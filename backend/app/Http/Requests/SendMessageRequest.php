<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

/** One message to the other side of an errand: plain text, trimmed, up to 1,000 characters. */
class SendMessageRequest extends FormRequest
{
    public function rules(): array
    {
        return [
            'body' => ['required', 'string', 'max:1000'],
        ];
    }

    public function messages(): array
    {
        return [
            'body.required' => 'Write a message first.',
            'body.max' => 'Keep it under 1,000 characters.',
        ];
    }
}
