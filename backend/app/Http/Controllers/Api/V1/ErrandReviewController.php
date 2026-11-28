<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\ErrandResource;
use App\Models\Errand;
use App\Services\Reviews;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Gate;

/** Rating the other side of a finished errand: 1 to 5 stars and an optional comment. */
class ErrandReviewController extends Controller
{
    /** 201 with the errand, now carrying `my_review`. */
    public function store(Request $request, Errand $errand, Reviews $reviews): JsonResponse
    {
        Gate::authorize('review', $errand);
        $data = $request->validate([
            'rating' => ['required', 'integer', 'between:1,5'],
            'comment' => ['nullable', 'string', 'max:500'],
        ]);

        $reviews->submit($request->user(), $errand, $data['rating'], $data['comment'] ?? null);

        return (new ErrandResource(Errand::presentableTo($request->user(), history: true)->findOrFail($errand->id)))
            ->response()
            ->setStatusCode(201);
    }
}
