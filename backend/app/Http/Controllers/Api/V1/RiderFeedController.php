<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ErrandCategory;
use App\Http\Controllers\Controller;
use App\Http\Resources\ErrandResource;
use App\Models\Errand;
use App\Models\ServiceArea;
use App\Services\Errands;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Validation\Rule;

/**
 * Open errands for approved riders (plan §5.2, "Find local errands"), newest
 * first, optionally narrowed to a category or to errands that start or end
 * in one area. Each shows the rider's own offer, if they sent one. Customers
 * the rider blocked, or who blocked them, are left out.
 */
class RiderFeedController extends Controller
{
    public function __invoke(Request $request, Errands $errands): AnonymousResourceCollection
    {
        $data = $request->validate([
            'category' => ['sometimes', Rule::enum(ErrandCategory::class)],
            'area' => ['sometimes', 'string', Rule::exists('service_areas', 'slug')],
        ]);
        $errands->expireDue();
        $rider = $request->user();

        $query = Errand::openForOffers()
            ->presentableTo($rider)
            ->where('customer_id', '!=', $rider->id)
            ->notBlockedFor($rider)
            ->sameWorldAs($rider)
            ->whereIn('category', array_map(fn (ErrandCategory $c): string => $c->value, ErrandCategory::available()));

        if (isset($data['category'])) {
            $query->where('category', $data['category']);
        }
        if (isset($data['area'])) {
            $areaId = ServiceArea::where('slug', $data['area'])->value('id');
            $query->where(fn ($stops) => $stops->where('pickup_area_id', $areaId)->orWhere('dropoff_area_id', $areaId));
        }

        return ErrandResource::collection($query->latest('id')->limit(50)->get());
    }
}
