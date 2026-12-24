<?php

use Illuminate\Notifications\DatabaseNotification;
use Illuminate\Support\Facades\Schedule;

// Housekeeping (data minimisation, plan §9): spent sign-in codes and expired tokens.
Schedule::command('model:prune')->daily();
// Personal data past its period (config/patulod.php). Before the token prune, which it learns from.
Schedule::command('patulod:clean-up')->daily()->withoutOverlapping();
Schedule::command('sanctum:prune-expired --hours=24')->daily();

// The in-app history keeps notices for a while (config/patulod.php).
Schedule::call(fn () => DatabaseNotification::where('created_at', '<', now()->subDays(config('patulod.notifications.keep_days')))->delete())
    ->daily()
    ->name('prune-notifications');

// Licenses about to expire, and those that have: just after midnight where the riders are.
Schedule::command('patulod:check-licenses')->dailyAt('00:05')->timezone('Asia/Manila')->withoutOverlapping();

// The app store reviewers' accounts and their made-up errands.
Schedule::command('patulod:review-accounts')->everyFiveMinutes()->withoutOverlapping(5);

// Open errands nobody chose a rider for in time (config/patulod.php).
Schedule::command('patulod:expire-errands')->everyMinute()->withoutOverlapping(5);
