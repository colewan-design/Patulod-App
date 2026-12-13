<?php

namespace App\Http\Resources;

use App\Models\UserBlock;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * Someone this person blocked. A rider who blocked a customer from the feed
 * never saw their name, so they get the errand's code instead.
 *
 * @mixin UserBlock
 */
class BlockResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $wasTheirCustomer = $this->errand->customer_id === $this->blocked_id;
        $nameKnown = ! $wasTheirCustomer || $this->errand->rider_id === $this->blocker_id;

        return [
            'user_id' => $this->blocked_id,
            'name' => $nameKnown ? $this->blocked->firstName() : null,
            'as' => $wasTheirCustomer ? 'customer' : 'rider',
            'code' => $this->errand->code,
            'blocked_at' => $this->created_at->toIso8601String(),
        ];
    }
}
