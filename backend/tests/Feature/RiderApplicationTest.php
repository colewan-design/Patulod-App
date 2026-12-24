<?php

namespace Tests\Feature;

use App\Enums\RiderStatus;
use App\Enums\Role;
use App\Models\AdminAuditLog;
use App\Models\User;
use App\Services\RiderApplications;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

/**
 * Exit criteria 2 and 3, rider side: riders can apply and be approved, and
 * nobody reaches rider functions without approval.
 */
class RiderApplicationTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        Storage::fake('local');
    }

    private function application(array $overrides = []): array
    {
        return [
            'vehicle_type' => 'motorcycle',
            'vehicle_model' => ' Honda Click 125i ',
            'vehicle_color' => 'Red',
            'vehicle_year' => '2024',
            'plate_number' => 'nbc 1234',
            'license_number' => 'n01-23-456789',
            'license_expires_on' => now()->addYear()->toDateString(),
            'is_adult' => '1',
            'owns_motorcycle' => '1',
            'license_photo' => UploadedFile::fake()->image('license.jpg', 800, 500),
            'orcr_photo' => UploadedFile::fake()->image('orcr.jpg', 800, 1100),
            'selfie' => UploadedFile::fake()->image('selfie.jpg', 600, 800),
            ...$overrides,
        ];
    }

    private function apply(User $user, array $overrides = [])
    {
        return $this->actingAs($user, 'sanctum')->post('/api/v1/rider/application', $this->application($overrides), ['Accept' => 'application/json']);
    }

    private function admin(): User
    {
        return User::factory()->admin()->create();
    }

    public function test_a_customer_applies_and_waits_for_review_without_rider_access(): void
    {
        $user = User::factory()->create();

        $this->apply($user)->assertCreated()
            ->assertJsonPath('status', 'pending')
            ->assertJsonPath('vehicle_model', 'Honda Click 125i')
            ->assertJsonPath('vehicle_color', 'Red')
            ->assertJsonPath('vehicle_year', 2024)
            ->assertJsonPath('plate_number', 'NBC 1234')
            ->assertJsonPath('license_number', 'N01-23-456789')
            ->assertJsonPath('documents', ['license_photo', 'orcr_photo', 'selfie']);

        $profile = $user->fresh()->riderProfile;
        $this->assertCount(3, $profile->documents);
        foreach ($profile->documents as $document) {
            Storage::disk('local')->assertExists($document->path);
        }
        $this->assertFalse($user->fresh()->hasRole(Role::Rider));
        $this->actingAs($user, 'sanctum')->getJson('/api/v1/rider/application')->assertOk()->assertJsonPath('status', 'pending');
    }

    public function test_someone_who_never_applied_gets_no_content(): void
    {
        $this->actingAs(User::factory()->create(), 'sanctum')->getJson('/api/v1/rider/application')->assertNoContent();
    }

    public function test_an_unfinished_profile_cannot_apply(): void
    {
        $this->apply(User::factory()->incomplete()->create())->assertUnprocessable();
    }

    public function test_details_and_photos_are_validated(): void
    {
        $user = User::factory()->create();

        $this->apply($user, ['selfie' => null])->assertUnprocessable()->assertJsonValidationErrors('selfie');
        $this->apply($user, ['license_expires_on' => now()->subDay()->toDateString()])
            ->assertUnprocessable()->assertJsonValidationErrors('license_expires_on');
        $this->apply($user, ['orcr_photo' => UploadedFile::fake()->create('orcr.pdf', 100, 'application/pdf')])
            ->assertUnprocessable()->assertJsonValidationErrors('orcr_photo');
        $this->apply($user, ['vehicle_type' => 'helicopter'])->assertUnprocessable()->assertJsonValidationErrors('vehicle_type');
        $this->apply($user, ['vehicle_model' => '  ', 'vehicle_color' => null])
            ->assertUnprocessable()->assertJsonValidationErrors(['vehicle_model', 'vehicle_color']);

        $this->assertNull($user->fresh()->riderProfile);
    }

    public function test_riders_are_adults_with_a_right_to_the_motorcycle(): void
    {
        $user = User::factory()->create();
        $this->apply($user, ['is_adult' => '0'])->assertJsonValidationErrors(['is_adult' => 'Riders have to be 18 or older.']);
        $this->apply($user, ['is_adult' => null])->assertJsonValidationErrors('is_adult');
        $this->apply($user, ['owns_motorcycle' => null])->assertJsonValidationErrors('owns_motorcycle');
        $this->apply($user, ['owns_motorcycle' => '0'])->assertJsonValidationErrors('owner_authorization');

        $letter = UploadedFile::fake()->image('letter.jpg');
        $this->apply($user, ['owns_motorcycle' => '0', 'owner_authorization' => $letter])->assertCreated()
            ->assertJsonPath('owns_motorcycle', false)
            ->assertJsonPath('documents', ['license_photo', 'orcr_photo', 'selfie', 'owner_authorization']);
        $this->assertNotNull($user->fresh()->riderProfile->adult_confirmed_at);

        // Nobody else's papers are kept when the motorcycle is the rider's own.
        $this->apply($other = User::factory()->create(), ['owner_authorization' => $letter])->assertCreated();
        $this->assertCount(3, $other->fresh()->riderProfile->documents);
    }

    public function test_approving_takes_every_check(): void
    {
        $this->apply($user = User::factory()->create(), ['owns_motorcycle' => '0', 'owner_authorization' => UploadedFile::fake()->image('letter.jpg')])
            ->assertCreated();
        $id = $user->fresh()->riderProfile->id;
        $admin = $this->admin();
        $this->app['auth']->forgetGuards();
        $approve = fn (array $checks) => $this->actingAs($admin, 'web')->postJson("/api/v1/admin/rider-applications/{$id}/approve", ['checks' => $checks]);

        $approve([])->assertUnprocessable();
        $approve(['age', 'licence', 'expiry', 'orcr'])->assertJsonValidationErrors('checks');
        $approve(['age', 'licence', 'expiry', 'orcr', 'owner_authorization'])->assertOk()->assertJsonPath('status', 'approved');
        $this->assertSame(['age', 'licence', 'expiry', 'orcr', 'owner_authorization'],
            AdminAuditLog::firstWhere('action', 'rider.approved')->meta['checks']);
    }

    public function test_an_approved_rider_describes_their_motorcycle_but_cannot_change_the_plate(): void
    {
        $rider = User::factory()->rider()->create();
        $rider->riderProfile->update(['vehicle_model' => null, 'vehicle_color' => null]);
        $plate = $rider->riderProfile->plate_number;

        $this->actingAs($rider, 'sanctum')
            ->putJson('/api/v1/rider/vehicle', ['vehicle_model' => ' Yamaha NMAX ', 'vehicle_color' => 'Gray', 'plate_number' => 'XYZ 9999'])
            ->assertOk()
            ->assertJsonPath('vehicle_model', 'Yamaha NMAX')
            ->assertJsonPath('vehicle_color', 'Gray')
            ->assertJsonPath('plate_number', $plate);
        $this->assertSame($plate, $rider->riderProfile->fresh()->plate_number);

        $this->actingAs($rider, 'sanctum')->putJson('/api/v1/rider/vehicle', ['vehicle_model' => ''])
            ->assertUnprocessable()->assertJsonValidationErrors(['vehicle_model', 'vehicle_color']);
        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->create(), 'sanctum')
            ->putJson('/api/v1/rider/vehicle', ['vehicle_model' => 'Honda Beat', 'vehicle_color' => 'Red'])
            ->assertForbidden();
    }

    public function test_a_pending_application_cannot_be_sent_again(): void
    {
        $user = User::factory()->create();
        $this->apply($user)->assertCreated();

        $this->apply($user)->assertStatus(409);
    }

    public function test_rider_functions_refuse_everyone_but_approved_riders(): void
    {
        $this->putJson('/api/v1/rider/availability', ['available' => true])->assertUnauthorized();

        $customer = User::factory()->create();
        $this->actingAs($customer, 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])->assertForbidden();

        $this->apply($customer)->assertCreated();
        $this->actingAs($customer, 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])->assertForbidden();

        app(RiderApplications::class)->approve($customer->fresh()->riderProfile, $this->admin());
        $this->app['auth']->forgetGuards();

        $this->actingAs($customer->fresh(), 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])
            ->assertOk()->assertJsonPath('is_available', true);
    }

    public function test_a_rejected_applicant_sees_why_and_can_apply_again(): void
    {
        $user = User::factory()->create();
        $this->apply($user)->assertCreated();
        $oldPaths = $user->fresh()->riderProfile->documents->pluck('path');

        app(RiderApplications::class)->reject($user->fresh()->riderProfile, $this->admin(), 'The OR/CR photo is too blurry to read.');

        $this->actingAs($user, 'sanctum')->getJson('/api/v1/me')
            ->assertJsonPath('rider.status', 'rejected')
            ->assertJsonPath('rider.review_note', 'The OR/CR photo is too blurry to read.');

        $this->apply($user)->assertCreated()->assertJsonPath('status', 'pending')->assertJsonPath('review_note', null);
        foreach ($oldPaths as $path) {
            Storage::disk('local')->assertMissing($path);
        }
    }

    public function test_suspension_takes_rider_access_away_and_reinstatement_gives_it_back(): void
    {
        $user = User::factory()->create();
        $this->apply($user)->assertCreated();
        $admin = $this->admin();
        $applications = app(RiderApplications::class);

        $applications->approve($user->fresh()->riderProfile, $admin);
        $applications->suspend($user->fresh()->riderProfile, $admin, 'Reported for reckless driving.');
        $this->assertSame(RiderStatus::Suspended, $user->fresh()->riderProfile->status);
        $this->actingAs($user->fresh(), 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])->assertForbidden();

        $applications->reinstate($user->fresh()->riderProfile, $admin);
        $this->app['auth']->forgetGuards();
        $this->actingAs($user->fresh(), 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])->assertOk();
    }
}
