<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

/**
 * A place Komyuter serves (plan §7): Baguio City and La Trinidad to start.
 * The boundary is a GeoJSON Polygon or MultiPolygon. Until PostGIS arrives
 * with dispatch (stack.md §5), containment is checked here in PHP.
 */
#[Fillable(['name', 'slug', 'enabled', 'boundary'])]
class ServiceArea extends Model
{
    protected function casts(): array
    {
        return [
            'enabled' => 'boolean',
            'boundary' => 'array',
        ];
    }

    /** Whether the point lies inside the boundary (holes respected). */
    public function contains(float $latitude, float $longitude): bool
    {
        $polygons = match ($this->boundary['type'] ?? null) {
            'Polygon' => [$this->boundary['coordinates']],
            'MultiPolygon' => $this->boundary['coordinates'],
            default => [],
        };

        foreach ($polygons as $rings) {
            if (! self::inRing($rings[0], $longitude, $latitude)) {
                continue;
            }
            $inHole = false;
            foreach (array_slice($rings, 1) as $hole) {
                $inHole = $inHole || self::inRing($hole, $longitude, $latitude);
            }
            if (! $inHole) {
                return true;
            }
        }

        return false;
    }

    /** Ray casting over one ring of [lng, lat] positions. */
    private static function inRing(array $ring, float $x, float $y): bool
    {
        $inside = false;
        $count = count($ring);
        for ($i = 0, $j = $count - 1; $i < $count; $j = $i++) {
            [$xi, $yi] = $ring[$i];
            [$xj, $yj] = $ring[$j];
            if ((($yi > $y) !== ($yj > $y)) && ($x < ($xj - $xi) * ($y - $yi) / ($yj - $yi) + $xi)) {
                $inside = ! $inside;
            }
        }

        return $inside;
    }
}
