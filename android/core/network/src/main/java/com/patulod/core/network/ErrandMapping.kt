package com.patulod.core.network

import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.Money
import com.patulod.core.model.Offer
import com.patulod.core.model.Place
import com.patulod.core.model.PurchaseFunding
import com.patulod.core.model.Rider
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
        postedAt = parseApiTime(postedAt) ?: LocalDateTime.now(),
        estimatedDoneAt = parseApiTime(estimatedDoneAt),
        suggestedBudget = suggestedFee?.let { Money(it) },
        agreedFee = agreedFee?.let { Money(it) },
        purchaseBudget = purchaseBudget?.let { Money(it) },
        purchaseFunding = PurchaseFunding.fromWire(purchaseFunding),
        offerCount = offerCount,
        rider = rider?.toRider(),
        customerName = customer?.name,
        customerPhone = customer?.mobile,
        paymentMethod = paymentLabel(paymentMethod),
        openUntil = if (status == ErrandStatus.Open) parseApiTime(expiresAt) else null,
        cancelReason = cancelReason,
        cancelledBy = cancelledBy,
        canReview = canReview,
        myRating = myReview?.rating,
        canMessage = canMessage,
    )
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
    name = name,
    phone = mobile,
    ratingAverage = ratingAverage,
    ratingCount = ratingCount,
    completedErrands = completedErrands,
    verified = verified,
    vehicle = vehicle,
)

fun OfferDto.toOffer(): Offer = Offer(
    id = id.toString(),
    errandId = errandId.toString(),
    rider = rider?.toRider() ?: Rider("Rider", null, null, 0, 0, verified = false),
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
