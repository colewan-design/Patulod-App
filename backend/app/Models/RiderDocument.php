<?php

namespace App\Models;

use App\Enums\RiderDocumentType;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

#[Fillable(['type', 'path', 'mime', 'size'])]
class RiderDocument extends Model
{
    protected function casts(): array
    {
        return ['type' => RiderDocumentType::class];
    }

    /** @return BelongsTo<RiderProfile, $this> */
    public function riderProfile(): BelongsTo
    {
        return $this->belongsTo(RiderProfile::class);
    }
}
