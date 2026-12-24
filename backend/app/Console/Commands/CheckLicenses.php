<?php

namespace App\Console\Commands;

use App\Services\RiderLicenses;
use Illuminate\Console\Command;

/** Reminds riders about expiring licenses, and stops expired ones. The scheduler runs it daily (routes/console.php). */
class CheckLicenses extends Command
{
    protected $signature = 'patulod:check-licenses';

    protected $description = 'Remind riders whose license expires soon, and stop new errands for those whose has';

    public function handle(RiderLicenses $licenses): int
    {
        foreach (array_filter($licenses->checkExpiries()) as $what => $count) {
            $this->info(ucfirst($what).": {$count}.");
        }

        return self::SUCCESS;
    }
}
