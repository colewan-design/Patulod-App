<?php

namespace App\Http\Resources;

use App\Enums\RiderStatus;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * A rider as a customer sees them: first name, approval, track record and
 * vehicle. The mobile number and plate are added only for the customer whose
 * errand the rider carries (withContact()). Load the user withRiderRecord().
 *
 * @mixin User
 */
class RiderSummaryResource extends JsonResource
{
    private bool $withContact = false;

    public function withContact(bool $withContact = true): static
    {
        $this->withContact = $withContact;

        return $this;
    }

    public function toArray(Request $request): array
    {
        $profile = $this->riderProfile;
        $vehicle = $profile === null ? null : ucfirst($profile->vehicle_type->value);

        return [
            'id' => $this->id,
            'name' => $this->firstName(),
            'mobile' => $this->withContact ? $this->mobile : null,
            'verified' => $profile?->status === RiderStatus::Approved,
            'completed_errands' => (int) ($this->completed_errands_count ?? 0),
            // Ratings arrive in Phase 3; until then nobody shows a misleading score.
            'rating_average' => null,
            'rating_count' => 0,
            'vehicle' => $vehicle !== null && $this->withContact ? "{$vehicle} · {$profile->plate_number}" : $vehicle,
        ];
    }
}
