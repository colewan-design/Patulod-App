<?php

namespace App\Services;

use App\Enums\ReportReason;
use App\Enums\ReportStatus;
use App\Exceptions\ErrandConflict;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\Report;
use App\Models\User;
use App\Notifications\PushNotice;
use Illuminate\Support\Facades\DB;

/**
 * Reports about the other side of an errand (plan §5.1, §5.3, §9). Filing one
 * changes nothing by itself: the errand goes on, and the reported person isn't
 * told. An administrator reads it, acts where needed (call the errand off,
 * suspend the account) and closes it, and the reporter hears that it was
 * looked at.
 */
class Reports
{
    public function file(User $reporter, Errand $errand, User $reported, ReportReason $reason, ?string $details): Report
    {
        return DB::transaction(function () use ($reporter, $errand, $reported, $reason, $details): Report {
            // Locked so a double tap files one report, not two.
            Errand::whereKey($errand->id)->lockForUpdate()->first();
            $waiting = Report::where('errand_id', $errand->id)
                ->where('reporter_id', $reporter->id)
                ->where('reported_id', $reported->id)
                ->where('status', ReportStatus::Open->value)
                ->exists();
            if ($waiting) {
                throw new ErrandConflict("You already reported this. We're looking into it.");
            }

            return Report::create([
                'errand_id' => $errand->id,
                'reporter_id' => $reporter->id,
                'reported_id' => $reported->id,
                'reporter_role' => $errand->customer_id === $reporter->id ? 'customer' : 'rider',
                'reason' => $reason,
                'details' => filled($details) ? $details : null,
                'status' => ReportStatus::Open,
            ]);
        });
    }

    /** Closes a report as resolved or dismissed. The note stays with the administrators. */
    public function close(User $admin, Report $report, ReportStatus $outcome, string $note): Report
    {
        if (in_array($admin->id, [$report->reporter_id, $report->reported_id], true)) {
            throw new ErrandConflict('Another administrator has to close a report that involves you.');
        }

        return DB::transaction(function () use ($admin, $report, $outcome, $note): Report {
            $updated = Report::whereKey($report->id)
                ->where('status', ReportStatus::Open->value)
                ->update([
                    'status' => $outcome->value,
                    'note' => $note,
                    'closed_by' => $admin->id,
                    'closed_at' => now(),
                    'updated_at' => now(),
                ]);
            if ($updated === 0) {
                throw new ErrandConflict('This report was already closed.');
            }

            AdminAuditLog::record($admin, "report.{$outcome->value}", $report, $note);
            $errand = $report->errand;
            DB::afterCommit(fn () => $report->reporter->notify(new PushNotice(
                $report->reporter_role,
                "We looked into your report on {$errand->code}",
                $outcome === ReportStatus::Resolved
                    ? 'Thank you for telling us. We acted on it.'
                    : "Thank you for telling us. We didn't find a reason to act, but we keep it on record.",
                data: ['errand_id' => (string) $errand->id, 'code' => (string) $errand->code],
            )));

            return $report->refresh();
        });
    }
}
