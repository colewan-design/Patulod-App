<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\CodePurpose;
use App\Enums\Role;
use App\Http\Controllers\Controller;
use App\Http\Requests\RequestEmailCodeRequest;
use App\Http\Requests\VerifyEmailCodeRequest;
use App\Http\Resources\UserResource;
use App\Models\User;
use App\Services\OneTimeCodes;
use App\Services\ReviewAccounts;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;
use Laravel\Sanctum\PersonalAccessToken;

/**
 * Sign-in for the mobile apps: an emailed code is the whole of it. The same
 * two steps create the account the first time an address is used, so there
 * is no separate sign-up to get wrong.
 */
class AuthController extends Controller
{
    /** Step 1: email a code. Answers the same whether or not the account exists. */
    public function requestCode(RequestEmailCodeRequest $request, OneTimeCodes $codes): JsonResponse
    {
        $codes->issue($request->validated('email'), CodePurpose::SignIn);

        return response()->json([
            'message' => 'We sent a code to your email.',
            'expires_in' => OneTimeCodes::TTL_MINUTES * 60,
        ], 202);
    }

    /** Step 2: trade the code for an API token, creating the customer account if it is new. */
    public function verify(VerifyEmailCodeRequest $request, OneTimeCodes $codes, ReviewAccounts $review): JsonResponse
    {
        $email = OneTimeCodes::normalize($request->validated('email'));
        if (! $codes->verify($email, CodePurpose::SignIn, $request->validated('code'))) {
            throw ValidationException::withMessages(['code' => 'That code is wrong or has expired.']);
        }
        if (ReviewAccounts::includes($email)) {
            $review->prepare(signingIn: true);
        }

        [$user, $isNew] = DB::transaction(function () use ($email) {
            $user = User::firstOrCreate(['email' => $email]);
            if ($user->wasRecentlyCreated) {
                $user->grantRole(Role::Customer);
            }
            if ($user->email_verified_at === null) {
                $user->forceFill(['email_verified_at' => now()])->save();
            }

            return [$user, $user->wasRecentlyCreated];
        });

        if ($user->isSuspended()) {
            $reason = rtrim((string) $user->suspension_reason, '. ');
            $support = config('patulod.support_email');
            $days = config('patulod.reports.appeal_days');
            abort(403, "This account is suspended: {$reason}. If you think this is a mistake, write to {$support} within {$days} days.");
        }

        $token = $user->createToken($request->validated('device_name'))->plainTextToken;

        return response()->json([
            'token' => $token,
            'is_new' => $isNew,
            'user' => new UserResource($user->load('roles', 'riderProfile')),
        ], $isNew ? 201 : 200);
    }

    /** Revokes the token this request was made with. */
    public function logout(Request $request): Response
    {
        $token = $request->user()->currentAccessToken();
        if ($token instanceof PersonalAccessToken) {
            // The retention schedule goes by this once the token is gone (App\Services\Retention).
            $request->user()->forceFill(['last_seen_at' => now()])->save();
            $token->delete();
        }

        return response()->noContent();
    }
}
