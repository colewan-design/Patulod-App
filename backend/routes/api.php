<?php

use App\Http\Controllers\Api\V1\Admin;
use App\Http\Controllers\Api\V1\AuthController;
use App\Http\Controllers\Api\V1\MeController;
use App\Http\Controllers\Api\V1\RiderApplicationController;
use App\Http\Controllers\Api\V1\RiderAvailabilityController;
use App\Http\Controllers\Api\V1\ServiceAreaController;
use Illuminate\Support\Facades\Route;

/*
 * Patulod API v1.
 *
 * Mobile apps authenticate with Sanctum bearer tokens (auth:sanctum).
 * The admin portal authenticates with a session cookie (auth:web) that only
 * password + emailed code can create; admin routes never accept tokens.
 * Roles are checked on every protected route: role:rider, role:admin.
 */
Route::prefix('v1')->group(function () {
    Route::post('auth/email-code', [AuthController::class, 'requestCode'])->middleware('throttle:email-code');
    Route::post('auth/verify', [AuthController::class, 'verify'])->middleware('throttle:verify-code');
    Route::get('service-areas', [ServiceAreaController::class, 'index']);

    Route::middleware('auth:sanctum')->group(function () {
        Route::post('auth/logout', [AuthController::class, 'logout']);
        Route::get('me', [MeController::class, 'show']);
        Route::patch('me', [MeController::class, 'update']);

        Route::get('rider/application', [RiderApplicationController::class, 'show']);
        Route::post('rider/application', [RiderApplicationController::class, 'store'])->middleware('throttle:uploads');

        Route::middleware('role:rider')->group(function () {
            Route::put('rider/availability', RiderAvailabilityController::class);
        });
    });

    Route::prefix('admin')->name('admin.')->middleware('web')->group(function () {
        Route::post('login', [Admin\SessionController::class, 'login'])->middleware('throttle:admin-login');
        Route::post('login/verify', [Admin\SessionController::class, 'verify'])->middleware('throttle:verify-code');

        Route::middleware(['auth:web', 'role:admin'])->group(function () {
            Route::get('me', [Admin\SessionController::class, 'me']);
            Route::post('logout', [Admin\SessionController::class, 'logout']);
            Route::get('dashboard', [Admin\OverviewController::class, 'dashboard']);
            Route::get('audit-logs', [Admin\OverviewController::class, 'auditLogs']);

            Route::get('rider-applications', [Admin\RiderApplicationController::class, 'index']);
            Route::get('rider-applications/{riderProfile}', [Admin\RiderApplicationController::class, 'show']);
            Route::post('rider-applications/{riderProfile}/approve', [Admin\RiderApplicationController::class, 'approve']);
            Route::post('rider-applications/{riderProfile}/reject', [Admin\RiderApplicationController::class, 'reject']);
            Route::post('rider-applications/{riderProfile}/suspend', [Admin\RiderApplicationController::class, 'suspend']);
            Route::post('rider-applications/{riderProfile}/reinstate', [Admin\RiderApplicationController::class, 'reinstate']);
            Route::get('rider-documents/{riderDocument}', [Admin\RiderDocumentController::class, 'show'])
                ->middleware('signed:relative')->name('rider-documents.show');

            Route::get('service-areas', [Admin\ServiceAreaController::class, 'index']);
            Route::patch('service-areas/{serviceArea}', [Admin\ServiceAreaController::class, 'update']);
        });
    });
});
