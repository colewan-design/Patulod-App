<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\RiderProfileResource;
use App\Models\Errand;
use App\Models\User;
use Illuminate\Http\Request;

/**
 * A rider's profile, for a customer deciding whose offer to take (plan §5.1).
 * Only a customer this rider has offered on, or is carrying an errand for,
 * may open it; to anyone else the rider doesn't exist.
 */
class RiderProfileController extends Controller
{
    private const RECENT_REVIEWS = 20;

    public function show(Request $request, User $rider): RiderProfileResource
    {
        $viewer = $request->user();
        $knowsThisRider = $rider->id !== $viewer->id
            && $rider->riderProfile()->exists()
            && Errand::where('customer_id', $viewer->id)
                ->where(fn ($errands) => $errands
                    ->where('rider_id', $rider->id)
                    ->orWhereHas('offers', fn ($offers) => $offers->where('rider_id', $rider->id)))
                ->exists();
        abort_unless($knowsThisRider, 404);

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

        return new RiderProfileResource($rider);
    }
}
