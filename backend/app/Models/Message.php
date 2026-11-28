<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * One message between an errand's customer and its rider (plan §5, "Task-linked
 * in-app messaging"). Messages are never edited.
 */
#[Fillable(['sender_id', 'body'])]
class Message extends Model
{
    public const UPDATED_AT = null;

    /** @return BelongsTo<Errand, $this> */
    public function errand(): BelongsTo
    {
        return $this->belongsTo(Errand::class);
    }

    /** @return BelongsTo<User, $this> */
    public function sender(): BelongsTo
    {
        return $this->belongsTo(User::class, 'sender_id');
    }
}
