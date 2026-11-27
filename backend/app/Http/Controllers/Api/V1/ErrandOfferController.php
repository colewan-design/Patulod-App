<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\OfferStatus;
use App\Http\Controllers\Controller;
use App\Http\Resources\ErrandResource;
use App\Http\Resources\OfferResource;
use App\Models\Errand;
use App\Models\Offer;
use App\Services\Errands;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Support\Facades\Gate;

/** The customer comparing riders' offers on their errand, and choosing one (plan §5.1). */
class ErrandOfferController extends Controller
{
    /** Offers still waiting, cheapest first. Withdrawn and closed offers don't show. */
    public function index(Request $request, Errand $errand): AnonymousResourceCollection
    {
        Gate::authorize('manage', $errand);

        $offers = $errand->offers()
            ->where('status', OfferStatus::Pending->value)
            ->with(['rider' => fn ($rider) => $rider->withRiderRecord()])
            ->orderBy('fee')
            ->orderBy('id')
            ->get();

        return OfferResource::collection($offers);
    }

    /**
     * Accepts one offer. `fee` is the fee the customer saw: if the rider
     * changed it since, nothing is accepted (409), so nobody agrees to a price
     * they didn't see.
     */
    public function accept(Request $request, Errand $errand, Offer $offer, Errands $errands): ErrandResource
    {
        Gate::authorize('manage', $errand);
        $data = $request->validate(['fee' => ['required', 'integer']]);

        $errand = $errands->acceptOffer($request->user(), $errand, $offer, $data['fee']);

        return new ErrandResource(Errand::presentableTo($request->user(), history: true)->findOrFail($errand->id));
    }
}
