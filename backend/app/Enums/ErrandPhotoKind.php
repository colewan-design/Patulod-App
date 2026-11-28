<?php

namespace App\Enums;

/**
 * Why a photo is on an errand (plan §4 steps 1 and 7, §11 errand_attachments).
 *
 *  - Reference: the customer's, added while it is open: the item, the shop
 *    shelf, the queue. Riders browsing see these before they offer.
 *  - Pickup and Completion: the assigned rider's proof, seen only by the
 *    customer (and administrators, through audited links).
 */
enum ErrandPhotoKind: string
{
    case Reference = 'reference';
    case Pickup = 'pickup';
    case Completion = 'completion';

    public function label(): string
    {
        return match ($this) {
            self::Reference => 'Reference',
            self::Pickup => 'Proof of pickup',
            self::Completion => 'Proof of completion',
        };
    }

    /** Proof the rider adds, as opposed to what the customer shows riders. */
    public function isProof(): bool
    {
        return $this !== self::Reference;
    }
}
