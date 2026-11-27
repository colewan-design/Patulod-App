<?php

namespace App\Enums;

/**
 * Pabili: how the goods get paid for (plan §15.6). The customer says which
 * when posting, so riders know before they offer. A rider is never required
 * to spend their own money: only riders willing to advance it offer on a
 * RiderAdvance errand.
 */
enum PurchaseFunding: string
{
    /** The customer sends or hands the purchase money to the rider before the rider buys. */
    case CustomerFirst = 'customer_first';

    /** The rider pays at the store and the customer repays them at the drop-off. */
    case RiderAdvance = 'rider_advance';
}
