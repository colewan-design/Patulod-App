<?php

namespace App\Http\Requests;

use App\Enums\ReportReason;
use Illuminate\Auth\Access\Response;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Support\Facades\Gate;
use Illuminate\Validation\Rule;

/**
 * A report about the other side of an errand: a reason from the list for this
 * side, what happened (required for "something else"), and whether to block
 * the person too. A customer still comparing offers names the one they mean.
 */
class ReportErrandRequest extends FormRequest
{
    /** Before the rules run, so a stranger learns nothing from them: see ErrandPolicy::report. */
    public function authorize(): Response
    {
        return Gate::inspect('report', $this->route('errand'));
    }

    public function rules(): array
    {
        $errand = $this->route('errand');
        $role = $errand->customer_id === $this->user()->id ? 'customer' : 'rider';

        return [
            'reason' => ['required', 'string', Rule::in(ReportReason::valuesFor($role))],
            'details' => ['nullable', 'required_if:reason,other', 'string', 'max:1000'],
            'block' => ['sometimes', 'boolean'],
            'offer_id' => ['sometimes', 'nullable', 'integer'],
        ];
    }

    public function messages(): array
    {
        return [
            'reason.required' => 'Choose what went wrong.',
            'reason.in' => 'Choose what went wrong.',
            'details.required_if' => 'Tell us what happened.',
            'details.max' => 'Keep it under 1,000 characters.',
        ];
    }
}
