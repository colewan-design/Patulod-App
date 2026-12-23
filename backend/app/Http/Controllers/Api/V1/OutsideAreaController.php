<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Services\OutsideAreas;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

/** The customer app, when someone picks a place Komyuter doesn't serve. Only the town is counted. */
class OutsideAreaController extends Controller
{
    public function __invoke(Request $request, OutsideAreas $outside): Response
    {
        $pin = $request->validate([
            'latitude' => ['required', 'numeric', 'between:-90,90'],
            'longitude' => ['required', 'numeric', 'between:-180,180'],
        ]);
        $outside->count((float) $pin['latitude'], (float) $pin['longitude']);

        return response()->noContent();
    }
}
