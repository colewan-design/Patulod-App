<?php

namespace App\Http\Resources;

use App\Models\Offer;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * A rider's quote. The customer comparing offers gets the rider (load it
 * withRiderRecord()); the rider listing their own offers gets the errand, as
 * ErrandResource shows it to them.
 *
 * @mixin Offer
 */
class OfferResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'errand_id' => $this->errand_id,
            'status' => $this->status->value,
            'fee' => $this->fee,
            'minutes' => $this->minutes,
            'note' => $this->note,
            'sent_at' => $this->created_at->toIso8601String(),
            'updated_at' => $this->updated_at->toIso8601String(),
            // Offers reach only the errand's customer and the rider who sent them: the customer
            // chooses knowing the bike and its plate.
            'rider' => $this->whenLoaded('rider', fn () => (new RiderSummaryResource($this->rider))->withPlate()),
            'errand' => $this->whenLoaded('errand', fn () => new ErrandResource($this->errand)),
        ];
    }
}
