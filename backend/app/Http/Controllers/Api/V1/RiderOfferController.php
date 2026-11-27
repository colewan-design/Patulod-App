<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\OfferStatus;
use App\Http\Controllers\Controller;
use App\Http\Requests\SendOfferRequest;
use App\Http\Resources\OfferResource;
use App\Models\Errand;
use App\Services\Errands;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Support\Facades\Gate;
use Illuminate\Validation\Rule;

/** A rider's offers (plan §5.2, "Manage offers"): send, change, withdraw, and list them. */
class RiderOfferController extends Controller
{
    /** "My offers", most recently changed first, optionally by status. */
    public function index(Request $request): AnonymousResourceCollection
    {
        $data = $request->validate(['status' => ['sometimes', Rule::enum(OfferStatus::class)]]);
        $rider = $request->user();

        $offers = $rider->offers()
            ->when(isset($data['status']), fn ($query) => $query->where('status', $data['status']))
            ->with(['errand' => fn ($errand) => $errand->presentableTo($rider)])
            ->latest('updated_at')
            ->latest('id')
            ->limit(50)
            ->get();

        return OfferResource::collection($offers);
    }

    /** Sends an offer, or changes a pending one. 201 the first time. */
    public function update(SendOfferRequest $request, Errand $errand, Errands $errands): JsonResponse
    {
        Gate::authorize('offer', $errand);

        $offer = $errands->sendOffer(
            $request->user(),
            $errand,
            $request->validated('fee'),
            $request->validated('minutes'),
            $request->validated('note'),
        );

        return (new OfferResource($offer))->response()->setStatusCode($offer->wasRecentlyCreated ? 201 : 200);
    }

    /** Withdraws a pending offer. Sending again later reopens it. */
    public function destroy(Request $request, Errand $errand, Errands $errands): OfferResource
    {
        return new OfferResource($errands->withdrawOffer($request->user(), $errand));
    }
}
