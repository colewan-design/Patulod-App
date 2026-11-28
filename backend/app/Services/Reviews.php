<?php

namespace App\Services;

use App\Enums\ErrandStatus;
use App\Exceptions\ErrandConflict;
use App\Models\Errand;
use App\Models\Review;
use App\Models\User;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Support\Facades\DB;

/**
 * Ratings after an errand (plan §4, step 10): the customer rates their rider
 * and the rider rates the customer, once each, only once it is done.
 * Customers' ratings of a rider become the average other customers see on
 * that rider's offers.
 */
class Reviews
{
    public function submit(User $by, Errand $errand, int $rating, ?string $comment): Review
    {
        if ($errand->status !== ErrandStatus::Completed) {
            throw new ErrandConflict('You can rate once the errand is done.');
        }

        $isCustomer = $errand->customer_id === $by->id;
        try {
            // Its own transaction: on PostgreSQL a failed insert aborts the
            // transaction around it, so the duplicate must fail on its own.
            return DB::transaction(fn (): Review => $errand->reviews()->create([
                'reviewer_id' => $by->id,
                'reviewee_id' => $isCustomer ? $errand->rider_id : $errand->customer_id,
                'reviewer_role' => $isCustomer ? 'customer' : 'rider',
                'rating' => $rating,
                'comment' => filled($comment) ? $comment : null,
            ]));
        } catch (UniqueConstraintViolationException) {
            throw new ErrandConflict('You already rated this errand.');
        }
    }
}
