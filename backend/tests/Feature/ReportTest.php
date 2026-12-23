<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Enums\ReportStatus;
use App\Mail\ReportFiledMail;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\Report;
use App\Models\User;
use App\Notifications\PushNotice;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\Notification;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/** Plan §9: either side reports or blocks the other, and administrators read and close reports. */
class ReportTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
    }

    private function report(User $by, Errand $errand, array $body): TestResponse
    {
        return $this->actingAs($by, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/report", $body);
    }

    private function feedOf(User $rider): TestResponse
    {
        return $this->actingAs($rider, 'sanctum')->getJson('/api/v1/rider/feed')->assertOk();
    }

    public function test_each_side_reports_the_other_once_at_a_time(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);

        $this->report($errand->customer, $errand, ['reason' => 'payment', 'details' => 'Asked for ₱50 more at the gate.'])
            ->assertCreated()->assertJsonPath('status', 'open')->assertJsonPath('blocked', false);
        $this->report($rider, $errand, ['reason' => 'harassment'])->assertCreated();
        $this->report($errand->customer, $errand, ['reason' => 'payment'])->assertStatus(409);

        $this->assertDatabaseHas('reports', [
            'reporter_id' => $errand->customer_id, 'reported_id' => $rider->id, 'reporter_role' => 'customer', 'reason' => 'payment',
        ]);
        $this->assertDatabaseHas('reports', [
            'reporter_id' => $rider->id, 'reported_id' => $errand->customer_id, 'reporter_role' => 'rider', 'reason' => 'harassment',
        ]);
        // Nothing happens to the errand by itself.
        $this->assertSame(ErrandStatus::Completed, $errand->fresh()->status);
    }

    public function test_reports_need_a_reason_for_that_side_and_a_part_in_the_errand(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();
        $open = Errand::factory()->create();

        $this->report($errand->customer, $errand, [])->assertUnprocessable()->assertJsonValidationErrors('reason');
        $this->report($errand->customer, $errand, ['reason' => 'prohibited'])->assertUnprocessable();
        $this->report($rider, $errand, ['reason' => 'items'])->assertUnprocessable();
        $this->report($rider, $errand, ['reason' => 'other'])->assertUnprocessable()->assertJsonValidationErrors('details');

        $this->report(User::factory()->create(), $errand, ['reason' => 'fake'])->assertNotFound();
        $this->report(User::factory()->rider()->create(), $errand, ['reason' => 'fake'])->assertNotFound();
        // A customer with no rider yet has nobody to report.
        $this->report($open->customer, $open, ['reason' => 'fake'])->assertUnprocessable();

        $this->assertDatabaseCount('reports', 0);
    }

    public function test_a_browsing_rider_reports_a_prohibited_errand_and_stops_seeing_that_customer(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->create();
        $another = Errand::factory()->for($errand->customer, 'customer')->create();

        $this->feedOf($rider)->assertJsonCount(2);
        $this->report($rider, $errand, ['reason' => 'prohibited', 'details' => 'Asks for prescription drugs.', 'block' => true])
            ->assertCreated()->assertJsonPath('blocked', true);

        $this->feedOf($rider)->assertJsonCount(0);
        $this->actingAs($rider, 'sanctum')->getJson("/api/v1/errands/{$another->id}")->assertNotFound();
        $this->actingAs($rider, 'sanctum')
            ->putJson("/api/v1/rider/errands/{$another->id}/offer", ['fee' => 9000, 'minutes' => 30])->assertNotFound();
        // The rider never saw this customer's name, so the list doesn't give it away.
        $this->actingAs($rider, 'sanctum')->getJson('/api/v1/me/blocks')->assertOk()
            ->assertJsonCount(1)
            ->assertJsonPath('0.name', null)->assertJsonPath('0.as', 'customer')->assertJsonPath('0.code', $errand->code);

        // Other riders still see both.
        $this->feedOf(User::factory()->rider()->create())->assertJsonCount(2);
    }

    public function test_a_customer_blocks_a_rider_from_their_offer(): void
    {
        $rider = User::factory()->rider()->create(['name' => 'Jun Dela Cruz']);
        $errand = Errand::factory()->create();
        $offer = $errand->offers()->create(['rider_id' => $rider->id, 'status' => OfferStatus::Pending, 'fee' => 9000, 'minutes' => 30]);
        $someoneElses = Errand::factory()->create()->offers()
            ->create(['rider_id' => $rider->id, 'status' => OfferStatus::Pending, 'fee' => 9000, 'minutes' => 30]);
        $customer = $errand->customer;

        $block = fn () => $this->actingAs($customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/block", ['offer_id' => $offer->id]);
        $block()->assertNoContent();
        $block()->assertNoContent();

        $this->assertSame(OfferStatus::Expired, $offer->fresh()->status);
        $this->assertSame(OfferStatus::Pending, $someoneElses->fresh()->status);
        $this->feedOf($rider)->assertJsonCount(1);
        $this->actingAs($customer, 'sanctum')->getJson('/api/v1/me/blocks')
            ->assertJsonCount(1)->assertJsonPath('0.name', 'Jun')->assertJsonPath('0.as', 'rider');

        $this->actingAs($customer, 'sanctum')->deleteJson("/api/v1/me/blocks/{$rider->id}")->assertNoContent();
        $this->feedOf($rider)->assertJsonCount(2);
        $this->assertDatabaseCount('user_blocks', 0);
    }

    public function test_a_blocked_pair_finish_their_errand_then_the_conversation_closes(): void
    {
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider, ErrandStatus::DeliveringOrInProgress)->create();
        $this->actingAs($rider, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/block")->assertNoContent();

        $send = fn () => $this->actingAs($errand->customer, 'sanctum')
            ->postJson("/api/v1/errands/{$errand->id}/messages", ['body' => 'I am at the green gate.']);
        $send()->assertCreated();
        $this->actingAs($errand->customer, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/confirm")
            ->assertOk()->assertJsonPath('can_message', false);
        $send()->assertStatus(409);
    }

    public function test_administrators_read_a_report_and_its_conversation_and_close_it(): void
    {
        Notification::fake();
        $admin = User::factory()->admin()->create();
        $rider = User::factory()->rider()->create();
        $errand = Errand::factory()->assignedTo($rider)->create();
        $errand->messages()->create(['sender_id' => $rider->id, 'body' => 'Add ₱50 or I leave.']);
        $id = $this->report($errand->customer, $errand, ['reason' => 'payment', 'details' => 'See the chat.'])->json('id');
        $this->report($rider, $errand, ['reason' => 'fake']);

        $this->actingAs($admin, 'web')->getJson('/api/v1/admin/reports?status=open')->assertOk()
            ->assertJsonCount(2, 'data')->assertJsonPath('data.0.id', $id)->assertJsonPath('data.0.urgent', false);
        $this->actingAs($admin, 'web')->getJson("/api/v1/admin/reports/{$id}")->assertOk()
            ->assertJsonPath('reported.id', $rider->id)
            ->assertJsonPath('errand.message_count', 1)
            ->assertJsonPath('earlier', []);
        $this->actingAs($admin, 'web')->getJson('/api/v1/admin/dashboard')->assertJsonPath('reports.open', 2);

        $this->actingAs($admin, 'web')->getJson("/api/v1/admin/reports/{$id}/messages")->assertOk()
            ->assertJsonPath('0.by', 'rider')->assertJsonPath('0.body', 'Add ₱50 or I leave.');
        $this->assertSame(1, AdminAuditLog::where('action', 'report.conversation_viewed')->count());

        $close = fn (array $body) => $this->actingAs($admin, 'web')->postJson("/api/v1/admin/reports/{$id}/close", $body);
        $close(['outcome' => 'open', 'note' => 'Not a way to close it.'])->assertUnprocessable();
        $close(['outcome' => 'resolved'])->assertUnprocessable()->assertJsonValidationErrors('note');
        $close(['outcome' => 'resolved', 'note' => 'Warned the rider by phone.'])->assertOk()
            ->assertJsonPath('status', 'resolved')->assertJsonPath('closed_by.id', $admin->id);
        $close(['outcome' => 'dismissed', 'note' => 'Changed my mind.'])->assertStatus(409);

        $this->assertSame(ReportStatus::Resolved, Report::find($id)->status);
        Notification::assertSentTo($errand->customer, PushNotice::class,
            fn (PushNotice $n): bool => $n->app === 'customer' && $n->title === "We looked into your report on {$errand->code}");
        Notification::assertNotSentTo($rider, PushNotice::class);

        $this->actingAs(User::factory()->create(), 'web')->getJson('/api/v1/admin/reports')->assertForbidden();
    }

    public function test_safety_reports_come_first_and_administrators_get_an_email(): void
    {
        Mail::fake();
        $admin = User::factory()->admin()->create();
        $ridingAdmin = User::factory()->admin()->rider()->create();
        $errand = Errand::factory()->assignedTo($ridingAdmin)->create();
        $first = $this->report($errand->customer, $errand, ['reason' => 'payment', 'details' => 'Private words.'])->json('id');
        $second = Errand::factory()->assignedTo($ridingAdmin)->create();
        $urgent = $this->report($second->customer, $second, ['reason' => 'unsafe'])->json('id');

        // The one it is about hears nothing.
        Mail::assertQueuedCount(2);
        Mail::assertNotQueued(ReportFiledMail::class, fn (ReportFiledMail $mail): bool => $mail->hasTo($ridingAdmin->email));
        Mail::assertQueued(ReportFiledMail::class, function (ReportFiledMail $mail) use ($admin, $first, $errand): bool {
            if ($mail->reportId !== $first) {
                return false;
            }
            $mail->assertHasSubject("New report: Payment problem ({$errand->code})");
            $mail->assertSeeInHtml("/admin/reports/{$first}");
            $mail->assertDontSeeInHtml('Private words.');
            $mail->assertDontSeeInHtml($errand->customer->name);

            return $mail->hasTo($admin->email);
        });

        $this->actingAs($admin, 'web')->getJson('/api/v1/admin/reports?status=open')->assertOk()
            ->assertJsonPath('data.0.id', $urgent)->assertJsonPath('data.0.urgent', true)
            ->assertJsonPath('data.1.id', $first);
        $this->actingAs($admin, 'web')->getJson('/api/v1/admin/dashboard')->assertJsonPath('reports.urgent', 1);
    }

    public function test_confirmed_reports_add_up_and_a_warning_reaches_the_person(): void
    {
        Notification::fake();
        $admin = User::factory()->admin()->create();
        $rider = User::factory()->rider()->create();
        $close = function (string $outcome) use ($admin, $rider): int {
            $errand = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);
            $this->app['auth']->forgetGuards();
            $id = $this->report($errand->customer, $errand, ['reason' => 'no_show'])->json('id');
            $this->actingAs($admin, 'web')->postJson("/api/v1/admin/reports/{$id}/close", ['outcome' => $outcome, 'note' => 'Checked the chat.'])->assertOk();

            return $id;
        };
        $record = fn () => $this->actingAs($admin, 'web')->getJson("/api/v1/admin/users/{$rider->id}")->assertOk();

        $close('resolved');
        $this->travel(91)->days();
        $close('resolved');
        $close('resolved');
        $close('dismissed');
        $record()->assertJsonPath('reports_confirmed', 2)->assertJsonPath('review_suggested', false);
        $last = $close('resolved');
        $record()->assertJsonPath('reports_confirmed', 3)->assertJsonPath('review_suggested', true);

        $warn = fn (User $user) => $this->actingAs($admin, 'web')->postJson("/api/v1/admin/users/{$user->id}/warn", ['reason' => 'You left three customers waiting.']);
        $warn($rider)->assertOk()->assertJsonPath('warnings_count', 1)->assertJsonPath('warnings.0.reason', 'You left three customers waiting.');
        Notification::assertSentTo($rider, PushNotice::class, fn (PushNotice $n): bool => $n->app === 'rider'
            && str_starts_with($n->body, 'You left three customers waiting. Think this is a mistake?'));
        $this->assertDatabaseHas('admin_audit_logs', ['action' => 'user.warned', 'subject_id' => $rider->id]);
        $this->actingAs($admin, 'web')->getJson("/api/v1/admin/reports/{$last}")
            ->assertJsonPath('reported.confirmed_reports', 3)->assertJsonPath('reported.warnings', 1);

        $warn($admin)->assertStatus(409);
        $rider->forceFill(['suspended_at' => now()])->save();
        $warn($rider)->assertStatus(409);
    }

    public function test_an_administrator_cannot_close_a_report_about_themselves(): void
    {
        $admin = User::factory()->admin()->rider()->create();
        $errand = Errand::factory()->assignedTo($admin)->create();
        $id = $this->report($errand->customer, $errand, ['reason' => 'unsafe'])->json('id');

        $this->actingAs($admin, 'web')->postJson("/api/v1/admin/reports/{$id}/close", ['outcome' => 'dismissed', 'note' => 'It was nothing.'])
            ->assertStatus(409);
    }
}
