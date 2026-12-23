<?php

namespace Database\Seeders;

use App\Models\ServiceArea;
use Illuminate\Database\Seeder;

/**
 * The launch areas (plan §7), with their official boundaries
 * (resources/geo). Only creates areas that don't exist yet: administrators
 * can redraw them in the portal.
 */
class ServiceAreaSeeder extends Seeder
{
    public function run(): void
    {
        $boundaries = json_decode(file_get_contents(resource_path('geo/service-areas.json')), true, flags: JSON_THROW_ON_ERROR);

        foreach (['baguio-city' => 'Baguio City', 'la-trinidad' => 'La Trinidad'] as $slug => $name) {
            ServiceArea::firstOrCreate(['slug' => $slug], [
                'name' => $name,
                'enabled' => true,
                'boundary' => $boundaries[$slug],
            ]);
        }
    }
}
