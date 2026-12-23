<?php

namespace App\Services;

use Illuminate\Http\Client\RequestException;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use RuntimeException;

/**
 * Firebase Cloud Messaging, HTTP v1 (stack.md §2, "Push notifications").
 *
 * Off until a Firebase service account is configured: set FIREBASE_CREDENTIALS
 * to the path of the JSON key from the Firebase console (Project settings →
 * Service accounts). Until then nothing is sent and nothing is queued.
 */
class Fcm
{
    private const SCOPE = 'https://www.googleapis.com/auth/firebase.messaging';

    public function isConfigured(): bool
    {
        return $this->credentials() !== null;
    }

    /**
     * Sends one push to one phone. Returns false when Firebase says the token
     * is gone (the app was uninstalled or the token rotated), so the caller
     * forgets it. Other failures throw, and the queue retries.
     *
     * @param  array{title: string, body: string, channel: string, data: array<string, string>}  $message
     *
     * @throws RequestException
     */
    public function send(string $token, array $message): bool
    {
        $credentials = $this->credentials();
        if ($credentials === null) {
            return true;
        }

        $response = Http::withToken($this->accessToken($credentials))
            ->timeout(10)
            ->post("https://fcm.googleapis.com/v1/projects/{$credentials['project_id']}/messages:send", [
                'message' => [
                    'token' => $token,
                    'notification' => ['title' => $message['title'], 'body' => $message['body']],
                    // An object, so no data is sent as {}: FCM rejects the [] an empty array becomes.
                    'data' => (object) $message['data'],
                    'android' => [
                        'priority' => 'high',
                        'notification' => ['channel_id' => $message['channel']],
                    ],
                ],
            ]);

        if ($response->successful()) {
            return true;
        }
        $errorCode = $response->json('error.details.0.errorCode') ?? $response->json('error.status');
        if ($response->status() === 404 || $errorCode === 'UNREGISTERED') {
            return false;
        }

        $response->throw();

        return true;
    }

    /**
     * A Google OAuth access token for the service account, kept for 50 of its 60 minutes.
     *
     * @param  array{project_id: string, client_email: string, private_key: string, token_uri?: string}  $credentials
     */
    private function accessToken(array $credentials): string
    {
        return Cache::remember('fcm.access_token.'.$credentials['client_email'], now()->addMinutes(50), function () use ($credentials): string {
            $tokenUri = $credentials['token_uri'] ?? 'https://oauth2.googleapis.com/token';
            $now = time();
            $unsigned = $this->base64Url(json_encode(['alg' => 'RS256', 'typ' => 'JWT']))
                .'.'.$this->base64Url(json_encode([
                    'iss' => $credentials['client_email'],
                    'scope' => self::SCOPE,
                    'aud' => $tokenUri,
                    'iat' => $now,
                    'exp' => $now + 3600,
                ]));
            if (! openssl_sign($unsigned, $signature, $credentials['private_key'], OPENSSL_ALGO_SHA256)) {
                throw new RuntimeException('The Firebase service account key could not sign a request.');
            }

            return Http::asForm()->post($tokenUri, [
                'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
                'assertion' => $unsigned.'.'.$this->base64Url($signature),
            ])->throw()->json('access_token');
        });
    }

    /** @return array{project_id: string, client_email: string, private_key: string, token_uri?: string}|null */
    private function credentials(): ?array
    {
        $path = config('services.fcm.credentials');
        if (blank($path) || ! is_file($path)) {
            return null;
        }
        $credentials = json_decode((string) file_get_contents($path), true);

        return is_array($credentials) && filled($credentials['project_id'] ?? null)
            && filled($credentials['client_email'] ?? null) && filled($credentials['private_key'] ?? null)
            ? $credentials
            : null;
    }

    private function base64Url(string $bytes): string
    {
        return rtrim(strtr(base64_encode($bytes), '+/', '-_'), '=');
    }
}
