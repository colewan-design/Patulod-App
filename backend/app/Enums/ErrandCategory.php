<?php

namespace App\Enums;

/**
 * What a customer can ask for (plan §3). The values match the apps'
 * ErrandCategory wire names.
 */
enum ErrandCategory: string
{
    case Parcel = 'parcel';
    case Pabili = 'pabili';
    case FoodPickup = 'food_pickup';
    case Queueing = 'queueing';
    case Custom = 'custom';

    /** A motorcycle ride for one passenger. Off unless `patulod.rides_enabled` is on. */
    case Ride = 'ride';

    /** The rider buys goods with the customer's money: a purchase budget and its funding are required. */
    public function isPurchase(): bool
    {
        return $this === self::Pabili;
    }

    /**
     * Whether riders browsing open errands may see the pickup's street.
     *
     * Only for stores and restaurants. Any other pickup may be somebody's
     * home, so it shows as its area until a rider is assigned (plan §7, §9).
     */
    public function showsPickupBeforeAssignment(): bool
    {
        return $this === self::Pabili || $this === self::FoodPickup;
    }

    /** @return list<self> the categories customers may post right now */
    public static function available(): array
    {
        return array_values(array_filter(
            self::cases(),
            fn (self $category): bool => $category !== self::Ride || config('patulod.rides_enabled'),
        ));
    }
}
