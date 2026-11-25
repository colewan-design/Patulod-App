<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Enums\CodePurpose;
use App\Enums\Role;
use App\Http\Controllers\Controller;
use App\Http\Requests\Admin\AdminLoginRequest;
use App\Http\Resources\UserResource;
use App\Models\AdminAuditLog;
use App\Models\User;
use App\Services\OneTimeCodes;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Auth;
use Illuminate\Support\Facades\Hash;
use Illuminate\Validation\ValidationException;

/**
 * Admin portal sign-in: password, then a code emailed to the administrator
 * (two factors, stack.md §9). It ends in a session cookie, never an API
 * token, and admin routes accept only that session, so a token from the
 * mobile apps can't reach them.
 */
class SessionController extends Controller
{
    private const PENDING = 'admin_login';

    public function login(AdminLoginRequest $request, OneTimeCodes $codes): JsonResponse
    {
        $email = OneTimeCodes::normalize($request->validated('email'));
        $user = User::where('email', $email)->first();

        $valid = $user !== null
            && $user->password !== null
            && Hash::check($request->validated('password'), $user->password)
            && $user->hasRole(Role::Admin);
        if (! $valid) {
            throw ValidationException::withMessages(['email' => 'Those details do not match an administrator.']);
        }

        $codes->issue($email, CodePurpose::AdminLogin);
        $request->session()->put(self::PENDING, ['user_id' => $user->id, 'at' => now()->timestamp]);

        return response()->json(['message' => 'We sent a code to your email.', 'next' => 'code'], 202);
    }

    public function verify(Request $request, OneTimeCodes $codes): UserResource
    {
        $data = $request->validate(['code' => ['required', 'string', 'digits:6']]);

        $pending = $request->session()->get(self::PENDING);
        $fresh = is_array($pending) && $pending['at'] >= now()->subMinutes(OneTimeCodes::TTL_MINUTES)->timestamp;
        if (! $fresh) {
            throw ValidationException::withMessages(['code' => 'Start again: enter your email and password.']);
        }

        $user = User::find($pending['user_id']);
        if ($user === null || ! $user->hasRole(Role::Admin) || ! $codes->verify($user->email, CodePurpose::AdminLogin, $data['code'])) {
            throw ValidationException::withMessages(['code' => 'That code is wrong or has expired.']);
        }

        $request->session()->forget(self::PENDING);
        Auth::guard('web')->login($user);
        $request->session()->regenerate();
        AdminAuditLog::record($user, 'admin.signed_in');

        return new UserResource($user->load('roles', 'riderProfile'));
    }

    public function me(Request $request): UserResource
    {
        return new UserResource($request->user()->load('roles', 'riderProfile'));
    }

    public function logout(Request $request): Response
    {
        Auth::guard('web')->logout();
        $request->session()->invalidate();
        $request->session()->regenerateToken();

        return response()->noContent();
    }
}
