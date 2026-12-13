<?php

namespace Tests\Feature;

use App\Enums\ErrandCategory;
use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

/** Plan §5.1: a customer opens the profile of a rider who offered on their errand. */
class RiderProfileTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function rated(User $rider, int $stars, string $comment, ErrandCategory $category = ErrandCategory::Parcel): void
    {
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)
            ->create(['completed_at' => now(), 'category' => $category]);
        $this->actingAs($errand->customer, 'sanctum')
            ->postJson("/api/v1/errands/{$errand->id}/review", ['rating' => $stars, 'comment' => $comment])->assertCreated();
        $this->app['auth']->forgetGuards();
    }

    public function test_a_customer_opens_the_profile_of_a_rider_who_offered(): void
    {
        $rider = User::factory()->rider()->create(['name' => 'Jun Dela Cruz']);
        $this->rated($rider, 5, 'Kept the eggs whole.', ErrandCategory::Pabili);
        $this->rated($rider, 4, 'A little late, but called ahead.');
        $open = Errand::factory()->create();
        $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$open->id}/offer", ['fee' => 9000, 'minutes' => 30])->assertCreated();
        $this->app['auth']->forgetGuards();

        $this->actingAs($open->customer, 'sanctum')->getJson("/api/v1/riders/{$rider->id}")->assertOk()
            ->assertJsonPath('name', 'Jun')
            ->assertJsonPath('verified', true)
            ->assertJsonPath('mobile', null)
            ->assertJsonPath('vehicle', 'Motorcycle')
            // The bike, but not its plate: that comes with an offer or the errand itself.
            ->assertJsonPath('vehicle_model', $rider->riderProfile->vehicle_model)
            ->assertJsonPath('plate_number', null)
            ->assertJsonPath('completed_errands', 2)
            ->assertJsonPath('rating_average', 4.5)
            ->assertJsonPath('rating_breakdown.5', 1)
            ->assertJsonPath('rating_breakdown.4', 1)
            ->assertJsonPath('rating_breakdown.1', 0)
            ->assertJsonPath('reviews.0.comment', 'A little late, but called ahead.')
            ->assertJsonPath('reviews.1.category', 'pabili')
            ->assertJsonMissingPath('reviews.0.reviewer');
    }

    public function test_only_customers_the_rider_offered_on_or_works_for_can_open_it(): void
    {
        $rider = User::factory()->rider()->create();
        $carried = Errand::factory()->assignedTo($rider)->create();

        $this->actingAs($carried->customer, 'sanctum')->getJson("/api/v1/riders/{$rider->id}")->assertOk();
        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->create(), 'sanctum')->getJson("/api/v1/riders/{$rider->id}")->assertNotFound();
        $this->app['auth']->forgetGuards();
        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/riders/{$carried->customer_id}")->assertNotFound();
    }
}
