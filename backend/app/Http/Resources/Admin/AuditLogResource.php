<?php

namespace App\Http\Resources\Admin;

use App\Models\AdminAuditLog;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/** @mixin AdminAuditLog */
class AuditLogResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'action' => $this->action,
            'admin' => $this->admin?->only(['id', 'name', 'email']),
            'subject_type' => $this->subject_type,
            'subject_id' => $this->subject_id,
            'reason' => $this->reason,
            'meta' => $this->meta,
            'ip' => $this->ip,
            'created_at' => $this->created_at?->toIso8601String(),
        ];
    }
}
