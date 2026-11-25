<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Http\Controllers\Controller;
use App\Http\Requests\Admin\UpdateServiceAreaRequest;
use App\Http\Resources\ServiceAreaResource;
use App\Models\AdminAuditLog;
use App\Models\ServiceArea;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

/** Service-area configuration (plan §5.3, §7): switch areas on and off, adjust their boundaries. */
class ServiceAreaController extends Controller
{
    public function index(): AnonymousResourceCollection
    {
        return ServiceAreaResource::collection(ServiceArea::orderBy('name')->get());
    }

    public function update(UpdateServiceAreaRequest $request, ServiceArea $serviceArea): ServiceAreaResource
    {
        $serviceArea->fill($request->validated());
        $changed = array_keys($serviceArea->getDirty());
        $serviceArea->save();

        if ($changed !== []) {
            AdminAuditLog::record($request->user(), 'service_area.updated', $serviceArea, null, [
                'changed' => $changed,
                'enabled' => $serviceArea->enabled,
            ]);
        }

        return new ServiceAreaResource($serviceArea);
    }
}
