<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\DeviceToken;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Validation\Rule;
use Laravel\Sanctum\PersonalAccessToken;

/**
 * The phone's push token (stack.md: POST /devices/push-token). The apps send
 * it after sign-in and whenever Firebase rotates it. A token moves to whoever
 * registered it last, so a shared phone never gets someone else's pushes.
 */
class DeviceTokenController extends Controller
{
    public function update(Request $request): Response
    {
        $data = $request->validate([
            'token' => ['required', 'string', 'max:512'],
            'app' => ['required', Rule::in(['customer', 'rider'])],
        ]);
        $accessToken = $request->user()->currentAccessToken();

        DeviceToken::updateOrCreate(['token' => $data['token']], [
            'user_id' => $request->user()->id,
            'personal_access_token_id' => $accessToken instanceof PersonalAccessToken ? $accessToken->id : null,
            'app' => $data['app'],
        ]);

        return response()->noContent();
    }

    /** Stops pushes to this phone, e.g. when the person turns notifications off. */
    public function destroy(Request $request): Response
    {
        $data = $request->validate(['token' => ['required', 'string', 'max:512']]);
        DeviceToken::where('token', $data['token'])->where('user_id', $request->user()->id)->delete();

        return response()->noContent();
    }
}
