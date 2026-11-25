<?php

namespace App\Models;

use App\Enums\CodePurpose;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\MassPrunable;
use Illuminate\Database\Eloquent\Model;

#[Fillable(['email', 'purpose', 'code_hash', 'attempts', 'expires_at', 'consumed_at'])]
class OneTimeCode extends Model
{
    use MassPrunable;

    /** Codes are kept a day past expiry (for the resend wait and support questions), then deleted. */
    public function prunable(): Builder
    {
        return static::where('expires_at', '<', now()->subDay());
    }

    protected function casts(): array
    {
        return [
            'purpose' => CodePurpose::class,
            'expires_at' => 'datetime',
            'consumed_at' => 'datetime',
        ];
    }
}
