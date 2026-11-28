<?php

namespace Tests\Feature;

use App\Models\Errand;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/**
 * Plan §5: the in-app history of errand news, one per app, which works with
 * or without Firebase. Riders hear when their offer is chosen, passed over,
 * or closes with the errand.
 */
class NotificationTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function history(User $user, string $app): TestResponse
    {
        $this->app['auth']->forgetGuards();

        return $this->actingAs($user, 'sanctum')->getJson("/api/v1/notifications?app={$app}")->assertOk();
    }

    private function offer(User $rider, Errand $errand, int $fee = 9000): int
    {
        $this->app['auth']->forgetGuards();

        return $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$errand->id}/offer", ['fee' => $fee, 'minutes' => 30])->json('id');
    }

    public function test_each_app_keeps_its_own_history_of_errand_news(): void
    {
        $customer = User::factory()->create(['name' => 'Ana Reyes']);
        $jun = User::factory()->rider()->create(['name' => 'Jun Dela Cruz']);
        $rose = User::factory()->rider()->create(['name' => 'Rose Bayan']);
        $errand = Errand::factory()->for($customer, 'customer')->create();

        $junOffer = $this->offer($jun, $errand, 9000);
        $this->offer($rose, $errand, 8000);
        $this->app['auth']->forgetGuards();
        $this->actingAs($customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/offers/{$junOffer}/accept", ['fee' => 9000])->assertOk();
        $this->app['auth']->forgetGuards();
        $this->actingAs($jun, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/messages", ['body' => 'On my way'])->assertCreated();

        $this->history($customer, 'customer')
            ->assertJsonPath('unread', 2)
            ->assertJsonCount(2, 'notifications')
            ->assertJsonPath('notifications.0.code', $errand->code)
            ->assertJsonPath('notifications.0.errand_id', $errand->id)
            ->assertJsonPath('notifications.0.read', false);
        $this->history($jun, 'rider')
            ->assertJsonPath('unread', 1)
            ->assertJsonPath('notifications.0.title', 'Ana chose your offer');
        $this->history($rose, 'rider')->assertJsonPath('notifications.0.title', 'Another rider was chosen');
        // Jun's own customer app hears nothing about the errands he rides, and messages stay in the chat.
        $this->history($jun, 'customer')->assertJsonPath('unread', 0)->assertJsonCount(0, 'notifications');

        $this->actingAs($customer, 'sanctum')->postJson('/api/v1/notifications/read', ['app' => 'customer'])->assertNoContent();
        $this->actingAs($customer, 'sanctum')->getJson('/api/v1/notifications/unread?app=customer')->assertJsonPath('unread', 0);
        $this->history($jun, 'rider')->assertJsonPath('unread', 1);
        $this->actingAs($jun, 'sanctum')->getJson('/api/v1/notifications')->assertUnprocessable()->assertJsonValidationErrors('app');
    }

    public function test_riders_hear_when_an_open_errand_closes_with_their_offer(): void
    {
        $jun = User::factory()->rider()->create();
        $rose = User::factory()->rider()->create();
        $cancelled = Errand::factory()->create();
        $this->offer($jun, $cancelled);
        $this->app['auth']->forgetGuards();
        $this->actingAs($cancelled->customer, 'sanctum')
            ->postJson("/api/v1/errands/{$cancelled->id}/cancel", ['reason' => 'Found another way'])->assertOk();

        $expiring = Errand::factory()->create(['expires_at' => now()->addMinutes(5)]);
        $this->offer($rose, $expiring);
        $this->travel(6)->minutes();
        $this->artisan('patulod:expire-errands')->assertSuccessful();

        $this->history($jun, 'rider')
            ->assertJsonPath('notifications.0.title', "{$cancelled->code} closed")
            ->assertJsonPath('notifications.0.body', 'The customer cancelled it, so your offer closed.');
        $this->history($rose, 'rider')
            ->assertJsonPath('notifications.0.title', "{$expiring->code} closed")
            ->assertJsonPath('notifications.0.body', 'No rider was chosen in time, so your offer closed.');
    }
}
