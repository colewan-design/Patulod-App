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

    public function test_the_same_words_over_and_over_are_refused(): void
    {
        $errand = Errand::factory()->assignedTo(User::factory()->rider()->create())->create();

        foreach (range(1, 3) as $ignored) {
            $this->send($errand->customer, $errand, 'Where are you?')->assertCreated();
        }
        $this->send($errand->customer, $errand, 'Where are you?')->assertUnprocessable()->assertJsonValidationErrors('body');
        $this->send($errand->customer, $errand, 'Please answer.')->assertCreated();
        $this->send($errand->rider, $errand, 'Where are you?')->assertCreated();

        $this->travel(11)->minutes();
        $this->send($errand->customer, $errand, 'Where are you?')->assertCreated();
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

    public function test_each_side_sees_how_many_of_the_others_messages_are_unread(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();
        $unread = fn (User $who) => $this->actingAs($who, 'sanctum')->getJson("/api/v1/errands/{$errand->id}")->json('unread_messages');
        $markRead = fn (User $who, int $upTo) => $this->actingAs($who, 'sanctum')
            ->putJson("/api/v1/errands/{$errand->id}/messages/read", ['message_id' => $upTo]);

        $first = $this->send($rider, $errand, 'Nasa Puregold na ako.')->json('id');
        $this->send($rider, $errand, 'Walang 5 kg, 2 kg x 3 na lang?')->assertCreated();
        $this->send($errand->customer, $errand, 'Sige!')->assertCreated();

        $this->assertSame(2, $unread($errand->customer));
        $this->assertSame(1, $unread($rider), 'Only messages from the customer count for the rider.');
        $this->actingAs($errand->customer, 'sanctum')->getJson('/api/v1/errands')->assertJsonPath('0.unread_messages', 2);

        $markRead($errand->customer, $first)->assertNoContent();
        $this->assertSame(1, $unread($errand->customer));
        // Past the newest message, the marker stops at the newest; and it never moves back.
        $markRead($errand->customer, 999_999)->assertNoContent();
        $markRead($errand->customer, $first)->assertNoContent();
        $this->assertSame(0, $unread($errand->customer));
        $this->send($rider, $errand, 'Papunta na.')->assertCreated();
        $this->assertSame(1, $unread($errand->customer));

        $markRead(User::factory()->create(), $first)->assertNotFound();
    }

    public function test_a_rider_finds_finished_errands_and_their_conversations(): void
    {
        $rider = User::factory()->rider()->create();
        $done = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);
        $this->travel(1)->minutes();
        $current = Errand::factory()->assignedTo($rider, ErrandStatus::OnTheWay)->create();
        Errand::factory()->assignedTo(User::factory()->rider()->create())->create();
        $this->send($done->customer, $done, 'Salamat!')->assertCreated();

        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/errands')->assertOk()
            ->assertJsonCount(2)
            ->assertJsonPath('0.id', $current->id)
            ->assertJsonPath('1.id', $done->id)
            ->assertJsonPath('1.unread_messages', 1)
            ->assertJsonPath('1.can_message', true);

        $this->actingAs(User::factory()->create(), 'sanctum')->getJson('/api/v1/rider/errands')->assertForbidden();
    }
}
