<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ErrandStatus;
use App\Http\Controllers\Controller;
use App\Http\Resources\RiderProfileResource;
use App\Models\Errand;
use App\Models\User;
use Illuminate\Http\Request;

/**
 * A rider's profile, for a customer deciding whose offer to take (plan §5.1),
 * and for the rider themselves (with what they earned). Only someone who
 * shares an errand with the rider may open it; to anyone else the rider
 * doesn't exist.
 */
class RiderProfileController extends Controller
{
    private const RECENT_REVIEWS = 20;

    public function show(Request $request, User $rider): RiderProfileResource
    {
        $viewer = $request->user();
        $isSelf = $rider->id === $viewer->id;
        abort_unless($rider->riderProfile()->exists() && $viewer->sharesAnErrandWith($rider), 404);

        $rider = User::withRiderRecord()->findOrFail($rider->id);
        $fromCustomers = fn () => $rider->reviewsReceived()->where('reviewer_role', 'customer');
        $rider->setRelation('recentReviews', $fromCustomers()
            ->with('errand:id,category')
            ->latest('id')
            ->limit(self::RECENT_REVIEWS)
            ->get());
        $rider->setAttribute('rating_breakdown', $fromCustomers()
            ->selectRaw('rating, count(*) as total')
            ->groupBy('rating')
            ->pluck('total', 'rating')
            ->all());
        if ($isSelf) {
            $rider->setAttribute('earnings', $this->earningsOf($rider));
        }

        return new RiderProfileResource($rider);
    }

    /**
     * What the rider's finished errands paid them, by the agreed fees. Komyuter
     * never handles the money; this only adds up what was agreed.
     *
     * @return array{completed_7d: int, earned_7d: int, completed_30d: int, earned_30d: int, earned_total: int}
     */
    private function earningsOf(User $rider): array
    {
        $done = fn () => Errand::where('rider_id', $rider->id)->where('status', ErrandStatus::Completed->value);
        $since = fn (int $days) => $done()->where('completed_at', '>=', now()->subDays($days));

        return [
            'completed_7d' => $since(7)->count(),
            'earned_7d' => (int) $since(7)->sum('agreed_fee'),
            'completed_30d' => $since(30)->count(),
            'earned_30d' => (int) $since(30)->sum('agreed_fee'),
            'earned_total' => (int) $done()->sum('agreed_fee'),
        ];
    }
}
