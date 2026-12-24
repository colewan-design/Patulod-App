<?php

namespace App\Http\Resources;

use App\Enums\RiderStatus;
use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

/** @mixin User */
class UserResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $rider = $this->riderProfile;

        return [
            'id' => $this->id,
            'name' => $this->name,
            'email' => $this->email,
            'mobile' => $this->mobile,
            'roles' => $this->roleNames(),
            'profile_complete' => $this->isProfileComplete(),
            'contact_preference' => $this->contact_preference ?? 'call_or_message',
            'avatar_url' => $this->avatarUrl(),
            'rider' => $rider === null ? null : [
                'status' => $rider->status->value,
                'review_note' => $rider->review_note,
                'is_available' => $rider->is_available,
                'license' => $rider->status !== RiderStatus::Approved ? null : [
                    'expires_on' => $rider->license_expires_on->toDateString(),
                    'state' => match (true) {
                        $rider->licenseExpired() => 'expired',
                        $rider->licenseExpiresSoon() => 'expiring',
                        default => 'ok',
                    },
                    // A renewed one is waiting for an administrator, or why the last was turned down.
                    'renewal_sent' => $rider->renewal_submitted_at !== null,
                    'renewal_note' => $rider->renewal_note,
                ],
            ],
        ];
    }
}
