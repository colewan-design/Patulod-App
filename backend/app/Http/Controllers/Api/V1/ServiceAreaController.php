<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\ServiceAreaResource;
use App\Models\ServiceArea;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

/** The areas Komyuter serves right now. Public: the apps show them before sign-in. */
class ServiceAreaController extends Controller
{
    public function index(): AnonymousResourceCollection
    {
        return ServiceAreaResource::collection(ServiceArea::where('enabled', true)->orderBy('name')->get());
    }
}
