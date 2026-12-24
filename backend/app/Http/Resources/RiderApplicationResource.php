<?php

namespace App\Http\Resources;

use App\Models\RiderDocument;
use App\Models\RiderProfile;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * A rider's own application, as their app shows it. The photos are listed, never returned.
 *
 * @mixin RiderProfile
 */
class RiderApplicationResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'status' => $this->status->value,
            'vehicle_type' => $this->vehicle_type->value,
            'vehicle_model' => $this->vehicle_model,
            'vehicle_color' => $this->vehicle_color,
            'vehicle_year' => $this->vehicle_year,
            'plate_number' => $this->plate_number,
            'license_number' => $this->license_number,
            'license_expires_on' => $this->license_expires_on->toDateString(),
            'owns_motorcycle' => $this->owns_motorcycle,
            'is_available' => $this->is_available,
            'submitted_at' => $this->submitted_at->toIso8601String(),
            'reviewed_at' => $this->reviewed_at?->toIso8601String(),
            'review_note' => $this->review_note,
            'documents' => $this->documents->map(fn (RiderDocument $d) => $d->type->value)->values(),
        ];
    }
}
