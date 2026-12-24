<?php

namespace App\Http\Resources\Admin;

use App\Models\RiderDocument;
use App\Models\RiderProfile;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\Facades\URL;

/**
 * A rider application for review. Each photo comes as a relative URL that is
 * signed and expires in ten minutes; opening one is written to the audit log.
 *
 * @mixin RiderProfile
 */
class RiderApplicationResource extends JsonResource
{
    public const DOCUMENT_LINK_MINUTES = 10;

    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'status' => $this->status->value,
            'vehicle_type' => $this->vehicle_type->value,
            'vehicle_model' => $this->vehicle_model,
            'vehicle_color' => $this->vehicle_color,
            'vehicle_year' => $this->vehicle_year,
            'plate_number' => $this->plate_number,
            'license_number' => $this->license_number,
            'license_expires_on' => $this->license_expires_on->toDateString(),
            'license_expired' => $this->licenseExpired(),
            // A renewed license to check; its photo is the license_renewal document.
            'renewal' => $this->renewal_submitted_at === null ? null : [
                'license_expires_on' => $this->renewal_expires_on->toDateString(),
                'submitted_at' => $this->renewal_submitted_at->toIso8601String(),
            ],
            'owns_motorcycle' => $this->owns_motorcycle,
            'adult_confirmed_at' => $this->adult_confirmed_at?->toIso8601String(),
            'is_available' => $this->is_available,
            'submitted_at' => $this->submitted_at->toIso8601String(),
            'reviewed_at' => $this->reviewed_at?->toIso8601String(),
            'review_note' => $this->review_note,
            'applicant' => [
                'id' => $this->user->id,
                'name' => $this->user->name,
                'email' => $this->user->email,
                'mobile' => $this->user->mobile,
            ],
            'reviewer' => $this->whenLoaded('reviewer', fn () => $this->reviewer?->only(['id', 'name', 'email'])),
            'documents' => $this->whenLoaded('documents', fn () => $this->documents->map(fn (RiderDocument $d) => [
                'id' => $d->id,
                'type' => $d->type->value,
                'label' => $d->type->label(),
                'url' => URL::temporarySignedRoute(
                    'admin.rider-documents.show',
                    now()->addMinutes(self::DOCUMENT_LINK_MINUTES),
                    ['riderDocument' => $d->id],
                    absolute: false,
                ),
            ])->values()),
        ];
    }
}
