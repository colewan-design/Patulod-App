<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Enums\ErrandStatus;
use App\Enums\ReportReason;
use App\Enums\ReportStatus;
use App\Enums\RiderStatus;
use App\Http\Controllers\Controller;
use App\Http\Resources\Admin\AuditLogResource;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\Report;
use App\Models\RiderProfile;
use App\Models\ServiceArea;
use App\Models\User;
use App\Services\CancellationReviews;
use App\Services\Errands;
use App\Services\OutsideAreas;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

/** The dashboard numbers and the audit trail. Counts only: no personal data leaves here. */
class OverviewController extends Controller
{
    public function dashboard(Errands $errands, CancellationReviews $cancellations): JsonResponse
    {
        $errands->expireDue();
        // App store reviewers' accounts and their made-up errands aren't business.
        $riderProfiles = fn () => RiderProfile::whereHas('user', fn ($user) => $user->where('is_review', false));
        $people = fn () => User::where('is_review', false);
        $posted = fn () => Errand::whereHas('customer', fn ($customer) => $customer->where('is_review', false));
        $riders = $riderProfiles()->selectRaw('status, count(*) as total')->groupBy('status')->pluck('total', 'status');
        $weekAgo = now()->subDays(7);

        return response()->json([
            'users' => $people()->count(),
            'new_users_7d' => $people()->where('created_at', '>=', $weekAgo)->count(),
            'riders' => collect(RiderStatus::cases())->mapWithKeys(fn ($s) => [$s->value => (int) ($riders[$s->value] ?? 0)]),
            'license_renewals' => $riderProfiles()->where('status', RiderStatus::Approved->value)->whereNotNull('renewal_submitted_at')->count(),
            'service_areas_enabled' => ServiceArea::where('enabled', true)->count(),
            'errands' => [
                'open' => $posted()->where('status', ErrandStatus::Open->value)->count(),
                'in_progress' => $posted()->whereIn('status', ErrandStatus::inProgress())->count(),
                'posted_7d' => $posted()->where('created_at', '>=', $weekAgo)->count(),
                'completed_7d' => $posted()->where('status', ErrandStatus::Completed->value)->where('completed_at', '>=', $weekAgo)->count(),
                'cancelled_7d' => $posted()->where('status', ErrandStatus::Cancelled->value)->where('cancelled_at', '>=', $weekAgo)->count(),
                'expired_7d' => $posted()->where('status', ErrandStatus::Expired->value)->where('expires_at', '>=', $weekAgo)->count(),
            ],
            'cancellation_reviews' => $cancellations->due()->count(),
            'reports' => [
                'open' => Report::where('status', ReportStatus::Open->value)->count(),
                'urgent' => Report::where('status', ReportStatus::Open->value)->whereIn('reason', ReportReason::urgent())->count(),
                'filed_7d' => Report::where('created_at', '>=', $weekAgo)->count(),
            ],
            'suspended_users' => User::whereNotNull('suspended_at')->count(),
        ]);
    }

    /** Requests from towns Komyuter doesn't serve, by month. */
    public function outsideAreas(OutsideAreas $outside): JsonResponse
    {
        return response()->json($outside->recent());
    }

    public function auditLogs(Request $request): AnonymousResourceCollection
    {
        return AuditLogResource::collection(AdminAuditLog::with('admin')->latest('id')->paginate(30));
    }
}
