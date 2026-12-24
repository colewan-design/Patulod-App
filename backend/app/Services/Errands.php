<?php

namespace App\Services;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Enums\RiderStatus;
use App\Events\ErrandChanged;
use App\Events\OfferChanged;
use App\Exceptions\ErrandConflict;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\Offer;
use App\Models\RiderProfile;
use App\Models\User;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;

/**
 * The marketplace (plan §4, §12 Phase 2): posting an errand, riders'
 * offers, the customer's choice, the rider's steps, cancelling, expiring.
 *
 * Every status change is one conditional UPDATE ("set assigned where it is
 * still open"), so two requests racing for the same errand can't both win,
 * and each change writes an errand_status_events row.
 */
class Errands
{
    /**
     * Posts an errand, or returns the one already posted under this key, so a
     * retried request never creates a second errand.
     *
     * @param  array{
     *     category: string,
     *     description: string,
     *     pickup: array<string, mixed>,
     *     dropoff: array<string, mixed>,
     *     distance_meters?: int|null,
     *     suggested_fee?: int|null,
     *     purchase_budget?: int|null,
     *     purchase_funding?: string|null,
     *     payment_method: string,
     *     needed_by?: string|null,
     * }  $details
     */
    public function post(User $customer, array $details, string $idempotencyKey): Errand
    {
        $existing = $customer->errands()->where('idempotency_key', $idempotencyKey)->first();
        if ($existing !== null) {
            return $existing;
        }

        $this->expireDue();
        $active = $customer->errands()->whereIn('status', ErrandStatus::active())->count();
        $limit = config('patulod.errands.max_active_per_customer');
        if ($active >= $limit) {
            throw new ErrandConflict("You already have {$active} errands going. Finish or cancel one before posting another.");
        }

        $neededBy = filled($details['needed_by'] ?? null) ? Carbon::parse($details['needed_by']) : null;
        $expiresAt = now()->addMinutes(config('patulod.errands.open_minutes'));
        if ($neededBy !== null && $neededBy->lessThan($expiresAt)) {
            $expiresAt = $neededBy;
        }

        try {
            return DB::transaction(function () use ($customer, $details, $idempotencyKey, $neededBy, $expiresAt): Errand {
                $errand = $customer->errands()->create([
                    'idempotency_key' => $idempotencyKey,
                    'category' => $details['category'],
                    'status' => ErrandStatus::Open,
                    'description' => $details['description'],
                    ...$this->stopColumns('pickup', $details['pickup']),
                    ...$this->stopColumns('dropoff', $details['dropoff']),
                    'distance_meters' => $details['distance_meters'] ?? null,
                    'suggested_fee' => $details['suggested_fee'] ?? null,
                    'purchase_budget' => $details['purchase_budget'] ?? null,
                    'purchase_funding' => $details['purchase_funding'] ?? null,
                    'payment_method' => $details['payment_method'],
                    'needed_by' => $neededBy,
                    'expires_at' => $expiresAt,
                ]);
                $errand->forceFill(['code' => Errand::codeFor($errand->id)])->save();
                $this->record($errand, null, ErrandStatus::Open, $customer, 'customer');
                ErrandChanged::dispatch($errand, true, $customer->id);

                return $errand;
            });
        } catch (UniqueConstraintViolationException) {
            // The same key arrived twice at once; the other request created it.
            return $customer->errands()->where('idempotency_key', $idempotencyKey)->firstOrFail();
        }
    }

    /**
     * Sends a rider's offer, or changes it while it is still pending. A
     * withdrawn offer can be sent again.
     */
    public function sendOffer(User $rider, Errand $errand, int $fee, int $minutes, ?string $note): Offer
    {
        $errand->refresh();
        if (! $errand->isOpenForOffers()) {
            throw new ErrandConflict('This errand is no longer taking offers.');
        }
        if ($rider->riderProfile?->licenseExpired()) {
            throw new ErrandConflict('Your license has expired. Send your renewed license to take errands again.');
        }
        if (! $rider->riderProfile?->is_available) {
            throw new ErrandConflict('Switch to available before you send offers.');
        }
        if ($this->activeCountFor($rider) >= config('patulod.riders.max_active_errands')) {
            throw new ErrandConflict('Finish your current errand before you offer on another.');
        }

        $existing = $errand->offers()->where('rider_id', $rider->id)->first();
        if ($existing !== null && ! in_array($existing->status, [OfferStatus::Pending, OfferStatus::Withdrawn], true)) {
            throw new ErrandConflict('This offer can no longer be changed.');
        }

        $isNewlyPending = $existing === null || $existing->status === OfferStatus::Withdrawn;
        $pendingLimit = config('patulod.offers.max_pending_per_rider');
        if ($isNewlyPending && $rider->offers()->where('status', OfferStatus::Pending)->count() >= $pendingLimit) {
            throw new ErrandConflict("You have {$pendingLimit} offers waiting. Withdraw one before you send another.");
        }

        $terms = ['status' => OfferStatus::Pending, 'fee' => $fee, 'minutes' => $minutes, 'note' => $note];
        if ($existing === null) {
            $offer = $errand->offers()->create(['rider_id' => $rider->id, ...$terms]);
            OfferChanged::dispatch($offer, true);

            return $offer;
        }

        // Changed only while still pending or withdrawn: never after the customer accepted it.
        $updated = Offer::whereKey($existing->id)
            ->whereIn('status', [OfferStatus::Pending->value, OfferStatus::Withdrawn->value])
            ->update([...$terms, 'status' => OfferStatus::Pending->value, 'updated_at' => now()]);
        if ($updated === 0) {
            throw new ErrandConflict('This offer can no longer be changed.');
        }

        $existing->refresh();
        OfferChanged::dispatch($existing);

        return $existing;
    }

    public function withdrawOffer(User $rider, Errand $errand): Offer
    {
        $offer = $errand->offers()->where('rider_id', $rider->id)->first();
        if ($offer === null) {
            throw new ErrandConflict("You haven't sent an offer on this errand.");
        }

        $updated = Offer::whereKey($offer->id)
            ->where('status', OfferStatus::Pending->value)
            ->update(['status' => OfferStatus::Withdrawn->value, 'updated_at' => now()]);
        if ($updated === 0) {
            throw new ErrandConflict('Only a waiting offer can be withdrawn.');
        }

        $offer->refresh();
        OfferChanged::dispatch($offer);

        return $offer;
    }

    /** Closes every offer this rider has waiting: they can't take errands for now. */
    public function closeWaitingOffers(User $rider): void
    {
        $waiting = $rider->offers()->where('status', OfferStatus::Pending->value)->get();
        Offer::whereKey($waiting->modelKeys())
            ->where('status', OfferStatus::Pending->value)
            ->update(['status' => OfferStatus::Expired->value, 'updated_at' => now()]);
        $waiting->each(fn (Offer $offer) => OfferChanged::dispatch($offer->refresh()));
    }

    /**
     * The customer chooses a rider (plan §4, step 5). The errand gets exactly
     * one rider, the offer's fee becomes the agreed fee, and every other
     * offer closes.
     *
     * $expectedFee is the fee the customer saw. If the rider changed it in
     * the meantime, nothing is accepted.
     */
    public function acceptOffer(User $customer, Errand $errand, Offer $offer, int $expectedFee): Errand
    {
        return DB::transaction(function () use ($customer, $errand, $offer, $expectedFee): Errand {
            $offer = Offer::whereKey($offer->id)->lockForUpdate()->with('rider')->firstOrFail();
            $name = $offer->rider->firstName();
            if ($offer->status !== OfferStatus::Pending) {
                throw new ErrandConflict("{$name}'s offer isn't available any more. Choose another.");
            }
            if ($offer->fee !== $expectedFee) {
                throw new ErrandConflict("{$name} changed their offer. Check it and accept again.");
            }

            $errand->refresh();
            if (! $errand->isOpenForOffers()) {
                throw new ErrandConflict($errand->status === ErrandStatus::Open
                    ? 'This errand expired before a rider was chosen. Post it again.'
                    : 'This errand already has a rider.');
            }

            // Locked so the same rider can't be chosen for two errands at once.
            $profile = RiderProfile::where('user_id', $offer->rider_id)->lockForUpdate()->first();
            if ($profile?->status !== RiderStatus::Approved || $profile->licenseExpired()) {
                throw new ErrandConflict("{$name} can't take errands right now. Choose another offer.");
            }
            $limit = config('patulod.riders.max_active_errands');
            if ($this->activeCountFor($offer->rider) >= $limit) {
                throw new ErrandConflict("{$name} just took another errand. Choose another offer.");
            }

            $now = now();
            $errand = $this->transition($errand, [ErrandStatus::Open], ErrandStatus::Assigned, [
                'rider_id' => $offer->rider_id,
                'agreed_fee' => $offer->fee,
                'assigned_at' => $now,
                'estimated_done_at' => $now->copy()->addMinutes($offer->minutes),
            ], $customer, 'customer', null, 'This errand already has a rider.');

            $offer->update(['status' => OfferStatus::Accepted]);
            $errand->offers()->where('status', OfferStatus::Pending->value)
                ->update(['status' => OfferStatus::Declined->value, 'updated_at' => $now]);
            if ($this->activeCountFor($offer->rider) >= $limit) {
                $lapsing = Offer::where('rider_id', $offer->rider_id)->where('status', OfferStatus::Pending->value)->get();
                Offer::whereKey($lapsing->modelKeys())
                    ->update(['status' => OfferStatus::Expired->value, 'updated_at' => $now]);
                // Those customers' offer lists just lost this rider.
                $lapsing->each(fn (Offer $lapsed) => OfferChanged::dispatch($lapsed->refresh()));
            }

            return $errand;
        });
    }

    /**
     * The assigned rider's next step. Steps go one at a time, in order; asking
     * for the step the errand is already at changes nothing, so a repeated tap
     * is harmless.
     */
    public function advance(User $rider, Errand $errand, ErrandStatus $to): Errand
    {
        if ($errand->status === $to) {
            return $errand;
        }

        $next = $errand->status->next();
        if ($next === null) {
            throw new ErrandConflict("This errand is {$this->describe($errand->status)} and can't move on.");
        }
        if ($next !== $to) {
            throw new ErrandConflict('Take the steps in order. Refresh to see where this errand is.');
        }

        return $this->transition($errand, [$errand->status], $to,
            $to === ErrandStatus::Completed ? ['completed_at' => now()] : [],
            $rider, 'rider', null, 'This errand changed. Refresh to see where it is.');
    }

    /** The customer confirms it's done (plan §4, step 8), once the rider is on the last leg. */
    public function confirmDone(User $customer, Errand $errand): Errand
    {
        if ($errand->status === ErrandStatus::Completed) {
            return $errand;
        }

        return $this->transition($errand, [ErrandStatus::DeliveringOrInProgress], ErrandStatus::Completed,
            ['completed_at' => now()], $customer, 'customer', null,
            'You can confirm once your rider is on the way to you.');
    }

    /**
     * The customer, or the assigned rider, calls it off with a reason (plan
     * §4). Possible until the rider has the goods or the passenger.
     */
    public function cancel(User $by, Errand $errand, string $reason): Errand
    {
        if (! $errand->status->allowsCancellation()) {
            throw new ErrandConflict($errand->status->next() === null
                ? "This errand is {$this->describe($errand->status)} already."
                : "It's too late to cancel: the rider has already started. Talk to them, or contact Komyuter support at ".config('patulod.support_email').'.');
        }

        $role = $errand->customer_id === $by->id ? 'customer' : 'rider';
        $errand = $this->transition($errand, [ErrandStatus::Open, ErrandStatus::Assigned, ErrandStatus::OnTheWay],
            ErrandStatus::Cancelled,
            ['cancelled_at' => now(), 'cancelled_by' => $role, 'cancel_reason' => $reason],
            $by, $role, $reason, 'This errand changed. Refresh to see where it is.');

        $errand->offers()->where('status', OfferStatus::Pending->value)
            ->update(['status' => OfferStatus::Expired->value, 'updated_at' => now()]);

        return $errand;
    }

    /**
     * An administrator calls the errand off (plan §5.3, moderating listings):
     * a prohibited item, a fake post, a safety problem. Possible at any point
     * before it is finished, with a reason both sides see, and written to the
     * audit log in the same transaction.
     */
    public function cancelAsPatulod(User $admin, Errand $errand, string $reason): Errand
    {
        if (! in_array($errand->status, ErrandStatus::active(), true)) {
            throw new ErrandConflict("This errand is {$this->describe($errand->status)} already.");
        }

        return DB::transaction(function () use ($admin, $errand, $reason): Errand {
            $was = $errand->status;
            $errand = $this->transition($errand, ErrandStatus::active(), ErrandStatus::Cancelled,
                ['cancelled_at' => now(), 'cancelled_by' => 'patulod', 'cancel_reason' => $reason],
                $admin, 'admin', $reason, 'This errand changed. Refresh to see where it is.');

            $errand->offers()->where('status', OfferStatus::Pending->value)
                ->update(['status' => OfferStatus::Expired->value, 'updated_at' => now()]);
            AdminAuditLog::record($admin, 'errand.cancelled', $errand, $reason, ['from' => $was->value]);

            return $errand;
        });
    }

    /**
     * Closes open errands whose time to find a rider has passed. Run every
     * minute by the scheduler, and before the reads that depend on it, so the
     * apps are right even where the scheduler isn't running.
     *
     * @return int how many errands expired
     */
    public function expireDue(int $limit = 200): int
    {
        $due = Errand::where('status', ErrandStatus::Open->value)
            ->where('expires_at', '<=', now())
            ->orderBy('expires_at')
            ->limit($limit)
            ->get();

        $expired = 0;
        foreach ($due as $errand) {
            try {
                DB::transaction(function () use ($errand): void {
                    $this->transition($errand, [ErrandStatus::Open], ErrandStatus::Expired, [], null, 'system', null, '');
                    $errand->offers()->where('status', OfferStatus::Pending->value)
                        ->update(['status' => OfferStatus::Expired->value, 'updated_at' => now()]);
                });
                $expired++;
            } catch (ErrandConflict) {
                // A rider was chosen at the last moment: it isn't expired after all.
            }
        }

        return $expired;
    }

    /** Errands this rider is carrying right now. */
    private function activeCountFor(User $rider): int
    {
        return Errand::where('rider_id', $rider->id)
            ->whereIn('status', ErrandStatus::inProgress())
            ->count();
    }

    /**
     * Moves the errand from one of $from to $to in a single conditional
     * UPDATE, then records the event. Throws ErrandConflict($conflict) when
     * the errand had already moved on.
     *
     * @param  list<ErrandStatus>  $from
     * @param  array<string, mixed>  $changes  other columns set in the same update
     */
    private function transition(
        Errand $errand,
        array $from,
        ErrandStatus $to,
        array $changes,
        ?User $actor,
        string $role,
        ?string $reason,
        string $conflict,
    ): Errand {
        $was = $errand->status;
        $updated = Errand::whereKey($errand->getKey())
            ->whereIn('status', array_map(fn (ErrandStatus $status): string => $status->value, $from))
            ->update([...$changes, 'status' => $to->value, 'updated_at' => now()]);
        if ($updated === 0) {
            throw new ErrandConflict($conflict);
        }

        $this->record($errand, $was, $to, $actor, $role, $reason);
        $errand->refresh();
        // Leaving open changes what riders browsing the feed see.
        ErrandChanged::dispatch($errand, $was === ErrandStatus::Open, $actor?->id);

        return $errand;
    }

    private function record(Errand $errand, ?ErrandStatus $from, ErrandStatus $to, ?User $actor, string $role, ?string $reason = null): void
    {
        $errand->statusEvents()->create([
            'from_status' => $from,
            'to_status' => $to,
            'actor_id' => $actor?->id,
            'actor_role' => $role,
            'reason' => $reason,
        ]);
    }

    /**
     * @param  array<string, mixed>  $stop  validated by PostErrandRequest
     * @return array<string, mixed>
     */
    private function stopColumns(string $prefix, array $stop): array
    {
        return [
            "{$prefix}_label" => $stop['label'],
            "{$prefix}_address" => $stop['address'],
            "{$prefix}_landmark" => $stop['landmark'] ?? null,
            "{$prefix}_locality" => $stop['locality'] ?? null,
            "{$prefix}_area_id" => $stop['service_area_id'],
            "{$prefix}_latitude" => $stop['latitude'] ?? null,
            "{$prefix}_longitude" => $stop['longitude'] ?? null,
        ];
    }

    private function describe(ErrandStatus $status): string
    {
        return match ($status) {
            ErrandStatus::Completed => 'done',
            ErrandStatus::Cancelled => 'cancelled',
            ErrandStatus::Expired => 'expired',
            ErrandStatus::Reported => 'under review',
            default => str_replace('_', ' ', $status->value),
        };
    }
}
