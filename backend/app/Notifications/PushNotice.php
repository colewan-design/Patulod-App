<?php

namespace App\Notifications;

use App\Notifications\Channels\FcmChannel;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Notifications\Notification;

/**
 * One push to one person's phones, for one of the two apps. Queued, so a
 * slow or failing Firebase never holds up a request.
 *
 * `channel` is the Android notification channel the apps create: "errands"
 * for offers and progress, "messages" for messages. `data` tells the app
 * which errand to open.
 */
class PushNotice extends Notification implements ShouldQueue
{
    use Queueable;

    /** @param array<string, string> $data */
    public function __construct(
        public string $app,
        public string $title,
        public string $body,
        public string $channel = 'errands',
        public array $data = [],
    ) {}

    /** @return list<class-string> */
    public function via(object $notifiable): array
    {
        return [FcmChannel::class];
    }

    /** @return array{title: string, body: string, channel: string, data: array<string, string>} */
    public function toFcm(object $notifiable): array
    {
        return ['title' => $this->title, 'body' => $this->body, 'channel' => $this->channel, 'data' => $this->data];
    }
}
