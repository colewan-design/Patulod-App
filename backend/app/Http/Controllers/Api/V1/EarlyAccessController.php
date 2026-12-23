<?php

namespace App\Http\Controllers\Api\V1;

use App\Http\Controllers\Controller;
use App\Models\EarlyAccessSignup;
use App\Services\OneTimeCodes;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

/** The website's early-access form. Answers the same whether or not the address was already there. */
class EarlyAccessController extends Controller
{
    public function __invoke(Request $request): Response
    {
        $data = $request->validate([
            'email' => ['required', 'string', 'email:rfc', 'max:254'],
            'audience' => ['required', 'string', 'in:customer,rider'],
        ]);

        EarlyAccessSignup::firstOrCreate([
            'email' => OneTimeCodes::normalize($data['email']),
            'audience' => $data['audience'],
        ]);

        return response()->noContent();
    }
}
