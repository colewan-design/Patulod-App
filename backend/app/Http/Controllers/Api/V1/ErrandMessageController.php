<?php

namespace App\Http\Controllers\Api\V1;

use App\Events\MessageSent;
use App\Exceptions\ErrandConflict;
use App\Http\Controllers\Controller;
use App\Http\Requests\SendMessageRequest;
use App\Http\Resources\MessageResource;
use App\Models\Errand;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Support\Facades\Gate;

/**
 * The conversation between an errand's customer and its rider (plan §5).
 * Until Reverb arrives the apps ask for what's new with `after`, the id of
 * the last message they have.
 */
class ErrandMessageController extends Controller
{
    /** Oldest first: the latest 200, or everything after `after`. */
    public function index(Request $request, Errand $errand): AnonymousResourceCollection
    {
        Gate::authorize('converse', $errand);
        $data = $request->validate(['after' => ['sometimes', 'integer', 'min:0']]);

        $messages = $errand->messages()
            ->when(isset($data['after']), fn ($query) => $query->where('id', '>', $data['after']))
            ->latest('id')
            ->limit(200)
            ->get()
            ->reverse()
            ->values();

        return MessageResource::collection($messages);
    }

    public function store(SendMessageRequest $request, Errand $errand): JsonResponse
    {
        Gate::authorize('converse', $errand);
        if (! $errand->acceptsMessages()) {
            throw new ErrandConflict('This conversation has closed.');
        }

        $message = $errand->messages()->create([
            'sender_id' => $request->user()->id,
            'body' => $request->validated('body'),
        ]);
        MessageSent::dispatch($message);

        return (new MessageResource($message))->response()->setStatusCode(201);
    }
}
