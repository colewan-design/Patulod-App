<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Requests\SavedPlaceRequest;
use App\Http\Resources\SavedPlaceResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Http\Response;
use Illuminate\Validation\ValidationException;

/** A customer's saved places (plan §5.1, "saved addresses"): only ever their own. */
class SavedPlaceController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        return SavedPlaceResource::collection($request->user()->savedPlaces()->with('serviceArea')->get());
    }

    public function store(SavedPlaceRequest $request): JsonResponse
    {
        $user = $request->user();
        $limit = config('patulod.saved_places.max_per_user');
        if ($user->savedPlaces()->count() >= $limit) {
            throw ValidationException::withMessages(['name' => "You can keep up to {$limit} places. Remove one first."]);
        }

        $place = $user->savedPlaces()->create($request->validated());

        return (new SavedPlaceResource($place->load('serviceArea')))->response()->setStatusCode(201);
    }

    public function destroy(Request $request, int $place): Response
    {
        $request->user()->savedPlaces()->findOrFail($place)->delete();

        return response()->noContent();
    }
}
