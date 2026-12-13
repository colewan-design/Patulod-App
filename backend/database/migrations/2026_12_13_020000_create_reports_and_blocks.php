<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * Phase 4 (plan §9, §11): reports about the other side of an errand, blocks
 * between two people, and suspending an account.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('reports', function (Blueprint $table) {
            $table->id();
            $table->foreignId('errand_id')->constrained()->cascadeOnDelete();
            $table->foreignId('reporter_id')->constrained('users');
            $table->foreignId('reported_id')->constrained('users');
            // customer or rider: which side of the errand the reporter was on.
            $table->string('reporter_role', 10);
            $table->string('reason', 20);
            $table->text('details')->nullable();
            // open, then resolved (something was done) or dismissed (nothing needed).
            $table->string('status', 20);
            // The administrator's own note. Neither side sees it.
            $table->text('note')->nullable();
            $table->foreignId('closed_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamp('closed_at')->nullable();
            $table->timestamps();

            $table->index(['status', 'id']);
            $table->index(['errand_id', 'reporter_id']);
            $table->index('reported_id');
        });

        // One row per direction. Either one keeps the two from being matched.
        Schema::create('user_blocks', function (Blueprint $table) {
            $table->id();
            $table->foreignId('blocker_id')->constrained('users')->cascadeOnDelete();
            $table->foreignId('blocked_id')->constrained('users')->cascadeOnDelete();
            // Where they met: it says who this was without naming a customer the rider never saw.
            $table->foreignId('errand_id')->constrained()->cascadeOnDelete();
            $table->timestamp('created_at')->nullable();

            $table->unique(['blocker_id', 'blocked_id']);
            $table->index('blocked_id');
        });

        Schema::table('users', function (Blueprint $table) {
            // Set while an administrator keeps this account out; the person sees the reason.
            $table->timestamp('suspended_at')->nullable();
            $table->text('suspension_reason')->nullable();
        });
    }

    public function down(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->dropColumn(['suspended_at', 'suspension_reason']);
        });
        Schema::dropIfExists('user_blocks');
        Schema::dropIfExists('reports');
    }
};
