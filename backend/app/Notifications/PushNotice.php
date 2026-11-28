<?php

namespace App\Notifications;

use App\Notifications\Channels\FcmChannel;
use App\Services\Fcm;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Notifications\Notification;

/**
 * One notice to one person, for one of the two apps. Queued, so a slow or
 * failing Firebase never holds up a request.
 *
 * Errand news ("errands") goes to the in-app history (the notifications
 * table) whether or not Firebase is set up, and to the person's phones once
 * it is. Messages ("messages") are pushed only: each conversation keeps its
 * own unread count. `data` tells the app which errand to open.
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

    /** @return list<string> */
    public function via(object $notifiable): array
    {
        $channels = $this->channel === 'messages' ? [] : ['database'];
        if (app(Fcm::class)->isConfigured()) {
            $channels[] = FcmChannel::class;
        }

        return $channels;
    }

    /** The history entry: which app shows it, what it says, and the errand it opens. */
    public function toDatabase(object $notifiable): array
    {
        return [
            'app' => $this->app,
            'title' => $this->title,
            'body' => $this->body,
            'errand_id' => isset($this->data['errand_id']) ? (int) $this->data['errand_id'] : null,
            'code' => $this->data['code'] ?? null,
        ];
    }

    public function databaseType(object $notifiable): string
    {
        return 'notice';
    }

    /** @return array{title: string, body: string, channel: string, data: array<string, string>} */
    public function toFcm(object $notifiable): array
    {
        return ['title' => $this->title, 'body' => $this->body, 'channel' => $this->channel, 'data' => $this->data];
    }
}
