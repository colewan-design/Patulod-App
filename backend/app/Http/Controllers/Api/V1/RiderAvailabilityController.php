<?php

namespace App\Http\Controllers\Api\V1;

use App\Exceptions\RiderStatusConflict;
use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/** Available / Unavailable (plan §5.2). Approved riders only, enforced by the route's `role:rider`. */
class RiderAvailabilityController extends Controller
{
    public function __invoke(Request $request): JsonResponse
    {
        $data = $request->validate(['available' => ['required', 'boolean']]);

        $profile = $request->user()->riderProfile;
        if ($data['available'] && $profile->licenseExpired()) {
            throw new RiderStatusConflict('Your license has expired. Send your renewed license to take errands again.');
        }
        $profile->update(['is_available' => $data['available']]);

        return response()->json(['is_available' => $profile->is_available]);
    }
}
