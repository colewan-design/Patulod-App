<?php

namespace App\Http\Resources\Admin;

use App\Models\Errand;
use App\Models\Report;
use App\Models\User;
use App\Models\UserWarning;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * An account for the administrators: who they are, what they've done here and
 * whether they're suspended. The detail adds their latest errands and reports.
 *
 * @mixin User
 */
class UserResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'name' => $this->name,
            'email' => $this->email,
            'mobile' => $this->mobile,
            'roles' => $this->roleNames(),
            'joined_at' => $this->created_at->toIso8601String(),
            'suspended_at' => $this->suspended_at?->toIso8601String(),
            'suspension_reason' => $this->suspension_reason,
            'rider' => $this->riderProfile === null ? null : [
                'profile_id' => $this->riderProfile->id,
                'status' => $this->riderProfile->status->value,
                'rating' => $this->rider_rating_avg === null ? null : round((float) $this->rider_rating_avg, 1),
                'rating_count' => (int) ($this->rider_rating_count ?? 0),
            ],
            'errands_posted' => (int) $this->errands_count,
            'errands_carried' => (int) $this->ridden_errands_count,
            // What suspending them would call off.
            'errands_unfinished' => (int) $this->unfinished_posted_count + (int) $this->unfinished_carried_count,
            'reports_received' => (int) $this->reports_received_count,
            'reports_open' => (int) $this->open_reports_count,
            // Reports found to be true lately: enough of them, and the account is worth suspending.
            'reports_confirmed' => (int) $this->confirmed_reports_count,
            'review_suggested' => $this->confirmed_reports_count >= config('patulod.reports.review_after'),
            'warnings_count' => (int) $this->warnings_count,
            'warnings' => $this->whenLoaded('warnings', fn () => $this->warnings->map(fn (UserWarning $warning): array => [
                'id' => $warning->id,
                'reason' => $warning->reason,
                'at' => $warning->created_at->toIso8601String(),
            ])->values()),
            'reports_filed' => (int) $this->reports_filed_count,
            'recent_errands' => $this->whenLoaded('recentErrands', fn () => $this->recentErrands->map(fn (Errand $errand): array => [
                'id' => $errand->id,
                'code' => $errand->code,
                'as' => $errand->customer_id === $this->id ? 'customer' : 'rider',
                'category' => $errand->category->value,
                'status' => $errand->status->value,
                'posted_at' => $errand->created_at->toIso8601String(),
            ])->values()),
            'reports' => $this->whenLoaded('reportsReceived', fn () => $this->reportsReceived->map(fn (Report $report): array => [
                'id' => $report->id,
                'status' => $report->status->value,
                'reason' => $report->reason->value,
                'code' => $report->errand->code,
                'filed_at' => $report->created_at->toIso8601String(),
            ])->values()),
        ];
    }
}
