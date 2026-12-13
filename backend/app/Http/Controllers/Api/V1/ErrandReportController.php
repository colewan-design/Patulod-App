<?php

namespace App\Http\Controllers\Api\V1;

use App\Enums\ReportReason;
use App\Http\Controllers\Controller;
use App\Http\Requests\ReportErrandRequest;
use App\Models\Errand;
use App\Services\Blocks;
use App\Services\Reports;
use Illuminate\Http\JsonResponse;

/**
 * Reporting the other side of an errand (plan §5.1, §5.2, §9): the customer
 * about a rider, or a rider about the customer or an errand that isn't
 * allowed. The reported person isn't told.
 */
class ErrandReportController extends Controller
{
    public function store(ReportErrandRequest $request, Errand $errand, Reports $reports, Blocks $blocks): JsonResponse
    {
        $reporter = $request->user();
        $reported = $errand->otherSideFor($reporter, $request->validated('offer_id'));
        abort_if($reported === null, 422, "There's nobody on this errand to report yet.");

        $report = $reports->file($reporter, $errand, $reported, ReportReason::from($request->validated('reason')), $request->validated('details'));
        if ($request->boolean('block')) {
            $blocks->block($reporter, $reported, $errand);
        }

        return response()->json(['id' => $report->id, 'status' => $report->status->value, 'blocked' => $request->boolean('block')], 201);
    }
}
