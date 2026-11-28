<?php

namespace App\Http\Requests;

use App\Enums\ErrandPhotoKind;
use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;

/** One photo for an errand, and why: the customer's reference, or the rider's proof of pickup or completion. */
class AddErrandPhotoRequest extends FormRequest
{
    public function rules(): array
    {
        return [
            'kind' => ['required', Rule::enum(ErrandPhotoKind::class)],
            'photo' => ['required', 'file', 'image', 'mimes:jpg,jpeg,png,webp', 'max:8192'],
        ];
    }

    public function messages(): array
    {
        return [
            'photo.image' => "That file isn't a photo.",
            'photo.max' => 'That photo is too large. Use one under 8 MB.',
        ];
    }

    public function kind(): ErrandPhotoKind
    {
        return ErrandPhotoKind::from($this->validated('kind'));
    }
}
