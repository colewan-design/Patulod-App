<?php

use App\Enums\Role;
use App\Models\User;
use Illuminate\Support\Facades\Broadcast;

/*
 * The private channels the apps subscribe to over Reverb (stack.md §6). The
 * apps authorize with their Sanctum token at /api/v1/broadcasting/auth.
 *
 * Events on them carry ids and what changed, never names or addresses: the
 * apps re-read the errand from the API, which applies the usual privacy rules.
 */

/* Everything about this person's own errands, offers and conversations. */
Broadcast::channel('users.{id}', fn (User $user, int $id): bool => $user->id === $id);

/* Approved riders: the feed of open errands changed. */
Broadcast::channel('riders', fn (User $user): bool => $user->hasRole(Role::Rider));
