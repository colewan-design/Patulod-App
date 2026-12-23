<?php

namespace Tests\Feature;

use App\Enums\Role;
use App\Http\Requests\Admin\ApproveRiderRequest;
use App\Mail\OneTimeCodeMail;
use App\Models\AdminAuditLog;
use App\Models\RiderProfile;
use App\Models\ServiceArea;
use App\Models\User;
use App\Services\RiderApplications;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

/**
 * Exit criteria 2 and 3, admin side: administrators approve riders, and only
 * administrators, signed in with password plus emailed code, reach admin functions.
 */
class AdminTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        Mail::fake();
        Storage::fake('local');
    }

    private function pendingApplication(?User $user = null): RiderProfile
    {
        return app(RiderApplications::class)->submit($user ?? User::factory()->create(), [
            'vehicle_type' => 'motorcycle',
            'vehicle_model' => 'Honda Click 125i',
            'vehicle_color' => 'Red',
            'plate_number' => 'NBC 1234',
            'license_number' => 'N01-23-456789',
            'license_expires_on' => now()->addYear()->toDateString(),
        ], [
            'license_photo' => UploadedFile::fake()->image('license.jpg'),
            'orcr_photo' => UploadedFile::fake()->image('orcr.jpg'),
            'selfie' => UploadedFile::fake()->image('selfie.jpg'),
        ]);
    }

    public function test_the_portal_needs_the_password_and_then_the_emailed_code(): void
    {
        $admin = User::factory()->admin()->create(['email' => 'ops@patulod.test']);

        $this->postJson('/api/v1/admin/login', ['email' => 'ops@patulod.test', 'password' => 'correct horse battery'])
            ->assertStatus(202)->assertJsonPath('next', 'code');
        $this->getJson('/api/v1/admin/me')->assertUnauthorized();

        $code = Mail::sent(OneTimeCodeMail::class)->last()->code;
        $this->postJson('/api/v1/admin/login/verify', ['code' => $code])->assertOk()->assertJsonPath('email', 'ops@patulod.test');

        $this->getJson('/api/v1/admin/me')->assertOk()->assertJsonPath('id', $admin->id);
        $this->assertDatabaseHas('admin_audit_logs', ['admin_id' => $admin->id, 'action' => 'admin.signed_in']);
    }

    public function test_a_wrong_password_or_a_non_administrator_gets_no_code(): void
    {
        User::factory()->admin()->create(['email' => 'ops@patulod.test']);
        $customer = User::factory()->create();

        $this->postJson('/api/v1/admin/login', ['email' => 'ops@patulod.test', 'password' => 'wrong password'])
            ->assertUnprocessable();
        $this->postJson('/api/v1/admin/login', ['email' => $customer->email, 'password' => 'anything at all'])
            ->assertUnprocessable();

        Mail::assertNothingSent();
    }

    public function test_an_app_sign_in_code_does_not_open_the_portal(): void
    {
        User::factory()->admin()->create(['email' => 'ops@patulod.test']);

        $this->postJson('/api/v1/admin/login', ['email' => 'ops@patulod.test', 'password' => 'correct horse battery'])->assertStatus(202);
        $this->travel(61)->seconds();
        $this->postJson('/api/v1/auth/email-code', ['email' => 'ops@patulod.test'])->assertStatus(202);
        $appCode = Mail::sent(OneTimeCodeMail::class)->last()->code;
        $portalCode = Mail::sent(OneTimeCodeMail::class)->first()->code;

        if ($appCode !== $portalCode) {
            $this->postJson('/api/v1/admin/login/verify', ['code' => $appCode])->assertUnprocessable();
        }
        $this->getJson('/api/v1/admin/me')->assertUnauthorized();
    }

    public function test_an_api_token_never_reaches_admin_routes_even_for_an_administrator(): void
    {
        $token = User::factory()->admin()->create()->createToken('phone')->plainTextToken;

        $this->withToken($token)->getJson('/api/v1/admin/dashboard')->assertUnauthorized();
    }

    public function test_customers_and_riders_are_refused_by_admin_routes(): void
    {
        $customer = User::factory()->create();

        $this->actingAs($customer, 'web')->getJson('/api/v1/admin/dashboard')->assertForbidden();
        $this->actingAs($customer, 'web')->getJson('/api/v1/admin/rider-applications')->assertForbidden();
    }

    public function test_an_administrator_approves_an_application_and_the_applicant_becomes_a_rider(): void
    {
        $admin = User::factory()->admin()->create();
        $application = $this->pendingApplication();

        $this->actingAs($admin, 'web')->getJson('/api/v1/admin/rider-applications?status=pending')
            ->assertOk()->assertJsonPath('data.0.id', $application->id)->assertJsonPath('meta.total', 1);

        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/rider-applications/{$application->id}/approve", ['checks' => ApproveRiderRequest::CHECKS])
            ->assertOk()->assertJsonPath('status', 'approved')->assertJsonPath('reviewer.id', $admin->id);

        $this->assertSame(['customer', 'rider'], $application->user->fresh()->roleNames());
        $this->assertDatabaseHas('admin_audit_logs', [
            'admin_id' => $admin->id, 'action' => 'rider.approved', 'subject_type' => 'RiderProfile', 'subject_id' => $application->id,
        ]);

        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/rider-applications/{$application->id}/approve", ['checks' => ApproveRiderRequest::CHECKS])->assertStatus(409);
    }

    public function test_rejecting_and_suspending_need_a_reason(): void
    {
        $admin = User::factory()->admin()->create();
        $application = $this->pendingApplication();

        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/rider-applications/{$application->id}/reject", [])
            ->assertUnprocessable()->assertJsonValidationErrors('reason');
        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/rider-applications/{$application->id}/reject", ['reason' => 'Selfie does not match the license.'])
            ->assertOk()->assertJsonPath('status', 'rejected')->assertJsonPath('review_note', 'Selfie does not match the license.');

        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/rider-applications/{$application->id}/suspend", ['reason' => 'Not approved yet.'])
            ->assertStatus(409);
    }

    public function test_an_administrator_cannot_approve_their_own_rider_application(): void
    {
        $admin = User::factory()->admin()->create();
        $own = $this->pendingApplication($admin);

        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/rider-applications/{$own->id}/approve", ['checks' => ApproveRiderRequest::CHECKS])->assertStatus(409);
        $this->assertFalse($admin->fresh()->roles->contains('role', Role::Rider));
    }

    public function test_verification_photos_need_a_fresh_signed_link_and_every_view_is_logged(): void
    {
        $admin = User::factory()->admin()->create();
        $application = $this->pendingApplication();

        $documents = $this->actingAs($admin, 'web')->getJson("/api/v1/admin/rider-applications/{$application->id}")
            ->assertOk()->assertJsonCount(3, 'documents')->json('documents');
        $url = $documents[0]['url'];
        $this->assertStringStartsWith('/api/v1/admin/rider-documents/', $url);

        $this->actingAs($admin, 'web')->get($url)->assertOk()->assertHeader('Cache-Control', 'max-age=0, no-store, private');
        $this->assertSame(1, AdminAuditLog::where('action', 'rider_document.viewed')->count());

        $this->actingAs($admin, 'web')->get(preg_replace('/signature=\w+/', 'signature=forged', $url))->assertForbidden();
        $this->travel(11)->minutes();
        $this->actingAs($admin, 'web')->get($url)->assertForbidden();
        $this->actingAs(User::factory()->create(), 'web')->get($url)->assertForbidden();
    }

    public function test_service_areas_switch_off_and_boundaries_are_validated(): void
    {
        $this->seed(ServiceAreaSeeder::class);
        $admin = User::factory()->admin()->create();
        $laTrinidad = ServiceArea::firstWhere('slug', 'la-trinidad');

        $this->getJson('/api/v1/service-areas')->assertOk()->assertJsonCount(2);

        $this->actingAs($admin, 'web')->patchJson("/api/v1/admin/service-areas/{$laTrinidad->id}", ['enabled' => false])
            ->assertOk()->assertJsonPath('enabled', false);
        $this->getJson('/api/v1/service-areas')->assertJsonCount(1)->assertJsonPath('0.slug', 'baguio-city');
        $this->assertDatabaseHas('admin_audit_logs', ['action' => 'service_area.updated', 'subject_id' => $laTrinidad->id]);

        $open = ['type' => 'Polygon', 'coordinates' => [[[120.5, 16.4], [120.6, 16.4], [120.6, 16.5]]]];
        $this->actingAs($admin, 'web')->patchJson("/api/v1/admin/service-areas/{$laTrinidad->id}", ['boundary' => $open])
            ->assertUnprocessable()->assertJsonValidationErrors('boundary');
    }

    public function test_the_seeded_areas_contain_the_places_patulod_serves(): void
    {
        $this->seed(ServiceAreaSeeder::class);
        $baguio = ServiceArea::firstWhere('slug', 'baguio-city');
        $laTrinidad = ServiceArea::firstWhere('slug', 'la-trinidad');

        $this->assertTrue($baguio->contains(16.40909, 120.59499));      // Burnham Park
        $this->assertTrue($laTrinidad->contains(16.44975, 120.58975));  // La Trinidad Municipal Hall
        $this->assertFalse($baguio->contains(14.5995, 120.9842));       // Manila
        $this->assertFalse($laTrinidad->contains(14.5995, 120.9842));
    }

    public function test_the_dashboard_counts_riders_by_status(): void
    {
        $admin = User::factory()->admin()->create();
        $this->pendingApplication();
        app(RiderApplications::class)->approve($this->pendingApplication(), $admin);

        $this->actingAs($admin, 'web')->getJson('/api/v1/admin/dashboard')->assertOk()
            ->assertJsonPath('riders.pending', 1)
            ->assertJsonPath('riders.approved', 1)
            ->assertJsonPath('users', 3);
    }
}
