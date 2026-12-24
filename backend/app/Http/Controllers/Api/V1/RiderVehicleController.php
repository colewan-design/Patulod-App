<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\RiderProfile;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/**
 * The motorcycle's make, model, year and colour, as customers see them on offers
 * and at the pickup. Approved riders only, enforced by the route's
 * `role:rider`. The plate isn't here: it was checked against the OR/CR, so
 * changing it means applying again.
 */
class RiderVehicleController extends Controller
{
    public function __invoke(Request $request): JsonResponse
    {
        $request->merge([
            'vehicle_model' => is_string($request->vehicle_model) ? trim($request->vehicle_model) : $request->vehicle_model,
            'vehicle_color' => is_string($request->vehicle_color) ? trim($request->vehicle_color) : $request->vehicle_color,
        ]);
        $data = $request->validate([
            'vehicle_model' => ['required', 'string', 'max:60'],
            'vehicle_color' => ['required', 'string', 'max:30'],
            'vehicle_year' => RiderProfile::yearRules(),
        ], RiderProfile::YEAR_MESSAGES);

        $profile = $request->user()->riderProfile;
        // An app from before the year was asked names another motorcycle: the old one's year doesn't fit it.
        if (! array_key_exists('vehicle_year', $data) && $data['vehicle_model'] !== $profile->vehicle_model) {
            $data['vehicle_year'] = null;
        }
        $profile->update($data);

        return response()->json([
            'vehicle_model' => $profile->vehicle_model,
            'vehicle_color' => $profile->vehicle_color,
            'vehicle_year' => $profile->vehicle_year,
            'plate_number' => $profile->plate_number,
        ]);
    }
}
