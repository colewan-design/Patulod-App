package com.patulod.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * The JSON the Laravel API speaks (backend/routes/api.php). Field names follow
 * the API's snake_case; unknown fields are ignored, so the API can grow.
 */

@Serializable
data class EmailCodeRequest(val email: String)

@Serializable
data class ChangeEmailRequest(val email: String, val code: String)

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
    /** "call_or_message" or "message_only": what the other side of an errand is told. */
    @SerialName("contact_preference") val contactPreference: String = "call_or_message",
    /** Where to fetch the profile photo, relative to the API; null without one. */
    @SerialName("avatar_url") val avatarUrl: String? = null,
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
    /** Approved riders only. */
    val license: LicenseDto? = null,
)

/** An approved rider's license, and the renewed one they sent. */
@Serializable
data class LicenseDto(
    /** "2027-03-14": the last day it's valid. */
    @SerialName("expires_on") val expiresOn: String,
    /** A plain string, so a state added later doesn't break this app: see [state]. */
    @SerialName("state") val stateName: String = "ok",
    /** A renewed license is waiting for an administrator. */
    @SerialName("renewal_sent") val renewalSent: Boolean = false,
    /** Why the last renewed license was turned down, written to them. */
    @SerialName("renewal_note") val renewalNote: String? = null,
) {
    val state: LicenseState get() = when (stateName) {
        "expired" -> LicenseState.Expired
        "expiring" -> LicenseState.Expiring
        else -> LicenseState.Ok
    }
}

/** Expired riders get no new errands. */
enum class LicenseState { Ok, Expiring, Expired }

@Serializable
data class ProfileUpdate(
    val name: String,
    val mobile: String,
    /** Sent the first time only: agreement to the terms and privacy notice. */
    val consent: Boolean? = null,
    /** "call_or_message" or "message_only"; left out, it stays as it is. */
    @SerialName("contact_preference") val contactPreference: String? = null,
)

@Serializable
data class RiderApplicationDto(
    val status: RiderStatus,
    @SerialName("vehicle_type") val vehicleType: String,
    /** "Honda Click 125i"; null for riders approved before it was asked. */
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_color") val vehicleColor: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    @SerialName("plate_number") val plateNumber: String,
    @SerialName("license_number") val licenseNumber: String,
    @SerialName("license_expires_on") val licenseExpiresOn: String,
    /** Null on applications sent before it was asked. */
    @SerialName("owns_motorcycle") val ownsMotorcycle: Boolean? = null,
    @SerialName("submitted_at") val submittedAt: String,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("review_note") val reviewNote: String? = null,
    val documents: List<String> = emptyList(),
)

@Serializable
data class AvailabilityRequest(val available: Boolean)

@Serializable
data class AvailabilityResponse(@SerialName("is_available") val isAvailable: Boolean)

/** The motorcycle as customers see it (PUT rider/vehicle). The plate can't change here. */
@Serializable
data class VehicleRequest(
    @SerialName("vehicle_model") val vehicleModel: String,
    @SerialName("vehicle_color") val vehicleColor: String,
    @SerialName("vehicle_year") val vehicleYear: Int,
)

@Serializable
data class VehicleDto(
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_color") val vehicleColor: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    @SerialName("plate_number") val plateNumber: String? = null,
)

/** An area Komyuter serves (GET service-areas). Each stop of an errand names one. */
@Serializable
data class ServiceAreaDto(
    val id: Long,
    val name: String,
    val slug: String,
    /** A GeoJSON Polygon or MultiPolygon. See [ServiceAreaDto.outline]. */
    val boundary: JsonObject? = null,
)

/*
 * Errands and offers (Phase 2). Money is integer centavos and times are
 * ISO-8601 with an offset; ErrandMapping.kt turns them into :core:model types.
 */

/**
 * One end of an errand as the API shows it to this person. A withheld stop
 * (a rider browsing, before assignment) has only [area] and [serviceAreaId].
 */
@Serializable
data class StopDto(
    val label: String? = null,
    val address: String? = null,
    val landmark: String? = null,
    /** "Sto. Tomas, Baguio City": the locality, if any, and the service area. */
    val area: String,
    @SerialName("service_area_id") val serviceAreaId: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

/**
 * A rider as a customer sees them. The plate comes with an offer and with the
 * errand they carry; [mobile] only once assigned.
 */
@Serializable
data class PublicRiderDto(
    val id: Long,
    /** First name only. */
    val name: String,
    val mobile: String? = null,
    val verified: Boolean = false,
    @SerialName("completed_errands") val completedErrands: Int = 0,
    @SerialName("rating_average") val ratingAverage: Double? = null,
    @SerialName("rating_count") val ratingCount: Int = 0,
    val vehicle: String? = null,
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_color") val vehicleColor: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    @SerialName("plate_number") val plateNumber: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    /** Only once assigned: they'd rather be messaged than called. */
    @SerialName("prefers_messages") val prefersMessages: Boolean? = null,
)

/** The customer, as their assigned rider sees them: first name and number. */
@Serializable
data class ContactDto(
    val name: String,
    val mobile: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("prefers_messages") val prefersMessages: Boolean = false,
)

@Serializable
data class ErrandEventDto(val status: String, val at: String, val by: String, val reason: String? = null)

@Serializable
data class ErrandDto(
    val id: Long,
    val code: String,
    val category: String,
    val status: String,
    val description: String,
    val pickup: StopDto,
    val dropoff: StopDto,
    /** By road, rounded; null when a stop had no pin. */
    @SerialName("distance_meters") val distanceMeters: Int? = null,
    @SerialName("suggested_fee") val suggestedFee: Long? = null,
    @SerialName("purchase_budget") val purchaseBudget: Long? = null,
    @SerialName("purchase_funding") val purchaseFunding: String? = null,
    @SerialName("payment_method") val paymentMethod: String? = null,
    @SerialName("agreed_fee") val agreedFee: Long? = null,
    @SerialName("posted_at") val postedAt: String,
    @SerialName("needed_by") val neededBy: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("estimated_done_at") val estimatedDoneAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("cancelled_by") val cancelledBy: String? = null,
    @SerialName("cancel_reason") val cancelReason: String? = null,
    /** The customer's own open errand: offers waiting for their choice. */
    @SerialName("offer_count") val offerCount: Int = 0,
    val rider: PublicRiderDto? = null,
    val customer: ContactDto? = null,
    /** A rider's view: the offer they sent on this errand, if any. */
    @SerialName("my_offer") val myOffer: OfferDto? = null,
    val events: List<ErrandEventDto> = emptyList(),
    /** This person's rating of the other side, once given. */
    @SerialName("my_review") val myReview: ReviewDto? = null,
    /** Done, with a rider, and not rated by this person yet. */
    @SerialName("can_review") val canReview: Boolean = false,
    /** The conversation with the other side is open for new messages. */
    @SerialName("can_message") val canMessage: Boolean = false,
    /** The other side's messages this person hasn't read. */
    @SerialName("unread_messages") val unreadMessages: Int = 0,
    /** Reference photos, and for the two sides the rider's proof. Fetched one by one by id. */
    val photos: List<PhotoDto> = emptyList(),
)

/** One photo on an errand: [kind] is reference, pickup or completion. */
@Serializable
data class PhotoDto(
    val id: Long,
    val kind: String,
    @SerialName("added_at") val addedAt: String,
)

/** How far this person has read an errand's conversation. */
@Serializable
data class ReadUpTo(@SerialName("message_id") val messageId: Long)

/** One customer's rating of a rider, anonymous. [category] is the errand's wire name. */
@Serializable
data class RiderReviewDto(
    val rating: Int,
    val comment: String? = null,
    val category: String,
    val at: String,
)

/** A rider's profile, as a customer they offered on sees it. No plate, no number. */
@Serializable
data class RiderProfileDto(
    val id: Long,
    val name: String,
    val verified: Boolean = false,
    @SerialName("completed_errands") val completedErrands: Int = 0,
    @SerialName("rating_average") val ratingAverage: Double? = null,
    @SerialName("rating_count") val ratingCount: Int = 0,
    val vehicle: String? = null,
    @SerialName("vehicle_model") val vehicleModel: String? = null,
    @SerialName("vehicle_color") val vehicleColor: String? = null,
    @SerialName("vehicle_year") val vehicleYear: Int? = null,
    @SerialName("riding_since") val ridingSince: String? = null,
    /** Reviews by stars: "5" → how many, down to "1". */
    @SerialName("rating_breakdown") val ratingBreakdown: Map<String, Int> = emptyMap(),
    val reviews: List<RiderReviewDto> = emptyList(),
    @SerialName("avatar_url") val avatarUrl: String? = null,
    /** Only on the rider's own profile: the agreed fees of finished errands, in centavos. */
    val earnings: EarningsDto? = null,
)

@Serializable
data class EarningsDto(
    @SerialName("completed_7d") val completed7d: Int = 0,
    @SerialName("earned_7d") val earned7d: Long = 0,
    @SerialName("completed_30d") val completed30d: Int = 0,
    @SerialName("earned_30d") val earned30d: Long = 0,
    @SerialName("earned_total") val earnedTotal: Long = 0,
)

/** One entry of the in-app history. [errandId] opens the errand it is about. */
@Serializable
data class NoticeDto(
    val id: String,
    val title: String,
    val body: String = "",
    @SerialName("errand_id") val errandId: Long? = null,
    val code: String? = null,
    val read: Boolean = false,
    val at: String,
)

@Serializable
data class NoticesDto(val unread: Int = 0, val notifications: List<NoticeDto> = emptyList())

@Serializable
data class UnreadNoticesDto(val unread: Int = 0)

/** Which app's history: "customer" or "rider". */
@Serializable
data class NoticeApp(val app: String)

/** A place the customer keeps, with what a stop needs. */
@Serializable
data class SavedPlaceDto(
    val id: Long,
    val name: String,
    val label: String,
    val address: String,
    val landmark: String? = null,
    val locality: String? = null,
    @SerialName("service_area_id") val serviceAreaId: Long,
    val area: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
data class NewSavedPlace(
    val name: String,
    val label: String,
    val address: String,
    val landmark: String? = null,
    val locality: String? = null,
    @SerialName("service_area_id") val serviceAreaId: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
data class ReviewDto(val rating: Int, val comment: String? = null)

/** [offerId] names the rider while a customer is still comparing offers. [block] keeps the two apart from now on. */
@Serializable
data class NewReport(
    val reason: String,
    val details: String?,
    val block: Boolean,
    @SerialName("offer_id") val offerId: Long?,
)

@Serializable
data class NewBlock(@SerialName("offer_id") val offerId: Long?)

@Serializable
data class BlockDto(
    @SerialName("user_id") val userId: Long,
    /** Null when this person never saw it. */
    val name: String? = null,
    /** "customer" or "rider": what they were on that errand. */
    @SerialName("as") val side: String,
    val code: String,
    @SerialName("blocked_at") val blockedAt: String,
)

/** One message about an errand. [mine] says which side of the conversation it sits on. */
@Serializable
data class MessageDto(
    val id: Long,
    val body: String,
    @SerialName("sent_at") val sentAt: String,
    val mine: Boolean,
)

@Serializable
data class NewMessage(val body: String)

/** Where to connect for live updates (Laravel Reverb). A null [host] means the API's own host. */
@Serializable
data class RealtimeDto(
    val key: String,
    val host: String? = null,
    val port: Int,
    val scheme: String,
    @SerialName("auth_path") val authPath: String = "broadcasting/auth",
)

/** This phone's Firebase Cloud Messaging token, and which app holds it: "customer" or "rider". */
@Serializable
data class PushToken(val token: String, val app: String)

@Serializable
data class OfferDto(
    val id: Long,
    @SerialName("errand_id") val errandId: Long,
    /** pending, accepted, declined, withdrawn or expired. */
    val status: String,
    val fee: Long,
    val minutes: Int,
    val note: String? = null,
    @SerialName("sent_at") val sentAt: String? = null,
    /** The customer comparing offers gets the rider. */
    val rider: PublicRiderDto? = null,
    /** The rider listing their own offers gets the errand. */
    val errand: ErrandDto? = null,
)

@Serializable
data class PinDto(val latitude: Double, val longitude: Double)

/** The fee suggestion's rates and the item limits. Money is centavos. */
@Serializable
data class ErrandRulesDto(val fees: FeesDto, val items: ItemLimitsDto) {
    @Serializable
    data class FeesDto(
        val base: Long,
        @SerialName("base_meters") val baseMeters: Int,
        @SerialName("per_km") val perKm: Long,
        /** By category wire name. */
        val extras: Map<String, Long> = emptyMap(),
    )

    @Serializable
    data class ItemLimitsDto(
        @SerialName("max_weight_kg") val maxWeightKg: Int,
        @SerialName("max_side_cm") val maxSideCm: Int,
        @SerialName("max_value") val maxValue: Long,
        @SerialName("max_purchase_budget") val maxPurchaseBudget: Long,
    )
}

@Serializable
data class NewStop(
    val label: String,
    val address: String,
    val landmark: String? = null,
    val locality: String? = null,
    @SerialName("service_area_id") val serviceAreaId: Long,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
data class NewErrand(
    val category: String,
    val description: String,
    val pickup: NewStop,
    val dropoff: NewStop,
    /** The road route's length, when this phone has it. For information only. */
    @SerialName("distance_meters") val distanceMeters: Int? = null,
    @SerialName("suggested_fee") val suggestedFee: Long? = null,
    @SerialName("purchase_budget") val purchaseBudget: Long? = null,
    @SerialName("purchase_funding") val purchaseFunding: String? = null,
    /** "cash" or "gcash". Informational only. */
    @SerialName("payment_method") val paymentMethod: String,
    @SerialName("needed_by") val neededBy: String? = null,
)

@Serializable
data class OfferTerms(val fee: Long, val minutes: Int, val note: String? = null)

/** The fee the customer saw: if the rider changed it since, nothing is accepted. */
@Serializable
data class AcceptOffer(val fee: Long)

@Serializable
data class CancelErrand(val reason: String)

@Serializable
data class ErrandStep(val status: String)

/** Laravel's error body: a message, and per-field messages on a 422. */
@Serializable
internal data class ErrorBody(
    val message: String? = null,
    val errors: Map<String, List<String>> = emptyMap(),
)
