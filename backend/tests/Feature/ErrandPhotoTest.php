<?php

namespace Tests\Feature;

use App\Enums\ErrandCategory;
use App\Enums\ErrandStatus;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/**
 * Plan §4 steps 1 and 7: the customer's optional reference photos, and the
 * rider's optional proof of pickup and completion. Who adds which, when, and
 * who may see them.
 */
class ErrandPhotoTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
        Storage::fake('local');
    }

    private function add(User $by, Errand $errand, string $kind, ?UploadedFile $photo = null): TestResponse
    {
        return $this->actingAs($by, 'sanctum')->post("/api/v1/errands/{$errand->id}/photos", [
            'kind' => $kind,
            'photo' => $photo ?? UploadedFile::fake()->image('photo.jpg', 1200, 900),
        ], ['Accept' => 'application/json']);
    }

    private function photoUrl(Errand $errand, int $photoId): string
    {
        return "/api/v1/errands/{$errand->id}/photos/{$photoId}";
    }

    public function test_a_customer_shows_riders_what_they_need_and_riders_browsing_see_it(): void
    {
        $errand = Errand::factory()->pabili()->create();
        $browsing = User::factory()->rider()->create();

        $photoId = $this->add($errand->customer, $errand, 'reference')->assertCreated()
            ->assertJsonPath('photos.0.kind', 'reference')
            ->json('photos.0.id');
        $this->add($errand->customer, $errand, 'reference')->assertCreated();
        $this->add($errand->customer, $errand, 'reference')->assertCreated()->assertJsonCount(3, 'photos');
        $this->add($errand->customer, $errand, 'reference')->assertStatus(409);

        $this->actingAs($browsing, 'sanctum')->getJson('/api/v1/rider/feed')->assertJsonCount(3, '0.photos');
        $this->actingAs($browsing, 'sanctum')->get($this->photoUrl($errand, $photoId))
            ->assertOk()->assertHeader('Content-Type', 'image/jpeg');
        Storage::disk('local')->assertExists(ErrandPhoto::find($photoId)->path);

        // Riders add proof, not references; and strangers see nothing.
        $this->add($browsing, $errand, 'reference')->assertNotFound();
        $this->actingAs(User::factory()->create(), 'sanctum')->get($this->photoUrl($errand, $photoId))->assertNotFound();
    }

    public function test_reference_photos_are_added_and_removed_only_while_the_errand_is_open(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->create();
        $photoId = $this->add($errand->customer, $errand, 'reference')->assertCreated()->json('photos.0.id');
        $path = ErrandPhoto::find($photoId)->path;

        $this->actingAs($errand->customer, 'sanctum')->deleteJson($this->photoUrl($errand, $photoId))
            ->assertOk()->assertJsonCount(0, 'photos');
        Storage::disk('local')->assertMissing($path);

        $assigned = Errand::factory()->assignedTo($rider)->create();
        $this->add($assigned->customer, $assigned, 'reference')->assertStatus(409);
        $this->add($errand->customer, $errand, 'reference', UploadedFile::fake()->create('notes.pdf', 20, 'application/pdf'))
            ->assertUnprocessable()->assertJsonValidationErrors('photo');
    }

    public function test_the_rider_adds_proof_and_only_the_two_sides_see_it(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->pabili()->assignedTo($rider, ErrandStatus::OnTheWay)->create();

        $this->add($rider, $errand, 'completion')->assertStatus(409);
        $pickupId = $this->add($rider, $errand, 'pickup')->assertCreated()
            ->assertJsonPath('photos.0.kind', 'pickup')->json('photos.0.id');
        $this->add($errand->customer, $errand, 'pickup')->assertStatus(409);

        $errand->update(['status' => ErrandStatus::DeliveringOrInProgress]);
        $this->add($rider, $errand, 'completion')->assertCreated()->assertJsonCount(2, 'photos');

        $this->actingAs($errand->customer, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")
            ->assertJsonPath('photos.0.kind', 'pickup')
            ->assertJsonPath('photos.1.kind', 'completion');
        $this->actingAs($errand->customer, 'sanctum')->get($this->photoUrl($errand, $pickupId))->assertOk();

        // Proof is evidence: not even the customer removes it, and other riders never see it.
        $this->actingAs($errand->customer, 'sanctum')->deleteJson($this->photoUrl($errand, $pickupId))->assertStatus(409);
        $this->actingAs(User::factory()->rider()->create(), 'sanctum')->get($this->photoUrl($errand, $pickupId))->assertNotFound();
    }

    public function test_a_completion_photo_can_follow_the_errand_by_an_hour(): void
    {
        $rider = User::factory()->rider()->create();
        $justDone = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()->subMinutes(30)]);
        $longDone = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()->subHours(2)]);

        $this->add($rider, $justDone, 'completion')->assertCreated();
        $this->add($rider, $longDone, 'completion')->assertStatus(409);
        $this->add($rider, $justDone, 'pickup')->assertStatus(409);
    }

    public function test_rides_take_no_photos(): void
    {
        $rider = User::factory()->rider()->create();
        $ride = Errand::factory()->assignedTo($rider, ErrandStatus::OnTheWay)->create(['category' => ErrandCategory::Ride]);

        $this->add($rider, $ride, 'pickup')->assertStatus(409);
        $this->assertDatabaseCount('errand_photos', 0);
        $this->assertSame([], Storage::disk('local')->allFiles());
    }

    public function test_administrators_open_photos_through_a_signed_link_and_every_view_is_logged(): void
    {
        $admin = User::factory()->admin()->create();
        $errand = Errand::factory()->create();
        $this->add($errand->customer, $errand, 'reference')->assertCreated();
        $this->app['auth']->forgetGuards();

        $url = $this->actingAs($admin, 'web')->getJson("/api/v1/admin/errands/{$errand->id}")
            ->assertOk()->assertJsonPath('photos.0.label', 'Reference')->json('photos.0.url');
        $this->assertStringStartsWith('/api/v1/admin/errand-photos/', $url);

        $this->actingAs($admin, 'web')->get($url)->assertOk();
        $this->assertSame(1, AdminAuditLog::where('action', 'errand_photo.viewed')->count());
        $this->travel(11)->minutes();
        $this->actingAs($admin, 'web')->get($url)->assertForbidden();
    }
}
