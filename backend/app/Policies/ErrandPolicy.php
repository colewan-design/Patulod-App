<?php

namespace App\Policies;

use App\Enums\ErrandStatus;
use App\Enums\Role;
use App\Models\Errand;
use App\Models\ErrandPhoto;
use App\Models\User;
use App\Services\Blocks;
use Illuminate\Auth\Access\Response;

/**
 * Who may see and act on an errand (plan §9). Anyone without a part in it is
 * told it doesn't exist, so errand ids can't be probed.
 */
class ErrandPolicy
{
    /**
     * The customer, the assigned rider, or an approved rider deciding whether
     * to offer on an open errand. What each of them sees differs: see
     * ErrandResource.
     */
    public function view(User $user, Errand $errand): Response
    {
        $browsingRider = $errand->status === ErrandStatus::Open
            && $errand->customer_id !== $user->id
            && $user->hasRole(Role::Rider)
            && ! $this->keptApart($user, $errand);

        return $this->isParty($user, $errand) || $browsingRider ? Response::allow() : Response::denyAsNotFound();
    }

    /** The customer who posted it: their offers, accepting one, confirming it's done. */
    public function manage(User $user, Errand $errand): Response
    {
        return $errand->customer_id === $user->id ? Response::allow() : Response::denyAsNotFound();
    }

    /** The customer, or the rider carrying it. */
    public function cancel(User $user, Errand $errand): Response
    {
        return $this->isParty($user, $errand) ? Response::allow() : Response::denyAsNotFound();
    }

    /** Only the rider carrying it moves it along. */
    public function progress(User $user, Errand $errand): Response
    {
        return $errand->rider_id !== null && $errand->rider_id === $user->id
            ? Response::allow()
            : Response::denyAsNotFound();
    }

    /**
     * Approved riders (the route's `role:rider`), never on their own errand,
     * and not where either of the two blocked the other.
     */
    public function offer(User $user, Errand $errand): Response
    {
        if ($errand->customer_id === $user->id) {
            return Response::deny("You can't offer on your own errand.");
        }

        return $this->keptApart($user, $errand) ? Response::denyAsNotFound() : Response::allow();
    }

    /**
     * Reporting or blocking the other side: the customer, their rider at any
     * time, or a rider browsing it while it's open (a prohibited or fake errand).
     */
    public function report(User $user, Errand $errand): Response
    {
        return $this->view($user, $errand);
    }

    /** The customer and their rider rate each other. When is up to the Reviews service. */
    public function review(User $user, Errand $errand): Response
    {
        return $this->isParty($user, $errand) && $errand->rider_id !== null
            ? Response::allow()
            : Response::denyAsNotFound();
    }

    /** The conversation belongs to the customer and the chosen rider, nobody else. */
    public function converse(User $user, Errand $errand): Response
    {
        return $this->isParty($user, $errand) && $errand->rider_id !== null
            ? Response::allow()
            : Response::denyAsNotFound();
    }

    /** Its customer or its rider adds (and the customer removes) photos. Which kind, and when, is up to ErrandPhotos. */
    public function photograph(User $user, Errand $errand): Response
    {
        return $this->isParty($user, $errand) ? Response::allow() : Response::denyAsNotFound();
    }

    /**
     * Reference photos are part of the listing: whoever may see the errand
     * sees them. Proof of pickup and completion is for the two sides only.
     */
    public function viewPhoto(User $user, Errand $errand, ErrandPhoto $photo): Response
    {
        if ($photo->kind->isProof()) {
            return $this->isParty($user, $errand) ? Response::allow() : Response::denyAsNotFound();
        }

        return $this->view($user, $errand);
    }

    /** Either blocked the other, or one is an app store reviewer's account and the other isn't. */
    private function keptApart(User $rider, Errand $errand): bool
    {
        return (bool) $rider->is_review !== (bool) $errand->customer->is_review
            || Blocks::between($rider->id, $errand->customer_id);
    }

    private function isParty(User $user, Errand $errand): bool
    {
        return $errand->customer_id === $user->id || ($errand->rider_id !== null && $errand->rider_id === $user->id);
    }
}
