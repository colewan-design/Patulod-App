<?php

namespace App\Mail;

use App\Models\User;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Mail\Mailable;
use Illuminate\Mail\Mailables\Content;
use Illuminate\Mail\Mailables\Envelope;

/**
 * Tells the old address that the account moved, in case it wasn't the owner
 * who did it. Doesn't name the new address: whoever reads this mailbox now
 * may not be the person. The account number is how support finds the account.
 */
class EmailChangedMail extends Mailable implements ShouldQueue
{
    use Queueable;

    public readonly int $account;

    public function __construct(User $user)
    {
        $this->account = $user->id;
    }

    public function envelope(): Envelope
    {
        return new Envelope(subject: 'Your Komyuter email address was changed');
    }

    public function content(): Content
    {
        return new Content(
            view: 'mail.email-changed',
            text: 'mail.email-changed-text',
            with: ['support' => config('patulod.support_email')],
        );
    }
}
