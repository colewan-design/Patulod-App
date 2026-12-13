<?php

namespace App\Models;

use App\Enums\ReportReason;
use App\Enums\ReportStatus;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * One side of an errand reporting the other (plan §9). Filed and closed
 * through App\Services\Reports. The reported person is never told.
 */
#[Fillable(['errand_id', 'reporter_id', 'reported_id', 'reporter_role', 'reason', 'details', 'status'])]
class Report extends Model
{
    protected function casts(): array
    {
        return [
            'reason' => ReportReason::class,
            'status' => ReportStatus::class,
            'closed_at' => 'datetime',
        ];
    }

    /** @return BelongsTo<Errand, $this> */
    public function errand(): BelongsTo
    {
        return $this->belongsTo(Errand::class);
    }

    /** @return BelongsTo<User, $this> */
    public function reporter(): BelongsTo
    {
        return $this->belongsTo(User::class, 'reporter_id');
    }

    /** @return BelongsTo<User, $this> */
    public function reported(): BelongsTo
    {
        return $this->belongsTo(User::class, 'reported_id');
    }

    /** @return BelongsTo<User, $this> The administrator who closed it. */
    public function closer(): BelongsTo
    {
        return $this->belongsTo(User::class, 'closed_by');
    }
}
