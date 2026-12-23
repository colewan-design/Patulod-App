<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Enums\ReportReason;
use App\Enums\ReportStatus;
use App\Http\Controllers\Controller;
use App\Http\Requests\Admin\CloseReportRequest;
use App\Http\Resources\Admin\ReportResource;
use App\Models\AdminAuditLog;
use App\Models\Message;
use App\Models\Report;
use App\Services\Reports;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Validation\Rule;

/**
 * Reports and disputes (plan §5.3): read one, look at the conversation it is
 * about, act from the errand's or the person's page, and close it.
 */
class ReportController extends Controller
{
    /** Open ones: safety and harassment first, then oldest first, so nobody waits behind newer reports. Closed ones latest first. */
    public function index(Request $request): AnonymousResourceCollection
    {
        $data = $request->validate([
            'status' => ['sometimes', 'nullable', Rule::enum(ReportStatus::class)],
            'reason' => ['sometimes', 'nullable', Rule::enum(ReportReason::class)],
        ]);

        $query = Report::with(['errand', 'reporter', 'reported'])
            ->when(filled($data['status'] ?? null), fn ($q) => $q->where('status', $data['status']))
            ->when(filled($data['reason'] ?? null), fn ($q) => $q->where('reason', $data['reason']));
        if (($data['status'] ?? null) === ReportStatus::Open->value) {
            $urgent = array_column(ReportReason::urgent(), 'value');
            $marks = implode(', ', array_fill(0, count($urgent), '?'));
            $query->orderByRaw("case when reason in ({$marks}) then 0 else 1 end", $urgent)->oldest('id');
        } else {
            $query->latest('id');
        }

        return ReportResource::collection($query->paginate(20)->withQueryString());
    }

    public function show(Report $report): ReportResource
    {
        $report->load(['errand' => fn ($errand) => $errand->withCount('messages'), 'reporter', 'reported' => fn ($reported) => $reported->withCount(['confirmedReports', 'warnings']), 'closer']);
        $report->setRelation('earlier', Report::where('reported_id', $report->reported_id)
            ->whereKeyNot($report->id)
            ->with('errand:id,code')
            ->latest('id')
            ->limit(10)
            ->get());

        return new ReportResource($report);
    }

    /**
     * The conversation on the reported errand. It is private otherwise, so
     * it opens only from a report, and every look is written to the audit log.
     */
    public function messages(Request $request, Report $report): JsonResponse
    {
        $errand = $report->errand;
        AdminAuditLog::record($request->user(), 'report.conversation_viewed', $report, null, ['errand' => $errand->code]);

        return response()->json($errand->messages()->with('sender')->latest('id')->limit(500)->get()->reverse()->values()
            ->map(fn (Message $message): array => [
                'id' => $message->id,
                'by' => $message->sender_id === $errand->customer_id ? 'customer' : 'rider',
                'name' => $message->sender?->name,
                'body' => $message->body,
                'sent_at' => $message->created_at->toIso8601String(),
            ]));
    }

    public function close(CloseReportRequest $request, Report $report, Reports $reports): ReportResource
    {
        $reports->close($request->user(), $report, ReportStatus::from($request->validated('outcome')), $request->validated('note'));

        return $this->show($report->refresh());
    }
}
