<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;

/** The fee suggestion's rates and the item limits (config/patulod.php), so they can change without an app update. */
class ErrandRulesController extends Controller
{
    public function __invoke(): JsonResponse
    {
        return response()->json([
            'fees' => config('patulod.fees'),
            'items' => config('patulod.items'),
        ]);
    }
}
