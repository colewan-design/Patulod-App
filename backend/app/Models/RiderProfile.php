<?php

namespace App\Models;

use App\Enums\RiderStatus;
use App\Enums\VehicleType;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Support\Carbon;

#[Fillable([
    'status', 'vehicle_type', 'vehicle_model', 'vehicle_color', 'vehicle_year', 'plate_number', 'license_number', 'license_expires_on',
    'owns_motorcycle', 'adult_confirmed_at', 'is_available', 'submitted_at', 'reviewed_at', 'reviewed_by', 'review_note',
    'license_reminded_at', 'license_stopped_at', 'renewal_expires_on', 'renewal_submitted_at', 'renewal_note',
])]
class RiderProfile extends Model
{
    /** What a profile holds when no renewed license is waiting. */
    public const NO_RENEWAL = ['renewal_expires_on' => null, 'renewal_submitted_at' => null, 'renewal_note' => null];

    public const YEAR_MESSAGES = [
        'vehicle_year.integer' => 'Use the four-digit model year, like 2024.',
        'vehicle_year.between' => 'Check the model year.',
    ];

    protected function casts(): array
    {
        return [
            'status' => RiderStatus::class,
            'vehicle_type' => VehicleType::class,
            'license_expires_on' => 'date',
            'vehicle_year' => 'integer',
            'license_reminded_at' => 'datetime',
            'license_stopped_at' => 'datetime',
            'renewal_expires_on' => 'date',
            'renewal_submitted_at' => 'datetime',
            'owns_motorcycle' => 'boolean',
            'adult_confirmed_at' => 'datetime',
            'is_available' => 'boolean',
            'submitted_at' => 'datetime',
            'reviewed_at' => 'datetime',
        ];
    }

    /** @return list<string> next year's models are on sale this year */
    public static function yearRules(): array
    {
        return ['sometimes', 'nullable', 'integer', 'between:1980,'.(now()->year + 1)];
    }

    /** Today where the riders are: a license is good through the date printed on it. */
    public static function licenseToday(): Carbon
    {
        return Carbon::now('Asia/Manila')->startOfDay();
    }

    public function licenseExpired(): bool
    {
        return $this->license_expires_on->toDateString() < self::licenseToday()->toDateString();
    }

    /** Within the reminder period, and not over yet. */
    public function licenseExpiresSoon(): bool
    {
        return ! $this->licenseExpired()
            && $this->license_expires_on->toDateString() <= self::licenseToday()->addDays(config('patulod.riders.license_reminder_days'))->toDateString();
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
