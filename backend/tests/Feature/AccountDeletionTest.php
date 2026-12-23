<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Enums\RiderStatus;
use App\Models\Errand;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

/** People delete their own account from the apps (Google Play asks for it; plan §9, data minimisation). */
class AccountDeletionTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
        Storage::fake('local');
    }

    public function test_deleting_removes_who_the_customer_was_and_keeps_the_riders_record(): void
    {
        $rider = User::factory()->rider()->create();
        $customer = User::factory()->create(['name' => 'Ana Santos', 'email' => 'ana@example.com']);
        $done = Errand::factory()->for($customer, 'customer')->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);
        $done->messages()->create(['sender_id' => $customer->id, 'body' => 'Blue gate, 0917 555 1234']);
        $done->messages()->create(['sender_id' => $rider->id, 'body' => 'On my way']);
        $path = UploadedFile::fake()->image('list.jpg')->store("errand-photos/{$done->id}", 'local');
        $done->photos()->create(['uploader_id' => $customer->id, 'kind' => 'reference', 'path' => $path, 'mime' => 'image/jpeg', 'size' => 1]);
        $open = Errand::factory()->for($customer, 'customer')->create();
        $offer = $open->offers()->create(['rider_id' => $rider->id, 'status' => OfferStatus::Pending, 'fee' => 9000, 'minutes' => 20]);
        $avatar = UploadedFile::fake()->image('me.jpg')->store("avatars/{$customer->id}", 'local');
        $customer->forceFill(['avatar_path' => $avatar, 'avatar_updated_at' => now()])->save();
        $token = $customer->createToken('Phone')->plainTextToken;

        $this->withToken($token)->deleteJson('/api/v1/me')->assertNoContent();

        $this->app['auth']->forgetGuards();
        $this->withToken($token)->getJson('/api/v1/me')->assertUnauthorized();
        $customer->refresh();
        $this->assertNull($customer->name);
        $this->assertNull($customer->mobile);
        $this->assertNotNull($customer->deleted_at);
        $this->assertDatabaseMissing('users', ['email' => 'ana@example.com']);
        Storage::disk('local')->assertMissing([$path, $avatar]);
        $this->assertSame(ErrandStatus::Cancelled, $open->refresh()->status);
        $this->assertSame(OfferStatus::Expired, $offer->refresh()->status);

        $this->withoutToken();
        $this->app['auth']->forgetGuards();
        $seen = $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$done->id}")->assertOk()
            ->assertJsonPath('customer.name', 'Deleted account')
            ->assertJsonPath('customer.mobile', null)
            ->assertJsonPath('agreed_fee', 10000)
            ->assertJsonPath('dropoff.latitude', null);
        $this->assertStringNotContainsString('Kayang', $seen->getContent());
        $messages = $this->getJson("/api/v1/errands/{$done->id}/messages")->assertOk();
        $this->assertStringNotContainsString('0917 555 1234', $messages->getContent());
        $this->assertStringContainsString('On my way', $messages->getContent());
    }

    public function test_deleting_a_rider_removes_their_application_and_documents(): void
    {
        $rider = User::factory()->rider()->create();
        $path = UploadedFile::fake()->image('license.jpg')->store("rider-documents/{$rider->id}", 'local');
        $rider->riderProfile->documents()->create(['type' => 'license_photo', 'path' => $path, 'mime' => 'image/jpeg', 'size' => 1]);
        $open = Errand::factory()->create();
        $offer = $open->offers()->create(['rider_id' => $rider->id, 'status' => OfferStatus::Pending, 'fee' => 9000, 'minutes' => 20, 'note' => 'Call me']);
        $done = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create();

        $this->actingAs($rider, 'sanctum')->deleteJson('/api/v1/me')->assertNoContent();

        Storage::disk('local')->assertMissing($path);
        $this->assertDatabaseMissing('rider_profiles', ['user_id' => $rider->id]);
        $this->assertDatabaseMissing('user_roles', ['user_id' => $rider->id]);
        $this->assertSame(OfferStatus::Withdrawn, $offer->refresh()->status);
        $this->assertNull($offer->note);
        $this->app['auth']->forgetGuards();
        $this->actingAs($open->customer, 'sanctum')->getJson("/api/v1/errands/{$open->id}/offers")->assertOk()->assertJsonCount(0);
        $this->app['auth']->forgetGuards();
        $this->actingAs($done->customer, 'sanctum')->getJson("/api/v1/errands/{$done->id}")->assertOk()
            ->assertJsonPath('rider.name', 'Deleted account')
            ->assertJsonPath('rider.plate_number', null);
    }

    public function test_a_suspended_rider_cannot_start_over_by_deleting(): void
    {
        $rider = User::factory()->rider()->create();
        $rider->riderProfile->update(['status' => RiderStatus::Suspended]);

        $this->actingAs($rider, 'sanctum')->deleteJson('/api/v1/me')->assertConflict();
        $this->assertNull($rider->refresh()->deleted_at);
    }

    public function test_an_errand_under_way_comes_first(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();

        foreach ([$rider, $errand->customer] as $person) {
            $this->app['auth']->forgetGuards();
            $this->actingAs($person, 'sanctum')->deleteJson('/api/v1/me')->assertConflict();
            $this->assertNull($person->refresh()->deleted_at);
        }
    }

    public function test_a_reported_errand_keeps_its_details_for_the_administrators(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);
        $errand->messages()->create(['sender_id' => $errand->customer_id, 'body' => 'Pay up or else']);
        $this->actingAs($rider, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/report", ['reason' => 'unsafe'])->assertCreated();

        $this->app['auth']->forgetGuards();
        $this->actingAs($errand->customer, 'sanctum')->deleteJson('/api/v1/me')->assertNoContent();

        $this->assertSame('Signed documents in a brown envelope', $errand->refresh()->description);
        $this->assertDatabaseHas('messages', ['body' => 'Pay up or else']);
    }

    public function test_the_same_email_can_start_over_and_administrators_cannot_leave_this_way(): void
    {
        $customer = User::factory()->create(['email' => 'ana@example.com']);
        $this->actingAs($customer, 'sanctum')->deleteJson('/api/v1/me')->assertNoContent();
        $this->assertNotSame($customer->id, User::factory()->create(['email' => 'ana@example.com'])->id);

        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->admin()->create(), 'sanctum')->deleteJson('/api/v1/me')->assertConflict();
    }
}
