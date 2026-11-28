<?php

namespace App\Http\Resources;

use App\Models\SavedPlace;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * A saved place, with the fields a stop needs so the post form fills in one
 * tap. Load it with its serviceArea.
 *
 * @mixin SavedPlace
 */
class SavedPlaceResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'name' => $this->name,
            'label' => $this->label,
            'address' => $this->address,
            'landmark' => $this->landmark,
            'locality' => $this->locality,
            'service_area_id' => $this->service_area_id,
            'area' => collect([$this->locality, $this->serviceArea?->name])->filter()->join(', '),
            'latitude' => $this->latitude,
            'longitude' => $this->longitude,
        ];
    }
}
