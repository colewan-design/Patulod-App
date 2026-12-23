<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Requests\UpdateProfileRequest;
use App\Http\Resources\UserResource;
use App\Services\AccountDeletion;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

class MeController extends Controller
{
    public function show(Request $request): UserResource
    {
        return new UserResource($request->user()->load('roles', 'riderProfile'));
    }

    /** Completes or edits the profile. Consent is recorded the first time only. */
    public function update(UpdateProfileRequest $request): UserResource
    {
        $user = $request->user();
        $user->fill($request->safe()->only(['name', 'mobile']));
        if ($request->has('contact_preference')) {
            $user->contact_preference = $request->validated('contact_preference');
        }
        if ($user->terms_accepted_at === null) {
            $user->terms_accepted_at = now();
        }
        $user->save();

        return new UserResource($user->load('roles', 'riderProfile'));
    }

    /** Deletes the account for good: see App\Services\AccountDeletion for what goes and what stays. */
    public function destroy(Request $request, AccountDeletion $deletion): Response
    {
        $deletion->delete($request->user());

        return response()->noContent();
    }
}
