<?php

namespace Tests\Feature;

use App\Models\Errand;
use App\Models\Offer;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/**
 * Exit criteria 2 and 3 of Phase 2: several riders can quote, and exactly one
 * can be assigned after the customer chooses (plan §4, §12).
 */
class OfferTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function offer(User $rider, Errand $errand, int $fee = 9000, int $minutes = 30, ?string $note = null): TestResponse
    {
        return $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$errand->id}/offer", ['fee' => $fee, 'minutes' => $minutes, 'note' => $note]);
    }

    private function accept(Errand $errand, int $offerId, int $fee): TestResponse
    {
        return $this->actingAs($errand->customer, 'sanctum')
            ->postJson("/api/v1/errands/{$errand->id}/offers/{$offerId}/accept", ['fee' => $fee]);
    }

    public function test_several_riders_quote_and_exactly_one_is_assigned(): void
    {
        $errand = Errand::factory()->create();
        $jun = User::factory()->rider()->create(['name' => 'Jun Dela Cruz', 'mobile' => '+639175550101']);
        $rose = User::factory()->rider()->create(['name' => 'Rose Bayan']);
        $mark = User::factory()->rider()->create(['name' => 'Mark Bautista']);

        $this->offer($jun, $errand, 9000, 30, 'I can go now.')->assertCreated()->assertJsonPath('status', 'pending');
        $this->offer($rose, $errand, 8000, 40)->assertCreated();
        $this->offer($mark, $errand, 10500, 20)->assertCreated();

        $this->actingAs($errand->customer, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")
            ->assertJsonPath('offer_count', 3);
        $offers = $this->actingAs($errand->customer, 'sanctum')->getJson("/api/v1/errands/{$errand->id}/offers")->assertOk()
            ->assertJsonPath('*.fee', [8000, 9000, 10500])
            ->assertJsonPath('1.rider.name', 'Jun')
            ->assertJsonPath('1.rider.mobile', null)
            // Choosing between offers: the bike and its plate, still no number.
            ->assertJsonPath('1.rider.vehicle', 'Motorcycle · '.$jun->riderProfile->plate_number)
            ->assertJsonPath('1.rider.plate_number', $jun->riderProfile->plate_number)
            ->assertJsonPath('1.rider.vehicle_model', $jun->riderProfile->vehicle_model)
            ->assertJsonPath('1.rider.vehicle_color', $jun->riderProfile->vehicle_color)
            ->assertJsonPath('1.rider.verified', true)
            ->assertJsonPath('1.rider.completed_errands', 0)
            ->assertJsonPath('1.note', 'I can go now.');
        $junOffer = $offers->json('1.id');

        $this->accept($errand, $junOffer, 9000)->assertOk()
            ->assertJsonPath('status', 'assigned')
            ->assertJsonPath('agreed_fee', 9000)
            ->assertJsonPath('rider.name', 'Jun')
            ->assertJsonPath('rider.mobile', '+639175550101')
            ->assertJsonPath('rider.vehicle', 'Motorcycle · '.$jun->riderProfile->plate_number)
            ->assertJsonPath('offer_count', 0);

        $roseOffer = Offer::where('rider_id', $rose->id)->value('id');
        $this->accept($errand, $roseOffer, 8000)->assertStatus(409);

        $this->assertSame($jun->id, $errand->fresh()->rider_id);
        $this->assertSame(
            ['accepted', 'declined', 'declined'],
            Offer::orderBy('id')->pluck('status')->map->value->all(),
        );
    }

    public function test_a_rider_changes_or_withdraws_a_pending_offer(): void
    {
        $errand = Errand::factory()->create();
        $rider = User::factory()->rider()->create();

        $id = $this->offer($rider, $errand, 9000)->assertCreated()->json('id');
        $this->offer($rider, $errand, 8000, 45)->assertOk()->assertJsonPath('id', $id)->assertJsonPath('fee', 8000);

        $this->actingAs($rider, 'sanctum')->deleteJson("/api/v1/rider/errands/{$errand->id}/offer")
            ->assertOk()->assertJsonPath('status', 'withdrawn');
        $this->actingAs($errand->customer, 'sanctum')->getJson("/api/v1/errands/{$errand->id}/offers")->assertJsonCount(0);

        $this->offer($rider, $errand, 8500)->assertOk()->assertJsonPath('status', 'pending')->assertJsonPath('id', $id);
    }

    public function test_the_customer_accepts_only_the_fee_they_saw(): void
    {
        $errand = Errand::factory()->create();
        $rider = User::factory()->rider()->create();
        $id = $this->offer($rider, $errand, 9000)->json('id');

        $this->offer($rider, $errand, 12000)->assertOk();

        $this->accept($errand, $id, 9000)->assertStatus(409);
        $this->assertSame('open', $errand->fresh()->status->value);
        $this->accept($errand, $id, 12000)->assertOk()->assertJsonPath('agreed_fee', 12000);
    }

    public function test_an_accepted_offer_can_no_longer_be_changed(): void
    {
        $errand = Errand::factory()->create();
        $rider = User::factory()->rider()->create();
        $id = $this->offer($rider, $errand, 9000)->json('id');
        $this->accept($errand, $id, 9000)->assertOk();

        $this->offer($rider, $errand, 20000)->assertStatus(409);
        $this->actingAs($rider, 'sanctum')->deleteJson("/api/v1/rider/errands/{$errand->id}/offer")->assertStatus(409);
        $this->assertSame(9000, Offer::find($id)->fee);
    }

    public function test_riders_cannot_offer_on_their_own_errand_or_while_unavailable(): void
    {
        $rider = User::factory()->rider()->create();

        $this->offer($rider, Errand::factory()->for($rider, 'customer')->create())->assertForbidden();
        $this->offer(User::factory()->create(), Errand::factory()->create())->assertForbidden();

        $rider->riderProfile->update(['is_available' => false]);
        $this->offer($rider, Errand::factory()->create())->assertStatus(409);
        $this->assertSame(0, Offer::count());
    }

    public function test_a_rider_carries_one_errand_at_a_time(): void
    {
        $rider = User::factory()->rider()->create();
        [$first, $second, $third] = Errand::factory()->count(3)->create();
        $firstOffer = $this->offer($rider, $first)->json('id');
        $secondOffer = $this->offer($rider, $second)->json('id');

        $this->accept($first, $firstOffer, 9000)->assertOk();

        $this->assertSame('expired', Offer::find($secondOffer)->status->value);
        $this->accept($second, $secondOffer, 9000)->assertStatus(409);
        $this->offer($rider, $third)->assertStatus(409);
    }

    public function test_a_rider_has_a_limit_on_waiting_offers(): void
    {
        $rider = User::factory()->rider()->create();
        $errands = Errand::factory()->count(6)->create();

        foreach ($errands->take(5) as $errand) {
            $this->offer($rider, $errand)->assertCreated();
        }
        $this->offer($rider, $errands->last())->assertStatus(409);
    }

    public function test_offers_close_when_the_errand_expires(): void
    {
        $errand = Errand::factory()->create();
        $rider = User::factory()->rider()->create();
        $id = $this->offer($rider, $errand)->json('id');

        $this->travelTo($errand->expires_at->addSecond());

        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/feed')->assertJsonCount(0);
        $this->accept($errand, $id, 9000)->assertStatus(409);
        $this->assertSame('expired', $errand->fresh()->status->value);
        $this->assertSame('expired', Offer::find($id)->status->value);
        $this->offer($rider, $errand)->assertStatus(409);
    }

    public function test_an_offer_is_accepted_only_through_its_own_errand(): void
    {
        $rider = User::factory()->rider()->create();
        $mine = Errand::factory()->create();
        $other = Errand::factory()->create();
        $offerOnOther = $this->offer($rider, $other)->json('id');

        $this->accept($mine, $offerOnOther, 9000)->assertNotFound();
        $this->assertSame('open', $other->fresh()->status->value);
    }

    public function test_my_offers_shows_each_errand_as_the_rider_may_see_it(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->create();
        $this->offer($rider, $errand, 9500)->assertCreated();

        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/offers')->assertOk()
            ->assertJsonPath('0.fee', 9500)
            ->assertJsonPath('0.errand.id', $errand->id)
            ->assertJsonPath('0.errand.dropoff.address', null)
            ->assertJsonPath('0.errand.my_offer.fee', 9500);
        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/offers?status=accepted')->assertJsonCount(0);
    }
}
