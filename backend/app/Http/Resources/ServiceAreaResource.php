<?php

namespace App\Http\Resources;

use App\Models\ServiceArea;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/** @mixin ServiceArea */
class ServiceAreaResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'name' => $this->name,
            'slug' => $this->slug,
            'enabled' => $this->enabled,
            'boundary' => $this->boundary,
            'updated_at' => $this->updated_at?->toIso8601String(),
        ];
    }
}
