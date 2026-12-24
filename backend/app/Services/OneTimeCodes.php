<?php

namespace App\Services;

use App\Enums\CodePurpose;
use App\Mail\OneTimeCodeMail;
use App\Models\OneTimeCode;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Mail;
use Illuminate\Validation\ValidationException;
use Symfony\Component\HttpKernel\Exception\HttpException;
use Symfony\Component\Mailer\Exception\TransportExceptionInterface;

/**
 * Emailed one-time codes: six digits, good for ten minutes, five tries, one
 * use. Asking again retires the previous code. Only a keyed hash is stored,
 * so a copy of the database holds no usable codes.
 */
class OneTimeCodes
{
    public const LENGTH = 6;

    public const TTL_MINUTES = 10;

    public const MAX_ATTEMPTS = 5;

    public const RESEND_SECONDS = 60;

    public function issue(string $email, CodePurpose $purpose): void
    {
        $email = self::normalize($email);
        if ($purpose === CodePurpose::SignIn && ReviewAccounts::includes($email)) {
            return; // They have a fixed code, and nobody reads that address.
        }

        $latest = OneTimeCode::where('email', $email)->where('purpose', $purpose->value)->latest('id')->first();
        if ($latest && $latest->created_at->gt(now()->subSeconds(self::RESEND_SECONDS))) {
            throw ValidationException::withMessages([
                'email' => 'We just sent a code. Wait a minute before asking for another.',
            ]);
        }

        $code = str_pad((string) random_int(0, 10 ** self::LENGTH - 1), self::LENGTH, '0', STR_PAD_LEFT);

        $record = DB::transaction(function () use ($email, $purpose, $code) {
            OneTimeCode::where('email', $email)->where('purpose', $purpose->value)
                ->whereNull('consumed_at')->update(['consumed_at' => now()]);

            return OneTimeCode::create([
                'email' => $email,
                'purpose' => $purpose,
                'code_hash' => self::hash($email, $purpose, $code),
                'expires_at' => now()->addMinutes(self::TTL_MINUTES),
            ]);
        });

        try {
            Mail::to($email)->send(new OneTimeCodeMail($code, $purpose, self::TTL_MINUTES));
        } catch (TransportExceptionInterface $e) {
            // No email, no code: let the person ask again straight away.
            $record->delete();
            report($e);
            throw new HttpException(503, "We couldn't send the email just now. Try again in a moment.");
        }
    }

    /** True once, for the latest live code. Every wrong guess counts against it. */
    public function verify(string $email, CodePurpose $purpose, string $code): bool
    {
        $email = self::normalize($email);
        if ($purpose === CodePurpose::SignIn && ReviewAccounts::includes($email)) {
            return ReviewAccounts::accepts($email, $code);
        }

        return DB::transaction(function () use ($email, $purpose, $code) {
            $record = OneTimeCode::where('email', $email)->where('purpose', $purpose->value)
                ->whereNull('consumed_at')->where('expires_at', '>', now())
                ->latest('id')->lockForUpdate()->first();

            if ($record === null) {
                return false;
            }

            $record->attempts++;
            $matches = hash_equals($record->code_hash, self::hash($email, $purpose, $code));
            if ($matches || $record->attempts >= self::MAX_ATTEMPTS) {
                $record->consumed_at = now();
            }
            $record->save();

            return $matches;
        });
    }

    public static function normalize(string $email): string
    {
        return mb_strtolower(trim($email));
    }

    private static function hash(string $email, CodePurpose $purpose, string $code): string
    {
        return hash_hmac('sha256', "{$purpose->value}|{$email}|{$code}", (string) config('app.key'));
    }
}
