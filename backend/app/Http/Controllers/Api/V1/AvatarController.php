<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Http\Resources\UserResource;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * Profile photos (plan §5.1). Kept on the private disk. A person's photo is
 * seen by themselves and by whoever shares an errand with them: their rider,
 * riders who offered on their errand, or the customer they carry one for.
 */
class AvatarController extends Controller
{
    private const DISK = 'local';

    public function store(Request $request): UserResource
    {
        $data = $request->validate(['photo' => ['required', 'file', 'image', 'mimes:jpg,jpeg,png,webp', 'max:8192']]);
        $user = $request->user();
        $previous = $user->avatar_path;

        $user->forceFill([
            'avatar_path' => $data['photo']->store("avatars/{$user->id}", self::DISK),
            'avatar_updated_at' => now(),
        ])->save();
        if ($previous !== null) {
            Storage::disk(self::DISK)->delete($previous);
        }

        return new UserResource($user->load('roles', 'riderProfile'));
    }

    public function destroy(Request $request): UserResource
    {
        $user = $request->user();
        if ($user->avatar_path !== null) {
            Storage::disk(self::DISK)->delete($user->avatar_path);
            $user->forceFill(['avatar_path' => null, 'avatar_updated_at' => null])->save();
        }

        return new UserResource($user->load('roles', 'riderProfile'));
    }

    /** The photo itself. A new photo gets a new URL, so phones may keep this one a day. */
    public function show(Request $request, User $user): StreamedResponse
    {
        abort_unless($user->avatar_path !== null && $request->user()->sharesAnErrandWith($user), 404);
        $disk = Storage::disk(self::DISK);
        abort_unless($disk->exists($user->avatar_path), 404);

        return $disk->response($user->avatar_path, null, [
            'Cache-Control' => 'private, max-age=86400',
            'X-Content-Type-Options' => 'nosniff',
        ]);
    }
}
