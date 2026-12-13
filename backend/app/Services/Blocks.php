<?php

namespace App\Services;

use App\Enums\OfferStatus;
use App\Events\OfferChanged;
use App\Models\Errand;
use App\Models\Offer;
use App\Models\User;
use App\Models\UserBlock;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Support\Facades\DB;

/**
 * Blocking (plan §9). A block in either direction keeps two people from being
 * matched again: the rider doesn't see the customer's errands and can't offer
 * on them, and offers already waiting between them close. The blocked person
 * isn't told.
 *
 * An errand they are already on together runs to its end, messages included,
 * so nobody is left holding somebody's goods with no way to reach them. Once
 * it ends, the conversation closes at once instead of staying open for a day.
 */
class Blocks
{
    public function block(User $by, User $other, Errand $errand): void
    {
        DB::transaction(function () use ($by, $other, $errand): void {
            UserBlock::createOrFirst(
                ['blocker_id' => $by->id, 'blocked_id' => $other->id],
                ['errand_id' => $errand->id],
            );

            $between = fn (User $rider, User $customer) => fn (Builder $offers) => $offers
                ->where('rider_id', $rider->id)
                ->whereHas('errand', fn (Builder $errands) => $errands->where('customer_id', $customer->id));
            $waiting = Offer::where('status', OfferStatus::Pending->value)
                ->where(fn (Builder $offers) => $offers->where($between($by, $other))->orWhere($between($other, $by)))
                ->get();
            Offer::whereKey($waiting->modelKeys())
                ->where('status', OfferStatus::Pending->value)
                ->update(['status' => OfferStatus::Expired->value, 'updated_at' => now()]);
            $waiting->each(fn (Offer $offer) => OfferChanged::dispatch($offer->refresh()));
        });
    }

    public function unblock(User $by, int $otherId): void
    {
        UserBlock::where('blocker_id', $by->id)->where('blocked_id', $otherId)->delete();
    }

    /** Either of them blocked the other. */
    public static function between(int $oneId, int $otherId): bool
    {
        return UserBlock::query()
            ->where(fn (Builder $q) => $q->where('blocker_id', $oneId)->where('blocked_id', $otherId))
            ->orWhere(fn (Builder $q) => $q->where('blocker_id', $otherId)->where('blocked_id', $oneId))
            ->exists();
    }
}
