<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * One side's rating of the other after a completed errand (plan §4, step
 * 10): 1 to 5 stars and an optional comment. `reviewer_role` is "customer"
 * when a customer rates their rider, "rider" the other way round.
 */
#[Fillable(['errand_id', 'reviewer_id', 'reviewee_id', 'reviewer_role', 'rating', 'comment'])]
class Review extends Model
{
    protected function casts(): array
    {
        return ['rating' => 'integer'];
    }

    /** @return BelongsTo<Errand, $this> */
    public function errand(): BelongsTo
    {
        return $this->belongsTo(Errand::class);
    }

    /** @return BelongsTo<User, $this> */
    public function reviewer(): BelongsTo
    {
        return $this->belongsTo(User::class, 'reviewer_id');
    }
}
