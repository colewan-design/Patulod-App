<?php

namespace App\Console\Commands;

use App\Services\ReviewAccounts;
use Illuminate\Console\Command;

/**
 * Keeps the app store reviewers' accounts and made-up errands ready, or
 * closes them when PATULOD_REVIEW_CODE is empty. The scheduler runs it every
 * few minutes (routes/console.php), so an errand a reviewer posts gets offers.
 */
class PrepareReviewAccounts extends Command
{
    protected $signature = 'patulod:review-accounts';

    protected $description = "Keep the app store reviewers' accounts ready, or close them when switched off";

    public function handle(ReviewAccounts $accounts): int
    {
        if (ReviewAccounts::code() === null) {
            $accounts->close();
            $this->info('Off: PATULOD_REVIEW_CODE is not six digits.');
        } else {
            $accounts->prepare();
            $this->info('Ready: '.ReviewAccounts::CUSTOMER.' and '.ReviewAccounts::RIDER.'.');
        }

        return self::SUCCESS;
    }
}
