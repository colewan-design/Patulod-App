<?php

namespace App\Console\Commands;

use App\Services\Errands;
use Illuminate\Console\Command;

/**
 * Closes open errands whose time to find a rider has passed, and their
 * pending offers. The scheduler runs it every minute (routes/console.php).
 */
class ExpireErrands extends Command
{
    protected $signature = 'patulod:expire-errands';

    protected $description = 'Expire open errands nobody chose a rider for in time';

    public function handle(Errands $errands): int
    {
        $expired = $errands->expireDue();
        if ($expired > 0) {
            $this->info("Expired {$expired} errand(s).");
        }

        return self::SUCCESS;
    }
}
