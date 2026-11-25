<?php

namespace App\Http\Requests;

use App\Enums\RiderDocumentType;
use App\Enums\VehicleType;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Http\UploadedFile;
use Illuminate\Validation\Rule;

/** License, vehicle and the three photos: license, OR/CR and a selfie. */
class SubmitRiderApplicationRequest extends FormRequest
{
    protected function prepareForValidation(): void
    {
        $this->merge([
            'plate_number' => is_string($this->plate_number) ? strtoupper(trim($this->plate_number)) : $this->plate_number,
            'license_number' => is_string($this->license_number) ? strtoupper(trim($this->license_number)) : $this->license_number,
        ]);
    }

    public function rules(): array
    {
        $photo = ['required', 'file', 'image', 'mimes:jpg,jpeg,png,webp', 'max:8192'];

        return [
            'vehicle_type' => ['required', Rule::enum(VehicleType::class)],
            'plate_number' => ['required', 'string', 'max:16', 'regex:/^[A-Z0-9][A-Z0-9 -]*$/'],
            'license_number' => ['required', 'string', 'max:32', 'regex:/^[A-Z0-9][A-Z0-9-]*$/'],
            'license_expires_on' => ['required', 'date_format:Y-m-d', 'after:today'],
            ...collect(RiderDocumentType::cases())->mapWithKeys(fn ($t) => [$t->value => $photo])->all(),
        ];
    }

    public function messages(): array
    {
        return [
            'license_expires_on.after' => 'Your license has expired. Renew it before applying.',
            'plate_number.regex' => 'Use letters, numbers and spaces, like ABC 1234.',
            'license_number.regex' => 'Use letters, numbers and dashes, like N01-23-456789.',
        ];
    }

    /** @return array{vehicle_type: string, plate_number: string, license_number: string, license_expires_on: string} */
    public function details(): array
    {
        return $this->safe()->only(['vehicle_type', 'plate_number', 'license_number', 'license_expires_on']);
    }

    /** @return array<string, UploadedFile> */
    public function photos(): array
    {
        return collect(RiderDocumentType::cases())->mapWithKeys(fn ($t) => [$t->value => $this->file($t->value)])->all();
    }
}
