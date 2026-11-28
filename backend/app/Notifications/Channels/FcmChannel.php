<?php

namespace App\Notifications\Channels;

use App\Models\DeviceToken;
use App\Models\User;
use App\Notifications\PushNotice;
use App\Services\Fcm;

/** Delivers a PushNotice to every phone the person registered for that app. */
class FcmChannel
{
    public function __construct(private Fcm $fcm) {}

    public function send(User $notifiable, PushNotice $notice): void
    {
        $message = $notice->toFcm($notifiable);

        $notifiable->deviceTokens()
            ->where('app', $notice->app)
            ->each(function (DeviceToken $device) use ($message): void {
                if (! $this->fcm->send($device->token, $message)) {
                    $device->delete();
                }
            });
    }
}
