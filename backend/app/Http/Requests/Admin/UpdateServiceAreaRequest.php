<?php

namespace App\Http\Requests\Admin;

use App\Rules\GeoJsonPolygon;
use Illuminate\Foundation\Http\FormRequest;

class UpdateServiceAreaRequest extends FormRequest
{
    public function rules(): array
    {
        return [
            'name' => ['sometimes', 'string', 'min:2', 'max:100'],
            'enabled' => ['sometimes', 'boolean'],
            'boundary' => ['sometimes', 'array', new GeoJsonPolygon],
        ];
    }
}
