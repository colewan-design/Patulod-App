<?php

namespace App\Http\Resources\Admin;

use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Models\ErrandStatusEvent;
use App\Models\Offer;
use App\Models\Review;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\Facades\URL;

/**
 * An errand for moderation (plan §5.3). The list shows what was asked, where
 * and by whom; the detail adds both addresses, the timeline, the offers, the
 * ratings and the photos. Photos come as relative links that are signed and
 * expire in ten minutes; opening one is written to the audit log. The
 * conversation itself is not shown: that waits for reports (Phase 4).
 *
 * @mixin Errand
 */
class ErrandResource extends JsonResource
{
    public const PHOTO_LINK_MINUTES = 10;

    public function toArray(Request $request): array
    {
        $person = fn ($user): ?array => $user?->only(['id', 'name', 'email', 'mobile']);

        return [
            'id' => $this->id,
            'code' => $this->code,
            'category' => $this->category->value,
            'status' => $this->status->value,
            'description' => $this->description,
            'pickup' => $this->stop('pickup'),
            'dropoff' => $this->stop('dropoff'),
            'suggested_fee' => $this->suggested_fee,
            'purchase_budget' => $this->purchase_budget,
            'agreed_fee' => $this->agreed_fee,
            'payment_method' => $this->payment_method->value,
            'posted_at' => $this->created_at->toIso8601String(),
            'expires_at' => $this->expires_at->toIso8601String(),
            'assigned_at' => $this->assigned_at?->toIso8601String(),
            'completed_at' => $this->completed_at?->toIso8601String(),
            'cancelled_at' => $this->cancelled_at?->toIso8601String(),
            'cancelled_by' => $this->cancelled_by,
            'cancel_reason' => $this->cancel_reason,
            'customer' => $person($this->customer),
            'rider' => $person($this->rider),
            'rider_profile_id' => $this->rider?->riderProfile?->id,
            'offer_count' => (int) ($this->offers_count ?? 0),
            'photo_count' => (int) ($this->photos_count ?? 0),
            'message_count' => $this->when(isset($this->messages_count), fn () => (int) $this->messages_count),
            'events' => $this->whenLoaded('statusEvents', fn () => $this->statusEvents->map(fn (ErrandStatusEvent $event): array => [
                'from' => $event->from_status?->value,
                'to' => $event->to_status->value,
                'by' => $event->actor_role,
                'actor' => $event->actor?->only(['id', 'name']),
                'reason' => $event->reason,
                'at' => $event->created_at->toIso8601String(),
            ])->values()),
            'offers' => $this->whenLoaded('offers', fn () => $this->offers->map(fn (Offer $offer): array => [
                'id' => $offer->id,
                'rider' => $offer->rider?->only(['id', 'name']),
                'status' => $offer->status->value,
                'fee' => $offer->fee,
                'minutes' => $offer->minutes,
                'note' => $offer->note,
                'sent_at' => $offer->created_at->toIso8601String(),
            ])->values()),
            'reviews' => $this->whenLoaded('reviews', fn () => $this->reviews->map(fn (Review $review): array => [
                'by' => $review->reviewer_role,
                'rating' => $review->rating,
                'comment' => $review->comment,
                'at' => $review->created_at->toIso8601String(),
            ])->values()),
            'photos' => $this->whenLoaded('photos', fn () => $this->photos->map(fn (ErrandPhoto $photo): array => [
                'id' => $photo->id,
                'kind' => $photo->kind->value,
                'label' => $photo->kind->label(),
                'added_at' => $photo->created_at->toIso8601String(),
                'url' => URL::temporarySignedRoute(
                    'admin.errand-photos.show',
                    now()->addMinutes(self::PHOTO_LINK_MINUTES),
                    ['errandPhoto' => $photo->id],
                    absolute: false,
                ),
            ])->values()),
        ];
    }

    /** @return array{label: string, address: string, landmark: ?string, area: string} */
    private function stop(string $stop): array
    {
        return [
            'label' => $this->{"{$stop}_label"},
            'address' => $this->{"{$stop}_address"},
            'landmark' => $this->{"{$stop}_landmark"},
            'area' => collect([$this->{"{$stop}_locality"}, $this->{"{$stop}Area"}->name])->filter()->join(', '),
        ];
    }
}
