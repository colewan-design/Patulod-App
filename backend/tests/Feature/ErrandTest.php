<?php

namespace Tests\Feature;

use App\Enums\ErrandCategory;
use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\ServiceArea;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Str;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/**
 * Exit criterion 1 of Phase 2: a customer can post a valid request. And the
 * privacy rule that goes with it (plan §7, §9): riders browsing see areas,
 * never the customer's address, name or number, until one is assigned.
 */
class ErrandTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function areaId(string $slug = 'baguio-city'): int
    {
        return ServiceArea::where('slug', $slug)->value('id');
    }

    /** A pabili from Puregold to a home in Sto. Tomas, both pinned inside Baguio City. */
    private function pabili(array $overrides = []): array
    {
        return array_replace_recursive([
            'category' => 'pabili',
            'description' => 'Rice 5 kg, eggs (1 tray), cooking oil 1 L',
            'pickup' => [
                'label' => 'Puregold Magsaysay',
                'address' => 'Magsaysay Ave',
                'service_area_id' => $this->areaId(),
                'latitude' => 16.41674,
                'longitude' => 120.59613,
            ],
            'dropoff' => [
                'label' => 'Home',
                'address' => '12 Kayang St, Sto. Tomas Proper',
                'landmark' => 'Green gate beside the sari-sari store',
                'locality' => 'Sto. Tomas',
                'service_area_id' => $this->areaId(),
                'latitude' => 16.41458,
                'longitude' => 120.59445,
            ],
            'suggested_fee' => 10000,
            'purchase_budget' => 50000,
            'purchase_funding' => 'customer_first',
            'payment_method' => 'cash',
        ], $overrides);
    }

    /** The same errand as a parcel: no purchase, and a pickup that may be somebody's home. */
    private function parcel(array $overrides = []): array
    {
        return $this->pabili([
            'category' => 'parcel',
            'description' => 'Signed documents in a brown envelope',
            'pickup' => ['label' => 'Office', 'address' => '3F Lopez Bldg, Session Rd', 'locality' => 'Session Road'],
            'purchase_budget' => null,
            'purchase_funding' => null,
            ...$overrides,
        ]);
    }

    private function postErrand(User $customer, array $body, ?string $key = null): TestResponse
    {
        return $this->actingAs($customer, 'sanctum')
            ->postJson('/api/v1/errands', $body, ['Idempotency-Key' => $key ?? (string) Str::uuid()]);
    }

    public function test_a_customer_posts_a_pabili_and_it_opens_for_offers(): void
    {
        $this->freezeSecond();
        $customer = User::factory()->create();

        $response = $this->postErrand($customer, $this->pabili())->assertCreated()
            ->assertJsonPath('status', 'open')
            ->assertJsonPath('category', 'pabili')
            ->assertJsonPath('purchase_budget', 50000)
            ->assertJsonPath('purchase_funding', 'customer_first')
            ->assertJsonPath('dropoff.address', '12 Kayang St, Sto. Tomas Proper')
            ->assertJsonPath('dropoff.area', 'Sto. Tomas, Baguio City')
            ->assertJsonPath('expires_at', now()->addMinutes(180)->toIso8601String())
            ->assertJsonPath('events.0.status', 'open')
            ->assertJsonPath('events.0.by', 'customer');

        $this->assertMatchesRegularExpression('/^PT-\d{4,}$/', $response->json('code'));
        $this->assertDatabaseHas('errands', ['customer_id' => $customer->id, 'status' => 'open']);
    }

    public function test_the_road_distance_reaches_riders_rounded(): void
    {
        $this->postErrand(User::factory()->create(), $this->parcel(['distance_meters' => 4268]))->assertCreated()
            ->assertJsonPath('distance_meters', 4300);
        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->rider()->create(), 'sanctum')->getJson('/api/v1/rider/feed')->assertOk()
            ->assertJsonPath('0.distance_meters', 4300);

        $this->app['auth']->forgetGuards();
        $this->postErrand(User::factory()->create(), $this->parcel())->assertCreated()->assertJsonPath('distance_meters', null);
        $this->postErrand(User::factory()->create(), $this->parcel(['distance_meters' => -5]))
            ->assertUnprocessable()->assertJsonValidationErrors('distance_meters');
    }

    public function test_a_retried_post_with_the_same_key_returns_the_same_errand(): void
    {
        $customer = User::factory()->create();

        $first = $this->postErrand($customer, $this->pabili(), 'retry-key-0001')->assertCreated();
        $this->postErrand($customer, $this->pabili(), 'retry-key-0001')->assertOk()->assertJsonPath('id', $first->json('id'));

        $this->assertSame(1, Errand::count());
    }

    public function test_the_errand_is_validated(): void
    {
        $customer = User::factory()->create();

        $this->postErrand($customer, $this->pabili(['purchase_budget' => null]))
            ->assertUnprocessable()->assertJsonValidationErrors('purchase_budget');
        $this->postErrand($customer, $this->pabili(['purchase_funding' => null]))
            ->assertUnprocessable()->assertJsonValidationErrors('purchase_funding');
        $this->postErrand($customer, $this->parcel(['purchase_budget' => 50000]))
            ->assertUnprocessable()->assertJsonValidationErrors('purchase_budget');
        // A pin in Manila, with Baguio City chosen as the area.
        $this->postErrand($customer, $this->pabili(['dropoff' => ['latitude' => 14.5995, 'longitude' => 120.9842]]))
            ->assertUnprocessable()->assertJsonValidationErrors('dropoff.latitude');
        $this->postErrand($customer, $this->pabili(['pickup' => ['latitude' => 16.41674, 'longitude' => null]]))
            ->assertUnprocessable()->assertJsonValidationErrors('pickup.longitude');
        $this->postErrand($customer, $this->pabili(['needed_by' => now()->addDays(3)->toIso8601String()]))
            ->assertUnprocessable()->assertJsonValidationErrors('needed_by');
        $this->postErrand($customer, $this->pabili(['category' => 'ride', 'purchase_budget' => null, 'purchase_funding' => null]))
            ->assertUnprocessable()->assertJsonValidationErrors('category');
        $this->actingAs($customer, 'sanctum')->postJson('/api/v1/errands', $this->pabili())
            ->assertUnprocessable()->assertJsonValidationErrors('idempotency_key');

        ServiceArea::where('slug', 'baguio-city')->update(['enabled' => false]);
        $this->postErrand($customer, $this->pabili())
            ->assertUnprocessable()->assertJsonValidationErrors(['pickup.service_area_id', 'dropoff.service_area_id']);

        $this->assertSame(0, Errand::count());
    }

    public function test_both_stops_need_a_pin_inside_an_area_we_serve(): void
    {
        $customer = User::factory()->create();

        $this->postErrand($customer, $this->parcel(['pickup' => ['latitude' => null, 'longitude' => null]]))
            ->assertUnprocessable()
            ->assertJsonValidationErrors(['pickup.latitude' => 'Pin the pickup on the map.']);
        // Asin Road in Tuba, just past the Baguio boundary.
        $this->postErrand($customer, $this->parcel(['dropoff' => ['latitude' => 16.4030, 'longitude' => 120.5080]]))
            ->assertJsonValidationErrors(['dropoff.latitude' => "We're not there yet. Komyuter serves Baguio City and La Trinidad."]);
        // In La Trinidad, with Baguio City chosen.
        $this->postErrand($customer, $this->parcel(['dropoff' => ['latitude' => 16.4616, 'longitude' => 120.5877]]))
            ->assertJsonValidationErrors(['dropoff.latitude' => 'That pin is outside Baguio City.']);

        // Between the two is fine.
        $this->postErrand($customer, $this->parcel([
            'dropoff' => ['latitude' => 16.4616, 'longitude' => 120.5877, 'service_area_id' => $this->areaId('la-trinidad'), 'locality' => 'Pico'],
        ]))->assertCreated()->assertJsonPath('dropoff.area', 'Pico, La Trinidad');
    }

    public function test_a_pabili_costs_no_more_than_the_limit(): void
    {
        $customer = User::factory()->create();
        $this->postErrand($customer, $this->pabili(['purchase_budget' => 300_001]))
            ->assertJsonValidationErrors(['purchase_budget' => 'A pabili can cost up to ₱3,000.']);
        $this->postErrand($customer, $this->pabili(['purchase_budget' => 300_000]))->assertCreated();
    }

    public function test_the_apps_read_the_fee_rates_and_limits(): void
    {
        $this->getJson('/api/v1/errand-rules')->assertOk()
            ->assertJsonPath('fees', ['base' => 6000, 'base_meters' => 2000, 'per_km' => 1000, 'extras' => ['pabili' => 3000, 'queueing' => 5000]])
            ->assertJsonPath('items.max_purchase_budget', 300000);
    }

    public function test_requests_from_outside_are_counted_by_town_only(): void
    {
        $customer = User::factory()->create();
        $ask = fn (float $latitude, float $longitude) => $this->actingAs($customer, 'sanctum')
            ->postJson('/api/v1/outside-areas', compact('latitude', 'longitude'));
        $ask(16.4030, 120.5080)->assertNoContent();     // Tuba
        $ask(16.4030, 120.5081)->assertNoContent();
        $ask(14.5995, 120.9842)->assertNoContent();     // Manila
        $ask(16.41312, 120.59666)->assertNoContent();   // Session Road: served, so not counted

        $month = now()->format('Y-m');
        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->admin()->create(), 'web')->getJson('/api/v1/admin/outside-areas')->assertOk()
            ->assertExactJson([
                ['month' => $month, 'town' => 'Tuba', 'requests' => 2],
                ['month' => $month, 'town' => 'Elsewhere', 'requests' => 1],
            ]);
    }

    public function test_phone_numbers_go_with_the_conversation(): void
    {
        $this->freezeSecond();
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();
        $customer = $errand->customer;
        $seen = function () use ($errand, $rider, $customer): array {
            $this->app['auth']->forgetGuards();
            $forRider = $this->actingAs($rider->fresh(), 'sanctum')->getJson("/api/v1/errands/{$errand->id}")->assertOk()->json('customer.mobile');
            $this->app['auth']->forgetGuards();

            return [$forRider, $this->actingAs($customer->fresh(), 'sanctum')->getJson("/api/v1/errands/{$errand->id}")->assertOk()->json('rider.mobile')];
        };

        $this->assertSame([$customer->mobile, $rider->mobile], $seen());

        $errand->forceFill(['status' => ErrandStatus::Completed, 'completed_at' => now()])->save();
        $this->travel(23)->hours();
        $this->assertSame([$customer->mobile, $rider->mobile], $seen());
        $this->travel(2)->hours();
        $this->assertSame([null, null], $seen());

        // "Message only" keeps the number private even while the errand runs.
        $errand->forceFill(['status' => ErrandStatus::Assigned, 'completed_at' => null])->save();
        $customer->forceFill(['contact_preference' => 'message_only'])->save();
        $this->assertSame([null, $rider->mobile], $seen());
        $rider->forceFill(['contact_preference' => 'message_only'])->save();
        $this->assertSame([null, null], $seen());
    }

    public function test_rides_can_be_posted_once_switched_on(): void
    {
        config(['patulod.rides_enabled' => true]);

        $this->postErrand(User::factory()->create(), $this->parcel(['category' => 'ride', 'description' => 'One passenger']))
            ->assertCreated()->assertJsonPath('category', 'ride');
    }

    public function test_an_unfinished_profile_cannot_post(): void
    {
        $this->postErrand(User::factory()->incomplete()->create(), $this->pabili())->assertUnprocessable();
    }

    public function test_a_customer_has_a_limit_on_errands_going_at_once(): void
    {
        $customer = User::factory()->create();
        Errand::factory()->count(2)->for($customer, 'customer')->create();
        Errand::factory()->for($customer, 'customer')->create(['status' => ErrandStatus::Completed]);

        $this->postErrand($customer, $this->pabili())->assertCreated();
        $this->postErrand($customer, $this->pabili())->assertStatus(409);
    }

    public function test_needed_by_brings_the_closing_time_forward(): void
    {
        $this->freezeSecond();
        $neededBy = now()->addHour()->toIso8601String();

        $this->postErrand(User::factory()->create(), $this->pabili(['needed_by' => $neededBy]))
            ->assertCreated()
            ->assertJsonPath('needed_by', $neededBy)
            ->assertJsonPath('expires_at', $neededBy);
    }

    public function test_a_browsing_rider_sees_areas_but_not_the_customers_address_or_contact(): void
    {
        $customer = User::factory()->create(['name' => 'Maria Santos', 'mobile' => '+639171234567']);
        $parcel = $this->postErrand($customer, $this->parcel())->assertCreated()->json('id');
        $pabili = $this->postErrand($customer, $this->pabili())->assertCreated()->json('id');
        $rider = User::factory()->rider()->create();

        $feed = $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/feed')->assertOk();

        $byId = collect($feed->json())->keyBy('id');
        $this->assertNull($byId[$parcel]['pickup']['address'], 'A parcel pickup may be a home: area only.');
        $this->assertSame('Session Road, Baguio City', $byId[$parcel]['pickup']['area']);
        $this->assertSame('Magsaysay Ave', $byId[$pabili]['pickup']['address'], 'A store is public.');
        foreach ($byId as $errand) {
            $this->assertNull($errand['dropoff']['address']);
            $this->assertNull($errand['dropoff']['landmark']);
            $this->assertNull($errand['dropoff']['latitude']);
            $this->assertNull($errand['customer']);
        }
        foreach (['Maria', 'Santos', '+639171234567', 'Kayang', 'Green gate', '16.41458'] as $private) {
            $this->assertStringNotContainsString($private, $feed->getContent());
        }

        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$parcel}")->assertOk()
            ->assertJsonPath('dropoff.address', null)
            ->assertJsonPath('description', 'Signed documents in a brown envelope');
    }

    public function test_the_assigned_rider_sees_the_addresses_and_the_customers_first_name_and_number(): void
    {
        $customer = User::factory()->create(['name' => 'Maria Santos', 'mobile' => '+639171234567']);
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->for($customer, 'customer')->assignedTo($rider)->create();

        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")->assertOk()
            ->assertJsonPath('pickup.address', '3F Lopez Bldg, Session Rd')
            ->assertJsonPath('dropoff.address', '12 Kayang St, Sto. Tomas Proper')
            ->assertJsonPath('dropoff.landmark', 'Green gate beside the sari-sari store')
            ->assertJsonPath('customer.name', 'Maria')
            ->assertJsonPath('customer.mobile', '+639171234567')
            ->assertJsonPath('agreed_fee', 10000);
    }

    public function test_nobody_else_can_see_an_errand(): void
    {
        $open = Errand::factory()->create();
        $assigned = Errand::factory()->assignedTo(User::factory()->rider()->create())->create();
        $stranger = User::factory()->create();
        $otherRider = User::factory()->rider()->create();

        $this->actingAs($stranger, 'sanctum')->getJson("/api/v1/errands/{$open->id}")->assertNotFound();
        $this->actingAs($stranger, 'sanctum')->getJson("/api/v1/errands/{$open->id}/offers")->assertNotFound();
        $this->actingAs($otherRider, 'sanctum')->getJson("/api/v1/errands/{$assigned->id}")->assertNotFound();
        $this->actingAs($otherRider, 'sanctum')->getJson("/api/v1/errands/{$open->id}")->assertOk();
    }

    public function test_only_approved_riders_reach_the_feed(): void
    {
        $this->getJson('/api/v1/rider/feed')->assertUnauthorized();
        $this->actingAs(User::factory()->create(), 'sanctum')->getJson('/api/v1/rider/feed')->assertForbidden();
    }

    public function test_the_feed_shows_other_peoples_open_errands_newest_first_with_filters(): void
    {
        $rider = User::factory()->rider()->create();
        $parcel = Errand::factory()->create();
        $pabili = Errand::factory()->pabili()->create();
        $toLaTrinidad = Errand::factory()->create(['dropoff_area_id' => $this->areaId('la-trinidad'), 'dropoff_locality' => 'Pico']);
        Errand::factory()->create(['expires_at' => now()->subMinute()]);
        Errand::factory()->for($rider, 'customer')->create();
        Errand::factory()->assignedTo(User::factory()->rider()->create())->create();
        Errand::factory()->create(['category' => ErrandCategory::Ride]);

        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/feed')->assertOk()
            ->assertJsonPath('*.id', [$toLaTrinidad->id, $pabili->id, $parcel->id]);
        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/feed?category=pabili')->assertOk()
            ->assertJsonPath('*.id', [$pabili->id]);
        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/feed?area=la-trinidad')->assertOk()
            ->assertJsonPath('*.id', [$toLaTrinidad->id]);
    }
}
