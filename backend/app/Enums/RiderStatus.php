<?php

namespace App\Enums;

/**
 * Where a rider application stands.
 *
 *   (none) → Pending → Approved ⇄ Suspended
 *                    ↘ Rejected → Pending (resubmitted)
 *
 * Only Approved carries the rider role.
 */
enum RiderStatus: string
{
    case Pending = 'pending';
    case Approved = 'approved';
    case Rejected = 'rejected';
    case Suspended = 'suspended';

    /** A rider may send a new application only when there is none, or the last was rejected. */
    public function allowsResubmission(): bool
    {
        return $this === self::Rejected;
    }
}
