<?php

namespace App\Console\Commands;

use App\Services\Retention;
use Illuminate\Console\Command;

/** Deletes personal data past its period. The scheduler runs it daily (routes/console.php). */
class CleanUp extends Command
{
    protected $signature = 'patulod:clean-up';

    protected $description = 'Delete personal data that is past its retention period';

    public function handle(Retention $retention): int
    {
        foreach (array_filter($retention->run()) as $what => $count) {
            $this->info("Cleaned up {$what}: {$count}.");
        }

        return self::SUCCESS;
    }
}
