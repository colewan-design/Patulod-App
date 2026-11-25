<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * One consequential administrator action, or one look at sensitive data
 * (plan §5.3, stack.md §9). Rows are only ever added.
 */
#[Fillable(['admin_id', 'action', 'subject_type', 'subject_id', 'reason', 'meta', 'ip'])]
class AdminAuditLog extends Model
{
    public const UPDATED_AT = null;

    protected function casts(): array
    {
        return ['meta' => 'array'];
    }

    /** @return BelongsTo<User, $this> */
    public function admin(): BelongsTo
    {
        return $this->belongsTo(User::class, 'admin_id');
    }

    public static function record(User $admin, string $action, ?Model $subject = null, ?string $reason = null, array $meta = []): self
    {
        return self::create([
            'admin_id' => $admin->id,
            'action' => $action,
            'subject_type' => $subject ? class_basename($subject) : null,
            'subject_id' => $subject?->getKey(),
            'reason' => $reason,
            'meta' => $meta ?: null,
            'ip' => request()?->ip(),
        ]);
    }
}
