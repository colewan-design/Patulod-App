<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * Phase 3 (plan §12): both sides rate each other after an errand, and the
 * customer and their rider message each other about it.
 */
return new class extends Migration
{
    public function up(): void
    {
        // One review per person per errand. reviewer_role says which way it goes:
        // "customer" rates their rider, "rider" rates their customer.
        Schema::create('reviews', function (Blueprint $table) {
            $table->id();
            $table->foreignId('errand_id')->constrained()->cascadeOnDelete();
            $table->foreignId('reviewer_id')->constrained('users');
            $table->foreignId('reviewee_id')->constrained('users');
            $table->string('reviewer_role', 20);
            $table->unsignedTinyInteger('rating');
            $table->string('comment', 500)->nullable();
            $table->timestamps();

            $table->unique(['errand_id', 'reviewer_id']);
            // A rider's average: reviews they received from customers.
            $table->index(['reviewee_id', 'reviewer_role']);
        });

        // The conversation is the errand: only its customer and assigned rider take part.
        Schema::create('messages', function (Blueprint $table) {
            $table->id();
            $table->foreignId('errand_id')->constrained()->cascadeOnDelete();
            $table->foreignId('sender_id')->constrained('users');
            $table->text('body');
            $table->timestamp('created_at')->nullable();

            $table->index(['errand_id', 'id']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('messages');
        Schema::dropIfExists('reviews');
    }
};
