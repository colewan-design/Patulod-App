<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Enums\ErrandCategory;
use App\Enums\ErrandStatus;
use App\Http\Controllers\Controller;
use App\Http\Requests\Admin\ReviewReasonRequest;
use App\Http\Resources\Admin\ErrandResource;
use App\Models\Errand;
use App\Models\ServiceArea;
use App\Services\CancellationReviews;
use App\Services\Errands;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Validation\Rule;

/**
 * Browsing and moderating errands (plan §5.3): find one by code, person,
 * status, category or area; read it; call it off with a reason. And the
 * accounts whose cancellations put them up for review.
 */
class ErrandController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        $data = $request->validate([
            'status' => ['sometimes', 'nullable', Rule::in(['active', 'in_progress', ...array_column(ErrandStatus::cases(), 'value')])],
            'category' => ['sometimes', 'nullable', Rule::enum(ErrandCategory::class)],
            'area' => ['sometimes', 'nullable', 'string', Rule::exists('service_areas', 'slug')],
            'search' => ['sometimes', 'nullable', 'string', 'max:100'],
        ]);

        $query = Errand::with(['customer', 'rider.riderProfile', 'pickupArea', 'dropoffArea'])
            ->withCount(['offers', 'photos']);

        match ($data['status'] ?? null) {
            null => null,
            'active' => $query->whereIn('status', ErrandStatus::active()),
            'in_progress' => $query->whereIn('status', ErrandStatus::inProgress()),
            default => $query->where('status', $data['status']),
        };
        if (filled($data['category'] ?? null)) {
            $query->where('category', $data['category']);
        }
        if (filled($data['area'] ?? null)) {
            $areaId = ServiceArea::where('slug', $data['area'])->value('id');
            $query->where(fn (Builder $stops) => $stops->where('pickup_area_id', $areaId)->orWhere('dropoff_area_id', $areaId));
        }
        if (filled($data['search'] ?? null)) {
            $term = '%'.mb_strtolower(trim($data['search'])).'%';
            $person = fn (Builder $users) => $users->whereRaw('lower(name) like ?', [$term])->orWhereRaw('lower(email) like ?', [$term]);
            $query->where(fn (Builder $q) => $q
                ->whereRaw('lower(code) like ?', [$term])
                ->orWhereRaw('lower(description) like ?', [$term])
                ->orWhereHas('customer', $person)
                ->orWhereHas('rider', $person));
        }

        return ErrandResource::collection($query->latest('id')->paginate(20)->withQueryString());
    }

    public function show(Errand $errand): ErrandResource
    {
        return new ErrandResource($errand->load([
            'customer', 'rider.riderProfile', 'pickupArea', 'dropoffArea',
            'statusEvents.actor', 'offers.rider', 'reviews', 'photos',
        ])->loadCount(['offers', 'photos', 'messages']));
    }

    /** Komyuter calls it off: both sides see the reason, and it goes in the audit log. */
    public function cancel(ReviewReasonRequest $request, Errand $errand, Errands $errands): ErrandResource
    {
        $errands->cancelAsPatulod($request->user(), $errand, $request->validated('reason'));

        return $this->show($errand->refresh());
    }

    /** Accounts that cancelled too often lately (config `patulod.cancellations`). */
    public function cancellationReviews(CancellationReviews $reviews): JsonResponse
    {
        return response()->json([
            'review_after' => config('patulod.cancellations.review_after'),
            'window_days' => config('patulod.cancellations.window_days'),
            'accounts' => $reviews->due(),
        ]);
    }
}
