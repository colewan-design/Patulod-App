<?php

namespace App\Enums;

/**
 * A rider's quote on an open errand (plan §4, step 3).
 *
 *   Pending → Accepted   (the customer chose it)
 *   Pending → Declined   (the customer chose another)
 *   Pending → Withdrawn  (the rider took it back; sending again makes it Pending)
 *   Pending → Expired    (the errand closed, or the rider became busy elsewhere)
 */
enum OfferStatus: string
{
    case Pending = 'pending';
    case Accepted = 'accepted';
    case Declined = 'declined';
    case Withdrawn = 'withdrawn';
    case Expired = 'expired';
}
