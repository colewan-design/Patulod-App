<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * The road distance of an errand, as the customer's app measured it, and when
 * an account was deleted by its owner (App\Services\AccountDeletion).
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::table('errands', function (Blueprint $table) {
            $table->unsignedInteger('distance_meters')->nullable();
        });

        Schema::table('users', function (Blueprint $table) {
            $table->timestamp('deleted_at')->nullable();
        });
    }

    public function down(): void
    {
        Schema::table('errands', fn (Blueprint $table) => $table->dropColumn('distance_meters'));
        Schema::table('users', fn (Blueprint $table) => $table->dropColumn('deleted_at'));
    }
};
