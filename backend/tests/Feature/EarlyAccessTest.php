<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

/** The website's early-access form. */
class EarlyAccessTest extends TestCase
{
    use RefreshDatabase;

    public function test_joining_is_saved_once_for_each_side(): void
    {
        $join = fn (string $email, string $audience) => $this->postJson('/api/v1/early-access', compact('email', 'audience'));

        $join('Ana@Example.com', 'customer')->assertNoContent();
        $join('ana@example.com', 'customer')->assertNoContent();
        $join('ana@example.com', 'rider')->assertNoContent();
        $join('not an email', 'rider')->assertUnprocessable();
        $join('ben@example.com', 'admin')->assertUnprocessable();

        $this->assertDatabaseCount('early_access_signups', 2);
        $this->artisan('patulod:early-access')->expectsOutputToContain('ana@example.com,customer')->assertSuccessful();
    }

    public function test_people_can_be_taken_off_and_leave_with_their_account(): void
    {
        foreach (['ana@example.com', 'ben@example.com'] as $email) {
            $this->postJson('/api/v1/early-access', ['email' => $email, 'audience' => 'rider'])->assertNoContent();
        }
        $this->artisan('patulod:early-access', ['--remove' => 'Ana@example.com'])->assertSuccessful();
        $this->assertDatabaseMissing('early_access_signups', ['email' => 'ana@example.com']);

        $this->actingAs(User::factory()->create(['email' => 'ben@example.com']), 'sanctum')->deleteJson('/api/v1/me')->assertNoContent();
        $this->assertDatabaseCount('early_access_signups', 0);
    }
}
