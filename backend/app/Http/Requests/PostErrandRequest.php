<?php

namespace App\Http\Requests;

use App\Enums\ErrandCategory;
use App\Enums\PaymentMethod;
use App\Enums\PurchaseFunding;
use App\Models\ServiceArea;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;
use Illuminate\Validation\Validator;

/**
 * A new errand (plan §5.1, "Post an errand"): the category, what to do, the
 * pickup and drop-off, the customer's fee suggestion and, for pabili, the
 * purchase budget and who pays for the goods first.
 *
 * Each stop names its service area and carries a map pin inside it.
 * The road distance comes from the phone, which already asked Mapbox for the
 * route; it is for information only and sets no fee.
 * The client sends an Idempotency-Key header so a retry never posts twice.
 * Money is integer centavos.
 */
class PostErrandRequest extends FormRequest
{
    protected function prepareForValidation(): void
    {
        $this->merge(['idempotency_key' => $this->header('Idempotency-Key')]);
    }

    public function rules(): array
    {
        $centavos = fn (int $max): array => ['integer', 'min:100', "max:{$max}"];

        return [
            'idempotency_key' => ['required', 'string', 'min:8', 'max:64'],
            'category' => ['required', Rule::in(array_map(fn (ErrandCategory $c): string => $c->value, ErrandCategory::available()))],
            'description' => ['required', 'string', 'min:3', 'max:500'],
            ...$this->stopRules('pickup'),
            ...$this->stopRules('dropoff'),
            'distance_meters' => ['nullable', 'integer', 'min:1', 'max:200000'],
            'suggested_fee' => ['nullable', ...$centavos(1_000_000)],
            'purchase_budget' => ['nullable', 'required_if:category,pabili', 'prohibited_unless:category,pabili', ...$centavos(config('patulod.items.max_purchase_budget'))],
            'purchase_funding' => ['nullable', 'required_if:category,pabili', 'prohibited_unless:category,pabili', Rule::enum(PurchaseFunding::class)],
            'payment_method' => ['required', Rule::enum(PaymentMethod::class)],
            'needed_by' => ['nullable', 'date', 'after:now', 'before:'.now()->addHours(config('patulod.errands.max_lead_hours'))->toIso8601String()],
        ];
    }

    public function messages(): array
    {
        return [
            'idempotency_key.required' => 'Send an Idempotency-Key header with each new errand.',
            'category.in' => "Komyuter can't take that kind of errand yet.",
            'purchase_budget.required_if' => 'Say how much the items may cost, up to.',
            'purchase_budget.max' => 'A pabili can cost up to ₱'.number_format(config('patulod.items.max_purchase_budget') / 100).'.',
            'pickup.latitude.required' => 'Pin the pickup on the map.',
            'dropoff.latitude.required' => 'Pin the drop-off on the map.',
            'purchase_funding.required_if' => 'Say who pays for the items first.',
            'pickup.service_area_id.exists' => 'Choose an area Komyuter serves.',
            'dropoff.service_area_id.exists' => 'Choose an area Komyuter serves.',
            'needed_by.before' => 'Choose a time within the next two days.',
        ];
    }

    /** A pin has to be inside the area the customer chose for that stop. */
    public function after(): array
    {
        return [
            function (Validator $validator): void {
                foreach (['pickup', 'dropoff'] as $stop) {
                    $latitude = $this->input("{$stop}.latitude");
                    $longitude = $this->input("{$stop}.longitude");
                    if ($latitude === null || $longitude === null || $validator->errors()->hasAny([
                        "{$stop}.latitude", "{$stop}.longitude", "{$stop}.service_area_id",
                    ])) {
                        continue;
                    }

                    $area = ServiceArea::find($this->input("{$stop}.service_area_id"));
                    if ($area !== null && ! $area->contains((float) $latitude, (float) $longitude)) {
                        $validator->errors()->add("{$stop}.latitude", ServiceArea::outsideMessage($area, (float) $latitude, (float) $longitude));
                    }
                }
            },
        ];
    }

    /** @return array<string, list<mixed>> */
    private function stopRules(string $stop): array
    {
        return [
            $stop => ['required', 'array'],
            "{$stop}.label" => ['required', 'string', 'max:80'],
            "{$stop}.address" => ['required', 'string', 'max:160'],
            "{$stop}.landmark" => ['nullable', 'string', 'max:160'],
            "{$stop}.locality" => ['nullable', 'string', 'max:60'],
            "{$stop}.service_area_id" => ['required', 'integer', Rule::exists('service_areas', 'id')->where('enabled', true)],
            "{$stop}.latitude" => ['required', 'numeric', 'between:-90,90'],
            "{$stop}.longitude" => ['required', 'numeric', 'between:-180,180'],
        ];
    }
}
