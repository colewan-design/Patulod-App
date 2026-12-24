<?php

namespace App\Enums;

/** The photos Komyuter holds of a rider's papers. */
enum RiderDocumentType: string
{
    case LicensePhoto = 'license_photo';
    case OrcrPhoto = 'orcr_photo';
    case Selfie = 'selfie';
    case OwnerAuthorization = 'owner_authorization';
    /** A renewed license an administrator hasn't checked yet; approved, it becomes the LicensePhoto. */
    case LicenseRenewal = 'license_renewal';

    /**
     * The ones an application carries. All are required, the owner's
     * authorization only when the motorcycle is someone else's.
     *
     * @return list<self>
     */
    public static function forApplication(): array
    {
        return [self::LicensePhoto, self::OrcrPhoto, self::Selfie, self::OwnerAuthorization];
    }

    public function label(): string
    {
        return match ($this) {
            self::LicensePhoto => "Driver's license",
            self::OrcrPhoto => 'OR/CR',
            self::Selfie => 'Selfie',
            self::OwnerAuthorization => "Owner's authorization",
            self::LicenseRenewal => 'Renewed license',
        };
    }
}
