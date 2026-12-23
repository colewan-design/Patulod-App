<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Routing\Route;
use Illuminate\Support\Facades\Route as Router;
use Tests\TestCase;

/** Every API route is closed unless it is on the short list below, so a new one can't be left open by mistake. */
class RouteAccessTest extends TestCase
{
    use RefreshDatabase;

    private const PUBLIC = [
        'POST api/v1/auth/email-code',
        'POST api/v1/auth/verify',
        'GET api/v1/service-areas',
        'GET api/v1/errand-rules',
        'POST api/v1/early-access',
        // Behind the password and an emailed code themselves.
        'POST api/v1/admin/login',
        'POST api/v1/admin/login/verify',
    ];

    /** @return list<Route> */
    private function closed(string $prefix = 'api/'): array
    {
        return array_values(array_filter(Router::getRoutes()->getRoutes(), fn (Route $route): bool => str_starts_with($route->uri(), $prefix)
            && ! in_array("{$route->methods()[0]} {$route->uri()}", self::PUBLIC, true)));
    }

    private function url(Route $route): string
    {
        return '/'.preg_replace('/\{[^}]+\}/', '1', $route->uri());
    }

    public function test_only_the_listed_routes_open_without_signing_in(): void
    {
        $routes = $this->closed();
        $this->assertGreaterThan(60, count($routes));
        foreach ($routes as $route) {
            $method = $route->methods()[0];
            $this->assertSame(401, $this->json($method, $this->url($route))->status(), "{$method} {$route->uri()} answers strangers");
        }
    }

    public function test_the_admin_portal_refuses_everyone_but_administrators(): void
    {
        $rider = User::factory()->rider()->create();
        $this->actingAs($rider, 'web')->getJson('/api/v1/admin/dashboard')->assertForbidden();
        foreach ($this->closed('api/v1/admin') as $route) {
            $this->assertContains('role:admin', $route->gatherMiddleware(), "{$route->uri()} lets a rider in");
        }
    }

    public function test_other_websites_cannot_read_the_api(): void
    {
        $this->getJson('/api/v1/service-areas', ['Origin' => 'https://elsewhere.example'])->assertOk()
            ->assertHeaderMissing('Access-Control-Allow-Origin');
    }
}
