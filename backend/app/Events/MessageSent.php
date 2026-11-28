<?php

namespace App\Events;

use App\Models\Message;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcast;
use Illuminate\Contracts\Events\ShouldDispatchAfterCommit;
use Illuminate\Foundation\Events\Dispatchable;
use Illuminate\Queue\SerializesModels;

/**
 * A new message about an errand. Told to both its customer and its rider (the
 * sender's other devices too); the apps fetch it by id, so the text never
 * travels over the socket.
 */
class MessageSent implements ShouldBroadcast, ShouldDispatchAfterCommit
{
    use Dispatchable, InteractsWithSockets, SerializesModels;

    public function __construct(public Message $message) {}

    /** @return list<PrivateChannel> */
    public function broadcastOn(): array
    {
        $errand = $this->message->errand;

        return collect([$errand->customer_id, $errand->rider_id])
            ->filter()
            ->map(fn (int $userId): PrivateChannel => new PrivateChannel("users.{$userId}"))
            ->values()
            ->all();
    }

    public function broadcastAs(): string
    {
        return 'message.sent';
    }

    /** @return array{errand_id: int, message_id: int} */
    public function broadcastWith(): array
    {
        return ['errand_id' => $this->message->errand_id, 'message_id' => $this->message->id];
    }
}
