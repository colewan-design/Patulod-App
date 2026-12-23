<?php

namespace App\Http\Requests;

use App\Models\ServiceArea;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;
use Illuminate\Validation\Validator;

/**
 * A place to keep: a short name of the customer's choosing, and the same
 * fields as an errand's stop. A pin, when given, has to be inside its area.
 */
class SavedPlaceRequest extends FormRequest
{
    public function rules(): array
    {
        return [
            'name' => ['required', 'string', 'max:30'],
            'label' => ['required', 'string', 'max:80'],
            'address' => ['required', 'string', 'max:160'],
            'landmark' => ['nullable', 'string', 'max:160'],
            'locality' => ['nullable', 'string', 'max:60'],
            'service_area_id' => ['required', 'integer', Rule::exists('service_areas', 'id')->where('enabled', true)],
            'latitude' => ['nullable', 'required_with:longitude', 'numeric', 'between:-90,90'],
            'longitude' => ['nullable', 'required_with:latitude', 'numeric', 'between:-180,180'],
        ];
    }

    public function messages(): array
    {
        return [
            'name.required' => 'Give it a name, like Home.',
            'service_area_id.exists' => 'Choose an area Komyuter serves.',
        ];
    }

    /** @return list<callable(Validator): void> */
    public function after(): array
    {
        return [
            function (Validator $validator): void {
                if ($validator->errors()->hasAny(['latitude', 'longitude', 'service_area_id']) || ! filled($this->input('latitude'))) {
                    return;
                }
                $area = ServiceArea::find($this->input('service_area_id'));
                if ($area !== null && ! $area->contains((float) $this->input('latitude'), (float) $this->input('longitude'))) {
                    $validator->errors()->add('latitude', ServiceArea::outsideMessage($area, (float) $this->input('latitude'), (float) $this->input('longitude')));
                }
            },
        ];
    }
}
