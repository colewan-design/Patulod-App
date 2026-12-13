<?php

namespace Database\Factories;

use App\Enums\RiderStatus;
use App\Enums\Role;
use App\Enums\VehicleType;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Facades\Hash;

/**
 * A customer with a complete profile and no password, as the apps create them.
 *
 * @extends Factory<User>
 */
class UserFactory extends Factory
{
    protected static ?string $password;

    public function definition(): array
    {
        return [
            'name' => fake()->name(),
            'email' => fake()->unique()->safeEmail(),
            'mobile' => '+639'.fake()->numerify('#########'),
            'email_verified_at' => now(),
            'terms_accepted_at' => now(),
            'password' => null,
        ];
    }

    public function configure(): static
    {
        return $this->afterCreating(fn (User $user) => $user->grantRole(Role::Customer));
    }

    /** Signed in once but never finished the profile. */
    public function incomplete(): static
    {
        return $this->state(fn () => ['name' => null, 'mobile' => null, 'terms_accepted_at' => null]);
    }

    /** An approved rider with a motorcycle, switched to available. */
    public function rider(): static
    {
        return $this->afterCreating(function (User $user): void {
            $user->riderProfile()->create([
                'status' => RiderStatus::Approved,
                'vehicle_type' => VehicleType::Motorcycle,
                'vehicle_model' => fake()->randomElement(['Honda Click 125i', 'Yamaha Mio i 125', 'Honda Beat', 'Suzuki Raider R150']),
                'vehicle_color' => fake()->randomElement(['Red', 'Black', 'White', 'Blue']),
                'plate_number' => 'NBC '.fake()->unique()->numerify('####'),
                'license_number' => 'N01-'.fake()->numerify('##-######'),
                'license_expires_on' => now()->addYear()->toDateString(),
                'is_available' => true,
                'submitted_at' => now(),
                'reviewed_at' => now(),
            ]);
            $user->grantRole(Role::Rider);
        });
    }

    /** An administrator whose password is "correct horse battery". */
    public function admin(): static
    {
        return $this->state(fn () => ['password' => static::$password ??= Hash::make('correct horse battery')])
            ->afterCreating(fn (User $user) => $user->grantRole(Role::Admin));
    }
}
