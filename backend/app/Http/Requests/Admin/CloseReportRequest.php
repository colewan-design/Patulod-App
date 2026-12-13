<?php

namespace App\Http\Requests\Admin;

use App\Enums\ReportStatus;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;

/** Closing a report: what came of it, and a note for the other administrators. */
class CloseReportRequest extends FormRequest
{
    public function rules(): array
    {
        return [
            'outcome' => ['required', Rule::in([ReportStatus::Resolved->value, ReportStatus::Dismissed->value])],
            'note' => ['required', 'string', 'min:5', 'max:1000'],
        ];
    }
}
