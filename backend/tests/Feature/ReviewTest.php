<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/** Plan §4, step 10: both sides rate each other once the errand is done. */
class ReviewTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function rate(User $by, Errand $errand, int $rating, ?string $comment = null): TestResponse
    {
        return $this->actingAs($by, 'sanctum')
            ->postJson("/api/v1/errands/{$errand->id}/review", ['rating' => $rating, 'comment' => $comment]);
    }

    private function completedFor(User $rider, ?User $customer = null): Errand
    {
        $factory = Errand::factory()->assignedTo($rider, ErrandStatus::Completed);

        return ($customer ? $factory->for($customer, 'customer') : $factory)->create(['completed_at' => now()]);
    }

    public function test_both_sides_rate_each_other_once_the_errand_is_done(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = $this->completedFor($rider);

        $this->actingAs($errand->customer, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")
            ->assertJsonPath('can_review', true)->assertJsonPath('my_review', null);

        $this->rate($errand->customer, $errand, 5, 'Fast, and kept the eggs whole.')->assertCreated()
            ->assertJsonPath('my_review.rating', 5)
            ->assertJsonPath('my_review.comment', 'Fast, and kept the eggs whole.')
            ->assertJsonPath('can_review', false);
        $this->rate($errand->customer, $errand, 1)->assertStatus(409);

        $this->rate($rider, $errand, 4)->assertCreated()->assertJsonPath('my_review.rating', 4);

        $this->assertDatabaseHas('reviews', ['errand_id' => $errand->id, 'reviewer_role' => 'customer', 'reviewee_id' => $rider->id, 'rating' => 5]);
        $this->assertDatabaseHas('reviews', ['errand_id' => $errand->id, 'reviewer_role' => 'rider', 'reviewee_id' => $errand->customer_id, 'rating' => 4]);
    }

    public function test_customers_ratings_become_the_average_on_the_riders_offers(): void
    {
        $rider = User::factory()->rider()->create();
        $this->rate(($first = $this->completedFor($rider))->customer, $first, 5)->assertCreated();
        $this->rate(($second = $this->completedFor($rider))->customer, $second, 4)->assertCreated();
        // The rider's own rating of a customer is not part of the rider's average.
        $this->rate($rider, $second, 1)->assertCreated();

        $open = Errand::factory()->create();
        $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$open->id}/offer", ['fee' => 9000, 'minutes' => 30])->assertCreated();

        $this->actingAs($open->customer, 'sanctum')->getJson("/api/v1/errands/{$open->id}/offers")
            ->assertJsonPath('0.rider.rating_average', 4.5)
            ->assertJsonPath('0.rider.rating_count', 2)
            ->assertJsonPath('0.rider.completed_errands', 2);
    }

    public function test_only_finished_errands_can_be_rated_and_only_by_their_two_sides(): void
    {
        $rider = User::factory()->rider()->create();
        $running = Errand::factory()->assignedTo($rider, ErrandStatus::OnTheWay)->create();
        $done = $this->completedFor($rider);

        $this->rate($running->customer, $running, 5)->assertStatus(409);
        $this->rate(User::factory()->create(), $done, 5)->assertNotFound();
        $this->rate($done->customer, $done, 6)->assertUnprocessable()->assertJsonValidationErrors('rating');
        $this->rate(($open = Errand::factory()->create())->customer, $open, 5)->assertNotFound();

        $this->assertDatabaseCount('reviews', 0);
    }
}
