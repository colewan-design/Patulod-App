<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class VerifyEmailCodeRequest extends FormRequest
{
    public function rules(): array
    {
        return [
            'email' => ['required', 'string', 'email:rfc', 'max:254'],
            'code' => ['required', 'string', 'digits:6'],
            // Names the token, so a user can tell their phones apart later.
            'device_name' => ['required', 'string', 'max:100'],
        ];
    }
}
