<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * Phase 3, last part (plan §5.1, §11): an in-app history of errand news for
 * each person, their saved places, and the profile's photo and contact
 * preference.
 */
return new class extends Migration
{
    public function up(): void
    {
        // Laravel's database notifications, with `data` as JSON so each app
        // can ask for its own (data->app is "customer" or "rider").
        Schema::create('notifications', function (Blueprint $table) {
            $table->uuid('id')->primary();
            $table->string('type');
            $table->morphs('notifiable');
            $table->json('data');
            $table->timestamp('read_at')->nullable();
            $table->timestamps();
        });

        // Places a customer uses often: "Home", "Lola's house". One stop each.
        Schema::create('saved_places', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('name', 30);
            $table->string('label', 80);
            $table->string('address', 160);
            $table->string('landmark', 160)->nullable();
            $table->string('locality', 60)->nullable();
            $table->foreignId('service_area_id')->constrained('service_areas');
            $table->decimal('latitude', 9, 6)->nullable();
            $table->decimal('longitude', 9, 6)->nullable();
            $table->timestamps();
        });

        Schema::table('users', function (Blueprint $table) {
            // call_or_message, or message_only: shown to the other side of an errand.
            $table->string('contact_preference', 20)->default('call_or_message');
            // The profile photo, on the private disk; its time versions the URL.
            $table->string('avatar_path')->nullable();
            $table->timestamp('avatar_updated_at')->nullable();
        });
    }

    public function down(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->dropColumn(['contact_preference', 'avatar_path', 'avatar_updated_at']);
        });
        Schema::dropIfExists('saved_places');
        Schema::dropIfExists('notifications');
    }
};
