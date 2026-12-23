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

    /** Someone may be in danger: looked at the same day, before anything else. */
    public function isUrgent(): bool
    {
        return in_array($this, self::urgent(), true);
    }

    /** @return list<self> */
    public static function urgent(): array
    {
        return [self::Unsafe, self::Harassment];
    }

    public function label(): string
    {
        return match ($this) {
            self::Unsafe => 'Unsafe or threatening',
            self::Harassment => 'Harassment or rudeness',
            self::NoShow => "Didn't show up or went silent",
            self::Payment => 'Payment problem',
            self::Items => 'Items missing, wrong or damaged',
            self::Prohibited => "Errand isn't allowed",
            self::Fake => 'Fake errand or account',
            self::Other => 'Something else',
        };
    }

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
