<?php

namespace App\Enums;

/** The photos a rider application carries. All are required, the owner's authorization only when the motorcycle is someone else's. */
enum RiderDocumentType: string
{
    case LicensePhoto = 'license_photo';
    case OrcrPhoto = 'orcr_photo';
    case Selfie = 'selfie';
    case OwnerAuthorization = 'owner_authorization';

    public function label(): string
    {
        return match ($this) {
            self::LicensePhoto => "Driver's license",
            self::OrcrPhoto => 'OR/CR',
            self::Selfie => 'Selfie',
            self::OwnerAuthorization => "Owner's authorization",
        };
    }
}
