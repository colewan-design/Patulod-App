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
            // From customers' reviews; no average at all until there is one.
            'rating_average' => $this->rider_rating_avg === null ? null : round((float) $this->rider_rating_avg, 1),
            'rating_count' => (int) ($this->rider_rating_count ?? 0),
            'vehicle' => $vehicle !== null && $this->withContact ? "{$vehicle} · {$profile->plate_number}" : $vehicle,
            'avatar_url' => $this->avatarUrl(),
            'prefers_messages' => $this->withContact ? $this->prefersMessages() : null,
        ];
    }
}
