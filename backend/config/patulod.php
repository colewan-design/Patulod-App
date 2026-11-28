<?php

/*
 * Marketplace rules (plan §15). The values are the defaults chosen in
 * November 2026 to start Phase 2. Each one is a product decision: change it
 * here rather than in code.
 */
return [

    /*
     * Passenger rides ("Patulod" in the apps) stay off until transport
     * authorization and passenger insurance are confirmed (stack.md §13).
     */
    'rides_enabled' => (bool) env('PATULOD_RIDES_ENABLED', false),

    'errands' => [
        /*
         * An open errand closes, as expired, when no offer has been accepted
         * this many minutes after posting, or at the customer's "needed by"
         * time if that comes first.
         */
        'open_minutes' => (int) env('PATULOD_ERRAND_OPEN_MINUTES', 180),

        /* How far ahead a customer may say they need an errand done. */
        'max_lead_hours' => 48,

        /* Open and in-progress errands one customer may have at once (anti-spam, plan §9). */
        'max_active_per_customer' => 3,
    ],

    'offers' => [
        /* Pending offers one rider may have out at once. */
        'max_pending_per_rider' => 5,
    ],

    'messages' => [
        /*
         * Hours after an errand is done or cancelled that its customer and
         * rider can still message each other. After that it is read-only.
         */
        'open_hours_after' => 24,
    ],

    /*
     * Where the apps connect for live updates (Laravel Reverb). REVERB_HOST
     * is where this server publishes, often "localhost"; the apps need the
     * address they can reach. Leave REVERB_CLIENT_HOST empty and the apps use
     * the API's own host (10.0.2.2 from the Android emulator).
     */
    'realtime' => [
        'host' => env('REVERB_CLIENT_HOST') ?: null,
        'port' => (int) env('REVERB_CLIENT_PORT', env('REVERB_PORT', 8080)),
        'scheme' => env('REVERB_CLIENT_SCHEME', env('REVERB_SCHEME', 'https')),
    ],

    'riders' => [
        /*
         * Errands one rider may carry at once. When a customer accepts an
         * offer and the rider reaches this number, the rider's other pending
         * offers lapse, so nobody can accept a rider who is already busy.
         */
        'max_active_errands' => 1,
    ],
];
