<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Requests\AddErrandPhotoRequest;
use App\Http\Resources\ErrandResource;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Services\ErrandPhotos;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Gate;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * Photos on an errand (plan §4): the customer's references while it is open,
 * the rider's proof of pickup and completion while they carry it. Adding and
 * removing answer with the errand, so the app shows the new set at once.
 */
class ErrandPhotoController extends Controller
{
    public function store(AddErrandPhotoRequest $request, Errand $errand, ErrandPhotos $photos): JsonResponse
    {
        Gate::authorize('photograph', $errand);

        $photos->add($request->user(), $errand, $request->kind(), $request->file('photo'));

        return $this->present($request, $errand)->response()->setStatusCode(201);
    }

    /** The photo itself, to whoever may see it. Photos never change, so phones may keep them a day. */
    public function show(Request $request, Errand $errand, ErrandPhoto $photo): StreamedResponse
    {
        Gate::authorize('viewPhoto', [$errand, $photo]);
        $disk = Storage::disk('local');
        abort_unless($disk->exists($photo->path), 404);

        return $disk->response($photo->path, null, [
            'Content-Type' => $photo->mime,
            'Cache-Control' => 'private, max-age=86400',
            'X-Content-Type-Options' => 'nosniff',
        ]);
    }

    public function destroy(Request $request, Errand $errand, ErrandPhoto $photo, ErrandPhotos $photos): ErrandResource
    {
        Gate::authorize('photograph', $errand);

        $photos->remove($request->user(), $errand, $photo);

        return $this->present($request, $errand);
    }

    private function present(Request $request, Errand $errand): ErrandResource
    {
        return new ErrandResource(Errand::presentableTo($request->user(), history: true)->findOrFail($errand->id));
    }
}
