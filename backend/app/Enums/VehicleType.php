<?php

namespace App\Enums;

/**
 * The vehicles a rider may apply with. Motorcycles only for now: every case
 * here must have a driver's license and an OR/CR. Other modes of transport
 * are an open product decision (plan §15.1).
 */
enum VehicleType: string
{
    case Motorcycle = 'motorcycle';
}
