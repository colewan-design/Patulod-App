<?php

namespace App\Models;

use App\Enums\ErrandCategory;
use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Enums\PaymentMethod;
use App\Enums\PurchaseFunding;
use App\Services\Blocks;
use Database\Factories\ErrandFactory;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Attributes\Scope;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Query\Builder as QueryBuilder;

/**
 * A customer's request (plan §4): what to do, from where to where, and,
 * once the customer accepts an offer, who does it for how much.
 *
 * Status changes go through App\Services\Errands, which records each one in
 * errand_status_events.
 */
#[Fillable([
    'customer_id', 'idempotency_key', 'category', 'status', 'description',
    'pickup_label', 'pickup_address', 'pickup_landmark', 'pickup_locality', 'pickup_area_id', 'pickup_latitude', 'pickup_longitude',
    'dropoff_label', 'dropoff_address', 'dropoff_landmark', 'dropoff_locality', 'dropoff_area_id', 'dropoff_latitude', 'dropoff_longitude',
    'distance_meters', 'suggested_fee', 'purchase_budget', 'purchase_funding', 'payment_method', 'needed_by', 'expires_at',
])]
class Errand extends Model
{
    /** @use HasFactory<ErrandFactory> */
    use HasFactory;

    protected function casts(): array
    {
        return [
            'category' => ErrandCategory::class,
            'status' => ErrandStatus::class,
            'purchase_funding' => PurchaseFunding::class,
            'payment_method' => PaymentMethod::class,
            'pickup_latitude' => 'float',
            'pickup_longitude' => 'float',
            'dropoff_latitude' => 'float',
            'dropoff_longitude' => 'float',
            'distance_meters' => 'integer',
            'suggested_fee' => 'integer',
            'purchase_budget' => 'integer',
            'agreed_fee' => 'integer',
            'needed_by' => 'datetime',
            'expires_at' => 'datetime',
            'assigned_at' => 'datetime',
            'estimated_done_at' => 'datetime',
            'completed_at' => 'datetime',
            'cancelled_at' => 'datetime',
            'details_removed_at' => 'datetime',
        ];
    }

    /** @return BelongsTo<User, $this> */
    public function customer(): BelongsTo
    {
        return $this->belongsTo(User::class, 'customer_id');
    }

    /** @return BelongsTo<User, $this> The rider whose offer was accepted. */
    public function rider(): BelongsTo
    {
        return $this->belongsTo(User::class, 'rider_id');
    }

    /** @return BelongsTo<ServiceArea, $this> */
    public function pickupArea(): BelongsTo
    {
        return $this->belongsTo(ServiceArea::class, 'pickup_area_id');
    }

    /** @return BelongsTo<ServiceArea, $this> */
    public function dropoffArea(): BelongsTo
    {
        return $this->belongsTo(ServiceArea::class, 'dropoff_area_id');
    }

    /** @return HasMany<Offer, $this> */
    public function offers(): HasMany
    {
        return $this->hasMany(Offer::class);
    }

    /** @return HasMany<Offer, $this> Offers still waiting for the customer's choice. */
    public function pendingOffers(): HasMany
    {
        return $this->hasMany(Offer::class)->where('status', OfferStatus::Pending->value);
    }

    /** @return HasMany<ErrandStatusEvent, $this> */
    public function statusEvents(): HasMany
    {
        return $this->hasMany(ErrandStatusEvent::class)->orderBy('id');
    }

    /** @return HasMany<Review, $this> At most one from each side. */
    public function reviews(): HasMany
    {
        return $this->hasMany(Review::class);
    }

    /** @return HasMany<Message, $this> */
    public function messages(): HasMany
    {
        return $this->hasMany(Message::class);
    }

    /** @return HasMany<ErrandPhoto, $this> The customer's references and the rider's proof, oldest first. */
    public function photos(): HasMany
    {
        return $this->hasMany(ErrandPhoto::class)->orderBy('id');
    }

    /** @return HasMany<Report, $this> Reports either side filed about the other. */
    public function reports(): HasMany
    {
        return $this->hasMany(Report::class);
    }

    /**
     * Who $viewer deals with on this errand. For a rider, its customer. For
     * the customer, the rider behind $offerId, or else the rider they chose;
     * null when there is nobody yet.
     */
    public function otherSideFor(User $viewer, ?int $offerId = null): ?User
    {
        if ($this->customer_id !== $viewer->id) {
            return $this->customer;
        }

        return $offerId === null ? $this->rider : $this->offers()->with('rider')->find($offerId)?->rider;
    }

    /** Leaves out customers this rider blocked, or who blocked them (App\Services\Blocks). */
    #[Scope]
    protected function notBlockedFor(Builder $query, User $rider): void
    {
        $query->whereNotExists(fn (QueryBuilder $blocks) => $blocks->from('user_blocks')
            ->where(fn (QueryBuilder $q) => $q
                ->where('blocker_id', $rider->id)->whereColumn('blocked_id', 'errands.customer_id'))
            ->orWhere(fn (QueryBuilder $q) => $q
                ->where('blocked_id', $rider->id)->whereColumn('blocker_id', 'errands.customer_id')));
    }

    /** App store reviewers see only made-up people's errands, and nobody else sees those (App\Services\ReviewAccounts). */
    #[Scope]
    protected function sameWorldAs(Builder $query, User $viewer): void
    {
        $query->whereHas('customer', fn (Builder $customer) => $customer->where('is_review', (bool) $viewer->is_review));
    }

    /** Open, and still inside its time to find a rider. */
    #[Scope]
    protected function openForOffers(Builder $query): void
    {
        $query->where('status', ErrandStatus::Open->value)->where('expires_at', '>', now());
    }

    /**
     * Loads what ErrandResource shows to $viewer: the areas, both parties, the
     * photos, the pending-offer count, how many of the other side's messages
     * $viewer hasn't read (unread_messages_count), and $viewer's own offer and
     * own review as the only loaded `offers` and `reviews`. With $history, the
     * status timeline too.
     */
    #[Scope]
    protected function presentableTo(Builder $query, User $viewer, bool $history = false): void
    {
        $query->with([
            'pickupArea',
            'dropoffArea',
            'customer',
            'rider' => fn (BelongsTo $rider) => $rider->withRiderRecord(),
            'offers' => fn (HasMany $offers) => $offers->where('rider_id', $viewer->id),
            'reviews' => fn (HasMany $reviews) => $reviews->where('reviewer_id', $viewer->id),
            'photos',
            ...($history ? ['statusEvents'] : []),
        ])->withCount([
            'pendingOffers',
            'messages as unread_messages_count' => fn (Builder $messages) => $messages
                ->where('sender_id', '!=', $viewer->id)
                ->whereRaw(
                    'messages.id > coalesce(case when errands.customer_id = ? then errands.customer_read_message_id else errands.rider_read_message_id end, 0)',
                    [$viewer->id],
                ),
        ]);
    }

    public function isOpenForOffers(): bool
    {
        return $this->status === ErrandStatus::Open && $this->expires_at->isFuture();
    }

    /**
     * Messages can be sent once a rider is chosen, while the errand runs, and
     * for a while after it ends (config `patulod.messages.open_hours_after`)
     * for the last word: "left the change with the guard". Then the
     * conversation is read-only. If one side blocked the other, it closes as
     * soon as the errand ends.
     */
    public function acceptsMessages(): bool
    {
        if ($this->rider_id === null) {
            return false;
        }
        if (in_array($this->status, ErrandStatus::inProgress(), true)) {
            return true;
        }
        $endedAt = $this->completed_at ?? $this->cancelled_at;

        return $endedAt !== null
            && $endedAt->copy()->addHours(config('patulod.messages.open_hours_after'))->isFuture()
            && ! Blocks::between($this->customer_id, $this->rider_id);
    }

    /** The column holding the last message $user has read here: they are the customer or the rider. */
    public function readMarkerColumnFor(User $user): string
    {
        return $this->customer_id === $user->id ? 'customer_read_message_id' : 'rider_read_message_id';
    }

    /** "PT-1001": short enough to read out over the phone, never reused. */
    public static function codeFor(int $id): string
    {
        return 'PT-'.(1000 + $id);
    }
}
