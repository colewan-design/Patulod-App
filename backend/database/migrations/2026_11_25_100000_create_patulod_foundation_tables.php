<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/*
 * Phase 1 (plan §12): roles, sign-in codes, rider verification, service areas
 * and the administrators' audit trail.
 */
return new class extends Migration
{
    public function up(): void
    {
        // customer, rider, admin (App\Enums\Role). A user may hold several:
        // the rider role is granted only when an administrator approves.
        Schema::create('user_roles', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('role', 20);
            $table->timestamps();
            $table->unique(['user_id', 'role']);
        });

        // Emailed one-time codes. Only a keyed hash is stored.
        Schema::create('one_time_codes', function (Blueprint $table) {
            $table->id();
            $table->string('email');
            $table->string('purpose', 20);
            $table->string('code_hash', 64);
            $table->unsignedTinyInteger('attempts')->default(0);
            $table->timestamp('expires_at');
            $table->timestamp('consumed_at')->nullable();
            $table->timestamps();
            $table->index(['email', 'purpose']);
        });

        Schema::create('rider_profiles', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->unique()->constrained()->cascadeOnDelete();
            $table->string('status', 20)->index();
            $table->string('vehicle_type', 20);
            $table->string('plate_number', 16);
            $table->string('license_number', 32);
            $table->date('license_expires_on');
            $table->boolean('is_available')->default(false);
            $table->timestamp('submitted_at');
            $table->timestamp('reviewed_at')->nullable();
            $table->foreignId('reviewed_by')->nullable()->constrained('users')->nullOnDelete();
            // Shown to the rider: why they were rejected or suspended.
            $table->text('review_note')->nullable();
            $table->timestamps();
        });

        // Files live on the private disk; administrators open them through a
        // signed, expiring, audited route.
        Schema::create('rider_documents', function (Blueprint $table) {
            $table->id();
            $table->foreignId('rider_profile_id')->constrained()->cascadeOnDelete();
            $table->string('type', 20);
            $table->string('path');
            $table->string('mime', 100);
            $table->unsignedInteger('size');
            $table->timestamps();
            $table->unique(['rider_profile_id', 'type']);
        });

        // boundary: a GeoJSON Polygon or MultiPolygon geometry (WGS84).
        Schema::create('service_areas', function (Blueprint $table) {
            $table->id();
            $table->string('name');
            $table->string('slug')->unique();
            $table->boolean('enabled')->default(true);
            $table->json('boundary');
            $table->timestamps();
        });

        Schema::create('admin_audit_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('admin_id')->nullable()->constrained('users')->nullOnDelete();
            $table->string('action', 50);
            $table->string('subject_type', 50)->nullable();
            $table->unsignedBigInteger('subject_id')->nullable();
            $table->text('reason')->nullable();
            $table->json('meta')->nullable();
            $table->string('ip', 45)->nullable();
            $table->timestamp('created_at')->nullable();
            $table->index(['subject_type', 'subject_id']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('admin_audit_logs');
        Schema::dropIfExists('service_areas');
        Schema::dropIfExists('rider_documents');
        Schema::dropIfExists('rider_profiles');
        Schema::dropIfExists('one_time_codes');
        Schema::dropIfExists('user_roles');
    }
};
