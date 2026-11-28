<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ErrandStatus;
use App\Http\Controllers\Controller;
use App\Http\Resources\ErrandResource;
use App\Models\Errand;
use App\Services\Errands;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Gate;
use Illuminate\Validation\Rule;

/** The errand a rider is carrying (plan §5.2, "Perform errands"). */
class RiderErrandController extends Controller
{
    /**
     * Errands this rider was chosen for, most recently assigned first: the 50
     * latest. The way back to a finished errand's conversation and photos.
     */
    public function index(Request $request): AnonymousResourceCollection
    {
        $rider = $request->user();

        return ErrandResource::collection(
            $rider->riddenErrands()->presentableTo($rider)->latest('assigned_at')->latest('id')->limit(50)->get(),
        );
    }

    /** The errand this rider is carrying now, or 204 when there is none. */
    public function active(Request $request): Response|JsonResponse
    {
        $rider = $request->user();
        $errand = $rider->riddenErrands()
            ->presentableTo($rider, history: true)
            ->whereIn('status', ErrandStatus::inProgress())
            ->latest('assigned_at')
            ->first();

        return $errand === null ? response()->noContent() : (new ErrandResource($errand))->response();
    }

    /**
     * The rider's next step: `status` is where the errand moves to. Steps go
     * in order, one at a time; repeating the current one changes nothing.
     */
    public function advance(Request $request, Errand $errand, Errands $errands): ErrandResource
    {
        Gate::authorize('progress', $errand);
        $data = $request->validate(['status' => ['required', Rule::enum(ErrandStatus::class)]]);

        $errand = $errands->advance($request->user(), $errand, ErrandStatus::from($data['status']));

        return new ErrandResource(Errand::presentableTo($request->user(), history: true)->findOrFail($errand->id));
    }
}
