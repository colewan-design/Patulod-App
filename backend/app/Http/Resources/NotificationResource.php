<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Notifications\DatabaseNotification;

/**
 * One entry of the in-app history: what happened, which errand it concerns
 * (to open it), and whether it has been seen.
 *
 * @mixin DatabaseNotification
 */
class NotificationResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'title' => $this->data['title'] ?? '',
            'body' => $this->data['body'] ?? '',
            'errand_id' => $this->data['errand_id'] ?? null,
            'code' => $this->data['code'] ?? null,
            'read' => $this->read_at !== null,
            'at' => $this->created_at->toIso8601String(),
        ];
    }
}
