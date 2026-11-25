<?php

namespace App\Rules;

use Closure;
use Illuminate\Contracts\Validation\ValidationRule;

/** A GeoJSON Polygon or MultiPolygon geometry: closed rings of at least four [lng, lat] positions. */
class GeoJsonPolygon implements ValidationRule
{
    public function validate(string $attribute, mixed $value, Closure $fail): void
    {
        $type = is_array($value) ? ($value['type'] ?? null) : null;
        $coordinates = is_array($value) ? ($value['coordinates'] ?? null) : null;

        $polygons = match ($type) {
            'Polygon' => [$coordinates],
            'MultiPolygon' => $coordinates,
            default => null,
        };

        if (! is_array($polygons) || $polygons === []) {
            $fail('The :attribute must be a GeoJSON Polygon or MultiPolygon.');

            return;
        }

        foreach ($polygons as $rings) {
            if (! is_array($rings) || $rings === []) {
                $fail('Each polygon in :attribute needs at least one ring.');

                return;
            }
            foreach ($rings as $ring) {
                if (! self::isClosedRing($ring)) {
                    $fail('Each ring in :attribute needs four or more [longitude, latitude] positions, ending where it starts.');

                    return;
                }
            }
        }
    }

    private static function isClosedRing(mixed $ring): bool
    {
        if (! is_array($ring) || count($ring) < 4) {
            return false;
        }
        foreach ($ring as $position) {
            if (! is_array($position) || count($position) < 2
                || ! is_numeric($position[0]) || ! is_numeric($position[1])
                || abs($position[0]) > 180 || abs($position[1]) > 90) {
                return false;
            }
        }
        $first = $ring[0];
        $last = $ring[count($ring) - 1];

        return (float) $first[0] === (float) $last[0] && (float) $first[1] === (float) $last[1];
    }
}
