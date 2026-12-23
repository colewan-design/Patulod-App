<?php

namespace App\Listeners;

use App\Enums\ErrandCategory;
use App\Enums\ErrandPhotoKind;
use App\Enums\ErrandStatus;
use App\Enums\OfferStatus;
use App\Events\ErrandChanged;
use App\Events\ErrandPhotosChanged;
use App\Events\MessageSent;
use App\Events\OfferChanged;
use App\Models\Errand;
use App\Models\User;
use App\Notifications\PushNotice;
use Illuminate\Support\Str;

/**
 * Turns marketplace changes into notices for the people they concern: the
 * in-app history always, and pushes to their phones once Firebase is set up
 * (stack.md §6: FCM for background alerts; Reverb while the app is open).
 * Nobody hears about their own action. PushNotice decides where each goes.
 */
class SendPushNotices
{
    public function handle(ErrandChanged|OfferChanged|MessageSent|ErrandPhotosChanged $event): void
    {
        match (true) {
            $event instanceof ErrandChanged => $this->errandChanged($event),
            $event instanceof OfferChanged => $this->offerChanged($event),
            $event instanceof MessageSent => $this->messageSent($event),
            $event instanceof ErrandPhotosChanged => $this->photoAdded($event),
        };
    }

    private function errandChanged(ErrandChanged $event): void
    {
        $errand = $event->errand->fresh(['customer', 'rider']);
        $code = $errand->code;
        $customer = $errand->customer;
        $rider = $errand->rider;
        $riderName = $rider?->firstName() ?: 'Your rider';
        $byCustomer = $event->actorId === $errand->customer_id;
        $isRide = $errand->category === ErrandCategory::Ride;

        match ($errand->status) {
            ErrandStatus::Assigned => $this->assigned($errand),
            ErrandStatus::OnTheWay => $this->push($customer, 'customer', "{$riderName} is on the way", $code, $errand),
            ErrandStatus::PickedUpOrPurchased => $this->push($customer, 'customer', match (true) {
                $isRide => "{$riderName} is at the pickup",
                $errand->category->isPurchase() => "{$riderName} bought your items",
                default => "{$riderName} has it",
            }, $code, $errand),
            ErrandStatus::DeliveringOrInProgress => $isRide ? null
                : $this->push($customer, 'customer', "{$riderName} is heading to you", $code, $errand),
            ErrandStatus::Completed => $byCustomer
                ? $this->push($rider, 'rider', "{$code} is done", "{$this->peso($errand->agreed_fee)} is yours in full. Rate {$customer->firstName()} when you have a moment.", $errand)
                : $this->push($customer, 'customer', "{$code} is done", "Rate {$riderName} when you have a moment.", $errand),
            ErrandStatus::Cancelled => match (true) {
                $errand->cancelled_by === 'patulod' => $this->cancelledByPatulod($errand),
                $byCustomer => $this->push($rider, 'rider', "{$code} was cancelled", (string) $errand->cancel_reason, $errand),
                default => $this->push($customer, 'customer', "{$riderName} cancelled {$code}", (string) $errand->cancel_reason, $errand),
            },
            ErrandStatus::Expired => $this->push($customer, 'customer', "No rider was chosen for {$code}", "It has closed. Post it again whenever you're ready.", $errand),
            default => null,
        };

        // An open errand that closed takes its riders' waiting offers with it.
        if ($event->feedChanged && in_array($errand->status, [ErrandStatus::Cancelled, ErrandStatus::Expired], true)) {
            $this->offersClosed($errand);
        }
    }

    /** Riders whose offers were still waiting hear that the errand is gone. */
    private function offersClosed(Errand $errand): void
    {
        $why = match (true) {
            $errand->status === ErrandStatus::Expired => 'No rider was chosen in time, so your offer closed.',
            $errand->cancelled_by === 'patulod' => 'Komyuter took it down, so your offer closed.',
            default => 'The customer cancelled it, so your offer closed.',
        };

        $errand->offers()
            ->whereIn('status', [OfferStatus::Pending->value, OfferStatus::Expired->value])
            ->with('rider')
            ->get()
            ->each(fn ($offer) => $this->push($offer->rider, 'rider', "{$errand->code} closed", $why, $errand));
    }

    /** The chosen rider hears it's theirs; the others, that someone else was chosen. */
    private function assigned(Errand $errand): void
    {
        $this->push($errand->rider, 'rider', "{$errand->customer->firstName()} chose your offer",
            "{$errand->code}: {$this->peso($errand->agreed_fee)} is yours in full. Head out when you're ready.", $errand);

        $errand->offers()->where('status', OfferStatus::Declined->value)->with('rider')->get()
            ->each(fn ($offer) => $this->push($offer->rider, 'rider', 'Another rider was chosen',
                "{$errand->code} went to someone else. New errands keep coming in the feed.", $errand));
    }

    /** Moderation: both sides hear it, with the reason. */
    private function cancelledByPatulod(Errand $errand): void
    {
        $title = "Komyuter cancelled {$errand->code}";
        $this->push($errand->customer, 'customer', $title, (string) $errand->cancel_reason, $errand);
        $this->push($errand->rider, 'rider', $title, (string) $errand->cancel_reason, $errand);
    }

    /** The rider's proof reaches the customer; reference photos are the customer's own. */
    private function photoAdded(ErrandPhotosChanged $event): void
    {
        if ($event->added === null || ! $event->kind->isProof()) {
            return;
        }

        $errand = $event->errand->fresh(['customer', 'rider']);
        $riderName = $errand->rider?->firstName() ?: 'Your rider';
        $this->push($errand->customer, 'customer', "{$riderName} added a photo",
            ($event->kind === ErrandPhotoKind::Pickup ? 'Proof of pickup' : 'Proof of completion')." for {$errand->code}.", $errand);
    }

    private function offerChanged(OfferChanged $event): void
    {
        $offer = $event->offer->fresh(['errand.customer', 'rider']);
        if (! $event->isNew || $offer->status !== OfferStatus::Pending) {
            return;
        }

        $this->push($offer->errand->customer, 'customer', "New offer on {$offer->errand->code}",
            "{$offer->rider->firstName()} offered {$this->peso($offer->fee)}.", $offer->errand);
    }

    private function messageSent(MessageSent $event): void
    {
        $message = $event->message->fresh(['errand', 'sender']);
        $errand = $message->errand;
        $toCustomer = $message->sender_id !== $errand->customer_id;
        $recipient = User::find($toCustomer ? $errand->customer_id : $errand->rider_id);

        $this->push($recipient, $toCustomer ? 'customer' : 'rider', "Message from {$message->sender->firstName()}",
            Str::limit($message->body, 100), $errand, channel: 'messages');
    }

    /** A tapped notice opens its errand in the app; a message opens the errand's chat (`open`). */
    private function push(?User $to, string $app, string $title, string $body, Errand $errand, string $channel = 'errands'): void
    {
        $data = ['errand_id' => (string) $errand->id, 'code' => (string) $errand->code];
        if ($channel === 'messages') {
            $data['open'] = 'chat';
        }

        $to?->notify(new PushNotice($app, $title, $body, $channel, $data));
    }

    /** 9000 → "₱90", 28980 → "₱289.80". */
    private function peso(?int $centavos): string
    {
        $centavos ??= 0;

        return '₱'.number_format($centavos / 100, $centavos % 100 === 0 ? 0 : 2);
    }
}
