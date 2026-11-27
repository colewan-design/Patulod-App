<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * Phase 2 (plan §12): errands, riders' offers, and the immutable status
 * history. Money is integer centavos (stack.md §5). An errand has exactly one
 * pickup and one drop-off; multi-stop errands are deferred (plan §10).
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('errands', function (Blueprint $table) {
            $table->id();
            // "PT-1001": what people read out to each other. Set right after insert, from the id.
            $table->string('code', 16)->nullable()->unique();
            $table->foreignId('customer_id')->constrained('users');
            // The client's key for this post, so a retried request never creates a second errand.
            $table->string('idempotency_key', 64);
            $table->string('category', 20);
            $table->string('status', 30);
            $table->text('description');

            foreach (['pickup', 'dropoff'] as $stop) {
                $table->string("{$stop}_label", 80);
                $table->string("{$stop}_address", 160);
                $table->string("{$stop}_landmark", 160)->nullable();
                // A neighbourhood or barangay, e.g. "Aurora Hill": shown to riders before assignment.
                $table->string("{$stop}_locality", 60)->nullable();
                $table->foreignId("{$stop}_area_id")->constrained('service_areas');
                // The map pin, when the customer placed one. Withheld with the address until assignment.
                $table->decimal("{$stop}_latitude", 9, 6)->nullable();
                $table->decimal("{$stop}_longitude", 9, 6)->nullable();
            }

            $table->unsignedInteger('suggested_fee')->nullable();
            // Pabili only: the customer's money for the goods, kept apart from the rider's fee.
            $table->unsignedInteger('purchase_budget')->nullable();
            $table->string('purchase_funding', 20)->nullable();
            $table->string('payment_method', 20);
            $table->timestamp('needed_by')->nullable();
            $table->timestamp('expires_at');

            // The assignment: who was chosen and the fee agreed, as a snapshot (plan §4).
            $table->foreignId('rider_id')->nullable()->constrained('users');
            $table->unsignedInteger('agreed_fee')->nullable();
            $table->timestamp('assigned_at')->nullable();
            $table->timestamp('estimated_done_at')->nullable();
            $table->timestamp('completed_at')->nullable();

            $table->timestamp('cancelled_at')->nullable();
            $table->string('cancelled_by', 20)->nullable();
            $table->text('cancel_reason')->nullable();
            $table->timestamps();

            $table->unique(['customer_id', 'idempotency_key']);
            // The rider feed and the expiry sweep: open errands by closing time.
            $table->index(['status', 'expires_at']);
            $table->index(['rider_id', 'status']);
        });

        // One offer per rider per errand; editing changes the row while it is pending.
        Schema::create('offers', function (Blueprint $table) {
            $table->id();
            $table->foreignId('errand_id')->constrained()->cascadeOnDelete();
            $table->foreignId('rider_id')->constrained('users');
            $table->string('status', 20);
            $table->unsignedInteger('fee');
            $table->unsignedSmallInteger('minutes');
            $table->string('note', 200)->nullable();
            $table->timestamps();

            $table->unique(['errand_id', 'rider_id']);
            $table->index(['rider_id', 'status']);
        });

        // Every change of status, who made it and why. Rows are only ever added.
        Schema::create('errand_status_events', function (Blueprint $table) {
            $table->id();
            $table->foreignId('errand_id')->constrained()->cascadeOnDelete();
            $table->string('from_status', 30)->nullable();
            $table->string('to_status', 30);
            $table->foreignId('actor_id')->nullable()->constrained('users')->nullOnDelete();
            // customer, rider or system (expiry)
            $table->string('actor_role', 20);
            $table->text('reason')->nullable();
            $table->timestamp('created_at')->nullable();

            $table->index(['errand_id', 'id']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('errand_status_events');
        Schema::dropIfExists('offers');
        Schema::dropIfExists('errands');
    }
};
