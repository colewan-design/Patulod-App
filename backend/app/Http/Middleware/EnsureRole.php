<?php

namespace App\Http\Middleware;

use App\Enums\Role;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/** `role:rider`, `role:admin`: lets the request through if the user holds any of the roles. */
class EnsureRole
{
    public function handle(Request $request, Closure $next, string ...$roles): Response
    {
        $user = $request->user();
        foreach ($roles as $role) {
            if ($user?->hasRole(Role::from($role))) {
                return $next($request);
            }
        }

        abort(403, 'You do not have access to this.');
    }
}
