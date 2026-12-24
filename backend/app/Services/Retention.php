<?php

namespace App\Services;

use App\Enums\ErrandStatus;
use App\Enums\ReportStatus;
use App\Enums\RiderStatus;
use App\Enums\Role;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Models\RiderProfile;
use App\Models\User;
use App\Models\UserWarning;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Laravel\Sanctum\PersonalAccessToken;

/**
 * Deletes what is no longer needed, on the periods in config/patulod.php
 * ("retention"). The privacy page on the website promises the same periods:
 * change both together.
 *
 * An errand with a report on it is left alone until its reports have been
 * closed for their own period. A suspended rider's application stays for as
 * long as the suspension: without it they could simply apply again.
 */
class Retention
{
    private const DISK = 'local';

    private const REMOVED = 'Removed to protect privacy';

    private const ENDED = [ErrandStatus::Completed, ErrandStatus::Cancelled, ErrandStatus::Expired];

    private const ENDED_AT = 'coalesce(completed_at, cancelled_at, expires_at)';

    /** @return array<string, int> how many of each were cleaned up */
    public function run(): array
    {
        $this->noteLastSeen();

        // Reports first: an errand they were holding is then cleaned up in the same run.
        return [
            'reports' => $this->deleteOldReports(),
            'warnings' => UserWarning::where('created_at', '<', $this->cutoff('report_days'))->delete(),
            'errand details' => $this->removeErrandDetails(),
            'errand names' => $this->removeErrandNames(),
            'rider documents' => $this->lapseInactiveRiders(),
            'rider applications' => $this->deleteOldApplications(),
        ];
    }

    /** Copies each account's latest use from its tokens, before those are pruned. */
    private function noteLastSeen(): void
    {
        PersonalAccessToken::query()
            ->where('tokenable_type', (new User)->getMorphClass())
            ->selectRaw('tokenable_id, max(coalesce(last_used_at, created_at)) as seen')
            ->groupBy('tokenable_id')
            ->orderBy('tokenable_id')
            ->toBase()
            ->each(fn (object $row) => User::whereKey($row->tokenable_id)
                ->where(fn (Builder $user) => $user->whereNull('last_seen_at')->orWhere('last_seen_at', '<', $row->seen))
                ->toBase()
                ->update(['last_seen_at' => $row->seen]));
    }

    private function deleteOldReports(): int
    {
        $cutoff = $this->cutoff('report_days');

        return $this->each(
            Errand::whereHas('reports')->whereDoesntHave('reports', fn (Builder $report) => $report
                ->where('status', ReportStatus::Open->value)
                ->orWhereNull('closed_at')
                ->orWhere('closed_at', '>=', $cutoff)),
            function (Errand $errand): array {
                $errand->reports()->delete();

                return [];
            },
        );
    }

    /** What was asked, where, the conversation and the photos. The fee, the areas and the ratings stay. */
    private function removeErrandDetails(): int
    {
        return $this->each(
            $this->endedBefore('errand_details_days')->whereNull('details_removed_at'),
            function (Errand $errand): array {
                $paths = ErrandPhoto::where('errand_id', $errand->id)->pluck('path')->all();
                ErrandPhoto::where('errand_id', $errand->id)->delete();
                $errand->messages()->delete();
                $errand->offers()->update(['note' => null]);
                $errand->statusEvents()->toBase()->update(['reason' => null]);

                $blank = ['description' => self::REMOVED, 'cancel_reason' => null, 'details_removed_at' => now()];
                foreach (['pickup', 'dropoff'] as $stop) {
                    $blank += [
                        "{$stop}_label" => self::REMOVED,
                        "{$stop}_address" => self::REMOVED,
                        "{$stop}_landmark" => null,
                        "{$stop}_locality" => null,
                        "{$stop}_latitude" => null,
                        "{$stop}_longitude" => null,
                    ];
                }
                $errand->forceFill($blank)->save();

                return $paths;
            },
        );
    }

    /**
     * Unties an old errand from the people in it. They become two stand-in
     * accounts, which read as "Deleted account" everywhere; two, because an
     * errand holds one review from each side. An old rating stops counting
     * towards a rider's average with it.
     */
    private function removeErrandNames(): int
    {
        $due = $this->endedBefore('errand_history_days')->whereNotNull('details_removed_at');
        if (! (clone $due)->exists()) {
            return 0;
        }
        $customer = $this->standIn('customer');
        $rider = $this->standIn('rider');

        return $this->each(
            $due->where('customer_id', '!=', $customer->id),
            function (Errand $errand) use ($customer, $rider): array {
                $errand->offers()->delete();
                $errand->statusEvents()->toBase()->update(['actor_id' => null]);
                foreach (['customer' => [$customer, $rider], 'rider' => [$rider, $customer]] as $role => [$by, $about]) {
                    $errand->reviews()->where('reviewer_role', $role)
                        ->update(['reviewer_id' => $by->id, 'reviewee_id' => $about->id, 'comment' => null]);
                }
                $errand->forceFill([
                    'customer_id' => $customer->id,
                    'rider_id' => $errand->rider_id === null ? null : $rider->id,
                    // Unique per customer, and now they all share one.
                    'idempotency_key' => "removed-{$errand->id}",
                ])->save();

                return [];
            },
        );
    }

    /**
     * An approved rider who has been away loses their document photos, and
     * with them the approval: nobody rides on papers we no longer hold. The
     * app shows them why, and lets them apply again.
     */
    private function lapseInactiveRiders(): int
    {
        return $this->each(
            $this->awaySince('rider_days', RiderStatus::Approved),
            function (RiderProfile $profile): array {
                $paths = $profile->documents()->pluck('path')->all();
                $profile->documents()->delete();
                $profile->update([
                    'status' => RiderStatus::Rejected,
                    'is_available' => false,
                    'reviewed_at' => now(),
                    'reviewed_by' => null,
                    ...RiderProfile::NO_RENEWAL,
                    'review_note' => 'You were away for a while, so we deleted your documents to protect your privacy. Send them again to ride with Komyuter.',
                ]);
                $profile->user->revokeRole(Role::Rider);

                return $paths;
            },
        );
    }

    /** Rejected ones count from the decision; ones still waiting, from when their rider was last here. */
    private function deleteOldApplications(): int
    {
        $delete = function (RiderProfile $profile): array {
            $paths = $profile->documents()->pluck('path')->all();
            $profile->documents()->delete();
            $profile->delete();

            return $paths;
        };

        return $this->each(
            RiderProfile::where('status', RiderStatus::Rejected->value)->where('reviewed_at', '<', $this->cutoff('rider_days')),
            $delete,
        ) + $this->each($this->awaySince('rider_days', RiderStatus::Pending), $delete);
    }

    /** @return Builder<Errand> */
    private function endedBefore(string $period): Builder
    {
        return Errand::whereIn('status', self::ENDED)
            ->whereRaw(self::ENDED_AT.' < ?', [$this->cutoff($period)])
            ->whereDoesntHave('reports');
    }

    /** @return Builder<RiderProfile> riders in $status with no sign of them since the cutoff */
    private function awaySince(string $period, RiderStatus $status): Builder
    {
        $cutoff = $this->cutoff($period);

        return RiderProfile::where('status', $status->value)
            ->where('submitted_at', '<', $cutoff)
            ->where(fn (Builder $profile) => $profile->whereNull('reviewed_at')->orWhere('reviewed_at', '<', $cutoff))
            ->whereHas('user', fn (Builder $user) => $user
                ->where(fn (Builder $seen) => $seen->whereNull('last_seen_at')->orWhere('last_seen_at', '<', $cutoff))
                ->whereDoesntHave('offers', fn (Builder $offer) => $offer->where('created_at', '>=', $cutoff))
                ->whereDoesntHave('riddenErrands', fn (Builder $errand) => $errand
                    ->whereIn('status', ErrandStatus::inProgress())
                    // Not updated_at: this class changes that itself.
                    ->orWhere('assigned_at', '>=', $cutoff)
                    ->orWhere('completed_at', '>=', $cutoff)));
    }

    /**
     * Each row in its own transaction, checked again under a lock: someone
     * may report an errand at this very moment. Files go only after the rows did.
     *
     * @param  callable(Errand|RiderProfile): list<string>  $clean  returns the files to delete
     */
    private function each(Builder $due, callable $clean): int
    {
        $count = 0;
        foreach ((clone $due)->pluck($due->getModel()->getKeyName()) as $id) {
            $files = DB::transaction(function () use ($due, $clean, $id): ?array {
                $due->getModel()->newQuery()->whereKey($id)->lockForUpdate()->first();
                $row = (clone $due)->whereKey($id)->first();

                return $row === null ? null : $clean($row);
            });
            if ($files !== null) {
                Storage::disk(self::DISK)->delete($files);
                $count++;
            }
        }

        return $count;
    }

    private function standIn(string $side): User
    {
        $user = User::firstOrCreate(['email' => "former-{$side}@deleted.invalid"]);
        if ($user->deleted_at === null) {
            $user->forceFill(['deleted_at' => now()])->save();
        }

        return $user;
    }

    private function cutoff(string $period): \DateTimeInterface
    {
        return now()->subDays(config("patulod.retention.{$period}"));
    }
}
