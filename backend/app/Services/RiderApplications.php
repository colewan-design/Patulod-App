<?php

namespace App\Services;

use App\Enums\RiderDocumentType;
use App\Enums\RiderStatus;
use App\Enums\Role;
use App\Exceptions\RiderStatusConflict;
use App\Models\AdminAuditLog;
use App\Models\RiderProfile;
use App\Models\User;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;

/**
 * Rider applications and their review (plan §5.2, §5.3).
 *
 * Every decision changes the status, grants or revokes the rider role, and
 * writes the audit log in one transaction, so the three never disagree.
 */
class RiderApplications
{
    private const DISK = 'local';

    /**
     * Sends a first application, or a new one after a rejection.
     *
     * @param  array{vehicle_type: string, plate_number: string, license_number: string, license_expires_on: string, owns_motorcycle?: bool}  $details
     * @param  array<string, UploadedFile>  $photos  keyed by RiderDocumentType value
     */
    public function submit(User $user, array $details, array $photos): RiderProfile
    {
        $current = $user->riderProfile;
        if ($current !== null && ! $current->status->allowsResubmission()) {
            throw new RiderStatusConflict(match ($current->status) {
                RiderStatus::Pending => 'Your application is already being reviewed.',
                RiderStatus::Approved => 'You are already an approved rider.',
                RiderStatus::Suspended => 'Your rider access is suspended. Contact Komyuter support at '.config('patulod.support_email').'.',
                default => 'You cannot apply again right now.',
            });
        }

        // Files first, then the rows; if the rows fail, the new files go.
        $stored = [];
        foreach ($photos as $type => $file) {
            $stored[] = [
                'type' => RiderDocumentType::from($type),
                'path' => $file->store("rider-documents/{$user->id}", self::DISK),
                'mime' => $file->getMimeType(),
                'size' => $file->getSize(),
            ];
        }

        try {
            [$profile, $oldPaths] = DB::transaction(function () use ($user, $details, $stored) {
                $profile = $user->riderProfile()->updateOrCreate([], [
                    ...$details,
                    'status' => RiderStatus::Pending,
                    'is_available' => false,
                    // The form asks for it every time (SubmitRiderApplicationRequest).
                    'adult_confirmed_at' => now(),
                    'submitted_at' => now(),
                    'reviewed_at' => null,
                    'reviewed_by' => null,
                    'review_note' => null,
                    'license_reminded_at' => null,
                    'license_stopped_at' => null,
                    ...RiderProfile::NO_RENEWAL,
                ]);
                $oldPaths = $profile->documents()->pluck('path')->all();
                $profile->documents()->delete();
                $profile->documents()->createMany($stored);

                return [$profile, $oldPaths];
            });
        } catch (\Throwable $e) {
            Storage::disk(self::DISK)->delete(array_column($stored, 'path'));
            throw $e;
        }

        // A rejected application's photos are not kept once replaced.
        Storage::disk(self::DISK)->delete($oldPaths);

        $user->setRelation('riderProfile', $profile);

        return $profile->load('documents');
    }

    /** @param  list<string>  $checks  what the administrator checked, for the audit log */
    public function approve(RiderProfile $profile, User $admin, array $checks = []): RiderProfile
    {
        return $this->decide($profile, $admin, [RiderStatus::Pending], RiderStatus::Approved, 'rider.approved', null,
            'Only an application waiting for review can be approved.', $checks === [] ? [] : ['checks' => $checks]);
    }

    public function reject(RiderProfile $profile, User $admin, string $reason): RiderProfile
    {
        return $this->decide($profile, $admin, [RiderStatus::Pending], RiderStatus::Rejected, 'rider.rejected', $reason,
            'Only an application waiting for review can be rejected.');
    }

    public function suspend(RiderProfile $profile, User $admin, string $reason): RiderProfile
    {
        return $this->decide($profile, $admin, [RiderStatus::Approved], RiderStatus::Suspended, 'rider.suspended', $reason,
            'Only an approved rider can be suspended.');
    }

    public function reinstate(RiderProfile $profile, User $admin): RiderProfile
    {
        return $this->decide($profile, $admin, [RiderStatus::Suspended], RiderStatus::Approved, 'rider.reinstated', null,
            'Only a suspended rider can be reinstated.');
    }

    /** @param  list<RiderStatus>  $from */
    private function decide(
        RiderProfile $profile,
        User $admin,
        array $from,
        RiderStatus $to,
        string $action,
        ?string $reason,
        string $conflict,
        array $meta = [],
    ): RiderProfile {
        if ($profile->user_id === $admin->id) {
            throw new RiderStatusConflict('Another administrator has to review your own rider account.');
        }

        return DB::transaction(function () use ($profile, $admin, $from, $to, $action, $reason, $conflict, $meta) {
            $profile = RiderProfile::whereKey($profile->getKey())->lockForUpdate()->firstOrFail();
            $was = $profile->status;
            if (! in_array($was, $from, true)) {
                throw new RiderStatusConflict($conflict);
            }

            $profile->fill([
                'status' => $to,
                'reviewed_at' => now(),
                'reviewed_by' => $admin->id,
                'review_note' => $reason,
                'is_available' => $to === RiderStatus::Approved && $profile->is_available,
            ])->save();

            if ($to === RiderStatus::Approved) {
                $profile->user->grantRole(Role::Rider);
            } else {
                $profile->user->revokeRole(Role::Rider);
            }

            AdminAuditLog::record($admin, $action, $profile, $reason, ['from' => $was->value, 'to' => $to->value, ...$meta]);

            return $profile->load('user', 'documents', 'reviewer');
        });
    }
}
