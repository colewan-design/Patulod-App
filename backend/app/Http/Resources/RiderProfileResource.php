<?php

namespace App\Http\Resources;

use App\Enums\RiderStatus;
use App\Models\Review;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * A rider's profile as a customer choosing between offers sees it (plan
 * §5.1, "Open rider profile"): the summary on their offer card, how long they
 * have ridden with Komyuter, how their stars spread, and what recent
 * customers wrote. Reviewers stay anonymous; no plate or number here.
 *
 * Load the user withRiderRecord(), set the `recentReviews` relation (their
 * latest reviews from customers, with each review's errand), and set
 * `rating_breakdown` (customers' reviews counted by stars).
 *
 * @mixin User
 */
class RiderProfileResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $profile = $this->riderProfile;
        $breakdown = $this->rating_breakdown ?? [];

        return [
            ...(new RiderSummaryResource($this->resource))->toArray($request),
            'riding_since' => ($profile->status === RiderStatus::Approved ? $profile->reviewed_at : null)?->toIso8601String(),
            'rating_breakdown' => collect([5, 4, 3, 2, 1])->mapWithKeys(fn (int $stars): array => [(string) $stars => (int) ($breakdown[$stars] ?? 0)]),
            // Only on the rider's own profile.
            'earnings' => $this->when($this->earnings !== null, fn () => $this->earnings),
            'reviews' => $this->recentReviews->map(fn (Review $review): array => [
                'rating' => $review->rating,
                'comment' => $review->comment,
                'category' => $review->errand->category->value,
                'at' => $review->created_at->toIso8601String(),
            ])->values(),
        ];
    }
}
