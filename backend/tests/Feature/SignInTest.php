<?php

namespace Tests\Feature;

use App\Mail\OneTimeCodeMail;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Mail;
use Tests\TestCase;

/** Exit criterion 1: customers can register (with an emailed code) and sign in. */
class SignInTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        Mail::fake();
    }

    private function requestCode(string $email): string
    {
        $this->postJson('/api/v1/auth/email-code', ['email' => $email])->assertStatus(202);

        return Mail::sent(OneTimeCodeMail::class)->last()->code;
    }

    private function verify(string $email, string $code)
    {
        return $this->postJson('/api/v1/auth/verify', ['email' => $email, 'code' => $code, 'device_name' => 'Pixel 9']);
    }

    public function test_the_code_is_emailed_to_the_normalised_address(): void
    {
        $this->postJson('/api/v1/auth/email-code', ['email' => '  Ana.Santos@Example.com '])->assertStatus(202);

        Mail::assertSent(OneTimeCodeMail::class, fn (OneTimeCodeMail $mail) => $mail->hasTo('ana.santos@example.com')
            && preg_match('/^\d{6}$/', $mail->code) === 1);
    }

    public function test_a_new_address_becomes_a_customer_account_that_must_finish_its_profile(): void
    {
        $code = $this->requestCode('ana@example.com');

        $response = $this->verify('ana@example.com', $code)->assertCreated()
            ->assertJsonPath('is_new', true)
            ->assertJsonPath('user.roles', ['customer'])
            ->assertJsonPath('user.profile_complete', false)
            ->assertJsonPath('user.rider', null);

        $this->withToken($response->json('token'))->getJson('/api/v1/me')
            ->assertOk()->assertJsonPath('email', 'ana@example.com');
        $this->assertNotNull(User::firstWhere('email', 'ana@example.com')->email_verified_at);
    }

    public function test_an_existing_account_signs_in_without_a_second_account_being_made(): void
    {
        User::factory()->create(['email' => 'ana@example.com']);

        $this->verify('ana@example.com', $this->requestCode('ana@example.com'))
            ->assertOk()->assertJsonPath('is_new', false)->assertJsonPath('user.profile_complete', true);

        $this->assertSame(1, User::count());
    }

    public function test_five_wrong_guesses_burn_the_code(): void
    {
        $code = $this->requestCode('ana@example.com');
        $wrong = $code === '000000' ? '111111' : '000000';

        foreach (range(1, 5) as $_) {
            $this->verify('ana@example.com', $wrong)->assertUnprocessable()->assertJsonValidationErrors('code');
        }

        $this->verify('ana@example.com', $code)->assertUnprocessable();
        $this->assertSame(0, User::count());
    }

    public function test_a_code_works_once(): void
    {
        $code = $this->requestCode('ana@example.com');

        $this->verify('ana@example.com', $code)->assertCreated();
        $this->verify('ana@example.com', $code)->assertUnprocessable();
    }

    public function test_a_code_expires_after_ten_minutes(): void
    {
        $code = $this->requestCode('ana@example.com');

        $this->travel(11)->minutes();

        $this->verify('ana@example.com', $code)->assertUnprocessable();
    }

    public function test_asking_again_waits_a_minute_and_retires_the_earlier_code(): void
    {
        $first = $this->requestCode('ana@example.com');
        $this->postJson('/api/v1/auth/email-code', ['email' => 'ana@example.com'])
            ->assertUnprocessable()->assertJsonValidationErrors('email');

        $this->travel(61)->seconds();
        $second = $this->requestCode('ana@example.com');

        if ($first !== $second) {
            $this->verify('ana@example.com', $first)->assertUnprocessable();
        }
        $this->verify('ana@example.com', $second)->assertCreated();
    }

    public function test_finishing_the_profile_needs_consent_and_a_philippine_mobile_number(): void
    {
        $user = User::factory()->incomplete()->create();
        $token = $user->createToken('test')->plainTextToken;

        $this->withToken($token)->patchJson('/api/v1/me', ['name' => 'Ana Santos', 'mobile' => '0917 123 4567'])
            ->assertUnprocessable()->assertJsonValidationErrors('consent');
        $this->withToken($token)->patchJson('/api/v1/me', ['name' => 'Ana Santos', 'mobile' => '12345', 'consent' => true])
            ->assertUnprocessable()->assertJsonValidationErrors('mobile');

        $this->withToken($token)->patchJson('/api/v1/me', ['name' => 'Ana Santos', 'mobile' => '0917 123 4567', 'consent' => true])
            ->assertOk()
            ->assertJsonPath('mobile', '+639171234567')
            ->assertJsonPath('profile_complete', true);
    }

    public function test_signing_out_revokes_the_token(): void
    {
        $token = User::factory()->create()->createToken('test')->plainTextToken;

        $this->withToken($token)->postJson('/api/v1/auth/logout')->assertNoContent();
        $this->app['auth']->forgetGuards();

        $this->withToken($token)->getJson('/api/v1/me')->assertUnauthorized();
    }

    public function test_requests_without_a_token_are_refused(): void
    {
        $this->getJson('/api/v1/me')->assertUnauthorized();
        $this->getJson('/api/v1/rider/application')->assertUnauthorized();
    }
}
