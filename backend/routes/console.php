<?php

use Illuminate\Support\Facades\Schedule;

// Housekeeping (data minimisation, plan §9): spent sign-in codes and expired tokens.
Schedule::command('model:prune')->daily();
Schedule::command('sanctum:prune-expired --hours=24')->daily();
