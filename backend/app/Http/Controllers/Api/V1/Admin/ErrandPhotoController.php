<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Http\Controllers\Controller;
use App\Models\AdminAuditLog;
use App\Models\ErrandPhoto;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * One errand photo, for moderation. Like verification photos, the route needs
 * an admin session and a valid, unexpired signature, and every look is logged.
 */
class ErrandPhotoController extends Controller
{
    public function show(Request $request, ErrandPhoto $errandPhoto): StreamedResponse
    {
        $disk = Storage::disk('local');
        abort_unless($disk->exists($errandPhoto->path), 404);

        AdminAuditLog::record($request->user(), 'errand_photo.viewed', $errandPhoto->errand, null, [
            'photo' => $errandPhoto->id,
            'kind' => $errandPhoto->kind->value,
        ]);

        return $disk->response($errandPhoto->path, null, [
            'Content-Type' => $errandPhoto->mime,
            'Cache-Control' => 'private, no-store, max-age=0',
            'X-Content-Type-Options' => 'nosniff',
        ]);
    }
}
