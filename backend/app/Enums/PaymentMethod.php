<?php

namespace App\Enums;

/**
 * How the customer means to pay the rider. Informational only: Komyuter does
 * not process, hold or verify payments (plan §8).
 */
enum PaymentMethod: string
{
    case Cash = 'cash';
    case Gcash = 'gcash';
}
