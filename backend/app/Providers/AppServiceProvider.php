<?php

namespace App\Providers;

use Illuminate\Cache\RateLimiting\Limit;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        //
    }

    public function boot(): void
    {
        // Resources are the response body itself, not wrapped in "data".
        JsonResource::withoutWrapping();

        $this->configureRateLimits();
    }

    /** Rate limits (plan §9): tight on anything that sends email or guesses a code. */
    private function configureRateLimits(): void
    {
        $email = fn (Request $request) => mb_strtolower(trim((string) $request->input('email')));

        RateLimiter::for('api', fn (Request $request) => Limit::perMinute(120)->by($request->user()?->id ?: $request->ip()));

        RateLimiter::for('email-code', fn (Request $request) => [
            Limit::perMinute(5)->by('ip:'.$request->ip()),
            Limit::perHour(10)->by('email:'.$email($request)),
        ]);

        // Apart from sign-in's limits, so nobody's account can use up another person's sign-in codes.
        RateLimiter::for('change-email', fn (Request $request) => [
            Limit::perHour(5)->by('user:'.$request->user()->id),
            Limit::perHour(10)->by('email:'.$email($request)),
        ]);

        RateLimiter::for('early-access', fn (Request $request) => Limit::perHour(20)->by($request->ip()));

        RateLimiter::for('verify-code', fn (Request $request) => Limit::perMinute(10)->by($request->ip()));

        RateLimiter::for('admin-login', fn (Request $request) => Limit::perMinute(5)->by($request->ip().'|'.$email($request)));

        RateLimiter::for('uploads', fn (Request $request) => Limit::perHour(10)->by($request->user()?->id ?: $request->ip()));

        // Anti-spam on the marketplace (plan §9): posting errands, and sending or changing offers.
        RateLimiter::for('errands', fn (Request $request) => Limit::perHour(10)->by($request->user()?->id ?: $request->ip()));

        RateLimiter::for('offers', fn (Request $request) => Limit::perMinute(30)->by($request->user()?->id ?: $request->ip()));

        // A count of towns to serve next: a few tries by one person shouldn't swing it.
        RateLimiter::for('outside-areas', fn (Request $request) => Limit::perHour(5)->by($request->user()->id));

        // Photos on errands: three references, and a few proof photos per errand.
        RateLimiter::for('photos', fn (Request $request) => Limit::perHour(30)->by($request->user()?->id ?: $request->ip()));

        // A conversation's pace, and a ceiling no real errand reaches.
        RateLimiter::for('messages', fn (Request $request) => [
            Limit::perMinute(20)->by('minute:'.($request->user()?->id ?: $request->ip())),
            Limit::perHour(200)->by('hour:'.($request->user()?->id ?: $request->ip())),
        ]);

        // Reports reach a person's desk; blocks come from the same screen.
        RateLimiter::for('reports', fn (Request $request) => Limit::perHour(20)->by($request->user()?->id ?: $request->ip()));
    }
}
