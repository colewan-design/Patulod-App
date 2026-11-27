<?php

use Illuminate\Support\Facades\Schedule;

// Housekeeping (data minimisation, plan §9): spent sign-in codes and expired tokens.
Schedule::command('model:prune')->daily();
Schedule::command('sanctum:prune-expired --hours=24')->daily();

// Open errands nobody chose a rider for in time (config/patulod.php).
Schedule::command('patulod:expire-errands')->everyMinute()->withoutOverlapping(5);
