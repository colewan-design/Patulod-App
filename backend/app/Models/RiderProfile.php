<?php

namespace App\Models;

use App\Enums\RiderStatus;
use App\Enums\VehicleType;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

#[Fillable([
    'status', 'vehicle_type', 'vehicle_model', 'vehicle_color', 'plate_number', 'license_number', 'license_expires_on',
    'owns_motorcycle', 'adult_confirmed_at', 'is_available', 'submitted_at', 'reviewed_at', 'reviewed_by', 'review_note',
])]
class RiderProfile extends Model
{
    protected function casts(): array
    {
        return [
            'status' => RiderStatus::class,
            'vehicle_type' => VehicleType::class,
            'license_expires_on' => 'date',
            'owns_motorcycle' => 'boolean',
            'adult_confirmed_at' => 'datetime',
            'is_available' => 'boolean',
            'submitted_at' => 'datetime',
            'reviewed_at' => 'datetime',
        ];
    }

    /** "Honda Click 125i · Red", "Honda Click 125i", or null before the rider has said. */
    public function motorcycle(): ?string
    {
        $parts = array_filter([$this->vehicle_model, $this->vehicle_color], fn ($part) => filled($part));

        return $parts === [] ? null : implode(' · ', $parts);
    }

    /** @return BelongsTo<User, $this> */
    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    /** @return BelongsTo<User, $this> */
    public function reviewer(): BelongsTo
    {
        return $this->belongsTo(User::class, 'reviewed_by');
    }

    /** @return HasMany<RiderDocument, $this> */
    public function documents(): HasMany
    {
        return $this->hasMany(RiderDocument::class)->orderBy('id');
    }
}
