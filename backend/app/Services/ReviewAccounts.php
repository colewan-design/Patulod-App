<?php

namespace App\Services;

use App\Enums\ErrandCategory;
use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Enums\PaymentMethod;
use App\Enums\PurchaseFunding;
use App\Enums\RiderStatus;
use App\Enums\Role;
use App\Enums\VehicleType;
use App\Models\Errand;
use App\Models\ServiceArea;
use App\Models\User;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\Str;

/**
 * Two accounts for Google Play's reviewers, who can't read an emailed code:
 * a customer and an approved rider that sign in with one fixed code
 * (PATULOD_REVIEW_CODE, six digits; empty switches them off).
 *
 * They only ever meet made-up people: users marked `is_review` and everyone
 * else never see each other's open errands or offers (Errand::sameWorldAs,
 * ErrandPolicy). The made-up customer and riders can't sign in at all.
 */
class ReviewAccounts
{
    public const CUSTOMER = 'play-customer@komyuter.com';

    public const RIDER = 'play-rider@komyuter.com';

    private const SAMPLE_CUSTOMER = 'sample-customer@review.invalid';

    private const SAMPLE_RIDERS = [
        'sample-rider-1@review.invalid' => ['Ben (sample)', 'Honda ADV160', 'Red', 'SMP 1001', 9500, 20, 'I have a dry box for documents.'],
        'sample-rider-2@review.invalid' => ['Carla (sample)', 'Yamaha Aerox 155', 'Black', 'SMP 1002', 9000, 30, 'I can go now.'],
    ];

    /** Wrong codes one account takes in a day: the code never changes, so guessing has to be hopeless. */
    private const MAX_WRONG_A_DAY = 20;

    public static function code(): ?string
    {
        $code = (string) config('patulod.review_code');

        return preg_match('/^\d{6}$/', $code) === 1 ? $code : null;
    }

    /** This address signs in with the fixed code right now. */
    public static function includes(string $email): bool
    {
        return self::code() !== null && in_array($email, [self::CUSTOMER, self::RIDER], true);
    }

    public static function accepts(string $email, string $code): bool
    {
        $key = "review-code:{$email}";
        if (! self::includes($email) || RateLimiter::tooManyAttempts($key, self::MAX_WRONG_A_DAY)) {
            return false;
        }
        if (hash_equals((string) self::code(), $code)) {
            return true;
        }
        RateLimiter::hit($key, 86_400);

        return false;
    }

    /**
     * Makes the accounts and their made-up errands, or puts them right again
     * after a reviewer changed or deleted something. With $signingIn, the
     * rider also gets an errand to carry if they have none.
     */
    public function prepare(bool $signingIn = false): void
    {
        DB::transaction(function () use ($signingIn): void {
            $customer = $this->account(self::CUSTOMER, 'Play Reviewer', '+639000000001');
            $rider = $this->account(self::RIDER, 'Play Rider', '+639000000002');
            $this->approve($rider, 'Yamaha NMAX', 'Blue', 'SMP 1000', 2025);
            $sampleCustomer = $this->account(self::SAMPLE_CUSTOMER, 'Dana (sample)', '+639000000003');
            $sampleRiders = [];
            foreach (self::SAMPLE_RIDERS as $email => [$name, $model, $color, $plate]) {
                $sampleRiders[$email] = $this->account($email, $name, '+639000000004');
                $this->approve($sampleRiders[$email], $model, $color, $plate, null);
            }

            // Nobody made-up finishes an errand, so an old one doesn't hold its rider back for good.
            Errand::whereIn('rider_id', collect($sampleRiders)->pluck('id'))
                ->whereIn('status', ErrandStatus::inProgress())
                ->where('assigned_at', '<', now()->subHours(2))
                ->update(['status' => ErrandStatus::Completed->value, 'completed_at' => now(), 'updated_at' => now()]);

            // For the rider: errands to offer on.
            foreach ([ErrandCategory::Parcel, ErrandCategory::Pabili, ErrandCategory::FoodPickup] as $category) {
                $this->keepOpen($sampleCustomer, $category);
            }
            // For the customer: one with offers, and offers on whatever they post.
            $this->keepOpen($customer, ErrandCategory::Parcel, onlyWithoutAny: true);
            foreach ($customer->errands()->where('status', ErrandStatus::Open->value)->get() as $errand) {
                foreach (self::SAMPLE_RIDERS as $email => [, , , , $fee, $minutes, $note]) {
                    $errand->offers()->firstOrCreate(['rider_id' => $sampleRiders[$email]->id],
                        ['status' => OfferStatus::Pending, 'fee' => $fee, 'minutes' => $minutes, 'note' => $note]);
                }
            }

            if ($signingIn && ! $rider->riddenErrands()->whereIn('status', ErrandStatus::inProgress())->exists()) {
                $errand = $this->errand($sampleCustomer, ErrandCategory::Parcel);
                $errand->forceFill([
                    'status' => ErrandStatus::Assigned, 'rider_id' => $rider->id, 'agreed_fee' => 9000,
                    'assigned_at' => now(), 'estimated_done_at' => now()->addMinutes(40),
                ])->save();
                $errand->offers()->create(['rider_id' => $rider->id, 'status' => OfferStatus::Accepted, 'fee' => 9000, 'minutes' => 40]);
                $errand->messages()->create(['sender_id' => $sampleCustomer->id, 'body' => 'Hi! The envelope is at the front desk.']);
            }
        });
    }

    /** Switched off: signs the accounts out and takes their errands off the list. */
    public function close(): void
    {
        $everyone = User::where('is_review', true)->get();
        $everyone->each(fn (User $user) => $user->tokens()->delete());
        Errand::whereIn('customer_id', $everyone->modelKeys())->where('status', ErrandStatus::Open->value)
            ->update(['status' => ErrandStatus::Expired->value, 'expires_at' => now(), 'updated_at' => now()]);
    }

    private function account(string $email, string $name, string $mobile): User
    {
        $user = User::firstOrNew(['email' => $email]);
        $user->forceFill([
            'name' => $user->name ?? $name,
            'mobile' => $user->mobile ?? $mobile,
            'email_verified_at' => $user->email_verified_at ?? now(),
            'terms_accepted_at' => $user->terms_accepted_at ?? now(),
            'is_review' => true,
        ])->save();
        $user->grantRole(Role::Customer);

        return $user;
    }

    private function approve(User $rider, string $model, string $color, string $plate, ?int $year): void
    {
        $profile = $rider->riderProfile()->firstOrNew();
        if ($profile->exists && $profile->status === RiderStatus::Approved && ! $profile->licenseExpiresSoon() && ! $profile->licenseExpired()) {
            return;
        }
        $profile->fill([
            'status' => RiderStatus::Approved, 'vehicle_type' => VehicleType::Motorcycle,
            'vehicle_model' => $model, 'vehicle_color' => $color, 'vehicle_year' => $year,
            'plate_number' => $plate, 'license_number' => 'SAMPLE-000000', 'license_expires_on' => now()->addYears(3),
            'owns_motorcycle' => true, 'adult_confirmed_at' => now(), 'is_available' => true,
            'submitted_at' => now(), 'reviewed_at' => now(), 'review_note' => null,
        ])->save();
        $rider->grantRole(Role::Rider);
    }

    /** One open errand of this kind, its time pushed back rather than a new one each time. */
    private function keepOpen(User $customer, ErrandCategory $category, bool $onlyWithoutAny = false): void
    {
        $open = $customer->errands()->where('status', ErrandStatus::Open->value)
            ->when(! $onlyWithoutAny, fn (Builder $errands) => $errands->where('category', $category->value));
        if ((clone $open)->exists()) {
            $open->update(['expires_at' => now()->addMinutes(config('patulod.errands.open_minutes'))]);
        } elseif (! $onlyWithoutAny || ! $customer->errands()->whereIn('status', ErrandStatus::inProgress())->exists()) {
            $this->errand($customer, $category);
        }
    }

    private function errand(User $customer, ErrandCategory $category): Errand
    {
        $area = ServiceArea::where('slug', 'baguio-city')->value('id');
        [$description, $label, $address, $extra] = match ($category) {
            ErrandCategory::Pabili => ['Rice 5 kg, eggs (1 tray), cooking oil 1 L', 'Public market', 'Magsaysay Ave',
                ['purchase_budget' => 50_000, 'purchase_funding' => PurchaseFunding::CustomerFirst]],
            ErrandCategory::FoodPickup => ['2 lunch orders, already paid for', 'Restaurant', 'Assumption Rd', []],
            default => ['Documents in a brown envelope', 'Office', 'Session Rd', []],
        };
        $errand = $customer->errands()->create([
            'idempotency_key' => (string) Str::uuid(), 'category' => $category, 'status' => ErrandStatus::Open,
            'description' => $description,
            'pickup_label' => $label, 'pickup_address' => $address, 'pickup_area_id' => $area,
            'pickup_latitude' => 16.41312, 'pickup_longitude' => 120.59666,
            'dropoff_label' => 'Home', 'dropoff_address' => 'Kayang St', 'dropoff_area_id' => $area,
            'dropoff_latitude' => 16.41458, 'dropoff_longitude' => 120.59445,
            'distance_meters' => 1200, 'suggested_fee' => 9000, 'payment_method' => PaymentMethod::Cash,
            'expires_at' => now()->addMinutes(config('patulod.errands.open_minutes')),
            ...$extra,
        ]);
        $errand->forceFill(['code' => Errand::codeFor($errand->id)])->save();

        return $errand;
    }
}
