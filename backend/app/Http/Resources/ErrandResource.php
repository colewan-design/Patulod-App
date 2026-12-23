<?php

namespace App\Http\Resources;

use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Models\ErrandStatusEvent;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * An errand as the person asking may see it (plan §7, §9).
 *
 * - Its customer and its assigned rider see everything, including the other
 *   side's first name. The mobile number goes with the conversation: once
 *   messaging closes it is withheld again, and someone who chose messages
 *   only never shares theirs.
 * - A rider browsing open errands sees what to do, the fees, the areas, the
 *   customer's reference photos, and the pickup's street only for stores and
 *   restaurants. Never the customer's name or number, the drop-off street, a
 *   landmark, a pin, or the rider's proof photos.
 *
 * Load it with Errand::presentableTo($viewer) so nothing is queried per row.
 *
 * @mixin Errand
 */
class ErrandResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $viewerId = $request->user()?->id;
        $isCustomer = $viewerId !== null && $viewerId === $this->customer_id;
        $isRider = $viewerId !== null && $viewerId === $this->rider_id;
        $isParty = $isCustomer || $isRider;
        $canMessage = $isParty && $this->acceptsMessages();
        $myReview = $isParty && $this->relationLoaded('reviews') ? $this->reviews->firstWhere('reviewer_id', $viewerId) : null;
        $myOffer = ! $isCustomer && $this->relationLoaded('offers') ? $this->offers->firstWhere('rider_id', $viewerId) : null;

        return [
            'id' => $this->id,
            'code' => $this->code,
            'category' => $this->category->value,
            'status' => $this->status->value,
            'description' => $this->description,
            'pickup' => $this->stop('pickup', withheld: ! $isParty && ! $this->category->showsPickupBeforeAssignment()),
            'dropoff' => $this->stop('dropoff', withheld: ! $isParty),
            // By road, rounded to 100 m; null when a stop had no pin.
            'distance_meters' => $this->distance_meters === null ? null : max(100, (int) round($this->distance_meters, -2)),
            'suggested_fee' => $this->suggested_fee,
            'purchase_budget' => $this->purchase_budget,
            'purchase_funding' => $this->purchase_funding?->value,
            'payment_method' => $this->payment_method->value,
            'agreed_fee' => $isParty ? $this->agreed_fee : null,
            'posted_at' => $this->created_at->toIso8601String(),
            'needed_by' => $this->needed_by?->toIso8601String(),
            'expires_at' => $this->expires_at->toIso8601String(),
            'assigned_at' => $isParty ? $this->assigned_at?->toIso8601String() : null,
            'estimated_done_at' => $isParty ? $this->estimated_done_at?->toIso8601String() : null,
            'completed_at' => $isParty ? $this->completed_at?->toIso8601String() : null,
            'cancelled_at' => $isParty ? $this->cancelled_at?->toIso8601String() : null,
            'cancelled_by' => $isParty ? $this->cancelled_by : null,
            'cancel_reason' => $isParty ? $this->cancel_reason : null,
            'offer_count' => $isCustomer && $this->status === ErrandStatus::Open ? (int) ($this->pending_offers_count ?? 0) : 0,
            'rider' => $isParty && $this->rider !== null
                ? (new RiderSummaryResource($this->rider))->withContact($canMessage)
                : null,
            'customer' => $isRider ? [
                'name' => $this->customer->firstName(),
                'mobile' => $canMessage ? $this->customer->sharedMobile() : null,
                'avatar_url' => $this->customer->avatarUrl(),
                'prefers_messages' => $this->customer->prefersMessages(),
            ] : null,
            'my_offer' => $myOffer === null ? null : new OfferResource($myOffer),
            'my_review' => $myReview === null ? null : ['rating' => $myReview->rating, 'comment' => $myReview->comment],
            'can_review' => $isParty && $this->rider_id !== null && $this->status === ErrandStatus::Completed && $myReview === null,
            'can_message' => $canMessage,
            // The other side's messages this person hasn't opened yet.
            'unread_messages' => $isParty ? (int) ($this->unread_messages_count ?? 0) : 0,
            'photos' => $this->whenLoaded('photos', fn () => $this->photos
                ->filter(fn (ErrandPhoto $photo): bool => $isParty || ! $photo->kind->isProof())
                ->map(fn (ErrandPhoto $photo): array => [
                    'id' => $photo->id,
                    'kind' => $photo->kind->value,
                    'added_at' => $photo->created_at->toIso8601String(),
                ])
                ->values(), []),
            'events' => $this->when($isParty && $this->relationLoaded('statusEvents'), fn () => $this->statusEvents->map(
                fn (ErrandStatusEvent $event): array => [
                    'status' => $event->to_status->value,
                    'at' => $event->created_at->toIso8601String(),
                    'by' => $event->actor_role,
                    'reason' => $event->reason,
                ],
            )),
        ];
    }

    /**
     * One end of the errand. A withheld stop keeps only its area.
     *
     * @return array{label: ?string, address: ?string, landmark: ?string, area: string, service_area_id: int, latitude: ?float, longitude: ?float}
     */
    private function stop(string $stop, bool $withheld): array
    {
        $area = $this->{"{$stop}Area"};

        return [
            'label' => $withheld ? null : $this->{"{$stop}_label"},
            'address' => $withheld ? null : $this->{"{$stop}_address"},
            'landmark' => $withheld ? null : $this->{"{$stop}_landmark"},
            'area' => collect([$this->{"{$stop}_locality"}, $area->name])->filter()->join(', '),
            'service_area_id' => $area->id,
            'latitude' => $withheld ? null : $this->{"{$stop}_latitude"},
            'longitude' => $withheld ? null : $this->{"{$stop}_longitude"},
        ];
    }
}
