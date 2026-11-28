<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\ServiceArea;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

/**
 * Plan §5.1, "Account and profile": a photo, how the person likes to be
 * reached, and saved places; and §5.2, the rider's own record.
 */
class ProfileTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    public function test_the_other_side_sees_who_would_rather_be_messaged(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();

        $this->actingAs($errand->customer, 'sanctum')->patchJson('/api/v1/me', [
            'name' => $errand->customer->name,
            'mobile' => $errand->customer->mobile,
            'contact_preference' => 'message_only',
        ])->assertOk()->assertJsonPath('contact_preference', 'message_only');
        $this->actingAs($errand->customer, 'sanctum')->patchJson('/api/v1/me', [
            'name' => 'Ana', 'mobile' => '09171234567', 'contact_preference' => 'smoke_signals',
        ])->assertUnprocessable()->assertJsonValidationErrors('contact_preference');

        $this->app['auth']->forgetGuards();
        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")
            ->assertJsonPath('customer.prefers_messages', true)
            ->assertJsonPath('rider.prefers_messages', false);
    }

    public function test_a_profile_photo_is_seen_only_by_whoever_shares_an_errand(): void
    {
        Storage::fake('local');
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();
        $customer = $errand->customer;

        $url = $this->actingAs($customer, 'sanctum')
            ->post('/api/v1/me/avatar', ['photo' => UploadedFile::fake()->image('me.jpg', 600, 600)], ['Accept' => 'application/json'])
            ->assertOk()->json('avatar_url');
        $this->assertStringStartsWith("users/{$customer->id}/avatar?v=", $url);
        $first = $customer->fresh()->avatar_path;

        $this->actingAs($customer, 'sanctum')->get("/api/v1/{$url}")->assertOk();
        $this->app['auth']->forgetGuards();
        $this->actingAs($rider, 'sanctum')->get("/api/v1/{$url}")->assertOk();
        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")->assertJsonPath('customer.avatar_url', $url);
        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->rider()->create(), 'sanctum')->get("/api/v1/{$url}")->assertNotFound();

        // A new photo replaces the old file; removing it leaves none.
        $this->app['auth']->forgetGuards();
        $this->actingAs($customer, 'sanctum')
            ->post('/api/v1/me/avatar', ['photo' => UploadedFile::fake()->image('me2.jpg')], ['Accept' => 'application/json'])->assertOk();
        Storage::disk('local')->assertMissing($first);
        $this->actingAs($customer, 'sanctum')->deleteJson('/api/v1/me/avatar')->assertOk()->assertJsonPath('avatar_url', null);
        $this->assertSame([], Storage::disk('local')->allFiles());
    }

    public function test_customers_keep_their_own_saved_places(): void
    {
        $customer = User::factory()->create();
        $baguio = ServiceArea::where('slug', 'baguio-city')->value('id');
        $home = [
            'name' => 'Home', 'label' => 'Home', 'address' => '12 Kayang St', 'locality' => 'Sto. Tomas',
            'landmark' => 'Green gate', 'service_area_id' => $baguio, 'latitude' => 16.41458, 'longitude' => 120.59445,
        ];

        $id = $this->actingAs($customer, 'sanctum')->postJson('/api/v1/me/places', $home)->assertCreated()
            ->assertJsonPath('area', 'Sto. Tomas, Baguio City')->json('id');
        $this->actingAs($customer, 'sanctum')->postJson('/api/v1/me/places', [...$home, 'latitude' => 14.5995, 'longitude' => 120.9842])
            ->assertUnprocessable()->assertJsonValidationErrors('latitude');
        $this->actingAs($customer, 'sanctum')->getJson('/api/v1/me/places')->assertJsonCount(1)->assertJsonPath('0.name', 'Home');

        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->create(), 'sanctum')->deleteJson("/api/v1/me/places/{$id}")->assertNotFound();
        $this->app['auth']->forgetGuards();
        $this->actingAs($customer, 'sanctum')->deleteJson("/api/v1/me/places/{$id}")->assertNoContent();

        foreach (range(1, 10) as $n) {
            $this->actingAs($customer, 'sanctum')->postJson('/api/v1/me/places', [...$home, 'name' => "Place {$n}"])->assertCreated();
        }
        $this->actingAs($customer, 'sanctum')->postJson('/api/v1/me/places', $home)->assertUnprocessable()->assertJsonValidationErrors('name');
    }

    public function test_a_rider_sees_their_own_profile_with_what_they_earned(): void
    {
        $rider = User::factory()->rider()->create();
        Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()->subDays(2)]);
        Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()->subDays(20)]);
        $open = Errand::factory()->create();
        $this->actingAs($rider, 'sanctum')->putJson("/api/v1/rider/errands/{$open->id}/offer", ['fee' => 9000, 'minutes' => 30])->assertCreated();

        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/riders/{$rider->id}")->assertOk()
            ->assertJsonPath('completed_errands', 2)
            ->assertJsonPath('earnings.completed_7d', 1)
            ->assertJsonPath('earnings.earned_7d', 10000)
            ->assertJsonPath('earnings.earned_30d', 20000)
            ->assertJsonPath('earnings.earned_total', 20000);

        $this->app['auth']->forgetGuards();
        $this->actingAs($open->customer, 'sanctum')->getJson("/api/v1/riders/{$rider->id}")->assertOk()->assertJsonMissingPath('earnings');
    }
}
