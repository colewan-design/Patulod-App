<?php

namespace App\Enums;

/**
 * The errand lifecycle (plan §4). The values match the apps' ErrandStatus.
 *
 *   Open → Assigned → OnTheWay → PickedUpOrPurchased → DeliveringOrInProgress → Completed
 *   Open → Expired                (nobody chosen in time)
 *   Open, Assigned, OnTheWay → Cancelled   (by its customer or rider, with a reason)
 *   any of the above, unfinished → Cancelled   (by Komyuter, moderating: Errands::cancelAsPatulod)
 *
 * Every category walks the same steps; the apps word them per category
 * ("Bought" for pabili, "Arrived" for a ride). Reported arrives with
 * moderation in Phase 4.
 */
enum ErrandStatus: string
{
    case Open = 'open';
    case Assigned = 'assigned';
    case OnTheWay = 'on_the_way';
    case PickedUpOrPurchased = 'picked_up_or_purchased';
    case DeliveringOrInProgress = 'delivering_or_in_progress';
    case Completed = 'completed';
    case Cancelled = 'cancelled';
    case Expired = 'expired';
    case Reported = 'reported';

    /** The one step the assigned rider may take from here, or null when there is none. */
    public function next(): ?self
    {
        return match ($this) {
            self::Assigned => self::OnTheWay,
            self::OnTheWay => self::PickedUpOrPurchased,
            self::PickedUpOrPurchased => self::DeliveringOrInProgress,
            self::DeliveringOrInProgress => self::Completed,
            default => null,
        };
    }

    /**
     * Cancelling is possible until the rider has the goods or the passenger.
     * After that, a problem is a report, not a cancellation.
     */
    public function allowsCancellation(): bool
    {
        return in_array($this, [self::Open, self::Assigned, self::OnTheWay], true);
    }

    /** @return list<self> a rider has been chosen and the errand isn't finished */
    public static function inProgress(): array
    {
        return [self::Assigned, self::OnTheWay, self::PickedUpOrPurchased, self::DeliveringOrInProgress];
    }

    /** @return list<self> not finished: open, or in progress */
    public static function active(): array
    {
        return [self::Open, ...self::inProgress()];
    }
}
