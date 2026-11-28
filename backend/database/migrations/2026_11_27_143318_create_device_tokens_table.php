<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * Firebase Cloud Messaging registrations (stack.md §2, "Push notifications").
 * Each row belongs to the sign-in that registered it, so signing out (or the
 * token expiring) stops pushes to that phone.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('device_tokens', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->foreignId('personal_access_token_id')->nullable()->constrained()->cascadeOnDelete();
            // customer or rider: which app the phone has, so each push goes to the right one.
            $table->string('app', 20);
            $table->string('token', 512)->unique();
            $table->timestamps();

            $table->index(['user_id', 'app']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('device_tokens');
    }
};
