<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Requests\SubmitRiderApplicationRequest;
use App\Http\Resources\RiderApplicationResource;
use App\Services\RiderApplications;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

/** A signed-in user's own rider application: what the rider app shows before approval. */
class RiderApplicationController extends Controller
{
    /** 204 when the user has never applied. */
    public function show(Request $request): Response|JsonResponse
    {
        $profile = $request->user()->riderProfile?->load('documents');

        return $profile === null
            ? response()->noContent()
            : (new RiderApplicationResource($profile))->response()->setStatusCode(200);
    }

    public function store(SubmitRiderApplicationRequest $request, RiderApplications $applications): JsonResponse
    {
        $user = $request->user();
        abort_unless($user->isProfileComplete(), 422, 'Add your name and mobile number before applying.');

        $profile = $applications->submit($user, $request->details(), $request->photos());

        return (new RiderApplicationResource($profile))->response()->setStatusCode(201);
    }
}
