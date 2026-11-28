<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/** Plan §5: task-linked messaging between an errand's customer and its rider, and nobody else. */
class MessageTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function send(User $by, Errand $errand, string $body): TestResponse
    {
        return $this->actingAs($by, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/messages", ['body' => $body]);
    }

    private function read(User $by, Errand $errand, ?int $after = null): TestResponse
    {
        return $this->actingAs($by, 'sanctum')
            ->getJson("/api/v1/errands/{$errand->id}/messages".($after === null ? '' : "?after={$after}"));
    }

    public function test_the_customer_and_their_rider_message_each_other(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();

        $first = $this->send($errand->customer, $errand, 'Please get the 5 kg rice, not the 2 kg.')->assertCreated()
            ->assertJsonPath('mine', true)->json('id');
        $this->read($rider, $errand)->assertOk()
            ->assertJsonPath('0.body', 'Please get the 5 kg rice, not the 2 kg.')
            ->assertJsonPath('0.mine', false);

        $this->send($rider, $errand, 'Got it. On my way to Puregold.')->assertCreated();

        $this->read($errand->customer, $errand, after: $first)->assertOk()
            ->assertJsonCount(1)
            ->assertJsonPath('0.body', 'Got it. On my way to Puregold.')
            ->assertJsonPath('0.mine', false);
        $this->read($errand->customer, $errand)->assertJsonCount(2);
    }

    public function test_nobody_else_reads_or_writes_the_conversation(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();
        $open = Errand::factory()->create();

        $this->read(User::factory()->create(), $errand)->assertNotFound();
        $this->send(User::factory()->rider()->create(), $errand, 'hello')->assertNotFound();
        $this->read($open->customer, $open)->assertNotFound();
        $this->send($errand->customer, $errand, '')->assertUnprocessable()->assertJsonValidationErrors('body');

        $this->assertDatabaseCount('messages', 0);
    }

    public function test_the_conversation_closes_a_day_after_the_errand_ends(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);

        $this->send($errand->customer, $errand, 'Thank you! Left the change with the guard?')->assertCreated();
        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")->assertJsonPath('can_message', true);

        $this->travel(25)->hours();

        $this->send($rider, $errand, 'Yes, with the guard.')->assertStatus(409);
        $this->read($rider, $errand)->assertOk()->assertJsonCount(1);
        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")->assertJsonPath('can_message', false);
    }
}
