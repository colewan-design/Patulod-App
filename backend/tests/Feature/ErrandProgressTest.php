<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\Offer;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/**
 * After the choice (plan §4, steps 7–8): the rider's steps in order, the
 * customer's confirmation, cancelling with a reason, and expiry. Every change
 * is recorded as a status event.
 */
class ErrandProgressTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function step(User $rider, Errand $errand, ErrandStatus $to): TestResponse
    {
        return $this->actingAs($rider, 'sanctum')
            ->postJson("/api/v1/rider/errands/{$errand->id}/status", ['status' => $to->value]);
    }

    private function cancel(User $by, Errand $errand, ?string $reason = 'Plans changed, not needed now'): TestResponse
    {
        return $this->actingAs($by, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/cancel", ['reason' => $reason]);
    }

    public function test_the_rider_takes_each_step_in_order_and_the_customer_confirms(): void
    {
        $errand = Errand::factory()->create();
        $rider = User::factory()->rider()->create();
        $offer = $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$errand->id}/offer", ['fee' => 9000, 'minutes' => 30])->json('id');
        $this->actingAs($errand->customer, 'sanctum')
            ->postJson("/api/v1/errands/{$errand->id}/offers/{$offer}/accept", ['fee' => 9000])->assertOk();

        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/active')->assertOk()->assertJsonPath('id', $errand->id);
        $this->step($rider, $errand, ErrandStatus::OnTheWay)->assertOk()->assertJsonPath('status', 'on_the_way');
        $this->step($rider, $errand, ErrandStatus::PickedUpOrPurchased)->assertOk();
        $this->step($rider, $errand, ErrandStatus::DeliveringOrInProgress)->assertOk();
        $this->step($rider, $errand, ErrandStatus::DeliveringOrInProgress)->assertOk()
            ->assertJsonPath('status', 'delivering_or_in_progress');

        $this->actingAs($errand->customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/confirm")->assertOk()
            ->assertJsonPath('status', 'completed')
            ->assertJsonPath('events.*.status', ['assigned', 'on_the_way', 'picked_up_or_purchased', 'delivering_or_in_progress', 'completed'])
            ->assertJsonPath('events.*.by', ['customer', 'rider', 'rider', 'rider', 'customer']);

        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/active')->assertNoContent();
        $this->assertNotNull($errand->fresh()->completed_at);
    }

    public function test_the_rider_can_also_finish_it(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::DeliveringOrInProgress)->create();

        $this->step($rider, $errand, ErrandStatus::Completed)->assertOk()->assertJsonPath('status', 'completed');
        $this->step($rider, $errand, ErrandStatus::OnTheWay)->assertStatus(409);
    }

    public function test_steps_cannot_be_skipped_or_taken_by_anyone_else(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();

        $this->step($rider, $errand, ErrandStatus::DeliveringOrInProgress)->assertStatus(409);
        $this->step(User::factory()->rider()->create(), $errand, ErrandStatus::OnTheWay)->assertNotFound();
        $this->step($errand->customer, $errand, ErrandStatus::OnTheWay)->assertForbidden();

        $this->assertSame(ErrandStatus::Assigned, $errand->fresh()->status);
    }

    public function test_the_customer_confirms_only_once_the_rider_is_on_the_last_leg(): void
    {
        $errand = Errand::factory()->assignedTo(User::factory()->rider()->create(), ErrandStatus::OnTheWay)->create();

        $this->actingAs($errand->customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/confirm")->assertStatus(409);
    }

    public function test_the_customer_cancels_an_open_errand_with_a_reason_and_its_offers_close(): void
    {
        $errand = Errand::factory()->create();
        $rider = User::factory()->rider()->create();
        $offer = $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$errand->id}/offer", ['fee' => 9000, 'minutes' => 30])->json('id');

        $this->cancel($errand->customer, $errand, null)->assertUnprocessable()->assertJsonValidationErrors('reason');
        $this->cancel($errand->customer, $errand)->assertOk()
            ->assertJsonPath('status', 'cancelled')
            ->assertJsonPath('cancelled_by', 'customer')
            ->assertJsonPath('cancel_reason', 'Plans changed, not needed now');

        $this->assertSame('expired', Offer::find($offer)->status->value);
        $this->assertDatabaseHas('errand_status_events', [
            'errand_id' => $errand->id, 'to_status' => 'cancelled', 'actor_role' => 'customer', 'reason' => 'Plans changed, not needed now',
        ]);
    }

    public function test_the_rider_can_cancel_before_pickup_but_not_after(): void
    {
        $rider = User::factory()->rider()->create();
        $early = Errand::factory()->assignedTo($rider, ErrandStatus::OnTheWay)->create();
        $late = Errand::factory()->assignedTo($rider, ErrandStatus::PickedUpOrPurchased)->create();

        $this->cancel($rider, $early, 'Flat tyre on Naguilian Road')->assertOk()->assertJsonPath('cancelled_by', 'rider');
        $this->cancel($rider, $late)->assertStatus(409);
        $this->cancel(User::factory()->create(), $late)->assertNotFound();

        $this->assertSame(ErrandStatus::PickedUpOrPurchased, $late->fresh()->status);
    }

    public function test_the_expiry_command_closes_errands_nobody_chose_a_rider_for(): void
    {
        $due = Errand::factory()->create(['expires_at' => now()->subMinute()]);
        $notYet = Errand::factory()->create();

        $this->artisan('patulod:expire-errands')->assertSuccessful();

        $this->assertSame(ErrandStatus::Expired, $due->fresh()->status);
        $this->assertSame(ErrandStatus::Open, $notYet->fresh()->status);
        $this->assertDatabaseHas('errand_status_events', ['errand_id' => $due->id, 'to_status' => 'expired', 'actor_role' => 'system']);
    }

    public function test_the_customers_list_shows_their_errands_newest_first(): void
    {
        $customer = User::factory()->create();
        $older = Errand::factory()->for($customer, 'customer')->create(['status' => ErrandStatus::Completed]);
        $newer = Errand::factory()->for($customer, 'customer')->create();
        Errand::factory()->create();

        $this->actingAs($customer, 'sanctum')->getJson('/api/v1/errands')->assertOk()
            ->assertJsonPath('*.id', [$newer->id, $older->id]);
    }
}
