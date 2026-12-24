<?php

namespace App\Services;

use App\Enums\RiderDocumentType;
use App\Enums\RiderStatus;
use App\Exceptions\RiderStatusConflict;
use App\Models\AdminAuditLog;
use App\Models\RiderProfile;
use App\Models\User;
use App\Notifications\PushNotice;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;

/**
 * Keeping approved riders' licenses current. A rider is reminded before
 * theirs expires. Once it has, they get no new errands until an administrator
 * has checked a renewed one; an errand they already carry runs to its end.
 */
class RiderLicenses
{
    private const DISK = 'local';

    public function __construct(private Errands $errands) {}

    /** The rider sends their renewed license. A newer one replaces one still waiting. */
    public function submitRenewal(User $rider, string $expiresOn, UploadedFile $photo): RiderProfile
    {
        $document = [
            'type' => RiderDocumentType::LicenseRenewal,
            'path' => $photo->store("rider-documents/{$rider->id}", self::DISK),
            'mime' => $photo->getMimeType(),
            'size' => $photo->getSize(),
        ];

        try {
            [$profile, $oldPaths] = DB::transaction(function () use ($rider, $expiresOn, $document): array {
                $profile = $this->lockApproved($rider->riderProfile);
                $oldPaths = $this->dropDocuments($profile, RiderDocumentType::LicenseRenewal);
                $profile->documents()->create($document);
                $profile->update(['renewal_expires_on' => $expiresOn, 'renewal_submitted_at' => now(), 'renewal_note' => null]);

                return [$profile, $oldPaths];
            });
        } catch (\Throwable $e) {
            Storage::disk(self::DISK)->delete($document['path']);
            throw $e;
        }

        Storage::disk(self::DISK)->delete($oldPaths);
        $rider->setRelation('riderProfile', $profile);

        return $profile;
    }

    /** @param  int  $documentId  the photo the administrator looked at: the rider may have sent another since */
    public function approve(RiderProfile $profile, User $admin, int $documentId): RiderProfile
    {
        [$profile, $oldPaths] = DB::transaction(function () use ($profile, $admin, $documentId): array {
            $profile = $this->lockRenewal($profile, $admin, $documentId);
            $was = $profile->license_expires_on->toDateString();
            $oldPaths = $this->dropDocuments($profile, RiderDocumentType::LicensePhoto);
            $profile->documents()->whereKey($documentId)->update(['type' => RiderDocumentType::LicensePhoto->value]);
            $profile->update([
                'license_expires_on' => $profile->renewal_expires_on,
                'license_reminded_at' => null,
                'license_stopped_at' => null,
                ...RiderProfile::NO_RENEWAL,
            ]);
            AdminAuditLog::record($admin, 'rider.license_renewed', $profile, null,
                ['from' => $was, 'to' => $profile->license_expires_on->toDateString()]);
            $this->tell($profile, 'Your renewed license is approved', $profile->is_available
                ? 'Nothing else to do. Ride safely.'
                : 'Switch to available when you\'re ready to take errands.');

            return [$profile, $oldPaths];
        });
        Storage::disk(self::DISK)->delete($oldPaths);

        return $profile->load('user', 'documents', 'reviewer');
    }

    public function reject(RiderProfile $profile, User $admin, int $documentId, string $reason): RiderProfile
    {
        [$profile, $oldPaths] = DB::transaction(function () use ($profile, $admin, $documentId, $reason): array {
            $profile = $this->lockRenewal($profile, $admin, $documentId);
            $oldPaths = $this->dropDocuments($profile, RiderDocumentType::LicenseRenewal);
            $profile->update([...RiderProfile::NO_RENEWAL, 'renewal_note' => $reason]);
            AdminAuditLog::record($admin, 'rider.license_refused', $profile, $reason);
            $this->tell($profile, 'Send your renewed license again', $reason);

            return [$profile, $oldPaths];
        });
        Storage::disk(self::DISK)->delete($oldPaths);

        return $profile->load('user', 'documents', 'reviewer');
    }

    /**
     * Reminds riders whose license expires soon, and stops those whose has.
     * Each is told once per license. Offers and going online check the date
     * themselves, so nothing slips through before this has run.
     *
     * @return array{reminded: int, stopped: int}
     */
    public function checkExpiries(): array
    {
        $today = RiderProfile::licenseToday();
        $soon = $today->copy()->addDays(config('patulod.riders.license_reminder_days'));
        $done = ['reminded' => 0, 'stopped' => 0];

        $due = RiderProfile::where('status', RiderStatus::Approved->value)
            ->whereNull('license_stopped_at')
            ->whereDate('license_expires_on', '<=', $soon->toDateString())
            ->pluck('id');

        foreach ($due as $id) {
            $what = DB::transaction(function () use ($id): ?string {
                $profile = RiderProfile::whereKey($id)->lockForUpdate()->first();
                if ($profile?->status !== RiderStatus::Approved || $profile->license_stopped_at !== null) {
                    return null;
                }
                if ($profile->licenseExpired()) {
                    $profile->update(['license_stopped_at' => now(), 'is_available' => false]);
                    $this->errands->closeWaitingOffers($profile->user);
                    $this->tell($profile, 'Your license has expired', $profile->renewal_submitted_at !== null
                        ? 'You can\'t take new errands until we\'ve checked the renewed license you sent.'
                        : 'You can\'t take new errands until you send your renewed license. Open the app to send it.');

                    return 'stopped';
                }
                // With a renewal already sent there is nothing to remind them of.
                if (! $profile->licenseExpiresSoon() || $profile->license_reminded_at !== null || $profile->renewal_submitted_at !== null) {
                    return null;
                }
                $profile->update(['license_reminded_at' => now()]);
                $this->tell($profile, 'Your license expires soon',
                    'It\'s valid until '.$profile->license_expires_on->format('j F Y').'. Renew it and send us a photo, so you can keep taking errands.');

                return 'reminded';
            });
            if ($what !== null) {
                $done[$what]++;
            }
        }

        return $done;
    }

    private function lockApproved(RiderProfile $profile): RiderProfile
    {
        $profile = RiderProfile::whereKey($profile->getKey())->lockForUpdate()->firstOrFail();
        if ($profile->status !== RiderStatus::Approved) {
            throw new RiderStatusConflict('Only an approved rider can renew their license here.');
        }

        return $profile;
    }

    private function lockRenewal(RiderProfile $profile, User $admin, int $documentId): RiderProfile
    {
        if ($profile->user_id === $admin->id) {
            throw new RiderStatusConflict('Another administrator has to review your own rider account.');
        }
        $profile = $this->lockApproved($profile);
        $waiting = $profile->documents()->where('type', RiderDocumentType::LicenseRenewal->value)->first();
        if ($profile->renewal_submitted_at === null || $waiting?->id !== $documentId) {
            throw new RiderStatusConflict('This renewal changed. Look at it again before deciding.');
        }

        return $profile;
    }

    /** @return list<string> the files to delete once the rows are gone for good */
    private function dropDocuments(RiderProfile $profile, RiderDocumentType $type): array
    {
        $documents = $profile->documents()->where('type', $type->value);
        $paths = (clone $documents)->pluck('path')->all();
        $documents->delete();

        return $paths;
    }

    private function tell(RiderProfile $profile, string $title, string $body): void
    {
        DB::afterCommit(fn () => $profile->user->notify(new PushNotice('rider', $title, $body)));
    }
}
