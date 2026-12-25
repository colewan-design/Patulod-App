<?php

namespace Tests\Feature;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Mail\OneTimeCodeMail;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\User;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Mail;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

/** Plan §5.3: administrators find an account, suspend it with a reason and let it back in. */
class AccountSuspensionTest extends TestCase
{
    use RefreshDatabase;

    private User $admin;

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
        $this->admin = User::factory()->admin()->create(['name' => 'Ops']);
    }

    private function suspend(User $user, string $reason = 'Threatened a rider.'): TestResponse
    {
        return $this->actingAs($this->admin, 'web')->postJson("/api/v1/admin/users/{$user->id}/suspend", ['reason' => $reason]);
    }

    private function signIn(string $email): TestResponse
    {
        Mail::fake();
        $this->travel(2)->minutes();
        $this->postJson('/api/v1/auth/email-code', ['email' => $email])->assertStatus(202);
        $code = null;
        Mail::assertSent(OneTimeCodeMail::class, function (OneTimeCodeMail $mail) use (&$code): bool {
            $code = $mail->code;

            return true;
        });

        return $this->postJson('/api/v1/auth/verify', ['email' => $email, 'code' => $code, 'device_name' => 'Test phone']);
    }

    public function test_administrators_find_accounts(): void
    {
        $ana = User::factory()->create(['name' => 'Ana Quintessa', 'mobile' => '+639171234567']);
        $jun = User::factory()->rider()->create(['name' => 'Jun Dela Cruz']);
        $errand = Errand::factory()->for($ana, 'customer')->assignedTo($jun)->create();
        $this->actingAs($ana, 'sanctum')->postJson("/api/v1/errands/{$errand->id}/report", ['reason' => 'unsafe'])->assertCreated();

        $list = fn (string $query) => $this->actingAs($this->admin, 'web')->getJson("/api/v1/admin/users?{$query}")->assertOk();
        $list('')->assertJsonCount(3, 'data');
        $list('filter=riders')->assertJsonCount(1, 'data')->assertJsonPath('data.0.name', 'Jun Dela Cruz');
        $gone = User::factory()->create(['deleted_at' => now()]);
        $gone->roles()->delete();
        $customers = $list('filter=customers')->json('data.*.id');
        $this->assertEqualsCanonicalizing([$ana->id, $jun->id, $this->admin->id], $customers);
        $list('filter=reported')->assertJsonCount(1, 'data')->assertJsonPath('data.0.id', $jun->id);
        $list('filter=suspended')->assertJsonCount(0, 'data');
        $list('search=quintessa')->assertJsonCount(1, 'data');
        $list('search='.urlencode('0917 123 4567'))->assertJsonCount(1, 'data')->assertJsonPath('data.0.id', $ana->id);
        $this->assertContains($ana->id, $list("search={$ana->id}")->json('data.*.id'));

        $this->actingAs($this->admin, 'web')->getJson("/api/v1/admin/users/{$jun->id}")->assertOk()
            ->assertJsonPath('errands_carried', 1)
            ->assertJsonPath('errands_unfinished', 1)
            ->assertJsonPath('reports.0.code', $errand->code)
            ->assertJsonPath('recent_errands.0.as', 'rider');
        $this->actingAs($ana, 'web')->getJson('/api/v1/admin/users')->assertForbidden();
    }

    public function test_suspending_signs_out_calls_off_errands_and_blocks_sign_in(): void
    {
        $rider = User::factory()->rider()->create(['email' => 'jun@example.com']);
        $token = $rider->createToken('Phone')->plainTextToken;
        $carrying = Errand::factory()->assignedTo($rider, ErrandStatus::OnTheWay)->create();
        $posted = Errand::factory()->for($rider, 'customer')->create();
        $done = Errand::factory()->assignedTo($rider, ErrandStatus::Completed)->create(['completed_at' => now()]);
        $offer = Errand::factory()->create()->offers()
            ->create(['rider_id' => $rider->id, 'status' => OfferStatus::Pending, 'fee' => 9000, 'minutes' => 30]);

        $this->suspend($rider, 'x')->assertUnprocessable();
        $this->suspend($rider)->assertOk()
            ->assertJsonPath('suspension_reason', 'Threatened a rider.')
            ->assertJsonPath('errands_unfinished', 0);
        $this->suspend($rider)->assertStatus(409);

        $this->assertSame(ErrandStatus::Cancelled, $carrying->fresh()->status);
        // The customer isn't told why, only that the account is gone.
        $this->assertSame('An account on this errand was suspended.', $carrying->fresh()->cancel_reason);
        $this->assertSame(ErrandStatus::Cancelled, $posted->fresh()->status);
        $this->assertSame(ErrandStatus::Completed, $done->fresh()->status);
        $this->assertSame(OfferStatus::Expired, $offer->fresh()->status);
        $this->assertFalse($rider->riderProfile->fresh()->is_available);
        $this->assertSame(0, $rider->tokens()->count());
        $this->assertSame(['errands_cancelled' => 2], AdminAuditLog::where('action', 'user.suspended')->sole()->meta);

        $this->app['auth']->forgetGuards();
        $this->withToken($token)->getJson('/api/v1/me')->assertUnauthorized();
        $this->withoutToken();
        $this->signIn('jun@example.com')->assertForbidden()
            ->assertJsonPath('message', 'This account is suspended: Threatened a rider. If you think this is a mistake, write to support@omaykan.com within 14 days.');

        $this->actingAs($this->admin, 'web')->postJson("/api/v1/admin/users/{$rider->id}/reinstate")->assertOk()
            ->assertJsonPath('suspended_at', null);
        $this->app['auth']->forgetGuards();
        $this->signIn('jun@example.com')->assertOk()->assertJsonPath('user.rider.status', 'approved');
    }

    public function test_administrators_are_not_suspended_here(): void
    {
        $this->suspend(User::factory()->admin()->create())->assertStatus(409);
        $this->suspend($this->admin)->assertStatus(409);
        $this->actingAs($this->admin, 'web')->postJson('/api/v1/admin/users/'.User::factory()->create()->id.'/reinstate')->assertStatus(409);
    }
}
