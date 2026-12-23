<?php

namespace Tests\Feature;

use App\Events\ErrandChanged;
use App\Events\MessageSent;
use App\Events\OfferChanged;
use App\Models\Errand;
use App\Models\ServiceArea;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Broadcast;
use Illuminate\Support\Facades\Event;
use Illuminate\Support\Str;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/**
 * Live updates over Reverb (stack.md §6): who may join which channel, and
 * who is told about each change. Events carry ids only.
 */
class RealtimeTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    /**
     * Tests broadcast to the null driver (phpunit.xml). Channels register on
     * the driver that exists at boot, so switching to Reverb means registering
     * them again on the new one.
     */
    private function useReverb(): void
    {
        config([
            'broadcasting.default' => 'reverb',
            'broadcasting.connections.reverb.key' => 'test-key',
            'broadcasting.connections.reverb.secret' => 'test-secret',
            'broadcasting.connections.reverb.app_id' => 'test-app',
        ]);
        Broadcast::forgetDrivers();
        require base_path('routes/channels.php');
    }

    private function join(User $user, string $channel): TestResponse
    {
        return $this->actingAs($user, 'sanctum')->postJson('/api/v1/broadcasting/auth', [
            'socket_id' => '1234.5678',
            'channel_name' => "private-{$channel}",
        ]);
    }

    /** @param list<PrivateChannel> $channels */
    private function names(array $channels): array
    {
        return collect($channels)->map->name->sort()->values()->all();
    }

    public function test_people_join_only_their_own_channel_and_riders_the_feed(): void
    {
        $this->useReverb();
        $customer = User::factory()->create();
        $rider = User::factory()->rider()->create();

        $this->join($customer, "users.{$customer->id}")->assertOk()->assertJsonStructure(['auth']);
        $this->join($customer, "users.{$rider->id}")->assertForbidden();
        $this->join($customer, 'riders')->assertForbidden();
        $this->join($rider, 'riders')->assertOk();

        $this->app['auth']->forgetGuards();
        $this->postJson('/api/v1/broadcasting/auth', ['socket_id' => '1234.5678', 'channel_name' => 'private-riders'])
            ->assertUnauthorized();
    }

    public function test_the_apps_learn_where_to_connect(): void
    {
        $user = User::factory()->create();
        $this->actingAs($user, 'sanctum')->getJson('/api/v1/realtime')->assertNoContent();

        $this->useReverb();
        config(['patulod.realtime.port' => 8080, 'patulod.realtime.scheme' => 'http', 'patulod.realtime.host' => null]);
        $this->actingAs($user, 'sanctum')->getJson('/api/v1/realtime')->assertOk()
            ->assertExactJson(['key' => 'test-key', 'host' => null, 'port' => 8080, 'scheme' => 'http', 'auth_path' => 'broadcasting/auth']);
    }

    public function test_each_change_reaches_the_people_it_concerns(): void
    {
        Event::fake([ErrandChanged::class, OfferChanged::class, MessageSent::class]);
        $customer = User::factory()->create();
        $jun = User::factory()->rider()->create();
        $rose = User::factory()->rider()->create();

        $baguio = ServiceArea::where('slug', 'baguio-city')->value('id');
        $errandId = $this->actingAs($customer, 'sanctum')->postJson('/api/v1/errands', [
            'category' => 'parcel',
            'description' => 'Signed documents in a brown envelope',
            'pickup' => ['label' => 'Office', 'address' => 'Session Rd', 'service_area_id' => $baguio, 'latitude' => 16.41312, 'longitude' => 120.59666],
            'dropoff' => ['label' => 'Home', 'address' => 'Kayang St', 'service_area_id' => $baguio, 'latitude' => 16.41458, 'longitude' => 120.59445],
            'payment_method' => 'cash',
        ], ['Idempotency-Key' => (string) Str::uuid()])->assertCreated()->json('id');
        Event::assertDispatched(ErrandChanged::class, fn (ErrandChanged $e) => $e->feedChanged
            && $this->names($e->broadcastOn()) === ['private-riders', "private-users.{$customer->id}"]);

        $errand = Errand::find($errandId);
        $junOffer = $this->actingAs($jun, 'sanctum')->putJson("/api/v1/rider/errands/{$errandId}/offer", ['fee' => 9000, 'minutes' => 30])->json('id');
        $this->actingAs($rose, 'sanctum')->putJson("/api/v1/rider/errands/{$errandId}/offer", ['fee' => 8000, 'minutes' => 30]);
        Event::assertDispatched(OfferChanged::class, fn (OfferChanged $e) => $e->isNew && $e->offer->rider_id === $jun->id
            && $this->names($e->broadcastOn()) === collect(["private-users.{$customer->id}", "private-users.{$jun->id}"])->sort()->values()->all());

        Event::fake([ErrandChanged::class, MessageSent::class]);
        $this->actingAs($customer, 'sanctum')->postJson("/api/v1/errands/{$errandId}/offers/{$junOffer}/accept", ['fee' => 9000])->assertOk();
        Event::assertDispatched(ErrandChanged::class, function (ErrandChanged $e) use ($customer, $jun, $rose) {
            return $e->feedChanged && $e->broadcastWith()['status'] === 'assigned'
                && $this->names($e->broadcastOn()) === collect(['private-riders', "private-users.{$customer->id}", "private-users.{$jun->id}", "private-users.{$rose->id}"])->sort()->values()->all();
        });

        $this->actingAs($jun, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/messages", ['body' => 'On my way'])->assertCreated();
        Event::assertDispatched(MessageSent::class, fn (MessageSent $e) => $e->broadcastWith()['errand_id'] === $errand->id
            && ! array_key_exists('body', $e->broadcastWith())
            && $this->names($e->broadcastOn()) === collect(["private-users.{$customer->id}", "private-users.{$jun->id}"])->sort()->values()->all());
    }
}
