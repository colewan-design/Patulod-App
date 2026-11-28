<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Response;

/**
 * Where the apps connect for live updates: the Reverb app key (public, as
 * Pusher-protocol keys are) and the host, port and scheme. 204 when this
 * server doesn't broadcast, and the apps keep re-reading on a timer instead.
 */
class RealtimeController extends Controller
{
    public function __invoke(): JsonResponse|Response
    {
        if (config('broadcasting.default') !== 'reverb') {
            return response()->noContent();
        }

        return response()->json([
            'key' => config('broadcasting.connections.reverb.key'),
            'host' => config('patulod.realtime.host'),
            'port' => config('patulod.realtime.port'),
            'scheme' => config('patulod.realtime.scheme'),
            'auth_path' => 'broadcasting/auth',
        ]);
    }
}
