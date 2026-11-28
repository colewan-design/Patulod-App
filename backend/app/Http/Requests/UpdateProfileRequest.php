<?php

namespace App\Http\Requests;

use App\Models\User;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;

/** Name, Philippine mobile number and, the first time, consent to the terms and privacy notice. */
class UpdateProfileRequest extends FormRequest
{
    protected function prepareForValidation(): void
    {
        if (is_string($this->mobile)) {
            $this->merge(['mobile' => self::normalizeMobile($this->mobile)]);
        }
    }

    public function rules(): array
    {
        return [
            'name' => ['required', 'string', 'min:2', 'max:100'],
            'mobile' => ['required', 'string', 'regex:/^\+639\d{9}$/'],
            // Asked once. `accepted` runs even on a missing field, so after that it is excluded outright.
            'consent' => [Rule::excludeIf(fn () => $this->user()->terms_accepted_at !== null), 'required', 'accepted'],
            'contact_preference' => ['sometimes', Rule::in(User::CONTACT_PREFERENCES)],
        ];
    }

    public function messages(): array
    {
        return [
            'mobile.regex' => 'Enter a Philippine mobile number, like 0917 123 4567.',
            'consent.required' => 'Agree to the terms and privacy notice to continue.',
            'consent.accepted' => 'Agree to the terms and privacy notice to continue.',
        ];
    }

    /** "0917 123 4567", "639171234567" and "+63 917-123-4567" all become "+639171234567". */
    public static function normalizeMobile(string $mobile): string
    {
        $digits = preg_replace('/\D/', '', $mobile);

        return match (true) {
            str_starts_with($digits, '09') && strlen($digits) === 11 => '+63'.substr($digits, 1),
            str_starts_with($digits, '639') && strlen($digits) === 12 => '+'.$digits,
            default => $mobile,
        };
    }
}
