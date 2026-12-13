<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/**
 * The motorcycle's make, model and colour, as customers see them on offers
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
        ]);

        $profile = $request->user()->riderProfile;
        $profile->update($data);

        return response()->json([
            'vehicle_model' => $profile->vehicle_model,
            'vehicle_color' => $profile->vehicle_color,
            'plate_number' => $profile->plate_number,
        ]);
    }
}
