package com.patulod.core.network

import com.patulod.core.model.BlockedPerson
import com.patulod.core.model.ErrandSide
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandPhoto
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.Money
import com.patulod.core.model.Offer
import com.patulod.core.model.PhotoKind
import com.patulod.core.model.Place
import com.patulod.core.model.PurchaseFunding
import com.patulod.core.model.Rider
import com.patulod.core.model.Earnings
import com.patulod.core.model.Notice
import com.patulod.core.model.RiderProfile
import com.patulod.core.model.ErrandRules
import com.patulod.core.model.FeeGuide
import com.patulod.core.model.ItemLimits
import com.patulod.core.model.SavedPlace
import com.patulod.core.model.RiderReview
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/*
 * The API's JSON as the apps' model (:core:model). Screens only ever see the
 * model, so they don't change when the wire format grows.
 */

/** "2026-11-27T13:45:00+00:00" as a time on this phone's clock. Null when absent or unreadable. */
fun parseApiTime(iso: String?): LocalDateTime? = iso?.let {
    runCatching { OffsetDateTime.parse(it).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime() }.getOrNull()
}

/** A time on this phone's clock, written the way the API reads it. */
fun LocalDateTime.toApiTime(): String = atZone(ZoneId.systemDefault()).toOffsetDateTime().toString()

fun ErrandDto.toErrand(): Errand {
    val category = ErrandCategory.fromWire(category) ?: ErrandCategory.Custom
    val status = ErrandStatus.fromWire(status) ?: ErrandStatus.Open
    return Errand(
        id = id.toString(),
        code = code,
        category = category,
        status = status,
        description = description,
        pickup = pickup.toPlace(fallbackLabel = "Pickup"),
        dropoff = dropoff.toPlace(fallbackLabel = ErrandCopy.dropoffLabel(category)),
        distanceKm = distanceMeters?.let { it / 1000.0 },
        postedAt = parseApiTime(postedAt) ?: LocalDateTime.now(),
        estimatedDoneAt = parseApiTime(estimatedDoneAt),
        completedAt = parseApiTime(completedAt),
        suggestedBudget = suggestedFee?.let { Money(it) },
        agreedFee = agreedFee?.let { Money(it) },
        purchaseBudget = purchaseBudget?.let { Money(it) },
        purchaseFunding = PurchaseFunding.fromWire(purchaseFunding),
        offerCount = offerCount,
        rider = rider?.toRider(),
        customerName = customer?.name,
        customerPhone = customer?.mobile,
        customerAvatarUrl = customer?.avatarUrl,
        customerPrefersMessages = customer?.prefersMessages ?: false,
        paymentMethod = paymentLabel(paymentMethod),
        openUntil = if (status == ErrandStatus.Open) parseApiTime(expiresAt) else null,
        cancelReason = cancelReason,
        cancelledBy = cancelledBy,
        canReview = canReview,
        myRating = myReview?.rating,
        canMessage = canMessage,
        unreadMessages = unreadMessages,
        photos = photos.mapNotNull { it.toPhoto() },
    )
}

/** Null for a kind this build doesn't know, so a newer API can't break the screen. */
fun PhotoDto.toPhoto(): ErrandPhoto? = PhotoKind.fromWire(kind)?.let {
    ErrandPhoto(id = id.toString(), kind = it, addedAt = parseApiTime(addedAt) ?: LocalDateTime.now())
}

/** A withheld stop keeps its area and gets a generic label: "Pickup", "Drop-off". */
fun StopDto.toPlace(fallbackLabel: String): Place = Place(
    label = label ?: fallbackLabel,
    address = address,
    area = area,
    landmark = landmark,
    point = if (latitude != null && longitude != null) GeoPoint(latitude, longitude) else null,
)

fun PublicRiderDto.toRider(): Rider = Rider(
    id = id.toString(),
    name = name,
    phone = mobile,
    ratingAverage = ratingAverage,
    ratingCount = ratingCount,
    completedErrands = completedErrands,
    verified = verified,
    vehicle = vehicle,
    motorcycle = vehicleModel,
    color = vehicleColor,
    year = vehicleYear,
    // A server from before plate_number put it in "Motorcycle · NBC 1234".
    plate = plateNumber ?: vehicle?.substringAfter(" · ", missingDelimiterValue = "")?.takeIf { it.isNotBlank() },
    avatarUrl = avatarUrl,
    prefersMessages = prefersMessages ?: false,
)

fun RiderProfileDto.toProfile(): RiderProfile = RiderProfile(
    rider = Rider(
        id = id.toString(),
        name = name,
        phone = null,
        ratingAverage = ratingAverage,
        ratingCount = ratingCount,
        completedErrands = completedErrands,
        verified = verified,
        vehicle = vehicle,
        motorcycle = vehicleModel,
        color = vehicleColor,
        year = vehicleYear,
        avatarUrl = avatarUrl,
    ),
    earnings = earnings?.let {
        Earnings(
            completed7d = it.completed7d,
            earned7d = Money(it.earned7d),
            completed30d = it.completed30d,
            earned30d = Money(it.earned30d),
            earnedTotal = Money(it.earnedTotal),
        )
    },
    ridingSince = parseApiTime(ridingSince),
    breakdown = (1..5).associateWith { stars -> ratingBreakdown[stars.toString()] ?: 0 },
    reviews = reviews.map { review ->
        RiderReview(
            rating = review.rating,
            comment = review.comment,
            category = ErrandCategory.fromWire(review.category),
            at = parseApiTime(review.at) ?: LocalDateTime.now(),
        )
    },
)

fun NoticeDto.toNotice(): Notice = Notice(
    id = id,
    title = title,
    body = body,
    errandId = errandId?.toString(),
    code = code,
    read = read,
    at = parseApiTime(at) ?: LocalDateTime.now(),
)

fun BlockDto.toBlockedPerson(): BlockedPerson = BlockedPerson(
    userId = userId,
    name = name,
    side = if (side == "rider") ErrandSide.Rider else ErrandSide.Customer,
    code = code,
    at = parseApiTime(blockedAt) ?: LocalDateTime.now(),
)

fun SavedPlaceDto.toSavedPlace(): SavedPlace = SavedPlace(
    id = id.toString(),
    name = name,
    label = label,
    address = address,
    landmark = landmark,
    locality = locality,
    serviceAreaId = serviceAreaId,
    area = area,
    point = if (latitude != null && longitude != null) GeoPoint(latitude, longitude) else null,
)

fun ErrandRulesDto.toRules(): ErrandRules = ErrandRules(
    fees = FeeGuide(
        base = Money(fees.base),
        baseMeters = fees.baseMeters,
        perKm = Money(fees.perKm),
        extras = fees.extras.mapNotNull { (wire, extra) -> ErrandCategory.fromWire(wire)?.let { it to Money(extra) } }.toMap(),
    ),
    items = ItemLimits(
        maxWeightKg = items.maxWeightKg,
        maxSideCm = items.maxSideCm,
        maxValue = Money(items.maxValue),
        maxPurchaseBudget = Money(items.maxPurchaseBudget),
    ),
)

fun OfferDto.toOffer(): Offer = Offer(
    id = id.toString(),
    errandId = errandId.toString(),
    rider = rider?.toRider() ?: Rider(name = "Rider", phone = null, ratingAverage = null, ratingCount = 0, completedErrands = 0, verified = false),
    fee = Money(fee),
    minutes = minutes,
    note = note,
)

/** "cash" → "Cash", "gcash" → "GCash": how the fee breakdown names the method. */
fun paymentLabel(wire: String?): String? = when (wire) {
    null -> null
    "cash" -> "Cash"
    "gcash" -> "GCash"
    else -> wire.replaceFirstChar { it.uppercase() }
}
