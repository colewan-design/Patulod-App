<?php

namespace App\Console\Commands;

use App\Models\EarlyAccessSignup;
use Illuminate\Console\Command;

/** Prints the early-access list as CSV, or takes an address off it. */
class ListEarlyAccess extends Command
{
    protected $signature = 'patulod:early-access {--remove= : Take this email address off the list}';

    protected $description = 'Print the early-access list, or remove someone from it';

    public function handle(): int
    {
        if ($email = $this->option('remove')) {
            $removed = EarlyAccessSignup::where('email', mb_strtolower(trim($email)))->delete();
            $this->info($removed > 0 ? 'Removed.' : 'That address is not on the list.');

            return self::SUCCESS;
        }

        $this->line('email,audience,joined');
        foreach (EarlyAccessSignup::orderBy('id')->lazy() as $signup) {
            $this->line("{$signup->email},{$signup->audience},{$signup->created_at->toDateString()}");
        }

        return self::SUCCESS;
    }
}
