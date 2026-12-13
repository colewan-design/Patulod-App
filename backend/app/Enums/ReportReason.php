<?php

namespace App\Enums;

/**
 * Why someone reports the other side of an errand (plan §5.1, §5.2). The
 * values match the apps' ReportReason, which words them for each side.
 */
enum ReportReason: string
{
    case Unsafe = 'unsafe';
    case Harassment = 'harassment';
    case NoShow = 'no_show';
    /** A customer: "asked for more than we agreed". A rider: "didn't pay as agreed". */
    case Payment = 'payment';
    /** Customers only: items missing, wrong or damaged. */
    case Items = 'items';
    /** Riders only: the errand asks for something that isn't allowed (plan §3). */
    case Prohibited = 'prohibited';
    case Fake = 'fake';
    /** Anything else; the details are required. */
    case Other = 'other';

    /** @return list<string> the reasons one side may give */
    public static function valuesFor(string $role): array
    {
        $without = $role === 'customer' ? self::Prohibited : self::Items;

        return array_values(array_map(
            fn (self $reason): string => $reason->value,
            array_filter(self::cases(), fn (self $reason): bool => $reason !== $without),
        ));
    }
}
