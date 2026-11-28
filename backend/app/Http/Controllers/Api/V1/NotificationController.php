<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\NotificationResource;
use App\Models\User;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Notifications\DatabaseNotification;
use Illuminate\Validation\Rule;

/**
 * The in-app history of errand news (plan §5, "Receive ... notifications"),
 * one per app: `app` is "customer" or "rider", since one account can be both.
 * Works without Firebase; pushes are the same notices sent to the phone.
 */
class NotificationController extends Controller
{
    private const LATEST = 50;

    /** The latest 50 notices, newest first, and how many are unread. */
    public function index(Request $request): JsonResponse
    {
        $notices = $this->noticesFor($request->user(), $this->app($request));

        return response()->json([
            'unread' => (clone $notices)->whereNull('read_at')->count(),
            'notifications' => NotificationResource::collection($notices->latest()->limit(self::LATEST)->get()),
        ]);
    }

    /** Only the unread count: cheap enough to ask with every refresh. */
    public function unread(Request $request): JsonResponse
    {
        return response()->json([
            'unread' => $this->noticesFor($request->user(), $this->app($request))->whereNull('read_at')->count(),
        ]);
    }

    /** Opening the list reads it: every unread notice for that app is marked read. */
    public function read(Request $request): Response
    {
        $this->noticesFor($request->user(), $this->app($request))
            ->whereNull('read_at')
            ->update(['read_at' => now()]);

        return response()->noContent();
    }

    /** @return Builder<DatabaseNotification> */
    private function noticesFor(User $user, string $app): Builder
    {
        return DatabaseNotification::query()->whereMorphedTo('notifiable', $user)->where('data->app', $app);
    }

    private function app(Request $request): string
    {
        return $request->validate(['app' => ['required', Rule::in(['customer', 'rider'])]])['app'];
    }
}
