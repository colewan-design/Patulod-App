<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/* The motorcycle's model year, and renewing a license before or after it expires. */
return new class extends Migration
{
    private const COLUMNS = [
        'vehicle_year', 'license_reminded_at', 'license_stopped_at',
        'renewal_expires_on', 'renewal_submitted_at', 'renewal_note',
    ];

    public function up(): void
    {
        Schema::table('rider_profiles', function (Blueprint $table) {
            // Null for riders who applied before it was asked.
            $table->unsignedSmallInteger('vehicle_year')->nullable();
            // When this license's rider was told it is about to expire, and that it has.
            $table->timestamp('license_reminded_at')->nullable();
            $table->timestamp('license_stopped_at')->nullable();
            // A renewed license waiting for an administrator; its photo is a rider document.
            $table->date('renewal_expires_on')->nullable();
            $table->timestamp('renewal_submitted_at')->nullable();
            // Why the last one sent was turned down.
            $table->string('renewal_note', 500)->nullable();
        });
    }

    public function down(): void
    {
        Schema::table('rider_profiles', fn (Blueprint $table) => $table->dropColumn(self::COLUMNS));
    }
};
