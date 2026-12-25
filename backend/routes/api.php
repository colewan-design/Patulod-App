<?php

use App\Http\Controllers\Api\V1\Admin;
use App\Http\Controllers\Api\V1\AuthController;
use App\Http\Controllers\Api\V1\AvatarController;
use App\Http\Controllers\Api\V1\BlockController;
use App\Http\Controllers\Api\V1\DeviceTokenController;
use App\Http\Controllers\Api\V1\EarlyAccessController;
use App\Http\Controllers\Api\V1\EmailController;
use App\Http\Controllers\Api\V1\ErrandController;
use App\Http\Controllers\Api\V1\ErrandMessageController;
use App\Http\Controllers\Api\V1\ErrandOfferController;
use App\Http\Controllers\Api\V1\ErrandPhotoController;
use App\Http\Controllers\Api\V1\ErrandReportController;
use App\Http\Controllers\Api\V1\ErrandReviewController;
use App\Http\Controllers\Api\V1\ErrandRulesController;
use App\Http\Controllers\Api\V1\MeController;
use App\Http\Controllers\Api\V1\NotificationController;
use App\Http\Controllers\Api\V1\OutsideAreaController;
use App\Http\Controllers\Api\V1\RealtimeController;
use App\Http\Controllers\Api\V1\RiderApplicationController;
use App\Http\Controllers\Api\V1\RiderAvailabilityController;
use App\Http\Controllers\Api\V1\RiderErrandController;
use App\Http\Controllers\Api\V1\RiderFeedController;
use App\Http\Controllers\Api\V1\RiderLicenseController;
use App\Http\Controllers\Api\V1\RiderOfferController;
use App\Http\Controllers\Api\V1\RiderProfileController;
use App\Http\Controllers\Api\V1\RiderVehicleController;
use App\Http\Controllers\Api\V1\SavedPlaceController;
use App\Http\Controllers\Api\V1\ServiceAreaController;
use Illuminate\Support\Facades\Route;

/*
 * Komyuter API v1.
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
    Route::get('errand-rules', ErrandRulesController::class);
    Route::post('early-access', EarlyAccessController::class)->middleware('throttle:early-access');

    Route::middleware('auth:sanctum')->group(function () {
        Route::post('auth/logout', [AuthController::class, 'logout']);
        Route::get('me', [MeController::class, 'show']);
        Route::get('realtime', RealtimeController::class);
        Route::put('devices/push-token', [DeviceTokenController::class, 'update']);
        Route::delete('devices/push-token', [DeviceTokenController::class, 'destroy']);
        Route::patch('me', [MeController::class, 'update']);
        Route::delete('me', [MeController::class, 'destroy']);
        Route::post('me/email-code', [EmailController::class, 'requestCode'])->middleware('throttle:change-email');
        Route::put('me/email', [EmailController::class, 'update'])->middleware('throttle:verify-code');
        Route::post('me/avatar', [AvatarController::class, 'store'])->middleware('throttle:photos');
        Route::delete('me/avatar', [AvatarController::class, 'destroy']);
        Route::get('users/{user}/avatar', [AvatarController::class, 'show']);
        Route::get('me/places', [SavedPlaceController::class, 'index']);
        Route::post('me/places', [SavedPlaceController::class, 'store']);
        Route::delete('me/places/{place}', [SavedPlaceController::class, 'destroy']);
        Route::get('me/blocks', [BlockController::class, 'index']);
        Route::delete('me/blocks/{user}', [BlockController::class, 'destroy'])->whereNumber('user');

        Route::post('outside-areas', OutsideAreaController::class)->middleware('throttle:outside-areas');

        // The in-app history, one per app (?app=customer or rider).
        Route::get('notifications', [NotificationController::class, 'index']);
        Route::get('notifications/unread', [NotificationController::class, 'unread']);
        Route::post('notifications/read', [NotificationController::class, 'read']);

        Route::get('rider/application', [RiderApplicationController::class, 'show']);
        Route::post('rider/application', [RiderApplicationController::class, 'store'])->middleware('throttle:uploads');

        // Errands (plan §5.1). Showing and cancelling also serve the assigned rider; ErrandPolicy decides.
        Route::get('errands', [ErrandController::class, 'index']);
        Route::post('errands', [ErrandController::class, 'store'])->middleware('throttle:errands');
        Route::get('errands/{errand}', [ErrandController::class, 'show']);
        Route::post('errands/{errand}/confirm', [ErrandController::class, 'confirm']);
        Route::post('errands/{errand}/cancel', [ErrandController::class, 'cancel']);
        Route::get('errands/{errand}/offers', [ErrandOfferController::class, 'index']);
        Route::post('errands/{errand}/offers/{offer}/accept', [ErrandOfferController::class, 'accept'])->scopeBindings();
        Route::post('errands/{errand}/review', [ErrandReviewController::class, 'store']);
        Route::get('errands/{errand}/messages', [ErrandMessageController::class, 'index']);
        Route::post('errands/{errand}/messages', [ErrandMessageController::class, 'store'])->middleware('throttle:messages');
        Route::put('errands/{errand}/messages/read', [ErrandMessageController::class, 'read']);
        Route::post('errands/{errand}/photos', [ErrandPhotoController::class, 'store'])->middleware('throttle:photos');
        Route::get('errands/{errand}/photos/{photo}', [ErrandPhotoController::class, 'show'])->scopeBindings();
        Route::delete('errands/{errand}/photos/{photo}', [ErrandPhotoController::class, 'destroy'])->scopeBindings();
        // Reporting or blocking the other side (plan §9). ErrandPolicy::report decides who may.
        Route::post('errands/{errand}/report', [ErrandReportController::class, 'store'])->middleware('throttle:reports');
        Route::post('errands/{errand}/block', [BlockController::class, 'store'])->middleware('throttle:reports');
        // A rider's profile, for customers they offered on or carry an errand for.
        Route::get('riders/{rider}', [RiderProfileController::class, 'show']);

        Route::middleware('role:rider')->group(function () {
            Route::put('rider/availability', RiderAvailabilityController::class);
            Route::put('rider/vehicle', RiderVehicleController::class);
            Route::post('rider/license', RiderLicenseController::class)->middleware('throttle:uploads');
            Route::get('rider/feed', RiderFeedController::class);
            Route::get('rider/offers', [RiderOfferController::class, 'index']);
            Route::put('rider/errands/{errand}/offer', [RiderOfferController::class, 'update'])->middleware('throttle:offers');
            Route::delete('rider/errands/{errand}/offer', [RiderOfferController::class, 'destroy']);
            Route::get('rider/errands', [RiderErrandController::class, 'index']);
            Route::get('rider/active', [RiderErrandController::class, 'active']);
            Route::post('rider/errands/{errand}/status', [RiderErrandController::class, 'advance']);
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
            Route::post('rider-applications/{riderProfile}/renewal/approve', [Admin\RiderApplicationController::class, 'approveRenewal']);
            Route::post('rider-applications/{riderProfile}/renewal/reject', [Admin\RiderApplicationController::class, 'rejectRenewal']);
            Route::get('rider-documents/{riderDocument}', [Admin\RiderDocumentController::class, 'show'])
                ->middleware('signed:relative')->name('rider-documents.show');

            Route::get('errands', [Admin\ErrandController::class, 'index']);
            Route::get('errands/{errand}', [Admin\ErrandController::class, 'show']);
            Route::post('errands/{errand}/cancel', [Admin\ErrandController::class, 'cancel']);
            Route::get('cancellation-reviews', [Admin\ErrandController::class, 'cancellationReviews']);
            Route::get('errand-photos/{errandPhoto}', [Admin\ErrandPhotoController::class, 'show'])
                ->middleware('signed:relative')->name('errand-photos.show');

            Route::get('users', [Admin\UserController::class, 'index']);
            Route::get('users/{user}', [Admin\UserController::class, 'show']);
            Route::post('users/{user}/suspend', [Admin\UserController::class, 'suspend']);
            Route::post('users/{user}/warn', [Admin\UserController::class, 'warn']);
            Route::post('users/{user}/reinstate', [Admin\UserController::class, 'reinstate']);

            Route::get('reports', [Admin\ReportController::class, 'index']);
            Route::get('reports/{report}', [Admin\ReportController::class, 'show']);
            Route::get('reports/{report}/messages', [Admin\ReportController::class, 'messages']);
            Route::post('reports/{report}/close', [Admin\ReportController::class, 'close']);

            Route::get('service-areas', [Admin\ServiceAreaController::class, 'index']);
            Route::get('outside-areas', [Admin\OverviewController::class, 'outsideAreas']);
            Route::patch('service-areas/{serviceArea}', [Admin\ServiceAreaController::class, 'update']);
        });
    });
});
