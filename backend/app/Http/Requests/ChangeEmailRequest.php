<?php

namespace App\Http\Requests;

class ChangeEmailRequest extends RequestEmailCodeRequest
{
    public function rules(): array
    {
        return [
            ...parent::rules(),
            'code' => ['required', 'string', 'digits:6'],
        ];
    }
}
