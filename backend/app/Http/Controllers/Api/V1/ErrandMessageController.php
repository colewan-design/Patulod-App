<?php

namespace App\Http\Controllers\Api\V1;

use App\Events\MessageSent;
use App\Exceptions\ErrandConflict;
use App\Http\Controllers\Controller;
use App\Http\Requests\SendMessageRequest;
use App\Http\Resources\MessageResource;
use App\Models\Errand;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Gate;
use Illuminate\Validation\ValidationException;

/**
 * The conversation between an errand's customer and its rider (plan §5).
 * The apps ask for what's new with `after`, the id of the last message they
 * have, and say how far they have read so the errand can show an unread count.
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

    /**
     * This person has seen the conversation up to `message_id`. The marker
     * only moves forward, and never past the newest message, so the unread
     * count on the errand stays honest.
     */
    public function read(Request $request, Errand $errand): Response
    {
        Gate::authorize('converse', $errand);
        $data = $request->validate(['message_id' => ['required', 'integer', 'min:1']]);

        $upTo = min($data['message_id'], (int) $errand->messages()->max('id'));
        $column = $errand->readMarkerColumnFor($request->user());
        Errand::whereKey($errand->id)
            ->where(fn ($marker) => $marker->whereNull($column)->orWhere($column, '<', $upTo))
            ->toBase()
            ->update([$column => $upTo]);

        return response()->noContent();
    }

    public function store(SendMessageRequest $request, Errand $errand): JsonResponse
    {
        Gate::authorize('converse', $errand);
        if (! $errand->acceptsMessages()) {
            throw new ErrandConflict('This conversation has closed.');
        }
        $this->refuseRepeats($request->user(), $errand, $request->validated('body'));

        $message = $errand->messages()->create([
            'sender_id' => $request->user()->id,
            'body' => $request->validated('body'),
        ]);
        MessageSent::dispatch($message);

        return (new MessageResource($message))->response()->setStatusCode(201);
    }

    /** Anti-spam (plan §9): the same words, over and over, within a few minutes. */
    private function refuseRepeats(User $sender, Errand $errand, string $body): void
    {
        $same = $errand->messages()
            ->where('sender_id', $sender->id)
            ->where('created_at', '>=', now()->subMinutes(config('patulod.messages.repeat_window_minutes')))
            ->where('body', $body)
            ->count();
        if ($same >= config('patulod.messages.max_repeats')) {
            throw ValidationException::withMessages(['body' => 'You already sent that. Give them a moment to answer.']);
        }
    }
}
