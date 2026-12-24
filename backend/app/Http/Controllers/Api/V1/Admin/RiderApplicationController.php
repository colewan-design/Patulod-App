<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Enums\RiderStatus;
use App\Http\Controllers\Controller;
use App\Http\Requests\Admin\ApproveRiderRequest;
use App\Http\Requests\Admin\ReviewReasonRequest;
use App\Http\Resources\Admin\RiderApplicationResource;
use App\Models\RiderProfile;
use App\Services\RiderApplications;
use App\Services\RiderLicenses;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Validation\Rule;

/** Review, approve, reject, suspend or reinstate riders (plan §5.3). */
class RiderApplicationController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        $data = $request->validate([
            'status' => ['sometimes', Rule::enum(RiderStatus::class)],
            'search' => ['sometimes', 'nullable', 'string', 'max:100'],
            'renewals' => ['sometimes', 'boolean'],
        ]);
        // Renewed licenses to check: only approved riders send them.
        $renewals = $request->boolean('renewals');
        $status = $renewals ? RiderStatus::Approved : RiderStatus::from($data['status'] ?? RiderStatus::Pending->value);

        $query = RiderProfile::with('user')->where('status', $status->value)
            ->when($renewals, fn ($q) => $q->whereNotNull('renewal_submitted_at')->orderBy('renewal_submitted_at'));
        if (filled($data['search'] ?? null)) {
            $term = '%'.mb_strtolower($data['search']).'%';
            $query->where(fn ($q) => $q
                ->whereRaw('lower(plate_number) like ?', [$term])
                ->orWhereHas('user', fn ($u) => $u->whereRaw('lower(name) like ?', [$term])->orWhereRaw('lower(email) like ?', [$term])));
        }

        // Oldest first while waiting, so nobody is left at the bottom of the pile.
        $query->orderBy('submitted_at', $status === RiderStatus::Pending ? 'asc' : 'desc');

        return RiderApplicationResource::collection($query->paginate(20)->withQueryString());
    }

    public function show(RiderProfile $riderProfile): RiderApplicationResource
    {
        return new RiderApplicationResource($riderProfile->load('user', 'documents', 'reviewer'));
    }

    public function approve(ApproveRiderRequest $request, RiderProfile $riderProfile, RiderApplications $applications): RiderApplicationResource
    {
        return new RiderApplicationResource($applications->approve($riderProfile, $request->user(), $request->needed()));
    }

    public function reject(ReviewReasonRequest $request, RiderProfile $riderProfile, RiderApplications $applications): RiderApplicationResource
    {
        return new RiderApplicationResource($applications->reject($riderProfile, $request->user(), $request->validated('reason')));
    }

    public function suspend(ReviewReasonRequest $request, RiderProfile $riderProfile, RiderApplications $applications): RiderApplicationResource
    {
        return new RiderApplicationResource($applications->suspend($riderProfile, $request->user(), $request->validated('reason')));
    }

    public function approveRenewal(Request $request, RiderProfile $riderProfile, RiderLicenses $licenses): RiderApplicationResource
    {
        $data = $request->validate(['document' => ['required', 'integer']]);

        return new RiderApplicationResource($licenses->approve($riderProfile, $request->user(), (int) $data['document']));
    }

    public function rejectRenewal(ReviewReasonRequest $request, RiderProfile $riderProfile, RiderLicenses $licenses): RiderApplicationResource
    {
        $data = $request->validate(['document' => ['required', 'integer']]);

        return new RiderApplicationResource($licenses->reject($riderProfile, $request->user(), (int) $data['document'], $request->validated('reason')));
    }

    public function reinstate(Request $request, RiderProfile $riderProfile, RiderApplications $applications): RiderApplicationResource
    {
        return new RiderApplicationResource($applications->reinstate($riderProfile, $request->user()));
    }
}
