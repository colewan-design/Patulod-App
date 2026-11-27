<?php

namespace App\Models;

use App\Enums\ErrandStatus;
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

    protected function casts(): array
    {
        return [
            'email_verified_at' => 'datetime',
            'terms_accepted_at' => 'datetime',
            'password' => 'hashed',
        ];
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

    /**
     * What a customer sees about a rider: their approval and vehicle, and
     * how many errands they have completed (as completed_errands_count).
     */
    #[Scope]
    protected function withRiderRecord(Builder $query): void
    {
        $query->with('riderProfile')->withCount([
            'riddenErrands as completed_errands_count' => fn (Builder $errands) => $errands->where('status', ErrandStatus::Completed->value),
        ]);
    }

    /** "Ana Marie Santos" → "Ana". The other side of an errand sees the first name only. */
    public function firstName(): string
    {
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
