<?php

namespace App\Services;

use App\Models\ServiceArea;
use Illuminate\Support\Facades\DB;

/**
 * Counts where people wanted Komyuter but it isn't yet, to help decide where
 * to go next. Only the town and the month are kept, never the pin or who asked.
 */
class OutsideAreas
{
    private const ELSEWHERE = 'Elsewhere';

    public function count(float $latitude, float $longitude): void
    {
        foreach (ServiceArea::all() as $area) {
            if ($area->contains($latitude, $longitude)) {
                if (! $area->enabled) {
                    $this->add($area->name);
                }

                return;
            }
        }
        $this->add($this->townAt($latitude, $longitude));
    }

    /** @return list<array{month: string, town: string, requests: int}> the latest months first */
    public function recent(int $months = 6): array
    {
        return DB::table('outside_area_counts')
            ->where('month', '>', now()->startOfMonth()->subMonths($months)->format('Y-m'))
            ->orderByDesc('month')->orderByDesc('requests')->orderBy('town')
            ->get(['month', 'town', 'requests'])
            ->map(fn (object $row): array => ['month' => $row->month, 'town' => $row->town, 'requests' => (int) $row->requests])
            ->all();
    }

    private function townAt(float $latitude, float $longitude): string
    {
        $towns = json_decode(file_get_contents(resource_path('geo/nearby-towns.json')), true, flags: JSON_THROW_ON_ERROR);
        foreach ($towns as $name => $boundary) {
            if (ServiceArea::within($boundary, $latitude, $longitude)) {
                return $name;
            }
        }

        return self::ELSEWHERE;
    }

    private function add(string $town): void
    {
        $row = ['month' => now()->format('Y-m'), 'town' => $town];
        DB::table('outside_area_counts')->insertOrIgnore($row);
        DB::table('outside_area_counts')->where($row)->increment('requests');
    }
}
