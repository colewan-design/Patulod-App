<?php

namespace App\Events;

use App\Models\Errand;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcast;
use Illuminate\Contracts\Events\ShouldDispatchAfterCommit;
use Illuminate\Foundation\Events\Dispatchable;
use Illuminate\Queue\SerializesModels;

/**
 * An errand moved: posted, assigned, a rider's step, done, cancelled or
 * expired. Told to its customer, its rider, every rider who offered on it
 * and, when the feed of open errands changed, to all approved riders.
 * The apps re-read the errand; the event carries only its id and status.
 */
class ErrandChanged implements ShouldBroadcast, ShouldDispatchAfterCommit
{
    use Dispatchable, InteractsWithSockets, SerializesModels;

    /** @var list<int> riders who offered on it when it changed */
    public array $offeredBy;

    /** $actorId: who made the change, so pushes skip them; null for the system (expiry). */
    public function __construct(public Errand $errand, public bool $feedChanged = false, public ?int $actorId = null)
    {
        $this->offeredBy = $errand->offers()->pluck('rider_id')->all();
    }

    /** @return list<PrivateChannel> */
    public function broadcastOn(): array
    {
        $channels = collect([$this->errand->customer_id, $this->errand->rider_id, ...$this->offeredBy])
            ->filter()
            ->unique()
            ->map(fn (int $userId): PrivateChannel => new PrivateChannel("users.{$userId}"))
            ->values()
            ->all();

        if ($this->feedChanged) {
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
