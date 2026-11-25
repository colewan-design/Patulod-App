<?php

namespace Database\Seeders;

use Illuminate\Database\Seeder;

class DatabaseSeeder extends Seeder
{
    /** Reference data only. Administrators come from `php artisan patulod:admin`. */
    public function run(): void
    {
        $this->call(ServiceAreaSeeder::class);
    }
}
