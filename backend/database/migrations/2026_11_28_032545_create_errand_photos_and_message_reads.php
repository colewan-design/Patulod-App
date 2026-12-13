<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * Phase 3, second part (plan §12): photos on errands, where each side has read
 * up to in the conversation, and errands Komyuter itself called off.
 */
return new class extends Migration
{
    public function up(): void
    {
        // The customer's reference photos and the rider's proof (App\Enums\ErrandPhotoKind),
        // on the private disk. Never edited; a reference photo can be removed while the errand is open.
        Schema::create('errand_photos', function (Blueprint $table) {
            $table->id();
            $table->foreignId('errand_id')->constrained()->cascadeOnDelete();
            $table->foreignId('uploader_id')->constrained('users');
            $table->string('kind', 20);
            $table->string('path');
            $table->string('mime', 50);
            $table->unsignedInteger('size');
            $table->timestamp('created_at')->nullable();

            $table->index(['errand_id', 'kind']);
        });

        // The conversation has exactly two sides, so each errand keeps the last
        // message id each of them has seen. Unread = the other side's messages after it.
        Schema::table('errands', function (Blueprint $table) {
            $table->unsignedBigInteger('customer_read_message_id')->nullable();
            $table->unsignedBigInteger('rider_read_message_id')->nullable();
        });
    }

    public function down(): void
    {
        Schema::table('errands', function (Blueprint $table) {
            $table->dropColumn(['customer_read_message_id', 'rider_read_message_id']);
        });
        Schema::dropIfExists('errand_photos');
    }
};
