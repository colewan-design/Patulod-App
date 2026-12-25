<?php

namespace Tests\Feature;

use App\Mail\EmailChangedMail;
use App\Mail\OneTimeCodeMail;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Mail;
use Tests\TestCase;

/** Moving an account to another address: whoever reads the new one gets the account, and the old one hears of it. */
class EmailChangeTest extends TestCase
{
    use RefreshDatabase;

    private User $ana;

    protected function setUp(): void
    {
        parent::setUp();
        Mail::fake();
        $this->ana = User::factory()->create(['email' => 'ana@example.com']);
    }

    private function requestCode(string $email, ?User $user = null): string
    {
        $this->actingAs($user ?? $this->ana, 'sanctum')->postJson('/api/v1/me/email-code', ['email' => $email])->assertStatus(202);

        return Mail::sent(OneTimeCodeMail::class)->last()->code;
    }

    private function change(string $email, string $code)
    {
        return $this->putJson('/api/v1/me/email', ['email' => $email, 'code' => $code]);
    }

    public function test_the_code_goes_to_the_new_address_and_moves_the_account_there(): void
    {
        $phone = $this->ana->createToken('phone')->plainTextToken;
        $code = $this->requestCode('  Ana.New@Example.com ');
        Mail::assertSent(OneTimeCodeMail::class, fn (OneTimeCodeMail $mail) => $mail->hasTo('ana.new@example.com')
            && str_contains($mail->render(), 'move your Komyuter account to this email address'));
        $this->assertSame('ana@example.com', $this->ana->fresh()->email);

        $this->change('Ana.New@example.com', $code)->assertOk()
            ->assertJsonPath('id', $this->ana->id)
            ->assertJsonPath('email', 'ana.new@example.com')
            ->assertJsonPath('profile_complete', true);

        // Phones that were signed in still are.
        $this->app['auth']->forgetGuards();
        $this->withToken($phone)->getJson('/api/v1/me')->assertOk()->assertJsonPath('email', 'ana.new@example.com');
    }

    public function test_from_then_on_the_new_address_signs_in_to_the_same_account(): void
    {
        $this->change('ana.new@example.com', $this->requestCode('ana.new@example.com'))->assertOk();
        $this->app['auth']->forgetGuards();

        $this->postJson('/api/v1/auth/email-code', ['email' => 'ana.new@example.com'])->assertStatus(202);
        $this->postJson('/api/v1/auth/verify', [
            'email' => 'ana.new@example.com', 'code' => Mail::sent(OneTimeCodeMail::class)->last()->code, 'device_name' => 'Pixel 9',
        ])->assertOk()->assertJsonPath('is_new', false)->assertJsonPath('user.id', $this->ana->id);
    }

    public function test_the_old_address_is_told_without_naming_the_new_one(): void
    {
        $this->change('ana.new@example.com', $this->requestCode('ana.new@example.com'))->assertOk();

        Mail::assertQueued(EmailChangedMail::class, 1);
        Mail::assertQueued(EmailChangedMail::class, function (EmailChangedMail $mail): bool {
            $html = $mail->render();

            return $mail->hasTo('ana@example.com')
                && str_contains($html, config('patulod.support_email'))
                && str_contains($html, "<strong>{$this->ana->id}</strong>")
                && ! str_contains($html, 'ana.new');
        });
    }

    public function test_only_that_code_for_that_address_works(): void
    {
        $code = $this->requestCode('ana.new@example.com');

        $this->change('ana.new@example.com', $code === '000000' ? '111111' : '000000')
            ->assertUnprocessable()->assertJsonValidationErrors('code');
        // Proving one address doesn't give the account another.
        $this->change('someone.else@example.com', $code)->assertUnprocessable()->assertJsonValidationErrors('code');
        // A code for changing the address is no way in, and one for signing in changes nothing.
        $this->postJson('/api/v1/auth/verify', ['email' => 'ana.new@example.com', 'code' => $code, 'device_name' => 'Pixel 9'])
            ->assertUnprocessable();
        $this->postJson('/api/v1/auth/email-code', ['email' => 'other@example.com'])->assertStatus(202);
        $this->change('other@example.com', Mail::sent(OneTimeCodeMail::class)->last()->code)->assertUnprocessable();

        $this->assertSame('ana@example.com', $this->ana->fresh()->email);
        Mail::assertNotQueued(EmailChangedMail::class);
    }

    public function test_an_address_with_an_account_is_refused_only_to_whoever_can_read_it(): void
    {
        $ben = User::factory()->create(['email' => 'ben@example.com']);

        // Asking looks the same as for any other address.
        $code = $this->requestCode('ben@example.com');
        $this->change('ben@example.com', $code)->assertUnprocessable()->assertJsonValidationErrors('email');

        $this->assertSame('ana@example.com', $this->ana->fresh()->email);
        $this->assertSame('ben@example.com', $ben->fresh()->email);
        Mail::assertNotQueued(EmailChangedMail::class);
    }

    public function test_the_address_it_already_has_gets_no_code(): void
    {
        $this->actingAs($this->ana, 'sanctum')->postJson('/api/v1/me/email-code', ['email' => 'ANA@example.com'])
            ->assertUnprocessable()->assertJsonValidationErrors('email');
        Mail::assertNothingOutgoing();
    }

    public function test_administrators_and_store_reviewers_keep_theirs(): void
    {
        $reviewer = User::factory()->create();
        $reviewer->forceFill(['is_review' => true])->save();

        foreach ([User::factory()->admin()->create(), $reviewer] as $user) {
            $this->actingAs($user, 'sanctum');
            $this->postJson('/api/v1/me/email-code', ['email' => 'new@example.com'])->assertConflict();
            $this->change('new@example.com', '123456')->assertConflict();
        }
        Mail::assertNothingOutgoing();
    }

    public function test_one_account_cannot_send_codes_to_address_after_address(): void
    {
        foreach (range(1, 5) as $i) {
            $this->requestCode("person{$i}@example.com");
        }
        $this->postJson('/api/v1/me/email-code', ['email' => 'person6@example.com'])->assertTooManyRequests();

        // And it leaves the sign-in codes of those people alone.
        $this->postJson('/api/v1/auth/email-code', ['email' => 'person1@example.com'])->assertStatus(202);
    }
}
