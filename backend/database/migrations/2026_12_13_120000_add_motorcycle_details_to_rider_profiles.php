<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * What the motorcycle looks like, so a customer choosing between offers, and
 * waiting at the pickup, knows which bike to expect: its make and model
 * ("Honda Click 125i") and colour ("Red"). New applications must give both;
 * riders approved before this add them from their service settings.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::table('rider_profiles', function (Blueprint $table) {
            $table->string('vehicle_model', 60)->nullable()->after('vehicle_type');
            $table->string('vehicle_color', 30)->nullable()->after('vehicle_model');
        });
    }

    public function down(): void
    {
        Schema::table('rider_profiles', function (Blueprint $table) {
            $table->dropColumn(['vehicle_model', 'vehicle_color']);
        });
    }
};
