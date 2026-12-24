<?php

namespace Tests\Feature;

use App\Enums\Role;
use App\Models\Errand;
use App\Models\User;
use App\Services\ReviewAccounts;
use Database\Seeders\ServiceAreaSeeder;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\RateLimiter;
use Tests\TestCase;

/** Google Play's reviewers get in with a fixed code, and never meet real people. */
class ReviewAccountsTest extends TestCase
{
    use RefreshDatabase;

    private const CODE = '314159';

    protected function setUp(): void
    {
        parent::setUp();
        $this->seed(ServiceAreaSeeder::class);
        config(['patulod.review_code' => self::CODE]);
        Mail::fake();
    }

    private function verify(string $email, string $code)
    {
        return $this->postJson('/api/v1/auth/verify', ['email' => $email, 'code' => $code, 'device_name' => 'Review phone']);
    }

    private function signIn(string $email): static
    {
        $this->app['auth']->forgetGuards();
        $this->postJson('/api/v1/auth/email-code', ['email' => $email])->assertStatus(202);

        return $this->withToken($this->verify($email, self::CODE)->assertOk()->json('token'));
    }

    public function test_the_customer_can_try_everything_up_to_choosing_a_rider(): void
    {
        $this->signIn(ReviewAccounts::CUSTOMER);
        Mail::assertNothingOutgoing();
        $this->getJson('/api/v1/me')->assertJsonPath('profile_complete', true);

        $errand = User::firstWhere('email', ReviewAccounts::CUSTOMER)->errands()->sole();
        $offers = $this->getJson("/api/v1/errands/{$errand->id}/offers")->assertOk()->assertJsonCount(2);
        $this->postJson("/api/v1/errands/{$errand->id}/offers/{$offers->json('0.id')}/accept", ['fee' => $offers->json('0.fee')])
            ->assertOk()->assertJsonPath('status', 'assigned');
    }

    public function test_the_rider_carries_an_errand_and_can_then_offer_on_others(): void
    {
        $this->signIn(ReviewAccounts::RIDER);
        $this->getJson('/api/v1/me')->assertJsonPath('rider.status', 'approved');
        $id = $this->getJson('/api/v1/rider/active')->assertOk()->json('id');
        foreach (['on_the_way', 'picked_up_or_purchased', 'delivering_or_in_progress', 'completed'] as $step) {
            $this->postJson("/api/v1/rider/errands/{$id}/status", ['status' => $step])->assertOk();
        }

        $feed = $this->getJson('/api/v1/rider/feed')->assertJsonCount(4);
        $this->putJson("/api/v1/rider/errands/{$feed->json('0.id')}/offer", ['fee' => 9000, 'minutes' => 20])->assertCreated();
    }

    public function test_reviewers_and_real_people_never_meet(): void
    {
        $this->artisan('patulod:review-accounts')->assertSuccessful();
        $real = User::factory()->rider()->create();
        $real->riderProfile->update(['is_available' => true]);
        $realErrand = Errand::factory()->create();
        $reviewErrand = Errand::whereHas('customer', fn ($c) => $c->where('is_review', true))->first();

        $this->actingAs($real, 'sanctum')->getJson('/api/v1/rider/feed')->assertJsonCount(1)->assertJsonPath('0.id', $realErrand->id);
        $this->getJson("/api/v1/errands/{$reviewErrand->id}")->assertNotFound();
        $this->putJson("/api/v1/rider/errands/{$reviewErrand->id}/offer", ['fee' => 9000, 'minutes' => 20])->assertNotFound();

        $this->app['auth']->forgetGuards();
        $this->actingAs(User::firstWhere('email', ReviewAccounts::RIDER), 'sanctum');
        $this->assertNotContains($realErrand->id, $this->getJson('/api/v1/rider/feed')->json('*.id'));
        $this->getJson("/api/v1/errands/{$realErrand->id}")->assertNotFound();
        $this->putJson("/api/v1/rider/errands/{$realErrand->id}/offer", ['fee' => 9000, 'minutes' => 20])->assertNotFound();

        $this->app['auth']->forgetGuards();
        $this->actingAs(User::factory()->admin()->create(), 'web')->getJson('/api/v1/admin/dashboard')
            ->assertJsonPath('errands.open', 1)->assertJsonPath('riders.approved', 1)->assertJsonPath('users', 3);
    }

    public function test_the_code_opens_nothing_else(): void
    {
        $admin = User::factory()->admin()->create();
        $this->verify($admin->email, self::CODE)->assertUnprocessable();
        $this->verify('someone@example.com', self::CODE)->assertUnprocessable();
        // The made-up people can't be signed in as.
        $this->artisan('patulod:review-accounts');
        $this->verify('sample-customer@review.invalid', self::CODE)->assertUnprocessable();
        $this->assertFalse(User::firstWhere('email', ReviewAccounts::CUSTOMER)->hasRole(Role::Admin));
    }

    public function test_guessing_locks_the_account_for_the_day(): void
    {
        for ($i = 0; $i < 20; $i++) {
            $this->assertFalse(ReviewAccounts::accepts(ReviewAccounts::RIDER, '000000'));
        }
        $this->assertFalse(ReviewAccounts::accepts(ReviewAccounts::RIDER, self::CODE));
        $this->assertTrue(ReviewAccounts::accepts(ReviewAccounts::CUSTOMER, self::CODE));
        RateLimiter::clear('review-code:'.ReviewAccounts::RIDER);
    }

    public function test_a_deleted_account_is_back_at_the_next_sign_in_and_nothing_piles_up(): void
    {
        $this->signIn(ReviewAccounts::CUSTOMER)->deleteJson('/api/v1/me')->assertNoContent();
        $this->signIn(ReviewAccounts::CUSTOMER);
        $this->assertTrue(User::firstWhere('email', ReviewAccounts::CUSTOMER)->is_review);

        $before = Errand::count();
        $this->travel(2)->hours();
        $this->artisan('patulod:review-accounts');
        $this->travel(2)->hours();
        $this->artisan('patulod:review-accounts');
        $this->assertSame($before, Errand::count());
        $this->assertSame(4, Errand::openForOffers()->count());
    }

    public function test_switching_it_off_signs_them_out(): void
    {
        $this->signIn(ReviewAccounts::CUSTOMER);
        foreach ([null, '', '12345', 'abcdef'] as $off) {
            config(['patulod.review_code' => $off]);
            $this->assertFalse(ReviewAccounts::accepts(ReviewAccounts::CUSTOMER, (string) $off));
        }
        $this->artisan('patulod:review-accounts')->assertSuccessful();
        $this->app['auth']->forgetGuards();
        $this->getJson('/api/v1/me')->assertUnauthorized();
        $this->verify(ReviewAccounts::CUSTOMER, self::CODE)->assertUnprocessable();
        $this->assertSame(0, Errand::openForOffers()->count());
    }
}
