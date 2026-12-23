<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/* What the retention schedule needs (App\Services\Retention), and the website's early-access list. */
return new class extends Migration
{
    public function up(): void
    {
        Schema::table('errands', function (Blueprint $table) {
            $table->timestamp('details_removed_at')->nullable();
        });

        // Outlives the sign-in tokens, which are pruned after they expire.
        Schema::table('users', function (Blueprint $table) {
            $table->timestamp('last_seen_at')->nullable();
        });

        Schema::create('early_access_signups', function (Blueprint $table) {
            $table->id();
            $table->string('email');
            $table->string('audience', 20);
            $table->timestamps();
            $table->unique(['email', 'audience']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('early_access_signups');
        Schema::table('users', fn (Blueprint $table) => $table->dropColumn('last_seen_at'));
        Schema::table('errands', fn (Blueprint $table) => $table->dropColumn('details_removed_at'));
    }
};
