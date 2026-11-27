<?php

namespace Database\Factories;

use App\Enums\ErrandCategory;
use App\Enums\ErrandStatus;
use App\Enums\PaymentMethod;
use App\Enums\PurchaseFunding;
use App\Models\Errand;
use App\Models\ServiceArea;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/**
 * An open parcel errand inside Baguio City. Needs the service areas seeded
 * (Database\Seeders\ServiceAreaSeeder).
 *
 * @extends Factory<Errand>
 */
class ErrandFactory extends Factory
{
    public function definition(): array
    {
        $area = fn (): int => ServiceArea::where('slug', 'baguio-city')->value('id');

        return [
            'customer_id' => User::factory(),
            'idempotency_key' => fake()->uuid(),
            'category' => ErrandCategory::Parcel,
            'status' => ErrandStatus::Open,
            'description' => 'Signed documents in a brown envelope',
            'pickup_label' => 'Office',
            'pickup_address' => '3F Lopez Bldg, Session Rd',
            'pickup_locality' => 'Session Road',
            'pickup_area_id' => $area,
            'pickup_latitude' => 16.41312,
            'pickup_longitude' => 120.59666,
            'dropoff_label' => 'Home',
            'dropoff_address' => '12 Kayang St, Sto. Tomas Proper',
            'dropoff_landmark' => 'Green gate beside the sari-sari store',
            'dropoff_locality' => 'Sto. Tomas',
            'dropoff_area_id' => $area,
            'dropoff_latitude' => 16.41458,
            'dropoff_longitude' => 120.59445,
            'suggested_fee' => 9000,
            'payment_method' => PaymentMethod::Cash,
            'expires_at' => now()->addMinutes(config('patulod.errands.open_minutes')),
        ];
    }

    public function configure(): static
    {
        return $this->afterCreating(fn (Errand $errand) => $errand->forceFill(['code' => Errand::codeFor($errand->id)])->save());
    }

    /** A pabili from a store, with ₱500 of the customer's money for the goods. */
    public function pabili(): static
    {
        return $this->state(fn () => [
            'category' => ErrandCategory::Pabili,
            'description' => 'Rice 5 kg, eggs (1 tray), cooking oil 1 L',
            'pickup_label' => 'Puregold Magsaysay',
            'pickup_address' => 'Magsaysay Ave',
            'pickup_locality' => null,
            'purchase_budget' => 50000,
            'purchase_funding' => PurchaseFunding::CustomerFirst,
        ]);
    }

    /** Already carried by $rider for an agreed ₱100, at $status. */
    public function assignedTo(User $rider, ErrandStatus $status = ErrandStatus::Assigned): static
    {
        return $this->state(fn () => ['status' => $status])->afterCreating(fn (Errand $errand) => $errand->forceFill([
            'rider_id' => $rider->id,
            'agreed_fee' => 10000,
            'assigned_at' => now(),
            'estimated_done_at' => now()->addMinutes(30),
        ])->save());
    }
}
