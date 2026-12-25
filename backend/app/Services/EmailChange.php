<?php

namespace App\Services;

use App\Enums\CodePurpose;
use App\Enums\Role;
use App\Exceptions\ErrandConflict;
use App\Mail\EmailChangedMail;
use App\Models\User;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Mail;
use Illuminate\Validation\ValidationException;

/**
 * Moving an account to another email address, from the profile in either app.
 *
 * The code goes to the new address, which proves the person reads it: from
 * then on it is how they sign in. The old address gets a notice but no say,
 * because losing that mailbox is a good reason to be here. Phones that are
 * signed in stay signed in.
 */
class EmailChange
{
    public function __construct(private OneTimeCodes $codes) {}

    /** Says nothing about whether the address has an account: only its owner finds out, in change(). */
    public function requestCode(User $user, string $email): void
    {
        $this->check($user, $email);
        $this->codes->issue($email, CodePurpose::ChangeEmail);
    }

    public function change(User $user, string $email, string $code): User
    {
        $this->check($user, $email);
        if (! $this->codes->verify($email, CodePurpose::ChangeEmail, $code)) {
            throw ValidationException::withMessages(['code' => 'That code is wrong or has expired.']);
        }

        $old = $user->email;
        try {
            // Its own transaction, so a clash undoes only this and nothing around it (PostgreSQL would give up on it all).
            DB::transaction(fn () => $user->forceFill(['email' => OneTimeCodes::normalize($email), 'email_verified_at' => now()])->save());
        } catch (UniqueConstraintViolationException) {
            throw ValidationException::withMessages([
                'email' => 'Another Komyuter account already uses this address. Use a different one, or sign in with this one instead.',
            ]);
        }
        Mail::to($old)->queue(new EmailChangedMail($user));

        return $user;
    }

    private function check(User $user, string $email): void
    {
        if ($user->hasRole(Role::Admin)) {
            // The address is half of the admin portal's sign-in, which the apps have no say in.
            throw new ErrandConflict("An administrator's email can't be changed from the app.");
        }
        if ($user->is_review) {
            throw new ErrandConflict("This is a test account, so its email can't be changed.");
        }
        if (OneTimeCodes::normalize($email) === OneTimeCodes::normalize($user->email)) {
            throw ValidationException::withMessages(['email' => 'Your account already uses this address.']);
        }
    }
}
