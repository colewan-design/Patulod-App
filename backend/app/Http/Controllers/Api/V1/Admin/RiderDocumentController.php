<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Http\Controllers\Controller;
use App\Models\AdminAuditLog;
use App\Models\RiderDocument;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * One verification photo. The route needs an admin session and a valid,
 * unexpired signature, and every look is logged (stack.md §9).
 */
class RiderDocumentController extends Controller
{
    public function show(Request $request, RiderDocument $riderDocument): StreamedResponse
    {
        $disk = Storage::disk('local');
        abort_unless($disk->exists($riderDocument->path), 404);

        AdminAuditLog::record($request->user(), 'rider_document.viewed', $riderDocument->riderProfile, null, [
            'document' => $riderDocument->type->value,
        ]);

        return $disk->response($riderDocument->path, null, [
            'Content-Type' => $riderDocument->mime,
            'Cache-Control' => 'private, no-store, max-age=0',
            'X-Content-Type-Options' => 'nosniff',
        ]);
    }
}
