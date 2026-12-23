<?php

namespace App\Services;

use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Enums\RiderStatus;
use App\Enums\Role;
use App\Events\OfferChanged;
use App\Exceptions\ErrandConflict;
use App\Models\EarlyAccessSignup;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Models\Message;
use App\Models\Offer;
use App\Models\OneTimeCode;
use App\Models\RiderProfile;
use App\Models\User;
use App\Models\UserBlock;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;

/**
 * A person deleting their own account, from either app. It is one account for
 * both, so customer and rider go together.
 *
 * The row stays, emptied of everything that says who it was, because the
 * other side's errands, ratings and reports point at it. Gone at once: the
 * name, email, number and photo, saved places, notices, phones, sign-ins, the
 * rider application with its documents, the messages they sent, and the
 * description, addresses and photos of the errands they posted. The same
 * email can sign up again, as a new account.
 *
 * Kept: that the errands happened, their fees and areas, and ratings, none of
 * them under a name. An errand someone reported keeps its details as well,
 * for the administrators, until the retention schedule covers it (plan §15.2).
 */
class AccountDeletion
{
    private const DISK = 'local';

    private const REMOVED = 'Removed with the account';

    public function __construct(private Errands $errands) {}

    public function delete(User $user): void
    {
        if ($user->hasRole(Role::Admin)) {
            throw new ErrandConflict("An administrator's account can't be deleted from the app.");
        }

        $files = DB::transaction(function () use ($user): array {
            // The lock acceptOffer takes: nobody can choose this rider while they leave.
            $profile = RiderProfile::where('user_id', $user->id)->lockForUpdate()->first();
            if ($profile?->status === RiderStatus::Suspended) {
                // Deleting would let a suspended rider apply afresh: an administrator handles this one.
                throw new ErrandConflict('Your rider access is suspended. To delete your account, write to '.config('patulod.support_email').'.');
            }
            $underWay = Errand::whereIn('status', ErrandStatus::inProgress())
                ->where(fn (Builder $theirs) => $theirs->where('customer_id', $user->id)->orWhere('rider_id', $user->id))
                ->exists();
            if ($underWay) {
                throw new ErrandConflict('You have an errand under way. Finish or cancel it, then delete your account.');
            }

            $this->closeOffers($user);
            foreach ($user->errands()->where('status', ErrandStatus::Open->value)->get() as $errand) {
                $this->errands->cancel($user, $errand, 'The customer deleted their account.');
            }

            return [
                ...$this->clearErrands($user),
                ...$this->clearRider($user),
                ...$this->clearAccount($user),
            ];
        });

        // Files last: a rolled-back deletion must not have lost them.
        Storage::disk(self::DISK)->delete($files);
    }

    private function closeOffers(User $rider): void
    {
        $waiting = $rider->offers()->where('status', OfferStatus::Pending->value)->get();
        Offer::whereKey($waiting->modelKeys())
            ->update(['status' => OfferStatus::Withdrawn->value, 'updated_at' => now()]);
        $waiting->each(fn (Offer $offer) => OfferChanged::dispatch($offer->refresh()));
        $rider->offers()->update(['note' => null]);
    }

    /** @return list<string> photo files to delete */
    private function clearErrands(User $user): array
    {
        $posted = $user->errands()->whereDoesntHave('reports')->pluck('id');
        $photos = ErrandPhoto::whereIn('errand_id', $posted)->get();
        ErrandPhoto::whereKey($photos->modelKeys())->delete();

        $blank = ['description' => self::REMOVED];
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
        Errand::whereKey($posted)->update($blank);

        Message::where('sender_id', $user->id)
            ->whereNotIn('errand_id', Errand::whereHas('reports')->select('id'))
            ->update(['body' => 'This message was removed: its sender deleted their account.']);

        return $photos->pluck('path')->all();
    }

    /** @return list<string> document files to delete */
    private function clearRider(User $user): array
    {
        $profile = $user->riderProfile()->first();
        if ($profile === null) {
            return [];
        }
        $paths = $profile->documents()->pluck('path')->all();
        $profile->documents()->delete();
        $profile->delete();

        return $paths;
    }

    /** @return list<string> the profile photo, if there is one */
    private function clearAccount(User $user): array
    {
        $avatar = $user->avatar_path;
        OneTimeCode::where('email', OneTimeCodes::normalize($user->email))->delete();
        EarlyAccessSignup::where('email', OneTimeCodes::normalize($user->email))->delete();
        UserBlock::where('blocker_id', $user->id)->orWhere('blocked_id', $user->id)->delete();
        $user->warnings()->delete();
        $user->savedPlaces()->delete();
        $user->notifications()->delete();
        $user->deviceTokens()->delete();
        $user->roles()->delete();
        $user->tokens()->delete();

        $user->forceFill([
            'name' => null,
            // Unique and never deliverable: .invalid is reserved for this.
            'email' => "deleted-{$user->id}@deleted.invalid",
            'email_verified_at' => null,
            'mobile' => null,
            'password' => null,
            'remember_token' => null,
            'terms_accepted_at' => null,
            'contact_preference' => 'call_or_message',
            'avatar_path' => null,
            'avatar_updated_at' => null,
            'deleted_at' => now(),
        ])->save();

        return $avatar === null ? [] : [$avatar];
    }
}
