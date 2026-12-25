<?php

/*
 * Marketplace rules (plan §15). The values are the defaults chosen in
 * November 2026 to start Phase 2. Each one is a product decision: change it
 * here rather than in code.
 */
return [

    /* Where people write for help. The apps show the same address (core/model Support.kt). */
    'support_email' => env('PATULOD_SUPPORT_EMAIL', 'support@omaykan.com'),

    /*
     * Six digits that sign in the two app store reviewer accounts and nobody
     * else (App\Services\ReviewAccounts). Empty switches those accounts off.
     */
    'review_code' => env('PATULOD_REVIEW_CODE'),

    /*
     * Passenger rides ("Patulod" in the apps). Off by default; production has
     * them on since 25 December 2026. Komyuter doesn't insure them (website/src/Terms.jsx).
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

    /*
     * The fee the customer app suggests, in centavos: `base` covers the first
     * `base_meters` by road, then `per_km`, plus the category's extra. Only a
     * suggestion: riders quote their own fee.
     */
    'fees' => [
        'base' => 6_000,
        'base_meters' => 2_000,
        'per_km' => 1_000,
        'extras' => ['pabili' => 3_000, 'queueing' => 5_000],
    ],

    /* What one errand may carry. The Terms (website/src/Terms.jsx) state the same limits. */
    'items' => [
        'max_weight_kg' => 15,
        'max_side_cm' => 45,
        /* Centavos: what a parcel may be worth, as nothing is insured, and what a pabili may cost. */
        'max_value' => 500_000,
        'max_purchase_budget' => 300_000,
    ],

    'reports' => [
        /* Safety and harassment are looked at the same day; anything else within this many days. */
        'answer_days' => 3,
        /*
         * The portal points out an account with this many confirmed reports
         * within window_days. An administrator still decides.
         */
        'review_after' => 3,
        'window_days' => 90,
        /* How long someone has to appeal a warning or a suspension. */
        'appeal_days' => 14,
    ],

    'messages' => [
        /*
         * Hours after an errand is done or cancelled that its customer and
         * rider can still message each other, and see each other's number.
         * After that the conversation is read-only and the numbers are gone.
         */
        'open_hours_after' => 24,

        /* Anti-spam: how many times one person may send the same words within this many minutes. */
        'max_repeats' => 3,
        'repeat_window_minutes' => 10,
    ],

    'photos' => [
        /*
         * Photos of each kind one errand may carry: the customer's reference
         * photos, the rider's proof of pickup, and their proof of completion.
         */
        'max_per_kind' => 3,

        /* Minutes after an errand is done that its rider can still add a completion photo. */
        'completion_minutes_after' => 60,
    ],

    'notifications' => [
        /* Days the in-app history keeps a notice before the daily prune removes it. */
        'keep_days' => 60,
    ],

    /*
     * How long personal data is kept, in days (App\Services\Retention, daily).
     * The website's privacy page (website/src/Privacy.jsx) states these
     * periods, so change both together.
     */
    'retention' => [
        /* After an errand ends: its description, addresses, pins, messages and photos. */
        'errand_details_days' => 90,
        /* After an errand ends: who took part. */
        'errand_history_days' => 730,
        /* After the last report on an errand is closed: the reports, and what they held back. Warnings too. */
        'report_days' => 365,
        /* Rider documents after the rider was last active, and applications after a rejection. */
        'rider_days' => 90,
    ],

    'saved_places' => [
        /* Places one customer may keep. */
        'max_per_user' => 10,
    ],

    'cancellations' => [
        /*
         * An account goes on the administrators' review list when it calls
         * off this many errands within window_days: a rider cancelling an
         * errand they carry, or a customer cancelling once a rider was chosen.
         * Cancelling an open errand before choosing anyone doesn't count.
         * Nothing happens to the account by itself; an administrator decides.
         */
        'review_after' => 3,
        'window_days' => 30,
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

        /*
         * Days before a rider's license expires that they are reminded. Once it
         * has, they get no new errands until a renewed one is approved.
         */
        'license_reminder_days' => 14,
    ],
];
