<?php

namespace App\Http\Resources;

use App\Models\Message;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * One message, as either side of the errand sees it. `mine` says which
 * bubble it is; names come from the errand itself.
 *
 * @mixin Message
 */
class MessageResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'body' => $this->body,
            'sent_at' => $this->created_at->toIso8601String(),
            'mine' => $this->sender_id === $request->user()?->id,
        ];
    }
}
