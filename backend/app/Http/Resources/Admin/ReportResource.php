<?php

namespace App\Http\Resources\Admin;

use App\Models\Report;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/**
 * A report for the administrators. The detail adds who closed it and the
 * reported person's other reports (`earlier`).
 *
 * @mixin Report
 */
class ReportResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $person = fn (?User $user): ?array => $user === null ? null : [
            ...$user->only(['id', 'name', 'email', 'mobile']),
            'suspended' => $user->isSuspended(),
        ];

        return [
            'id' => $this->id,
            'status' => $this->status->value,
            'reason' => $this->reason->value,
            'details' => $this->details,
            'reporter_role' => $this->reporter_role,
            'reporter' => $person($this->reporter),
            'reported' => $person($this->reported),
            'errand' => [
                'id' => $this->errand->id,
                'code' => $this->errand->code,
                'category' => $this->errand->category->value,
                'status' => $this->errand->status->value,
                'description' => $this->errand->description,
                'message_count' => $this->when(isset($this->errand->messages_count), fn () => (int) $this->errand->messages_count),
            ],
            'filed_at' => $this->created_at->toIso8601String(),
            'note' => $this->note,
            'closed_at' => $this->closed_at?->toIso8601String(),
            'closed_by' => $this->whenLoaded('closer', fn () => $this->closer?->only(['id', 'name', 'email'])),
            'earlier' => $this->whenLoaded('earlier', fn () => $this->earlier->map(fn (Report $other): array => [
                'id' => $other->id,
                'status' => $other->status->value,
                'reason' => $other->reason->value,
                'code' => $other->errand->code,
                'filed_at' => $other->created_at->toIso8601String(),
            ])->values()),
        ];
    }
}
