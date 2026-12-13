<?php

namespace App\Mail;

use App\Enums\CodePurpose;
use Illuminate\Mail\Mailable;
use Illuminate\Mail\Mailables\Content;
use Illuminate\Mail\Mailables\Envelope;

/** The sign-in code email. The code leads the subject so it shows in the notification. */
class OneTimeCodeMail extends Mailable
{
    public function __construct(
        public readonly string $code,
        public readonly CodePurpose $purpose,
        public readonly int $minutes,
    ) {}

    public function envelope(): Envelope
    {
        return new Envelope(subject: "{$this->code} is your Komyuter code");
    }

    public function content(): Content
    {
        return new Content(
            view: 'mail.one-time-code',
            text: 'mail.one-time-code-text',
            with: [
                'intro' => $this->purpose === CodePurpose::AdminLogin
                    ? 'Use this code to finish signing in to the Komyuter admin portal.'
                    : 'Use this code to sign in to Komyuter.',
            ],
        );
    }
}
