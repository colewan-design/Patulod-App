<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Enums\RiderStatus;
use App\Http\Controllers\Controller;
use App\Http\Resources\Admin\AuditLogResource;
use App\Models\AdminAuditLog;
use App\Models\RiderProfile;
use App\Models\ServiceArea;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

/** The dashboard numbers and the audit trail. Counts only: no personal data leaves here. */
class OverviewController extends Controller
{
    public function dashboard(): JsonResponse
    {
        $riders = RiderProfile::selectRaw('status, count(*) as total')->groupBy('status')->pluck('total', 'status');

        return response()->json([
            'users' => User::count(),
            'new_users_7d' => User::where('created_at', '>=', now()->subDays(7))->count(),
            'riders' => collect(RiderStatus::cases())->mapWithKeys(fn ($s) => [$s->value => (int) ($riders[$s->value] ?? 0)]),
            'service_areas_enabled' => ServiceArea::where('enabled', true)->count(),
        ]);
    }

    public function auditLogs(Request $request): AnonymousResourceCollection
    {
        return AuditLogResource::collection(AdminAuditLog::with('admin')->latest('id')->paginate(30));
    }
}
