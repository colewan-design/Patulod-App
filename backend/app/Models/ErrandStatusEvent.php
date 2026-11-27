<?php

namespace App\Models;

use App\Enums\ErrandStatus;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * One change of an errand's status: from what, to what, by whom, and why
 * (plan §9: an event history for acceptance, status changes and
 * cancellations). Rows are only ever added.
 */
#[Fillable(['from_status', 'to_status', 'actor_id', 'actor_role', 'reason'])]
class ErrandStatusEvent extends Model
{
    public const UPDATED_AT = null;

    protected function casts(): array
    {
        return [
            'from_status' => ErrandStatus::class,
            'to_status' => ErrandStatus::class,
        ];
    }

    /** @return BelongsTo<Errand, $this> */
    public function errand(): BelongsTo
    {
        return $this->belongsTo(Errand::class);
    }

    /** @return BelongsTo<User, $this> */
    public function actor(): BelongsTo
    {
        return $this->belongsTo(User::class, 'actor_id');
    }
}
