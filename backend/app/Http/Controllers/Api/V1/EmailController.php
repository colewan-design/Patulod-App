<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Requests\ChangeEmailRequest;
use App\Http\Requests\RequestEmailCodeRequest;
use App\Http\Resources\UserResource;
use App\Services\EmailChange;
use App\Services\OneTimeCodes;
use Illuminate\Http\JsonResponse;

/** The address an account signs in with, changed in two steps like signing in: see App\Services\EmailChange. */
class EmailController extends Controller
{
    /** Step 1: email a code to the new address. */
    public function requestCode(RequestEmailCodeRequest $request, EmailChange $change): JsonResponse
    {
        $change->requestCode($request->user(), $request->validated('email'));

        return response()->json([
            'message' => 'We sent a code to your new email.',
            'expires_in' => OneTimeCodes::TTL_MINUTES * 60,
        ], 202);
    }

    /** Step 2: the code moves the account there. */
    public function update(ChangeEmailRequest $request, EmailChange $change): UserResource
    {
        $user = $change->change($request->user(), $request->validated('email'), $request->validated('code'));

        return new UserResource($user->load('roles', 'riderProfile'));
    }
}
