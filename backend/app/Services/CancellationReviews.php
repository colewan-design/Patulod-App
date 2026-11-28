<?php

namespace App\Services;

use App\Models\Errand;
use App\Models\User;
use Illuminate\Support\Collection;

/**
 * Who has called off too many errands lately (plan §4: "simple limits to
 * prevent repeated abuse", §15.5). Counted over the last
 * `patulod.cancellations.window_days`:
 *
 *  - a rider: errands they were carrying and cancelled;
 *  - a customer: errands they cancelled after choosing a rider.
 *
 * Reaching `review_after` puts the account on the administrators' list.
 * Nothing happens to the account by itself.
 */
class CancellationReviews
{
    /**
     * @return Collection<int, array{
     *     user: array{id: int, name: ?string, email: string},
     *     as: string,
     *     rider_profile_id: ?int,
     *     cancellations: int,
     *     last_at: string,
     *     recent: list<array{errand_id: int, code: string, reason: ?string, at: string}>,
     * }>
     */
    public function due(): Collection
    {
        $since = now()->subDays(config('patulod.cancellations.window_days'));
        $threshold = config('patulod.cancellations.review_after');

        $counted = fn (string $by, string $column) => Errand::where('cancelled_by', $by)
            ->where('cancelled_at', '>=', $since)
            ->whereNotNull('rider_id')
            ->selectRaw("{$column} as user_id, count(*) as total")
            ->groupBy($column)
            ->havingRaw('count(*) >= ?', [$threshold])
            ->get()
            ->map(fn (Errand $row): array => ['user_id' => (int) $row->user_id, 'as' => $by, 'total' => (int) $row->total]);

        $due = $counted('rider', 'rider_id')->concat($counted('customer', 'customer_id'));
        $users = User::with('riderProfile')->findMany($due->pluck('user_id'))->keyBy('id');

        return $due->map(function (array $row) use ($users, $since): array {
            $user = $users[$row['user_id']];
            $column = $row['as'] === 'rider' ? 'rider_id' : 'customer_id';
            $recent = Errand::where($column, $user->id)
                ->where('cancelled_by', $row['as'])
                ->whereNotNull('rider_id')
                ->where('cancelled_at', '>=', $since)
                ->latest('cancelled_at')
                ->limit(5)
                ->get(['id', 'code', 'cancel_reason', 'cancelled_at']);

            return [
                'user' => ['id' => $user->id, 'name' => $user->name, 'email' => $user->email],
                'as' => $row['as'],
                'rider_profile_id' => $row['as'] === 'rider' ? $user->riderProfile?->id : null,
                'cancellations' => $row['total'],
                'last_at' => $recent->first()->cancelled_at->toIso8601String(),
                'recent' => $recent->map(fn (Errand $errand): array => [
                    'errand_id' => $errand->id,
                    'code' => $errand->code,
                    'reason' => $errand->cancel_reason,
                    'at' => $errand->cancelled_at->toIso8601String(),
                ])->all(),
            ];
        })->sortByDesc('cancellations')->values();
    }
}
