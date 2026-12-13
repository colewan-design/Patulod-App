package com.patulod.customer.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.patulod.core.designsystem.RateSheet
import com.patulod.core.designsystem.ReasonDialog
import androidx.compose.runtime.remember
import com.patulod.core.model.PurchaseFunding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.EstimateCard
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.HighlightBlock
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.MapSheetScaffold
import com.patulod.core.maps.RouteMap
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.ProblemLink
import com.patulod.core.designsystem.SlideToConfirm
import com.patulod.core.designsystem.dial
import com.patulod.core.designsystem.errand.ErrandStatusChip
import com.patulod.core.designsystem.errand.minutesUntil
import com.patulod.core.designsystem.errand.routeFraction
import com.patulod.core.designsystem.errand.timeLabel
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.ErrandPhoto
import com.patulod.core.model.MAX_PHOTOS_PER_KIND
import com.patulod.core.model.PhotoKind
import com.patulod.feature.photos.PhotoAdd
import com.patulod.feature.photos.PhotoSourceDialog
import com.patulod.feature.photos.PhotoStrip
import com.patulod.feature.photos.PhotoViewer
import com.patulod.feature.photos.rememberPhotoTaker
import android.net.Uri
import java.time.LocalDateTime

/**
 * One errand or ride, followed: where it has got to, who is doing it, where
 * it is going, what it costs, and the photos: the customer's own references
 * (added or removed while it is open) and the rider's proof. Laid out in the
 * order the person holding the phone asks those questions.
 */
@Composable
fun TrackErrandScreen(
    errand: Errand,
    now: LocalDateTime,
    onBack: () -> Unit,
    onCompareOffers: () -> Unit,
    onConfirmDone: () -> Unit,
    onCancel: (reason: String) -> Unit,
    onMessage: () -> Unit,
    onRate: (rating: Int, comment: String, onDone: (Boolean) -> Unit) -> Unit,
    say: (String) -> Unit,
    onAddPhoto: (Uri) -> Unit = {},
    onRemovePhoto: (photoId: String) -> Unit = {},
    uploadingPhoto: Boolean = false,
    onReport: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    var cancelling by rememberSaveable { mutableStateOf(false) }
    var choosingPhoto by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<ErrandPhoto?>(null) }
    val photoTaker = rememberPhotoTaker(
        name = "reference",
        onPicked = onAddPhoto,
        onNoCamera = { say("There's no camera app on this phone.") },
    )
    var rating by rememberSaveable { mutableStateOf(false) }
    var sendingRating by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val rider = errand.rider
    val category = errand.category
    val noun = ErrandCopy.noun(category)
    val feeWord = ErrandCopy.feeWord(category)

    MapSheetScaffold(
        topBar = {
            FrameTopBar(
                start = { CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
                end = {
                    if (rider != null) {
                        val unread = errand.unreadMessages
                        CircleIconButton(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            description = if (unread > 0) "Message ${rider.firstName}, $unread unread" else "Message ${rider.firstName}",
                            onClick = onMessage,
                            badge = unread > 0,
                        )
                    }
                },
            ) { FrameTitle("Track $noun") }
        },
        floating = estimateFor(errand, now)?.let { (label, value, detail) ->
            { EstimateCard(label = label, value = value, detail = detail) }
        },
        map = { modifier, obscuredTop, obscuredBottom ->
            RouteMap(
                pickup = errand.pickup.point,
                dropoff = errand.dropoff.point,
                modifier = modifier,
                riderAt = errand.status.routeFraction(),
                obscuredTop = obscuredTop,
                obscuredBottom = obscuredBottom,
                description = "Route from ${errand.pickup.label} to ${errand.dropoff.label}",
            )
        },
        footer = footerFor(errand, onConfirmDone, onAskToCancel = { cancelling = true }, onAskToRate = { rating = true }),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = ErrandCopy.title(errand),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            ErrandStatusChip(errand)
        }
        Text(
            text = ErrandCopy.customerHeadline(errand),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
        )
        Spacer(Modifier.height(14.dp))

        if (rider != null) {
            HighlightBlock(
                label = "Your rider · ${rider.ratingLabel}",
                value = rider.name,
                trailing = rider.phone?.let { phone ->
                    {
                        CircleIconButton(
                            icon = Icons.Filled.Call,
                            description = "Call ${rider.firstName}",
                            onClick = { if (!context.dial(phone)) say("No phone app to call with") },
                            style = CircleButtonStyle.Paper,
                        )
                    }
                },
            )
            if (rider.prefersMessages) {
                Text(
                    text = "${rider.firstName} would rather be messaged than called.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        } else if (errand.status == ErrandStatus.Open) {
            HighlightBlock(
                label = errand.openUntil?.let { "Rider offers · open until ${it.timeLabel()}" } ?: "Rider offers",
                value = ErrandCopy.customerHeadline(errand),
                trailing = {
                    CircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        description = "Compare offers",
                        onClick = onCompareOffers,
                        style = CircleButtonStyle.Paper,
                    )
                },
            )
        }

        Spacer(Modifier.height(10.dp))
        InfoRow("Pickup", listOfNotNull(errand.pickup.label, errand.pickup.address).joinToString(", "))
        InfoRow(ErrandCopy.dropoffLabel(category), listOfNotNull(errand.dropoff.label, errand.dropoff.address).distinct().joinToString(", "))
        errand.dropoff.landmark?.let { InfoRow("Landmark", it) }
        if (category.isRide) {
            // Check the plate before getting on: the one safety step a passenger can always take.
            rider?.vehicle?.let { InfoRow("Vehicle", it) }
            InfoRow("Notes", errand.description)
        } else {
            InfoRow("Errand", errand.description)
        }

        errand.purchaseFunding?.let {
            InfoRow("Paid first by", if (it == PurchaseFunding.CustomerFirst) "You" else "Your rider, repaid by you")
        }
        if (errand.status == ErrandStatus.Cancelled) {
            InfoRow(
                "Cancelled by",
                when (errand.cancelledBy) {
                    "rider" -> rider?.firstName ?: "Your rider"
                    "patulod" -> "Komyuter"
                    else -> "You"
                },
            )
            errand.cancelReason?.let { InfoRow("Reason", it) }
        }

        val canAddReference = errand.status == ErrandStatus.Open && !category.isRide &&
            errand.referencePhotos.size < MAX_PHOTOS_PER_KIND
        if (errand.referencePhotos.isNotEmpty() || canAddReference) {
            PhotoSection(
                title = "Your photos",
                hint = if (errand.status == ErrandStatus.Open) "Riders browsing see these." else null,
                errandId = errand.id,
                photos = errand.referencePhotos,
                onOpen = { viewing = it },
                add = if (canAddReference) PhotoAdd("Add photo", uploadingPhoto) { choosingPhoto = true } else null,
            )
        }
        if (errand.proofPhotos.isNotEmpty()) {
            PhotoSection(
                title = "From ${rider?.firstName ?: "your rider"}",
                hint = "Proof of pickup and completion. Only you see these.",
                errandId = errand.id,
                photos = errand.proofPhotos,
                onOpen = { viewing = it },
            )
        }
        if (errand.status == ErrandStatus.Expired) {
            Text(
                text = "No offer was accepted in time, so riders stopped seeing it. Post it again whenever you're ready.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.line)

        val fee = errand.agreedFee
        if (fee != null) {
            InfoRow("Rider's $feeWord", fee.peso())
        } else {
            errand.suggestedBudget?.let { InfoRow("Your suggestion", it.peso()) }
        }
        errand.purchaseBudget?.let { InfoRow("Purchase", "Up to ${it.peso()}") }
        InfoRow("Komyuter fee", errand.platformFee.peso())
        errand.totalToSettle?.let { total ->
            val upTo = if (errand.purchaseBudget != null) "Up to " else ""
            val method = errand.paymentMethod?.let { " · $it" }.orEmpty()
            InfoRow("Total to pay", "$upTo${total.peso()}$method", emphasize = true)
        }
        Text(
            text = "You pay your rider directly. Komyuter doesn't process or verify payments.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (rider != null) {
            ProblemLink("Report or block ${rider.firstName}", onReport)
        }
        Spacer(Modifier.height(8.dp))
    }

    if (rating && rider != null) {
        RateSheet(
            title = "Rate ${rider.firstName}",
            message = "How did it go? Other customers see your stars and comment on ${rider.firstName}'s profile, without your name.",
            sending = sendingRating,
            onSubmit = { stars, comment ->
                sendingRating = true
                onRate(stars, comment) { done ->
                    sendingRating = false
                    if (done) rating = false
                }
            },
            onDismiss = { rating = false },
        )
    }

    viewing?.let { photo ->
        PhotoViewer(
            errandId = errand.id,
            photo = photo,
            title = if (photo.kind == PhotoKind.Reference) "Your photo" else photo.kind.label,
            onDismiss = { viewing = null },
            onRemove = if (photo.kind == PhotoKind.Reference && errand.status == ErrandStatus.Open) {
                {
                    viewing = null
                    onRemovePhoto(photo.id)
                }
            } else {
                null
            },
        )
    }

    if (choosingPhoto) {
        PhotoSourceDialog(
            title = "Add a photo",
            onCamera = {
                choosingPhoto = false
                photoTaker.take()
            },
            onGallery = {
                choosingPhoto = false
                photoTaker.choose()
            },
            onDismiss = { choosingPhoto = false },
        )
    }

    if (cancelling) {
        ReasonDialog(
            title = "Cancel this $noun?",
            message = if (rider != null) {
                "${rider.firstName} will see your reason. Cancel only if you must: they may already be on the way."
            } else {
                "Riders' offers on it will close. Tell us why."
            },
            reasons = listOf("I don't need it any more", "I found another way", "I made a mistake in the details"),
            confirmLabel = "Cancel $noun",
            onConfirm = { reason ->
                cancelling = false
                onCancel(reason)
            },
            onDismiss = { cancelling = false },
        )
    }
}

/** A heading, an optional line under it, and a row of photos. */
@Composable
private fun PhotoSection(
    title: String,
    hint: String?,
    errandId: String,
    photos: List<ErrandPhoto>,
    onOpen: (ErrandPhoto) -> Unit,
    add: PhotoAdd? = null,
) {
    val colors = PatulodTheme.colors
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = colors.ink,
        modifier = Modifier.padding(top = 14.dp),
    )
    hint?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
    }
    PhotoStrip(
        errandId = errandId,
        photos = photos,
        onOpen = onOpen,
        add = add,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** The one step the customer can take from here, or null when there is none. */
private fun footerFor(
    errand: Errand,
    onConfirmDone: () -> Unit,
    onAskToCancel: () -> Unit,
    onAskToRate: () -> Unit,
): (@Composable ColumnScope.() -> Unit)? {
    val rider = errand.rider
    val cancelLink: @Composable ColumnScope.() -> Unit = {
        TextButton(onClick = onAskToCancel, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Cancel this ${ErrandCopy.noun(errand.category)}",
                style = MaterialTheme.typography.bodyMedium,
                color = PatulodTheme.colors.inkSecondary,
            )
        }
    }
    return when {
        ErrandCopy.customerCanConfirm(errand.status) -> {
            { SlideToConfirm(text = ErrandCopy.customerConfirmAction(errand.category), onConfirmed = onConfirmDone) }
        }
        errand.status == ErrandStatus.Completed && rider != null && errand.canReview -> {
            { PrimaryButton(text = "Rate ${rider.firstName}", onClick = onAskToRate) }
        }
        errand.status == ErrandStatus.Completed && rider != null && errand.myRating != null -> {
            {
                Text(
                    text = "You gave ${rider.firstName} ${"★".repeat(errand.myRating ?: 0)}. Thank you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PatulodTheme.colors.inkSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                )
            }
        }
        // Until the rider has the goods or the passenger, the customer can still call it off.
        errand.status == ErrandStatus.Open || errand.status == ErrandStatus.Assigned || errand.status == ErrandStatus.OnTheWay ->
            cancelLink
        else -> null
    }
}

/** The floating card's three lines, or null when there is nothing honest to put in it. */
private fun estimateFor(errand: Errand, now: LocalDateTime): Triple<String, String, String?>? {
    val rider = errand.rider ?: return null
    val first = rider.firstName
    val at = errand.estimatedDoneAt

    if (errand.category.isRide) {
        return when (errand.status) {
            ErrandStatus.Assigned, ErrandStatus.OnTheWay -> at?.let {
                Triple("$first arrives in", minutesUntil(now, it) ?: "a moment", "at the pickup by ${it.timeLabel()}")
            }
            // The plate, large: what to look for at the kerb.
            ErrandStatus.PickedUpOrPurchased ->
                Triple("$first is here · check the plate", rider.vehicle?.substringAfter("· ") ?: "Look for $first", null)
            ErrandStatus.DeliveringOrInProgress -> Triple("On your way to", errand.dropoff.label, null)
            ErrandStatus.Completed -> Triple("You've arrived", "Done", null)
            else -> null
        }
    }

    return when {
        errand.status == ErrandStatus.Completed -> Triple("$first finished", "Done", null)
        errand.status.isInProgress && at != null -> {
            val by = at.timeLabel()
            val left = minutesUntil(now, at)
            Triple("$first's estimate", left ?: by, if (left != null) "done by $by" else "was due")
        }
        else -> null
    }
}
