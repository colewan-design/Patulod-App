<?php

namespace App\Http\Requests\Admin;

use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Validator;

/**
 * Approving a rider means having checked their papers. The portal asks for
 * each check, and the audit log keeps the list.
 */
class ApproveRiderRequest extends FormRequest
{
    public const CHECKS = ['age', 'licence', 'expiry', 'orcr'];

    public const OWNER_CHECK = 'owner_authorization';

    public function rules(): array
    {
        return ['checks' => ['required', 'array'], 'checks.*' => ['string', 'max:40']];
    }

    public function after(): array
    {
        return [
            function (Validator $validator): void {
                if ($validator->errors()->isEmpty() && array_diff($this->needed(), $this->input('checks')) !== []) {
                    $validator->errors()->add('checks', 'Go through every check before approving.');
                }
            },
        ];
    }

    /** @return list<string> */
    public function needed(): array
    {
        return $this->route('riderProfile')->owns_motorcycle === false
            ? [...self::CHECKS, self::OWNER_CHECK]
            : self::CHECKS;
    }
}
