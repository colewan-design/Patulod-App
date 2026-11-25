<?php

namespace App\Enums;

/** The photos a rider application carries. Every one is required. */
enum RiderDocumentType: string
{
    case LicensePhoto = 'license_photo';
    case OrcrPhoto = 'orcr_photo';
    case Selfie = 'selfie';

    public function label(): string
    {
        return match ($this) {
            self::LicensePhoto => "Driver's license",
            self::OrcrPhoto => 'OR/CR',
            self::Selfie => 'Selfie',
        };
    }
}
