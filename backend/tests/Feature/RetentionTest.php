<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Enums\ReportStatus;
use App\Enums\RiderStatus;
use App\Enums\Role;
use App\Models\Errand;
use App\Models\Report;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

/** Personal data goes when its period is over (config/patulod.php, and the website's privacy page). */
class RetentionTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
        Storage::fake('local');
    }

    private function cleanUp(): void
    {
        $this->artisan('patulod:clean-up')->assertSuccessful();
    }

    private function doneErrand(int $daysAgo, ?User $rider = null): Errand
    {
        $rider ??= User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)
            ->create(['completed_at' => now()->subDays($daysAgo), 'expires_at' => now()->subDays($daysAgo)]);
        $errand->forceFill(['assigned_at' => now()->subDays($daysAgo)])->save();
        $errand->messages()->create(['sender_id' => $errand->customer_id, 'body' => 'Blue gate, 0917 555 1234']);
        $errand->offers()->create(['rider_id' => $rider->id, 'status' => 'accepted', 'fee' => 10000, 'minutes' => 20, 'note' => 'Call me'])
            ->forceFill(['created_at' => now()->subDays($daysAgo)])->save();
        $path = UploadedFile::fake()->image('list.jpg')->store("errand-photos/{$errand->id}", 'local');
        $errand->photos()->create(['uploader_id' => $errand->customer_id, 'kind' => 'reference', 'path' => $path, 'mime' => 'image/jpeg', 'size' => 1]);
        $errand->reviews()->create(['reviewer_id' => $errand->customer_id, 'reviewee_id' => $rider->id, 'reviewer_role' => 'customer', 'rating' => 5, 'comment' => 'Thanks Ben']);
        $errand->reviews()->create(['reviewer_id' => $rider->id, 'reviewee_id' => $errand->customer_id, 'reviewer_role' => 'rider', 'rating' => 4]);

        return $errand->refresh();
    }

    private function report(Errand $errand, ReportStatus $status, ?int $closedDaysAgo): Report
    {
        $report = Report::create([
            'errand_id' => $errand->id, 'reporter_id' => $errand->rider_id, 'reported_id' => $errand->customer_id,
            'reporter_role' => 'rider', 'reason' => 'unsafe', 'details' => 'Threatened me', 'status' => $status,
        ]);
        $report->forceFill(['closed_at' => $closedDaysAgo === null ? null : now()->subDays($closedDaysAgo)])->save();

        return $report;
    }

    /** A rider with document photos, whose last sign of life was $daysAgo. */
    private function riderAway(int $daysAgo, RiderStatus $status = RiderStatus::Approved): array
    {
        $rider = User::factory()->rider()->create();
        $rider->forceFill(['last_seen_at' => now()->subDays($daysAgo)])->save();
        $rider->riderProfile->update(['status' => $status, 'submitted_at' => now()->subDays(400), 'reviewed_at' => $status === RiderStatus::Pending ? null : now()->subDays(max($daysAgo, 1))]);
        $path = UploadedFile::fake()->image('license.jpg')->store("rider-documents/{$rider->id}", 'local');
        $rider->riderProfile->documents()->create(['type' => 'license_photo', 'path' => $path, 'mime' => 'image/jpeg', 'size' => 1]);

        return [$rider, $path];
    }

    public function test_errand_details_go_after_90_days_and_the_record_stays(): void
    {
        $recent = $this->doneErrand(89);
        $old = $this->doneErrand(91);
        $oldPath = $old->photos()->first()->path;

        $this->cleanUp();

        $this->assertSame('Signed documents in a brown envelope', $recent->refresh()->description);
        $this->assertSame(1, $recent->messages()->count());
        Storage::disk('local')->assertExists($recent->photos()->first()->path);

        $old->refresh();
        $this->assertSame('Removed to protect privacy', $old->description);
        $this->assertSame('Removed to protect privacy', $old->dropoff_address);
        $this->assertNull($old->dropoff_landmark);
        $this->assertNull($old->pickup_latitude);
        $this->assertSame(0, $old->messages()->count());
        $this->assertSame(0, $old->photos()->count());
        $this->assertNull($old->offers()->first()->note);
        Storage::disk('local')->assertMissing($oldPath);
        $this->assertSame(10000, $old->agreed_fee);
        $this->assertSame(2, $old->reviews()->count());

        // Its customer can still open it.
        $this->actingAs($old->customer, 'sanctum')->getJson("/api/v1/errands/{$old->id}")->assertOk()
            ->assertJsonPath('agreed_fee', 10000);
    }

    public function test_unfinished_and_long_closed_errands(): void
    {
        $underWay = Errand::factory()->assignedTo(User::factory()->rider()->create())->create(['expires_at' => now()->subDays(200)]);
        $expired = Errand::factory()->create(['status' => ErrandStatus::Expired, 'expires_at' => now()->subDays(91)]);
        $cancelled = Errand::factory()->create(['status' => ErrandStatus::Cancelled, 'cancelled_at' => now()->subDays(91), 'cancel_reason' => 'Ana is ill']);

        $this->cleanUp();

        $this->assertNull($underWay->refresh()->details_removed_at);
        $this->assertNotNull($expired->refresh()->details_removed_at);
        $this->assertNull($cancelled->refresh()->cancel_reason);
    }

    public function test_a_reported_errand_waits_until_a_year_after_its_last_report_closed(): void
    {
        $open = $this->doneErrand(500);
        $this->report($open, ReportStatus::Resolved, 400);
        $this->report($open, ReportStatus::Open, null);
        $closedLately = $this->doneErrand(500);
        $this->report($closedLately, ReportStatus::Dismissed, 364);
        $closedLongAgo = $this->doneErrand(500);
        $this->report($closedLongAgo, ReportStatus::Resolved, 366);

        $this->cleanUp();

        foreach ([$open, $closedLately] as $kept) {
            $this->assertSame('Signed documents in a brown envelope', $kept->refresh()->description);
            $this->assertSame(1, $kept->messages()->count());
        }
        $this->assertSame(2, $open->reports()->count());
        $this->assertSame(0, $closedLongAgo->reports()->count());
        $this->assertNotNull($closedLongAgo->refresh()->details_removed_at);
    }

    public function test_warnings_go_after_a_year(): void
    {
        $user = User::factory()->create();
        $user->warnings()->create(['reason' => 'Old one.'])->forceFill(['created_at' => now()->subDays(366)])->save();
        $user->warnings()->create(['reason' => 'Recent one.'])->forceFill(['created_at' => now()->subDays(364)])->save();

        $this->artisan('patulod:clean-up')->assertSuccessful();

        $this->assertSame(['Recent one.'], $user->warnings()->pluck('reason')->all());
    }

    public function test_after_two_years_an_errand_names_nobody(): void
    {
        $old = $this->doneErrand(731);
        $older = $this->doneErrand(800, $old->rider);
        [$customer, $rider] = [$old->customer, $old->rider];

        $this->cleanUp();
        $this->cleanUp();

        foreach ([$old, $older] as $errand) {
            $errand->refresh();
            $this->assertNotContains($errand->customer_id, [$customer->id, $rider->id]);
            $this->assertNotSame($rider->id, $errand->rider_id);
            $this->assertSame('Deleted account', $errand->customer->firstName());
            $this->assertSame([5, 4], $errand->reviews()->orderBy('id')->pluck('rating')->all());
            $this->assertNull($errand->reviews()->first()->comment);
            $this->assertSame(0, $errand->offers()->count());
        }
        $this->assertDatabaseMissing('reviews', ['reviewee_id' => $rider->id]);
        $this->actingAs($customer, 'sanctum')->getJson("/api/v1/errands/{$old->id}")->assertNotFound();
    }

    public function test_a_rider_who_is_away_loses_their_documents_and_can_apply_again(): void
    {
        [$away, $awayPath] = $this->riderAway(91);
        [$active, $activePath] = $this->riderAway(89);

        $this->cleanUp();

        Storage::disk('local')->assertMissing($awayPath);
        Storage::disk('local')->assertExists($activePath);
        $this->assertSame(RiderStatus::Rejected, $away->refresh()->riderProfile->status);
        $this->assertFalse($away->hasRole(Role::Rider));
        $this->assertTrue($away->riderProfile->status->allowsResubmission());
        $this->assertSame(RiderStatus::Approved, $active->refresh()->riderProfile->status);

        $this->travel(91)->days();
        $active->forceFill(['last_seen_at' => now()])->save();
        $this->cleanUp();
        $this->assertDatabaseMissing('rider_profiles', ['user_id' => $away->id]);
    }

    public function test_signs_of_life_keep_a_rider_even_after_their_sign_in_is_gone(): void
    {
        [$signedIn] = $this->riderAway(200);
        $token = $signedIn->createToken('Phone')->accessToken;
        $token->forceFill(['last_used_at' => now()->subDays(10)])->save();
        [$carrying] = $this->riderAway(200);
        Errand::factory()->assignedTo($carrying)->create();
        // Cleaning up their old errands is not a sign of life.
        [$away] = $this->riderAway(200);
        $this->doneErrand(100, $away);

        $this->cleanUp();
        $token->delete();
        $this->cleanUp();

        $this->assertSame(RiderStatus::Approved, $signedIn->refresh()->riderProfile->status);
        $this->assertSame(RiderStatus::Approved, $carrying->refresh()->riderProfile->status);
        $this->assertSame(RiderStatus::Rejected, $away->refresh()->riderProfile->status);
    }

    public function test_rejected_and_abandoned_applications_go_and_suspended_ones_stay(): void
    {
        [$rejected, $path] = $this->riderAway(91, RiderStatus::Rejected);
        [$abandoned] = $this->riderAway(91, RiderStatus::Pending);
        [$waiting] = $this->riderAway(5, RiderStatus::Pending);
        [$suspended] = $this->riderAway(300, RiderStatus::Suspended);

        $this->cleanUp();

        Storage::disk('local')->assertMissing($path);
        $this->assertDatabaseMissing('rider_profiles', ['user_id' => $rejected->id]);
        $this->assertDatabaseMissing('rider_profiles', ['user_id' => $abandoned->id]);
        $this->assertDatabaseHas('rider_profiles', ['user_id' => $waiting->id]);
        $this->assertSame(1, $suspended->riderProfile->documents()->count());
    }
}
