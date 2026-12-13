<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** One person keeping another out of their errands: see App\Services\Blocks. */
#[Fillable(['blocker_id', 'blocked_id', 'errand_id'])]
class UserBlock extends Model
{
    public const UPDATED_AT = null;

    /** @return BelongsTo<User, $this> */
    public function blocked(): BelongsTo
    {
        return $this->belongsTo(User::class, 'blocked_id');
    }

    /** @return BelongsTo<Errand, $this> The errand it was done from. */
    public function errand(): BelongsTo
    {
        return $this->belongsTo(Errand::class);
    }
}
