<?php

namespace App\Events;

use App\Enums\ErrandPhotoKind;
use App\Enums\ErrandStatus;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcast;
use Illuminate\Contracts\Events\ShouldDispatchAfterCommit;
use Illuminate\Foundation\Events\Dispatchable;
use Illuminate\Queue\SerializesModels;

/**
 * A photo was added to an errand, or a reference photo removed. The apps hear
 * it as `errand.changed` and re-read the errand. A reference photo on an open
 * errand changes the feed, so approved riders hear it too. $added is the new
 * photo, null for a removal.
 */
class ErrandPhotosChanged implements ShouldBroadcast, ShouldDispatchAfterCommit
{
    use Dispatchable, InteractsWithSockets, SerializesModels;

    public function __construct(public Errand $errand, public ErrandPhotoKind $kind, public ?ErrandPhoto $added = null) {}

    /** @return list<PrivateChannel> */
    public function broadcastOn(): array
    {
        $channels = collect([$this->errand->customer_id, $this->errand->rider_id])
            ->filter()
            ->map(fn (int $userId): PrivateChannel => new PrivateChannel("users.{$userId}"))
            ->values()
            ->all();

        if ($this->kind === ErrandPhotoKind::Reference && $this->errand->status === ErrandStatus::Open) {
            $channels[] = new PrivateChannel('riders');
        }

        return $channels;
    }

    public function broadcastAs(): string
    {
        return 'errand.changed';
    }

    /** @return array{errand_id: int, status: string} */
    public function broadcastWith(): array
    {
        return ['errand_id' => $this->errand->id, 'status' => $this->errand->status->value];
    }
}
