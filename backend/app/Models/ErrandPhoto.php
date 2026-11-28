<?php

namespace App\Models;

use App\Enums\ErrandPhotoKind;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * A photo on an errand: the customer's reference, or the rider's proof of
 * pickup or completion. The file is on the private disk; see App\Services\ErrandPhotos.
 */
#[Fillable(['uploader_id', 'kind', 'path', 'mime', 'size'])]
class ErrandPhoto extends Model
{
    public const UPDATED_AT = null;

    protected function casts(): array
    {
        return ['kind' => ErrandPhotoKind::class];
    }

    /** @return BelongsTo<Errand, $this> */
    public function errand(): BelongsTo
    {
        return $this->belongsTo(Errand::class);
    }

    /** @return BelongsTo<User, $this> */
    public function uploader(): BelongsTo
    {
        return $this->belongsTo(User::class, 'uploader_id');
    }
}
