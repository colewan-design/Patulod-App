<?php

namespace App\Events;

use App\Models\Offer;
use Illuminate\Broadcasting\InteractsWithSockets;
use Illuminate\Broadcasting\PrivateChannel;
use Illuminate\Contracts\Broadcasting\ShouldBroadcast;
use Illuminate\Contracts\Events\ShouldDispatchAfterCommit;
use Illuminate\Foundation\Events\Dispatchable;
use Illuminate\Queue\SerializesModels;

/**
 * An offer was sent, changed, withdrawn, or closed because its rider took
 * another errand. Told to the errand's customer (their offer list changed)
 * and to the rider who sent it.
 */
class OfferChanged implements ShouldBroadcast, ShouldDispatchAfterCommit
{
    use Dispatchable, InteractsWithSockets, SerializesModels;

    /** True the first time the rider sends it: the customer is told "new offer". */
    public function __construct(public Offer $offer, public bool $isNew = false) {}

    /** @return list<PrivateChannel> */
    public function broadcastOn(): array
    {
        return [
            new PrivateChannel("users.{$this->offer->errand->customer_id}"),
            new PrivateChannel("users.{$this->offer->rider_id}"),
        ];
    }

    public function broadcastAs(): string
    {
        return 'offer.changed';
    }

    /** @return array{errand_id: int, offer_id: int, status: string} */
    public function broadcastWith(): array
    {
        return ['errand_id' => $this->offer->errand_id, 'offer_id' => $this->offer->id, 'status' => $this->offer->status->value];
    }
}
