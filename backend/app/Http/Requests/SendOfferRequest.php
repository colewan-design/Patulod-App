<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

/**
 * A rider's quote (plan §5.2): their own fee in centavos, how many minutes,
 * and an optional note. The price is the rider's to set (plan §1).
 */
class SendOfferRequest extends FormRequest
{
    public function rules(): array
    {
        return [
            'fee' => ['required', 'integer', 'min:100', 'max:1000000'],
            'minutes' => ['required', 'integer', 'min:5', 'max:480'],
            'note' => ['nullable', 'string', 'max:200'],
        ];
    }

    public function messages(): array
    {
        return [
            'fee.min' => 'Quote at least ₱1.',
            'fee.max' => 'Quote at most ₱10,000.',
        ];
    }
}
