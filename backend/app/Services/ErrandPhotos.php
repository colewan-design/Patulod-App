<?php

namespace App\Services;

use App\Enums\ErrandCategory;
use App\Enums\ErrandPhotoKind;
use App\Enums\ErrandStatus;
use App\Events\ErrandPhotosChanged;
use App\Exceptions\ErrandConflict;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Models\User;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;

/**
 * Photos on errands (plan §4 steps 1 and 7): the customer's optional
 * reference photos while it is open, and the assigned rider's optional proof
 * of pickup and of completion. Files live on the private disk and are only
 * ever served through the API (or audited admin links).
 *
 * Rides take no photos: the only thing to photograph would be the passenger.
 */
class ErrandPhotos
{
    private const DISK = 'local';

    public function add(User $by, Errand $errand, ErrandPhotoKind $kind, UploadedFile $file): ErrandPhoto
    {
        $this->ensureAllowed($by, $errand, $kind);

        // The file first, then the row; if the row fails, the file goes.
        $path = $file->store("errand-photos/{$errand->id}", self::DISK);
        try {
            $photo = DB::transaction(function () use ($by, $errand, $kind, $file, $path): ErrandPhoto {
                // Two uploads at once must not both slip under the limit.
                Errand::whereKey($errand->id)->lockForUpdate()->first();
                $limit = config('patulod.photos.max_per_kind');
                if ($errand->photos()->where('kind', $kind->value)->count() >= $limit) {
                    throw new ErrandConflict("This errand already has {$limit} ".($kind->isProof() ? 'photos of this kind' : 'photos').'.');
                }

                return $errand->photos()->create([
                    'uploader_id' => $by->id,
                    'kind' => $kind,
                    'path' => $path,
                    'mime' => $file->getMimeType(),
                    'size' => $file->getSize(),
                ]);
            });
        } catch (\Throwable $e) {
            Storage::disk(self::DISK)->delete($path);
            throw $e;
        }

        ErrandPhotosChanged::dispatch($errand, $kind, $photo);

        return $photo;
    }

    /**
     * The customer takes back a reference photo while the errand is still
     * open. Proof stays with the errand: it is the record of what happened.
     */
    public function remove(User $by, Errand $errand, ErrandPhoto $photo): void
    {
        if ($photo->kind->isProof() || $errand->customer_id !== $by->id) {
            throw new ErrandConflict('Proof photos stay with the errand.');
        }
        if ($errand->status !== ErrandStatus::Open) {
            throw new ErrandConflict('Photos can be removed only while the errand is open for offers.');
        }

        $photo->delete();
        Storage::disk(self::DISK)->delete($photo->path);
        ErrandPhotosChanged::dispatch($errand, $photo->kind);
    }

    private function ensureAllowed(User $by, Errand $errand, ErrandPhotoKind $kind): void
    {
        if ($errand->category === ErrandCategory::Ride) {
            throw new ErrandConflict("Rides don't take photos.");
        }

        if ($kind === ErrandPhotoKind::Reference) {
            if ($errand->customer_id !== $by->id) {
                throw new ErrandConflict('Only the customer adds reference photos.');
            }
            if ($errand->status !== ErrandStatus::Open) {
                throw new ErrandConflict('Reference photos can be added only while the errand is open for offers.');
            }

            return;
        }

        if ($errand->rider_id === null || $errand->rider_id !== $by->id) {
            throw new ErrandConflict('Only the rider carrying the errand adds proof photos.');
        }

        $allowed = match ($kind) {
            ErrandPhotoKind::Pickup => in_array($errand->status, [
                ErrandStatus::OnTheWay, ErrandStatus::PickedUpOrPurchased, ErrandStatus::DeliveringOrInProgress,
            ], true),
            ErrandPhotoKind::Completion => $errand->status === ErrandStatus::DeliveringOrInProgress
                || ($errand->status === ErrandStatus::Completed
                    && $errand->completed_at?->copy()->addMinutes(config('patulod.photos.completion_minutes_after'))->isFuture()),
        };
        if (! $allowed) {
            throw new ErrandConflict($kind === ErrandPhotoKind::Pickup
                ? "A pickup photo can be added once you're on the way, until the errand is done."
                : 'A completion photo can be added at the drop-off, or within an hour of finishing.');
        }
    }
}
