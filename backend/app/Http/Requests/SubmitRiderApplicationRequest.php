<?php

namespace App\Http\Requests;

use App\Enums\RiderDocumentType;
use App\Enums\VehicleType;
use App\Models\RiderProfile;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Http\UploadedFile;
use Illuminate\Validation\Rule;

/**
 * License, vehicle and the photos: license, OR/CR, a selfie and, when the
 * motorcycle is someone else's, their signed authorization.
 */
class SubmitRiderApplicationRequest extends FormRequest
{
    protected function prepareForValidation(): void
    {
        $this->merge([
            'vehicle_model' => is_string($this->vehicle_model) ? trim($this->vehicle_model) : $this->vehicle_model,
            'vehicle_color' => is_string($this->vehicle_color) ? trim($this->vehicle_color) : $this->vehicle_color,
            'plate_number' => is_string($this->plate_number) ? strtoupper(trim($this->plate_number)) : $this->plate_number,
            'license_number' => is_string($this->license_number) ? strtoupper(trim($this->license_number)) : $this->license_number,
        ]);
    }

    public function rules(): array
    {
        $photo = ['required', 'file', 'image', 'mimes:jpg,jpeg,png,webp', 'max:8192'];

        return [
            'vehicle_type' => ['required', Rule::enum(VehicleType::class)],
            'vehicle_model' => ['required', 'string', 'max:60'],
            'vehicle_color' => ['required', 'string', 'max:30'],
            // Apps from before it was asked don't send it.
            'vehicle_year' => RiderProfile::yearRules(),
            'plate_number' => ['required', 'string', 'max:16', 'regex:/^[A-Z0-9][A-Z0-9 -]*$/'],
            'license_number' => ['required', 'string', 'max:32', 'regex:/^[A-Z0-9][A-Z0-9-]*$/'],
            'license_expires_on' => ['required', 'date_format:Y-m-d', 'after:today'],
            'is_adult' => ['required', 'accepted'],
            'owns_motorcycle' => ['required', 'boolean'],
            ...collect(RiderDocumentType::forApplication())->mapWithKeys(fn ($t) => [$t->value => $photo])->all(),
            RiderDocumentType::OwnerAuthorization->value => [
                Rule::requiredIf(fn (): bool => ! $this->boolean('owns_motorcycle')), 'nullable', ...array_slice($photo, 1),
            ],
        ];
    }

    public function messages(): array
    {
        return [
            'license_expires_on.after' => 'Your license has expired. Renew it before applying.',
            ...RiderProfile::YEAR_MESSAGES,
            'is_adult.required' => 'Riders have to be 18 or older.',
            'is_adult.accepted' => 'Riders have to be 18 or older.',
            'owner_authorization.required' => "Add a photo of the owner's signed authorization.",
            'plate_number.regex' => 'Use letters, numbers and spaces, like ABC 1234.',
            'license_number.regex' => 'Use letters, numbers and dashes, like N01-23-456789.',
        ];
    }

    /** @return array{vehicle_type: string, vehicle_model: string, vehicle_color: string, vehicle_year: int|null, plate_number: string, license_number: string, license_expires_on: string, owns_motorcycle: bool} */
    public function details(): array
    {
        return [
            ...$this->safe()->only(['vehicle_type', 'vehicle_model', 'vehicle_color', 'plate_number', 'license_number', 'license_expires_on']),
            'vehicle_year' => $this->validated('vehicle_year'),
            'owns_motorcycle' => $this->boolean('owns_motorcycle'),
        ];
    }

    /** @return array<string, UploadedFile> */
    public function photos(): array
    {
        return collect(RiderDocumentType::forApplication())
            // An owner's own motorcycle needs nobody's authorization, so one sent anyway isn't kept.
            ->reject(fn ($t) => $t === RiderDocumentType::OwnerAuthorization && $this->boolean('owns_motorcycle'))
            ->mapWithKeys(fn ($t) => [$t->value => $this->file($t->value)])
            ->all();
    }
}
