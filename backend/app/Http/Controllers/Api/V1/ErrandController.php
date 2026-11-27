<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Requests\PostErrandRequest;
use App\Http\Resources\ErrandResource;
use App\Models\Errand;
use App\Services\Errands;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Support\Facades\Gate;

/**
 * A customer's errands (plan §5.1): posting one, following it, confirming
 * it's done, cancelling it. Showing and cancelling also serve the assigned
 * rider; ErrandPolicy decides who may.
 */
class ErrandController extends Controller
{
    /** The customer's own errands, newest first: the 50 most recent. */
    public function index(Request $request, Errands $errands): AnonymousResourceCollection
    {
        $errands->expireDue();
        $user = $request->user();

        return ErrandResource::collection(
            $user->errands()->presentableTo($user)->latest('id')->limit(50)->get(),
        );
    }

    /** 201 for a new errand; 200 when the Idempotency-Key already posted one. */
    public function store(PostErrandRequest $request, Errands $errands): JsonResponse
    {
        $user = $request->user();
        abort_unless($user->isProfileComplete(), 422, 'Add your name and mobile number before posting an errand.');

        $errand = $errands->post($user, $request->safe()->except('idempotency_key'), $request->validated('idempotency_key'));

        return $this->present($request, $errand)->response()->setStatusCode($errand->wasRecentlyCreated ? 201 : 200);
    }

    public function show(Request $request, Errand $errand, Errands $errands): ErrandResource
    {
        Gate::authorize('view', $errand);
        $errands->expireDue();

        return $this->present($request, $errand);
    }

    /** The customer confirms the rider finished (plan §4, step 8). */
    public function confirm(Request $request, Errand $errand, Errands $errands): ErrandResource
    {
        Gate::authorize('manage', $errand);

        return $this->present($request, $errands->confirmDone($request->user(), $errand));
    }

    /** The customer, or the assigned rider, calls it off. A reason is required (plan §4). */
    public function cancel(Request $request, Errand $errand, Errands $errands): ErrandResource
    {
        Gate::authorize('cancel', $errand);
        $data = $request->validate(['reason' => ['required', 'string', 'min:3', 'max:300']]);

        return $this->present($request, $errands->cancel($request->user(), $errand, $data['reason']));
    }

    private function present(Request $request, Errand $errand): ErrandResource
    {
        return new ErrandResource(Errand::presentableTo($request->user(), history: true)->findOrFail($errand->id));
    }
}
