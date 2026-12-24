<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\User;
use App\Notifications\PushNotice;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\Notification;
use Illuminate\Support\Facades\Storage;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/** An approved rider's license: the reminder, what stops when it expires, and renewing it. */
class RiderLicenseTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
        Storage::fake('local');
        Notification::fake();
        // Noon in the Philippines.
        $this->travelTo(Carbon::parse('2027-03-10 04:00:00', 'UTC'));
    }

    private function rider(string $expires): User
    {
        $rider = User::factory()->rider()->create();
        $rider->riderProfile->update(['license_expires_on' => $expires, 'is_available' => true]);
        $path = UploadedFile::fake()->image('license.jpg')->store("rider-documents/{$rider->id}", 'local');
        $rider->riderProfile->documents()->create(['type' => 'license_photo', 'path' => $path, 'mime' => 'image/jpeg', 'size' => 1]);

        return $rider;
    }

    private function check(): void
    {
        $this->artisan('patulod:check-licenses')->assertSuccessful();
    }

    private function renew(User $rider, string $expires): TestResponse
    {
        return $this->as($rider, 'sanctum')->post('/api/v1/rider/license',
            ['license_expires_on' => $expires, 'license_photo' => UploadedFile::fake()->image('new.jpg')], ['Accept' => 'application/json']);
    }

    private function as(User $user, string $guard): static
    {
        $this->app['auth']->forgetGuards();

        return $this->actingAs($user->fresh(), $guard);
    }

    private function decide(User $rider, string $what, array $body = []): TestResponse
    {
        $profile = $rider->riderProfile()->first();
        $document = $profile->documents()->where('type', 'license_renewal')->value('id');

        return $this->as(User::factory()->admin()->create(), 'web')
            ->postJson("/api/v1/admin/rider-applications/{$profile->id}/renewal/{$what}", ['document' => $document, ...$body]);
    }

    private function assertTold(User $rider, string $title, int $times = 1): void
    {
        $this->assertCount($times, Notification::sent($rider, PushNotice::class, fn (PushNotice $n) => $n->app === 'rider' && $n->title === $title));
    }

    public function test_riders_are_reminded_once_two_weeks_before(): void
    {
        $soon = $this->rider('2027-03-24');
        $later = $this->rider('2027-03-25');

        $this->check();
        $this->check();

        $this->assertTold($soon, 'Your license expires soon');
        $this->assertTrue($soon->riderProfile->fresh()->is_available);
        Notification::assertNothingSentTo($later);
        $this->as($soon, 'sanctum')->getJson('/api/v1/me')->assertJsonPath('rider.license.state', 'expiring');
        $this->as($later, 'sanctum')->getJson('/api/v1/me')->assertJsonPath('rider.license.state', 'ok');
    }

    public function test_a_license_is_good_through_its_last_day_in_the_philippines(): void
    {
        $rider = $this->rider('2027-03-10');
        $this->travelTo(Carbon::parse('2027-03-10 23:59:00', 'Asia/Manila'));
        $this->check();
        $this->assertTrue($rider->riderProfile->fresh()->is_available);

        // Still the 10th in UTC.
        $this->travelTo(Carbon::parse('2027-03-11 00:05:00', 'Asia/Manila'));
        $this->check();
        $this->check();
        $this->assertFalse($rider->riderProfile->fresh()->is_available);
        $this->assertTold($rider, 'Your license has expired');
    }

    public function test_an_expired_license_closes_waiting_offers_but_not_the_errand_under_way(): void
    {
        $rider = $this->rider('2027-03-09');
        $waiting = Errand::factory()->create()->offers()->create(['rider_id' => $rider->id, 'status' => 'pending', 'fee' => 9000, 'minutes' => 20]);
        $carried = Errand::factory()->assignedTo($rider)->create();

        $this->check();

        $this->assertSame(OfferStatus::Expired, $waiting->fresh()->status);
        $this->as($rider, 'sanctum')->postJson("/api/v1/rider/errands/{$carried->id}/status", ['status' => 'on_the_way'])->assertOk();
        $this->assertSame(ErrandStatus::OnTheWay, $carried->fresh()->status);
    }

    public function test_an_expired_license_takes_no_errands_even_before_the_daily_check(): void
    {
        $rider = $this->rider('2027-03-09');
        $errand = Errand::factory()->create();

        $this->as($rider, 'sanctum')->putJson("/api/v1/rider/errands/{$errand->id}/offer", ['fee' => 9000, 'minutes' => 20])
            ->assertStatus(409)->assertJsonPath('message', 'Your license has expired. Send your renewed license to take errands again.');
        $this->as($rider, 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])->assertStatus(409);
        $this->as($rider, 'sanctum')->putJson('/api/v1/rider/availability', ['available' => false])->assertOk();

        $offer = $errand->offers()->create(['rider_id' => $rider->id, 'status' => 'pending', 'fee' => 9000, 'minutes' => 20]);
        $this->as($errand->customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/offers/{$offer->id}/accept", ['fee' => 9000])->assertStatus(409);
        $this->assertSame(ErrandStatus::Open, $errand->fresh()->status);
    }

    public function test_an_approved_renewal_lets_the_rider_back_and_replaces_the_photo(): void
    {
        $rider = $this->rider('2027-03-09');
        $this->check();
        $old = $rider->riderProfile->documents()->first()->path;

        $this->renew($rider, '2032-03-09')->assertOk()
            ->assertJsonPath('rider.license.state', 'expired')->assertJsonPath('rider.license.renewal_sent', true);
        // Sent isn't checked: they still wait.
        $this->as($rider, 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])->assertStatus(409);

        $admin = User::factory()->admin()->create();
        $this->as($admin, 'web')->getJson('/api/v1/admin/dashboard')->assertJsonPath('license_renewals', 1);
        $this->as($admin, 'web')->getJson('/api/v1/admin/rider-applications?renewals=1')
            ->assertJsonPath('meta.total', 1)->assertJsonPath('data.0.renewal.license_expires_on', '2032-03-09');

        $this->decide($rider, 'approve')->assertOk()->assertJsonPath('renewal', null)->assertJsonPath('license_expires_on', '2032-03-09')
            ->assertJsonCount(1, 'documents')->assertJsonPath('documents.0.type', 'license_photo');
        Storage::disk('local')->assertMissing($old);
        Storage::disk('local')->assertExists($rider->riderProfile->documents()->first()->path);
        $this->assertSame(1, AdminAuditLog::where('action', 'rider.license_renewed')->count());
        $this->assertTold($rider, 'Your renewed license is approved');
        $this->as($rider, 'sanctum')->putJson('/api/v1/rider/availability', ['available' => true])->assertOk();

        // The next license gets its own reminder.
        $this->travelTo(Carbon::parse('2032-03-01 04:00:00', 'UTC'));
        $this->check();
        $this->assertTold($rider, 'Your license expires soon');
    }

    public function test_a_refused_renewal_says_why_and_can_be_sent_again(): void
    {
        $rider = $this->rider('2027-03-20');
        $this->renew($rider, '2032-03-20')->assertOk();
        $path = $rider->riderProfile->documents()->where('type', 'license_renewal')->value('path');

        $this->decide($rider, 'reject')->assertJsonValidationErrors('reason');
        $this->decide($rider, 'reject', ['reason' => 'The photo is too blurry to read.'])->assertOk()->assertJsonPath('renewal', null);
        Storage::disk('local')->assertMissing($path);
        $this->as($rider, 'sanctum')->getJson('/api/v1/me')
            ->assertJsonPath('rider.license.renewal_note', 'The photo is too blurry to read.')
            ->assertJsonPath('rider.license.renewal_sent', false);

        $this->renew($rider, '2032-03-20')->assertOk()->assertJsonPath('rider.license.renewal_note', null);
    }

    public function test_an_administrator_decides_only_on_the_photo_they_saw(): void
    {
        $rider = $this->rider('2027-03-20');
        $this->renew($rider, '2032-03-20')->assertOk();
        $seen = $rider->riderProfile->documents()->where('type', 'license_renewal')->first();
        $this->renew($rider, '2033-03-20')->assertOk();

        Storage::disk('local')->assertMissing($seen->path);
        $this->decide($rider, 'approve', ['document' => $seen->id])->assertStatus(409);
        $this->assertSame('2027-03-20', $rider->riderProfile->fresh()->license_expires_on->toDateString());
        $this->decide($rider, 'approve')->assertOk()->assertJsonPath('license_expires_on', '2033-03-20');
        $this->decide($rider, 'approve', ['document' => $seen->id])->assertStatus(409);
    }

    public function test_a_renewal_needs_a_later_date_and_an_approved_rider(): void
    {
        $rider = $this->rider('2027-03-20');
        $this->renew($rider, '2027-03-20')->assertJsonValidationErrors('license_expires_on');
        $this->as($rider, 'sanctum')->postJson('/api/v1/rider/license', ['license_expires_on' => '2032-03-20'])->assertJsonValidationErrors('license_photo');
        $this->renew(User::factory()->create(), '2032-03-20')->assertForbidden();
    }

    public function test_the_model_year_is_optional_and_shown_with_the_motorcycle(): void
    {
        $rider = $this->rider('2030-01-01');
        $vehicle = fn (array $body) => $this->as($rider, 'sanctum')->putJson('/api/v1/rider/vehicle', ['vehicle_color' => 'Gray', ...$body]);

        $vehicle(['vehicle_model' => 'Yamaha NMAX', 'vehicle_year' => 2025])->assertOk()->assertJsonPath('vehicle_year', 2025);
        $vehicle(['vehicle_model' => 'Yamaha NMAX', 'vehicle_year' => 25])->assertJsonValidationErrors('vehicle_year');
        $vehicle(['vehicle_model' => 'Yamaha NMAX', 'vehicle_year' => 2029])->assertJsonValidationErrors('vehicle_year');
        // Apps from before it was asked: kept for the same motorcycle, dropped for another.
        $vehicle(['vehicle_model' => 'Yamaha NMAX'])->assertOk()->assertJsonPath('vehicle_year', 2025);

        $errand = Errand::factory()->create();
        $errand->offers()->create(['rider_id' => $rider->id, 'status' => 'pending', 'fee' => 9000, 'minutes' => 20]);
        $this->as($errand->customer, 'sanctum')->getJson("/api/v1/errands/{$errand->id}/offers")->assertJsonPath('0.rider.vehicle_year', 2025);

        $vehicle(['vehicle_model' => 'Honda Beat'])->assertOk()->assertJsonPath('vehicle_year', null);
    }
}
