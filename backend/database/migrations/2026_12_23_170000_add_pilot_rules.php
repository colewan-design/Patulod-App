<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

/* The rules decided for the pilot: who may ride, warnings, and the official service-area boundaries. */
return new class extends Migration
{
    /** The rectangles the areas started with. A boundary someone has drawn since is left alone. */
    private const RECTANGLES = [
        'baguio-city' => [120.5438, 16.3575, 120.6360, 16.4345],
        'la-trinidad' => [120.5436, 16.4286, 120.6591, 16.5137],
    ];

    public function up(): void
    {
        // Null on applications sent before these were asked.
        Schema::table('rider_profiles', function (Blueprint $table) {
            $table->timestamp('adult_confirmed_at')->nullable();
            $table->boolean('owns_motorcycle')->nullable();
        });

        Schema::create('user_warnings', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->foreignId('admin_id')->nullable()->constrained('users')->nullOnDelete();
            $table->string('reason', 500);
            $table->timestamps();
            $table->index(['user_id', 'created_at']);
        });

        // How often people asked for a place outside the areas: a number for each town and month, nobody's name or pin.
        Schema::create('outside_area_counts', function (Blueprint $table) {
            $table->id();
            $table->string('month', 7);
            $table->string('town', 60);
            $table->unsignedInteger('requests')->default(0);
            $table->unique(['month', 'town']);
        });

        $official = json_decode(file_get_contents(resource_path('geo/service-areas.json')), true, flags: JSON_THROW_ON_ERROR);
        foreach (self::RECTANGLES as $slug => [$west, $south, $east, $north]) {
            $area = DB::table('service_areas')->where('slug', $slug)->first();
            $rectangle = [[[$west, $south], [$east, $south], [$east, $north], [$west, $north], [$west, $south]]];
            if ($area !== null && (json_decode($area->boundary, true)['coordinates'] ?? null) == $rectangle) {
                DB::table('service_areas')->where('id', $area->id)
                    ->update(['boundary' => json_encode($official[$slug]), 'updated_at' => now()]);
            }
        }
    }

    public function down(): void
    {
        Schema::dropIfExists('outside_area_counts');
        Schema::dropIfExists('user_warnings');
        Schema::table('rider_profiles', fn (Blueprint $table) => $table->dropColumn(['adult_confirmed_at', 'owns_motorcycle']));
    }
};
