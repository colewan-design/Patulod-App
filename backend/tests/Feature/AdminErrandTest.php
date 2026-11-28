<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

/**
 * Plan §5.3: administrators browse errands, call one off with a reason, and
 * see who has cancelled too often lately (plan §15.5).
 */
class AdminErrandTest extends TestCase
{
    use RefreshDatabase;

    private User $admin;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
        $this->admin = User::factory()->admin()->create();
    }

    public function test_administrators_find_errands_by_status_and_search(): void
    {
        $ana = User::factory()->create(['name' => 'Ana Quintessa', 'email' => 'ana.quintessa@example.com']);
        $open = Errand::factory()->for($ana, 'customer')->create();
        $running = Errand::factory()->assignedTo(User::factory()->rider()->create(['name' => 'Jun Dela Cruz']), ErrandStatus::OnTheWay)->create();
        Errand::factory()->create(['status' => ErrandStatus::Expired]);

        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/errands')->assertOk()->assertJsonCount(3, 'data');
        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/errands?status=active')->assertJsonCount(2, 'data');
        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/errands?status=in_progress')
            ->assertJsonCount(1, 'data')->assertJsonPath('data.0.rider.name', 'Jun Dela Cruz');
        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/errands?search=quintessa')
            ->assertJsonCount(1, 'data')->assertJsonPath('data.0.id', $open->id);
        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/errands?search='.strtolower($running->code))
            ->assertJsonCount(1, 'data')->assertJsonPath('data.0.code', $running->code);

        $this->actingAs($this->admin, 'web')->getJson("/api/v1/admin/errands/{$running->id}")->assertOk()
            ->assertJsonPath('dropoff.address', '12 Kayang St, Sto. Tomas Proper')
            ->assertJsonPath('message_count', 0)
            ->assertJsonStructure(['events', 'offers', 'reviews', 'photos']);

        $this->actingAs(User::factory()->create(), 'web')->getJson('/api/v1/admin/errands')->assertForbidden();
    }

    public function test_patulod_calls_off_an_errand_with_a_reason_both_sides_see(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::PickedUpOrPurchased)->create();
        $open = Errand::factory()->create();
        $offer = $open->offers()->create(['rider_id' => $rider->id, 'status' => OfferStatus::Pending, 'fee' => 9000, 'minutes' => 30]);

        $this->actingAs($this->admin, 'web')->postJson("/api/v1/admin/errands/{$errand->id}/cancel", ['reason' => 'x'])
            ->assertUnprocessable()->assertJsonValidationErrors('reason');
        $this->actingAs($this->admin, 'web')->postJson("/api/v1/admin/errands/{$errand->id}/cancel", ['reason' => 'Prohibited item: prescription drugs.'])
            ->assertOk()
            ->assertJsonPath('status', 'cancelled')
            ->assertJsonPath('cancelled_by', 'patulod')
            ->assertJsonPath('events.0.by', 'admin');
        $this->actingAs($this->admin, 'web')->postJson("/api/v1/admin/errands/{$open->id}/cancel", ['reason' => 'Duplicate of PT-1001.'])->assertOk();
        $this->assertSame(OfferStatus::Expired, $offer->fresh()->status);
        $this->actingAs($this->admin, 'web')->postJson("/api/v1/admin/errands/{$open->id}/cancel", ['reason' => 'Again, by mistake.'])->assertStatus(409);

        $this->assertSame(2, AdminAuditLog::where('action', 'errand.cancelled')->count());
        $this->app['auth']->forgetGuards();
        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")
            ->assertJsonPath('cancelled_by', 'patulod')
            ->assertJsonPath('cancel_reason', 'Prohibited item: prescription drugs.');
    }

    public function test_frequent_cancellations_put_an_account_up_for_review(): void
    {
        $rider = User::factory()->rider()->create(['name' => 'Jun Dela Cruz']);
        $customer = User::factory()->create(['name' => 'Ana Reyes']);
        $cancelled = fn (User $by, string $as, array $extra = []) => Errand::factory()
            ->assignedTo($as === 'rider' ? $by : User::factory()->rider()->create(), ErrandStatus::Cancelled)
            ->create([
                ...($as === 'customer' ? ['customer_id' => $by->id] : []),
                'cancelled_by' => $as,
                'cancelled_at' => now(),
                'cancel_reason' => "Cancelled by the {$as}",
                ...$extra,
            ]);

        $cancelled($rider, 'rider');
        $cancelled($rider, 'rider');
        $cancelled($rider, 'rider', ['cancelled_at' => now()->subDays(40)]);
        $cancelled($customer, 'customer');
        $cancelled($customer, 'customer');
        // Calling off an open errand before choosing anyone doesn't count.
        Errand::factory()->for($customer, 'customer')->create(['status' => ErrandStatus::Cancelled, 'cancelled_by' => 'customer', 'cancelled_at' => now()]);

        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/cancellation-reviews')->assertOk()->assertJsonCount(0, 'accounts');
        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/dashboard')->assertJsonPath('cancellation_reviews', 0);

        $cancelled($rider, 'rider');
        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/cancellation-reviews')->assertOk()
            ->assertJsonPath('review_after', 3)
            ->assertJsonCount(1, 'accounts')
            ->assertJsonPath('accounts.0.user.name', 'Jun Dela Cruz')
            ->assertJsonPath('accounts.0.as', 'rider')
            ->assertJsonPath('accounts.0.cancellations', 3)
            ->assertJsonPath('accounts.0.rider_profile_id', $rider->riderProfile->id)
            ->assertJsonCount(3, 'accounts.0.recent');
        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/dashboard')->assertJsonPath('cancellation_reviews', 1);
    }

    public function test_the_dashboard_counts_errands(): void
    {
        $rider = User::factory()->rider()->create();
        Errand::factory()->count(2)->create();
        Errand::factory()->assignedTo($rider, ErrandStatus::OnTheWay)->create();
        Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);
        Errand::factory()->create(['status' => ErrandStatus::Cancelled, 'cancelled_by' => 'customer', 'cancelled_at' => now()]);

        $this->actingAs($this->admin, 'web')->getJson('/api/v1/admin/dashboard')->assertOk()
            ->assertJsonPath('errands.open', 2)
            ->assertJsonPath('errands.in_progress', 1)
            ->assertJsonPath('errands.posted_7d', 5)
            ->assertJsonPath('errands.completed_7d', 1)
            ->assertJsonPath('errands.cancelled_7d', 1);
    }
}
