<?php

namespace App\Http\Resources;

use App\Enums\RiderStatus;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * A rider as a customer sees them: first name, approval, track record and
 * motorcycle. The plate is added where the customer is choosing between
 * offers or riding with them (withPlate()), so they know which bike to look
 * for; the mobile number only for the customer whose errand the rider
 * carries (withContact(), which includes the plate). Load the user
 * withRiderRecord().
 *
 * @mixin User
 */
class RiderSummaryResource extends JsonResource
{
    private bool $withPlate = false;

    private bool $withContact = false;

    public function withPlate(bool $withPlate = true): static
    {
        $this->withPlate = $withPlate;

        return $this;
    }

    public function withContact(bool $withContact = true): static
    {
        $this->withContact = $withContact;

        return $this;
    }

    public function toArray(Request $request): array
    {
        $profile = $this->riderProfile;
        $kind = $profile === null ? null : ucfirst($profile->vehicle_type->value);
        $plate = $this->withPlate || $this->withContact ? $profile?->plate_number : null;

        return [
            'id' => $this->id,
            'name' => $this->firstName(),
            'mobile' => $this->withContact ? $this->mobile : null,
            'verified' => $profile?->status === RiderStatus::Approved,
            'completed_errands' => (int) ($this->completed_errands_count ?? 0),
            // From customers' reviews; no average at all until there is one.
            'rating_average' => $this->rider_rating_avg === null ? null : round((float) $this->rider_rating_avg, 1),
            'rating_count' => (int) ($this->rider_rating_count ?? 0),
            // "Motorcycle · NBC 1234" where the plate may be shown; apps before the fields below read it from here.
            'vehicle' => $kind !== null && $plate !== null ? "{$kind} · {$plate}" : $kind,
            'vehicle_model' => $profile?->vehicle_model,
            'vehicle_color' => $profile?->vehicle_color,
            'plate_number' => $plate,
            'avatar_url' => $this->avatarUrl(),
            'prefers_messages' => $this->withContact ? $this->prefersMessages() : null,
        ];
    }
}
