<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\UserResource;
use App\Models\RiderProfile;
use App\Services\RiderLicenses;
use Illuminate\Http\Request;

/** An approved rider's renewed license: its new expiry date and a photo, for an administrator to check. */
class RiderLicenseController extends Controller
{
    public function __invoke(Request $request, RiderLicenses $licenses): UserResource
    {
        $rider = $request->user();
        // Later than the one on file, and not over already.
        $after = max(RiderProfile::licenseToday()->toDateString(), $rider->riderProfile->license_expires_on->toDateString());
        $data = $request->validate([
            'license_expires_on' => ['required', 'date_format:Y-m-d', "after:{$after}"],
            'license_photo' => ['required', 'file', 'image', 'mimes:jpg,jpeg,png,webp', 'max:8192'],
        ], [
            'license_expires_on.after' => 'Enter the expiry date on your renewed license. This one is the old date, or has passed.',
        ]);

        $licenses->submitRenewal($rider, $data['license_expires_on'], $request->file('license_photo'));

        return new UserResource($rider->load('roles'));
    }
}
