<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Enums\ErrandStatus;
use App\Enums\ReportStatus;
use App\Enums\Role;
use App\Http\Controllers\Controller;
use App\Http\Requests\Admin\ReviewReasonRequest;
use App\Http\Resources\Admin\UserResource;
use App\Models\Errand;
use App\Models\User;
use App\Services\Accounts;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Validation\Rule;

/** Accounts (plan §5.3): find someone, see their record, keep them out or let them back in. */
class UserController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        $data = $request->validate([
            'filter' => ['sometimes', 'nullable', Rule::in(['customers', 'riders', 'admins', 'reported', 'suspended'])],
            'search' => ['sometimes', 'nullable', 'string', 'max:100'],
        ]);

        $query = $this->withRecord(User::query());
        match ($data['filter'] ?? null) {
            // Everyone who can order, riders and administrators included. Deleted accounts have no roles left.
            'customers' => $query->whereHas('roles', fn (Builder $roles) => $roles->where('role', Role::Customer->value)),
            'riders' => $query->whereHas('roles', fn (Builder $roles) => $roles->where('role', Role::Rider->value)),
            'admins' => $query->whereHas('roles', fn (Builder $roles) => $roles->where('role', Role::Admin->value)),
            'reported' => $query->whereHas('reportsReceived', fn (Builder $reports) => $reports->where('status', ReportStatus::Open->value)),
            'suspended' => $query->whereNotNull('suspended_at'),
            default => null,
        };
        if (filled($data['search'] ?? null)) {
            $term = '%'.mb_strtolower(trim($data['search'])).'%';
            // "0917…" as people type it, against the stored "+63917…".
            $digits = ltrim(preg_replace('/\D+/', '', $data['search']), '0');
            $query->where(fn (Builder $q) => $q
                ->whereRaw('lower(name) like ?', [$term])
                ->orWhereRaw('lower(email) like ?', [$term])
                // The account number, which the "your email was changed" notice asks people to give.
                ->when(preg_match('/^\s*\d{1,9}\s*$/', $data['search']) === 1, fn (Builder $number) => $number->orWhere('id', (int) $data['search']))
                ->when(strlen($digits) >= 4, fn (Builder $numbers) => $numbers->orWhere('mobile', 'like', "%{$digits}%")));
        }

        return UserResource::collection($query->latest('id')->paginate(20)->withQueryString());
    }

    public function show(User $user): UserResource
    {
        $user = $this->withRecord(User::query())->withRiderRecord()->findOrFail($user->id);
        $user->setRelation('recentErrands', Errand::where('customer_id', $user->id)->orWhere('rider_id', $user->id)
            ->latest('id')->limit(10)->get());
        $user->load(['reportsReceived' => fn ($reports) => $reports->with('errand:id,code')->latest('id')->limit(10), 'warnings' => fn ($warnings) => $warnings->limit(10)]);

        return new UserResource($user);
    }

    /** Signs them out and calls off what they left unfinished. They see the reason when they try to sign in. */
    public function suspend(ReviewReasonRequest $request, User $user, Accounts $accounts): UserResource
    {
        $accounts->suspend($user, $request->user(), $request->validated('reason'));

        return $this->show($user);
    }

    /** They see the reason in their app. It counts towards nothing by itself. */
    public function warn(ReviewReasonRequest $request, User $user, Accounts $accounts): UserResource
    {
        $accounts->warn($user, $request->user(), $request->validated('reason'));

        return $this->show($user);
    }

    public function reinstate(Request $request, User $user, Accounts $accounts): UserResource
    {
        $accounts->reinstate($user, $request->user());

        return $this->show($user);
    }

    /** @param  Builder<User>  $query */
    private function withRecord(Builder $query): Builder
    {
        $unfinished = fn (Builder $errands) => $errands->whereIn('status', array_column(ErrandStatus::active(), 'value'));

        return $query->with(['roles', 'riderProfile'])->withCount([
            'errands',
            'riddenErrands',
            'errands as unfinished_posted_count' => $unfinished,
            'riddenErrands as unfinished_carried_count' => $unfinished,
            'reportsReceived',
            'reportsReceived as open_reports_count' => fn (Builder $reports) => $reports->where('status', ReportStatus::Open->value),
            'confirmedReports',
            'warnings',
            'reportsFiled',
        ]);
    }
}
