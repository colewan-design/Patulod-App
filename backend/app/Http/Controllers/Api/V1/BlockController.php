<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\BlockResource;
use App\Models\Errand;
use App\Services\Blocks;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Gate;

/** The people someone doesn't want to be matched with again (plan §9). Blocking starts from an errand. */
class BlockController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        return BlockResource::collection($request->user()->blocks()->with(['blocked', 'errand'])->get());
    }

    /** Blocks the other side of this errand. Blocking someone twice changes nothing. */
    public function store(Request $request, Errand $errand, Blocks $blocks): Response
    {
        Gate::authorize('report', $errand);
        $data = $request->validate(['offer_id' => ['sometimes', 'nullable', 'integer']]);
        $other = $errand->otherSideFor($request->user(), $data['offer_id'] ?? null);
        abort_if($other === null, 422, "There's nobody on this errand to block yet.");

        $blocks->block($request->user(), $other, $errand);

        return response()->noContent();
    }

    public function destroy(Request $request, int $user, Blocks $blocks): Response
    {
        $blocks->unblock($request->user(), $user);

        return response()->noContent();
    }
}
