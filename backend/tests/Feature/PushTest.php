<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Models\DeviceToken;
use App\Models\Errand;
use App\Models\User;
use App\Notifications\PushNotice;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\Client\Request;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Notification;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

/**
 * Push notifications through Firebase Cloud Messaging: phones register,
 * changes become pushes for the other side, and nothing at all happens until
 * a Firebase service account is configured.
 */
class PushTest extends TestCase
{
    use RefreshDatabase;

    private const CLIENT_EMAIL = 'push@patulod-test.iam.gserviceaccount.com';

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    /** A service account file with a placeholder key; the access token is put in the cache instead of signed for. */
    private function configureFirebase(): void
    {
        $path = storage_path('framework/testing/firebase-test.json');
        @mkdir(dirname($path), 0777, true);
        file_put_contents($path, json_encode([
            'project_id' => 'patulod-test',
            'client_email' => self::CLIENT_EMAIL,
            'private_key' => 'placeholder',
        ]));
        config(['services.fcm.credentials' => $path]);
        Cache::put('fcm.access_token.'.self::CLIENT_EMAIL, 'test-access-token', now()->addHour());
    }

    private function offer(User $rider, Errand $errand, int $fee = 9000): int
    {
        return $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$errand->id}/offer", ['fee' => $fee, 'minutes' => 30])->json('id');
    }

    public function test_a_phone_registers_and_signing_out_stops_its_pushes(): void
    {
        $user = User::factory()->create();
        $bearer = ['Authorization' => 'Bearer '.$user->createToken('Pixel 6')->plainTextToken];

        $this->putJson('/api/v1/devices/push-token', ['token' => 'fcm-token-1', 'app' => 'customer'], $bearer)->assertNoContent();
        $this->putJson('/api/v1/devices/push-token', ['token' => 'fcm-token-1', 'app' => 'customer'], $bearer)->assertNoContent();
        $this->putJson('/api/v1/devices/push-token', ['token' => 'fcm-token-1', 'app' => 'driver'], $bearer)
            ->assertUnprocessable()->assertJsonValidationErrors('app');
        $this->assertSame(1, $user->deviceTokens()->count());

        $this->postJson('/api/v1/auth/logout', [], $bearer)->assertNoContent();
        $this->assertDatabaseCount('device_tokens', 0);
    }

    public function test_a_shared_phone_pushes_only_to_whoever_registered_it_last(): void
    {
        $first = User::factory()->create();
        $second = User::factory()->create();

        $this->actingAs($first, 'sanctum')->putJson('/api/v1/devices/push-token', ['token' => 'shared', 'app' => 'customer']);
        $this->app['auth']->forgetGuards();
        $this->actingAs($second, 'sanctum')->putJson('/api/v1/devices/push-token', ['token' => 'shared', 'app' => 'customer']);

        $this->assertSame($second->id, DeviceToken::where('token', 'shared')->value('user_id'));
    }

    public function test_changes_become_pushes_for_the_other_side_only(): void
    {
        $this->configureFirebase();
        Notification::fake();
        $customer = User::factory()->create(['name' => 'Ana Reyes']);
        $jun = User::factory()->rider()->create(['name' => 'Jun Dela Cruz']);
        $rose = User::factory()->rider()->create(['name' => 'Rose Bayan']);
        $errand = Errand::factory()->for($customer, 'customer')->create();

        $junOffer = $this->offer($jun, $errand, 9000);
        $this->offer($rose, $errand, 8000);
        Notification::assertSentTo($customer, PushNotice::class, fn (PushNotice $n) => $n->app === 'customer'
            && $n->title === "New offer on {$errand->code}" && $n->body === 'Jun offered ₱90.');

        $this->actingAs($customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/offers/{$junOffer}/accept", ['fee' => 9000])->assertOk();
        Notification::assertSentTo($jun, PushNotice::class, fn (PushNotice $n) => $n->app === 'rider' && $n->title === 'Ana chose your offer');
        Notification::assertSentTo($rose, PushNotice::class, fn (PushNotice $n) => $n->title === 'Another rider was chosen');

        $this->actingAs($jun, 'sanctum')->postJson("/api/v1/rider/errands/{$errand->id}/status", ['status' => 'on_the_way'])->assertOk();
        Notification::assertSentTo($customer, PushNotice::class, fn (PushNotice $n) => $n->title === 'Jun is on the way'
            && $n->data === ['errand_id' => (string) $errand->id, 'code' => $errand->code]);

        $this->actingAs($jun, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/messages", ['body' => 'Nasa Puregold na ako'])->assertCreated();
        Notification::assertSentTo($customer, PushNotice::class, fn (PushNotice $n) => $n->channel === 'messages'
            && $n->title === 'Message from Jun' && $n->body === 'Nasa Puregold na ako'
            && $n->data === ['errand_id' => (string) $errand->id, 'code' => $errand->code, 'open' => 'chat']);

        // Nobody hears about their own action: Jun's steps and message never push to Jun.
        Notification::assertNotSentTo($jun, PushNotice::class, fn (PushNotice $n) => str_contains($n->title, 'on the way') || $n->channel === 'messages');
    }

    public function test_without_firebase_notices_reach_only_the_in_app_history(): void
    {
        Notification::fake();
        $errand = Errand::factory()->create();
        $rider = User::factory()->rider()->create();
        $offer = $this->offer($rider, $errand);
        $this->actingAs($errand->customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/offers/{$offer}/accept", ['fee' => 9000]);
        $this->actingAs($rider, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/messages", ['body' => 'On my way'])->assertCreated();

        Notification::assertSentTo($rider, PushNotice::class, fn (PushNotice $n, array $channels) => $channels === ['database']);
        // Messages have their own unread count, so without Firebase they go nowhere.
        Notification::assertNotSentTo($errand->customer, PushNotice::class, fn (PushNotice $n, array $channels) => $n->channel === 'messages' && $channels !== []);
    }

    public function test_a_push_reaches_firebase_and_a_dead_token_is_forgotten(): void
    {
        $this->configureFirebase();
        Http::fake([
            'fcm.googleapis.com/*' => Http::sequence()
                ->push(['name' => 'projects/patulod-test/messages/1'])
                ->push(['error' => ['status' => 'NOT_FOUND', 'details' => [['errorCode' => 'UNREGISTERED']]]], 404),
        ]);
        $user = User::factory()->create();
        $user->deviceTokens()->create(['token' => 'alive', 'app' => 'rider']);
        $user->deviceTokens()->create(['token' => 'gone', 'app' => 'rider']);
        $user->deviceTokens()->create(['token' => 'customer-app', 'app' => 'customer']);

        $user->notify(new PushNotice('rider', 'Ana chose your offer', 'PT-1001: ₱90 is yours in full.', 'errands', ['errand_id' => '1']));

        Http::assertSentCount(2);
        Http::assertSent(fn (Request $request) => $request->url() === 'https://fcm.googleapis.com/v1/projects/patulod-test/messages:send'
            && $request->hasHeader('Authorization', 'Bearer test-access-token')
            && $request['message']['token'] === 'alive'
            && $request['message']['android']['notification']['channel_id'] === 'errands'
            && data_get(json_decode($request->body(), true), 'message.data') === ['errand_id' => '1']);
        $this->assertEqualsCanonicalizing(['alive', 'customer-app'], DeviceToken::pluck('token')->all());
    }

    public function test_a_push_without_data_still_sends_firebase_an_object(): void
    {
        $this->configureFirebase();
        Http::fake(['fcm.googleapis.com/*' => Http::response(['name' => 'projects/patulod-test/messages/1'])]);
        $user = User::factory()->create();
        $user->deviceTokens()->create(['token' => 'alive', 'app' => 'customer']);

        $user->notify(new PushNotice('customer', 'Welcome', 'Komyuter is ready.'));

        Http::assertSent(fn (Request $request) => str_contains($request->body(), '"data":{}'));
    }

    public function test_finishing_tells_the_side_that_did_not_finish_it(): void
    {
        $this->configureFirebase();
        Notification::fake();
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::DeliveringOrInProgress)->create();

        $this->actingAs($errand->customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/confirm")->assertOk();

        Notification::assertSentTo($rider, PushNotice::class, fn (PushNotice $n) => $n->title === "{$errand->code} is done"
            && str_starts_with($n->body, '₱100 is yours in full.'));
        Notification::assertNotSentTo($errand->customer, PushNotice::class);
    }

    public function test_proof_photos_and_patulod_cancellations_reach_the_customer(): void
    {
        $this->configureFirebase();
        Notification::fake();
        Storage::fake('local');
        $jun = User::factory()->rider()->create(['name' => 'Jun Dela Cruz']);
        $errand = Errand::factory()->assignedTo($jun, ErrandStatus::OnTheWay)->create();

        $this->actingAs($jun, 'sanctum')->post("/api/v1/errands/{$errand->id}/photos", [
            'kind' => 'pickup',
            'photo' => UploadedFile::fake()->image('receipt.jpg'),
        ], ['Accept' => 'application/json'])->assertCreated();
        Notification::assertSentTo($errand->customer, PushNotice::class, fn (PushNotice $n) => $n->title === 'Jun added a photo'
            && $n->body === "Proof of pickup for {$errand->code}.");

        $admin = User::factory()->admin()->create();
        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/errands/{$errand->id}/cancel", ['reason' => 'Safety report from the rider.'])->assertOk();
        foreach ([$errand->customer, $jun] as $party) {
            Notification::assertSentTo($party, PushNotice::class, fn (PushNotice $n) => $n->title === "Komyuter cancelled {$errand->code}"
                && $n->body === 'Safety report from the rider.');
        }
    }
}
