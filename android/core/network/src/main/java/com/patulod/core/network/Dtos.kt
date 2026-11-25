package com.patulod.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * The JSON the Laravel API speaks (backend/routes/api.php). Field names follow
 * the API's snake_case; unknown fields are ignored, so the API can grow.
 */

@Serializable
data class EmailCodeRequest(val email: String)

@Serializable
data class VerifyCodeRequest(
    val email: String,
    val code: String,
    @SerialName("device_name") val deviceName: String,
)

@Serializable
data class SignInResponse(
    val token: String,
    @SerialName("is_new") val isNew: Boolean,
    val user: UserDto,
)

@Serializable
data class UserDto(
    val id: Long,
    val name: String? = null,
    val email: String,
    /** E.164, e.g. "+639171234567". */
    val mobile: String? = null,
    val roles: List<String> = emptyList(),
    /** Name, mobile and consent are all in: the account can post and apply. */
    @SerialName("profile_complete") val profileComplete: Boolean = false,
    /** Null until the account first applies to ride. */
    val rider: RiderSummaryDto? = null,
) {
    /** Approved to ride right now. Only the server's rider role counts, never the app's guess. */
    val isRider: Boolean get() = "rider" in roles
}

@Serializable
enum class RiderStatus {
    @SerialName("pending") Pending,
    @SerialName("approved") Approved,
    @SerialName("rejected") Rejected,
    @SerialName("suspended") Suspended,
}

@Serializable
data class RiderSummaryDto(
    val status: RiderStatus,
    /** Why the application was rejected or the rider suspended, written to them. */
    @SerialName("review_note") val reviewNote: String? = null,
    @SerialName("is_available") val isAvailable: Boolean = false,
)

@Serializable
data class ProfileUpdate(
    val name: String,
    val mobile: String,
    /** Sent the first time only: agreement to the terms and privacy notice. */
    val consent: Boolean? = null,
)

@Serializable
data class RiderApplicationDto(
    val status: RiderStatus,
    @SerialName("vehicle_type") val vehicleType: String,
    @SerialName("plate_number") val plateNumber: String,
    @SerialName("license_number") val licenseNumber: String,
    @SerialName("license_expires_on") val licenseExpiresOn: String,
    @SerialName("submitted_at") val submittedAt: String,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("review_note") val reviewNote: String? = null,
    val documents: List<String> = emptyList(),
)

@Serializable
data class AvailabilityRequest(val available: Boolean)

@Serializable
data class AvailabilityResponse(@SerialName("is_available") val isAvailable: Boolean)

/** Laravel's error body: a message, and per-field messages on a 422. */
@Serializable
internal data class ErrorBody(
    val message: String? = null,
    val errors: Map<String, List<String>> = emptyMap(),
)
