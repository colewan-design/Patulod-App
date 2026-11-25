<?php

namespace Database\Seeders;

use App\Models\ServiceArea;
use Illuminate\Database\Seeder;

/**
 * The launch areas (plan §7). The boundaries are the bounding boxes Mapbox
 * Geocoding gives for each place (November 2026): generous rectangles that
 * also take in some neighbouring land. Refine them in the admin portal before
 * launch; the seeder only creates areas that don't exist yet.
 */
class ServiceAreaSeeder extends Seeder
{
    public function run(): void
    {
        $areas = [
            'baguio-city' => ['Baguio City', [120.5438, 16.3575, 120.6360, 16.4345]],
            'la-trinidad' => ['La Trinidad', [120.5436, 16.4286, 120.6591, 16.5137]],
        ];

        foreach ($areas as $slug => [$name, [$west, $south, $east, $north]]) {
            ServiceArea::firstOrCreate(['slug' => $slug], [
                'name' => $name,
                'enabled' => true,
                'boundary' => [
                    'type' => 'Polygon',
                    'coordinates' => [[
                        [$west, $south], [$east, $south], [$east, $north], [$west, $north], [$west, $south],
                    ]],
                ],
            ]);
        }
    }
}
