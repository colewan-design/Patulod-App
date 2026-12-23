<?php

namespace App\Services;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Enums\Role;
use App\Events\OfferChanged;
use App\Exceptions\ErrandConflict;
use App\Models\AdminAuditLog;
use App\Models\Errand;
use App\Models\Offer;
use App\Models\User;
use App\Models\UserWarning;
use App\Notifications\PushNotice;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Support\Facades\DB;

/**
 * Keeping a whole account out (plan §5.3): customer and rider alike, unlike
 * RiderApplications::suspend, which only takes away riding.
 *
 * Suspending signs the person out everywhere, closes their waiting offers and
 * calls off their unfinished errands, so nobody waits on them. They see the
 * reason when they try to sign in. The other side of a called-off errand is
 * told only that an account on it was suspended.
 */
class Accounts
{
    public function __construct(private Errands $errands) {}

    public function suspend(User $user, User $admin, string $reason): User
    {
        if ($user->hasRole(Role::Admin)) {
            throw new ErrandConflict("An administrator's account can't be suspended here.");
        }

        return DB::transaction(function () use ($user, $admin, $reason): User {
            $updated = User::whereKey($user->id)->whereNull('suspended_at')
                ->update(['suspended_at' => now(), 'suspension_reason' => $reason, 'updated_at' => now()]);
            if ($updated === 0) {
                throw new ErrandConflict('This account is already suspended.');
            }

            // Their phones stop receiving pushes too: each registration belongs to a token.
            $user->tokens()->delete();
            $user->riderProfile()->update(['is_available' => false]);
            $this->closeOffers($user);
            $calledOff = $this->callOffErrands($user, $admin);

            AdminAuditLog::record($admin, 'user.suspended', $user, $reason, ['errands_cancelled' => $calledOff]);

            return $user->refresh();
        });
    }

    /**
     * Tells someone what they did wrong. They find it in the app they use on
     * that side of an errand: riders in the rider app, everyone else in the
     * customer app.
     */
    public function warn(User $user, User $admin, string $reason): UserWarning
    {
        if ($user->is($admin)) {
            throw new ErrandConflict("You can't warn yourself.");
        }
        if ($user->deleted_at !== null || $user->suspended_at !== null) {
            throw new ErrandConflict("This person can't sign in, so they wouldn't see a warning.");
        }

        return DB::transaction(function () use ($user, $admin, $reason): UserWarning {
            $warning = $user->warnings()->create(['admin_id' => $admin->id, 'reason' => $reason]);
            AdminAuditLog::record($admin, 'user.warned', $user, $reason);
            $appeal = 'Think this is a mistake? Write to '.config('patulod.support_email').' within '.config('patulod.reports.appeal_days').' days.';
            DB::afterCommit(fn () => $user->notify(new PushNotice(
                $user->hasRole(Role::Rider) ? 'rider' : 'customer',
                'A warning about your account',
                rtrim($reason, '. ').'. '.$appeal,
            )));

            return $warning;
        });
    }

    public function reinstate(User $user, User $admin): User
    {
        return DB::transaction(function () use ($user, $admin): User {
            $updated = User::whereKey($user->id)->whereNotNull('suspended_at')
                ->update(['suspended_at' => null, 'suspension_reason' => null, 'updated_at' => now()]);
            if ($updated === 0) {
                throw new ErrandConflict("This account isn't suspended.");
            }
            AdminAuditLog::record($admin, 'user.reinstated', $user);

            return $user->refresh();
        });
    }

    private function closeOffers(User $rider): void
    {
        $waiting = $rider->offers()->where('status', OfferStatus::Pending->value)->get();
        Offer::whereKey($waiting->modelKeys())
            ->where('status', OfferStatus::Pending->value)
            ->update(['status' => OfferStatus::Expired->value, 'updated_at' => now()]);
        $waiting->each(fn (Offer $offer) => OfferChanged::dispatch($offer->refresh()));
    }

    /** @return int how many errands were called off */
    private function callOffErrands(User $user, User $admin): int
    {
        $unfinished = Errand::whereIn('status', ErrandStatus::active())
            ->where(fn (Builder $theirs) => $theirs->where('customer_id', $user->id)->orWhere('rider_id', $user->id))
            ->get();

        $calledOff = 0;
        foreach ($unfinished as $errand) {
            try {
                $this->errands->cancelAsPatulod($admin, $errand, 'An account on this errand was suspended.');
                $calledOff++;
            } catch (ErrandConflict) {
                // It finished in the meantime: nothing left to call off.
            }
        }

        return $calledOff;
    }
}
