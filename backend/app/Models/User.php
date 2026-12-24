<?php

namespace App\Models;

use App\Enums\ErrandStatus;
use App\Enums\ReportStatus;
use App\Enums\Role;
use Database\Factories\UserFactory;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Attributes\Hidden;
use Illuminate\Database\Eloquent\Attributes\Scope;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\Relations\HasOne;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Illuminate\Notifications\Notifiable;
use Illuminate\Support\Str;
use Laravel\Sanctum\HasApiTokens;

#[Fillable(['name', 'email', 'mobile', 'password'])]
#[Hidden(['password', 'remember_token'])]
class User extends Authenticatable
{
    /** @use HasFactory<UserFactory> */
    use HasApiTokens, HasFactory, Notifiable;

    public const CONTACT_PREFERENCES = ['call_or_message', 'message_only'];

    protected function casts(): array
    {
        return [
            'email_verified_at' => 'datetime',
            'terms_accepted_at' => 'datetime',
            'avatar_updated_at' => 'datetime',
            'suspended_at' => 'datetime',
            'deleted_at' => 'datetime',
            'last_seen_at' => 'datetime',
            'password' => 'hashed',
            'is_review' => 'boolean',
        ];
    }

    /** @return HasMany<SavedPlace, $this> Places this customer uses often, oldest first. */
    public function savedPlaces(): HasMany
    {
        return $this->hasMany(SavedPlace::class)->orderBy('id');
    }

    /**
     * Where the apps fetch this person's photo, relative to /api/v1; null
     * without one. The version changes with each new photo, so caches renew.
     */
    public function avatarUrl(): ?string
    {
        return $this->avatar_path === null
            ? null
            : "users/{$this->id}/avatar?v={$this->avatar_updated_at?->timestamp}";
    }

    /** This person wants messages only: the other side never gets their number. */
    public function prefersMessages(): bool
    {
        return $this->contact_preference === 'message_only';
    }

    /** The number as the other side of an errand may see it. Administrators see it regardless. */
    public function sharedMobile(): ?string
    {
        return $this->prefersMessages() ? null : $this->mobile;
    }

    /**
     * $other has a part in one of this person's errands, or the other way
     * round: a rider who offered on or carries their errand, or the customer
     * whose errand they carry. That is who may see their photo and profile.
     */
    public function sharesAnErrandWith(User $other): bool
    {
        if ($other->id === $this->id) {
            return true;
        }

        return Errand::query()
            ->where(fn (Builder $errands) => $errands
                ->where('customer_id', $this->id)
                ->where(fn (Builder $theirs) => $theirs
                    ->where('rider_id', $other->id)
                    ->orWhereHas('offers', fn (Builder $offers) => $offers->where('rider_id', $other->id))))
            ->orWhere(fn (Builder $errands) => $errands
                ->where('customer_id', $other->id)
                ->where(fn (Builder $theirs) => $theirs
                    ->where('rider_id', $this->id)
                    ->orWhereHas('offers', fn (Builder $offers) => $offers->where('rider_id', $this->id))))
            ->exists();
    }

    /** @return HasMany<UserBlock, $this> People this person keeps out of their errands, latest first. */
    public function blocks(): HasMany
    {
        return $this->hasMany(UserBlock::class, 'blocker_id')->latest('id');
    }

    /** @return HasMany<Report, $this> Reports other people filed about this person. */
    public function reportsReceived(): HasMany
    {
        return $this->hasMany(Report::class, 'reported_id');
    }

    /** @return HasMany<Report, $this> Reports this person filed. */
    public function reportsFiled(): HasMany
    {
        return $this->hasMany(Report::class, 'reporter_id');
    }

    /** @return HasMany<Report, $this> Recent reports an administrator found to be true (config `patulod.reports.window_days`). */
    public function confirmedReports(): HasMany
    {
        return $this->reportsReceived()
            ->where('status', ReportStatus::Resolved->value)
            ->where('closed_at', '>=', now()->subDays(config('patulod.reports.window_days')));
    }

    /** @return HasMany<UserWarning, $this> Latest first. */
    public function warnings(): HasMany
    {
        return $this->hasMany(UserWarning::class)->latest('id');
    }

    /** An administrator is keeping this account out: see App\Services\Accounts. */
    public function isSuspended(): bool
    {
        return $this->suspended_at !== null;
    }

    /** @return HasMany<UserRole, $this> */
    public function roles(): HasMany
    {
        return $this->hasMany(UserRole::class);
    }

    /** @return HasOne<RiderProfile, $this> */
    public function riderProfile(): HasOne
    {
        return $this->hasOne(RiderProfile::class);
    }

    /** @return HasMany<Errand, $this> Errands this user posted as a customer. */
    public function errands(): HasMany
    {
        return $this->hasMany(Errand::class, 'customer_id');
    }

    /** @return HasMany<Errand, $this> Errands this user was chosen to carry as a rider. */
    public function riddenErrands(): HasMany
    {
        return $this->hasMany(Errand::class, 'rider_id');
    }

    /** @return HasMany<Offer, $this> Offers this user sent as a rider. */
    public function offers(): HasMany
    {
        return $this->hasMany(Offer::class, 'rider_id');
    }

    /** @return HasMany<DeviceToken, $this> Phones registered for push notifications. */
    public function deviceTokens(): HasMany
    {
        return $this->hasMany(DeviceToken::class);
    }

    /** @return HasMany<Review, $this> Reviews other people wrote about this user. */
    public function reviewsReceived(): HasMany
    {
        return $this->hasMany(Review::class, 'reviewee_id');
    }

    /**
     * What a customer sees about a rider: their approval and vehicle, how many
     * errands they have completed (completed_errands_count), and what
     * customers rated them (rider_rating_avg, rider_rating_count).
     */
    #[Scope]
    protected function withRiderRecord(Builder $query): void
    {
        $fromCustomers = fn (Builder $reviews) => $reviews->where('reviewer_role', 'customer');

        $query->with('riderProfile')
            ->withCount([
                'riddenErrands as completed_errands_count' => fn (Builder $errands) => $errands->where('status', ErrandStatus::Completed->value),
                'reviewsReceived as rider_rating_count' => $fromCustomers,
            ])
            ->withAvg(['reviewsReceived as rider_rating_avg' => $fromCustomers], 'rating');
    }

    /** "Ana Marie Santos" → "Ana". The other side of an errand sees the first name only. */
    public function firstName(): string
    {
        if ($this->deleted_at !== null) {
            return 'Deleted account';
        }

        return Str::before(trim((string) $this->name), ' ');
    }

    public function hasRole(Role $role): bool
    {
        return $this->roles->contains(fn (UserRole $r) => $r->role === $role);
    }

    public function grantRole(Role $role): void
    {
        $this->roles()->firstOrCreate(['role' => $role->value]);
        $this->unsetRelation('roles');
    }

    public function revokeRole(Role $role): void
    {
        $this->roles()->where('role', $role->value)->delete();
        $this->unsetRelation('roles');
    }

    /** @return list<string> */
    public function roleNames(): array
    {
        return $this->roles->map(fn (UserRole $r) => $r->role->value)->sort()->values()->all();
    }

    /** Name, mobile number and consent: what an account needs before it can post or apply. */
    public function isProfileComplete(): bool
    {
        return filled($this->name) && filled($this->mobile) && $this->terms_accepted_at !== null;
    }
}
