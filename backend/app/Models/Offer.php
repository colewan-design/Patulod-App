<?php

namespace App\Models;

use App\Enums\OfferStatus;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * A rider's quote on an open errand: their own fee, how long, and a note
 * (plan §4, step 3). Fees are integer centavos.
 */
#[Fillable(['rider_id', 'status', 'fee', 'minutes', 'note'])]
class Offer extends Model
{
    protected function casts(): array
    {
        return [
            'status' => OfferStatus::class,
            'fee' => 'integer',
            'minutes' => 'integer',
        ];
    }

    /** @return BelongsTo<Errand, $this> */
    public function errand(): BelongsTo
    {
        return $this->belongsTo(Errand::class);
    }

    /** @return BelongsTo<User, $this> */
    public function rider(): BelongsTo
    {
        return $this->belongsTo(User::class, 'rider_id');
    }
}
