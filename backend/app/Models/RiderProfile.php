<?php

namespace App\Models;

use App\Enums\RiderStatus;
use App\Enums\VehicleType;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

#[Fillable([
    'status', 'vehicle_type', 'plate_number', 'license_number', 'license_expires_on',
    'is_available', 'submitted_at', 'reviewed_at', 'reviewed_by', 'review_note',
])]
class RiderProfile extends Model
{
    protected function casts(): array
    {
        return [
            'status' => RiderStatus::class,
            'vehicle_type' => VehicleType::class,
            'license_expires_on' => 'date',
            'is_available' => 'boolean',
            'submitted_at' => 'datetime',
            'reviewed_at' => 'datetime',
        ];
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
        return $this->hasMany(RiderDocument::class);
    }
}
