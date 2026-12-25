package com.patulod.customer.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.EtaBadge
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.MapSheetScaffold
import com.patulod.core.designsystem.MapStatusPill
import com.patulod.core.designsystem.MapTopBar
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodGlyphs
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PersonRow
import com.patulod.core.designsystem.PlateBadge
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.ProblemLink
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.ReasonDialog
import com.patulod.core.designsystem.RouteProgress
import com.patulod.core.designsystem.RouteStop
import com.patulod.core.designsystem.RouteStops
import com.patulod.core.designsystem.SearchingBar
import com.patulod.core.designsystem.SecondaryButton
import com.patulod.core.designsystem.SlideToConfirm
import com.patulod.core.designsystem.dial
import com.patulod.core.designsystem.errand.art
import com.patulod.core.designsystem.errand.ratingLine
import com.patulod.core.designsystem.errand.routeFraction
import com.patulod.core.designsystem.errand.timeLabel
import com.patulod.core.designsystem.errand.motorcycleLine
import com.patulod.core.maps.RouteMap
import com.patulod.core.motorcycle3d.MotorcycleArt
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandPhoto
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.MAX_PHOTOS_PER_KIND
import com.patulod.core.model.PhotoKind
import com.patulod.core.model.PurchaseFunding
import com.patulod.feature.photos.PhotoAdd
import com.patulod.feature.photos.PhotoSourceDialog
import com.patulod.feature.photos.PhotoStrip
import com.patulod.feature.photos.PhotoViewer
import com.patulod.feature.photos.UserAvatar
import com.patulod.feature.photos.rememberPhotoTaker
import java.time.Duration
import java.time.LocalDateTime

/**
 * One errand or ride, followed, after the ride reference: the map fills the
 * screen with the status floating over it, and the sheet answers, in order,
 * where it has got to, who is doing it (and the plate to check), where it is
 * going, and what it costs. While it is open, the sheet is the search for a
 * rider; once it is done, it leads to the summary and the rating.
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
    onOpenSummary: () -> Unit,
    say: (String) -> Unit,
    onAddPhoto: (Uri) -> Unit = {},
    onRemovePhoto: (photoId: String) -> Unit = {},
    uploadingPhoto: Boolean = false,
    onReport: () -> Unit = {},
    onSafety: () -> Unit = {},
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
    val context = LocalContext.current
    val rider = errand.rider
    val category = errand.category
    val ride = category.isRide
    val noun = ErrandCopy.noun(category)
    val status = errand.status
    val canCancel = status == ErrandStatus.Open || status == ErrandStatus.Assigned || status == ErrandStatus.OnTheWay
    val (pillText, pillTrailing) = pillFor(errand, now)

    MapSheetScaffold(
        overlay = {
            MapTopBar(
                start = { CircleIconButton(PatulodIcons.Back, "Back", onBack, style = CircleButtonStyle.Paper) },
                end = {
                    if (rider != null && errand.canMessage) {
                        val unread = errand.unreadMessages
                        CircleIconButton(
                            icon = PatulodIcons.Chat,
                            description = if (unread > 0) "Message ${rider.firstName}, $unread unread" else "Message ${rider.firstName}",
                            onClick = onMessage,
                            style = CircleButtonStyle.Paper,
                            badge = unread > 0,
                        )
                    }
                },
            ) {
                MapStatusPill(
                    text = pillText,
                    trailing = pillTrailing,
                    dot = if (status == ErrandStatus.Reported || status == ErrandStatus.Cancelled) colors.danger else colors.ink,
                )
            }
        },
        map = { modifier, obscuredTop, obscuredBottom ->
            RouteMap(
                pickup = errand.pickup.point,
                dropoff = errand.dropoff.point,
                modifier = modifier,
                riderAt = status.routeFraction(),
                obscuredTop = obscuredTop,
                obscuredBottom = obscuredBottom,
                description = "Route from ${errand.pickup.label} to ${errand.dropoff.label}",
            )
        },
        footer = footerFor(
            errand = errand,
            onCompareOffers = onCompareOffers,
            onConfirmDone = onConfirmDone,
            onAskToCancel = { cancelling = true },
            onOpenSummary = onOpenSummary,
        ),
    ) {
        Spacer(Modifier.height(14.dp))
        val marker = ErrandCopy.markerIndex(status)
        if (status == ErrandStatus.Open) {
            SearchingBar()
        } else if (marker != null) {
            RouteProgress(
                steps = ErrandStatus.TRACK.size,
                current = marker,
                description = ErrandCopy.statusLabel(status, category),
            )
        }
        Spacer(Modifier.height(18.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(headlineFor(errand), style = MaterialTheme.typography.headlineMedium, color = colors.ink)
                Text(
                    text = sublineFor(errand),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            etaFor(errand, now)?.let { (value, caption) ->
                EtaBadge(value, caption, Modifier.padding(start = 12.dp))
            }
        }
        Spacer(Modifier.height(16.dp))

        when {
            status == ErrandStatus.Open -> RequestCard(errand)
            rider != null -> OutlinedCard(Modifier.fillMaxWidth()) {
                if (ride || rider.plate != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            rider.plate?.let { PlateBadge(it) }
                            Text(
                                text = rider.motorcycleLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        MotorcycleArt(rider.motorcycle, rider.year, rider.color, Modifier.width(118.dp))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 14.dp), color = colors.line)
                }
                PersonRow(
                    name = rider.name,
                    detail = if (status == ErrandStatus.Completed) "Thanks for ${if (ride) "riding with" else "choosing"} ${rider.firstName}" else rider.ratingLine,
                    avatar = { UserAvatar(rider.name, rider.avatarUrl, size = 48.dp) },
                    verified = rider.verified,
                ) {
                    if (!status.isTerminal) {
                        rider.phone?.let { phone ->
                            CircleIconButton(
                                icon = PatulodIcons.Call,
                                description = "Call ${rider.firstName}",
                                onClick = { if (!context.dial(phone)) say("No phone app to call with") },
                            )
                        }
                        if (errand.canMessage) {
                            CircleIconButton(PatulodIcons.Chat, "Message ${rider.firstName}", onMessage)
                        }
                    }
                }
                if (rider.prefersMessages && !status.isTerminal) {
                    Text(
                        text = "${rider.firstName} takes messages only, so their number isn't shown.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }

        // The one safety step a passenger can always take, where the reference asks for a PIN.
        if (ride && rider != null && (status == ErrandStatus.Assigned || status == ErrandStatus.OnTheWay || status == ErrandStatus.PickedUpOrPurchased)) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radii.tile))
                    .background(colors.mist)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(PatulodIcons.Helmet, contentDescription = null, tint = colors.ink, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Before you get on", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.ink)
                    Text(
                        text = "Match the plate${rider.plate?.let { " $it" }.orEmpty()}, and wear the helmet ${rider.firstName} hands you.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedCard(Modifier.fillMaxWidth()) {
            RouteStops(stopsFor(errand))
        }

        // A ride posted without a note says "One passenger"; that needs no card of its own.
        if (!ride || (errand.description.isNotBlank() && errand.description != "One passenger")) {
            DetailsCard(errand)
        }

        val canAddReference = status == ErrandStatus.Open && !ride && errand.referencePhotos.size < MAX_PHOTOS_PER_KIND
        if (errand.referencePhotos.isNotEmpty() || canAddReference) {
            PhotoSection(
                title = "Your photos",
                hint = if (status == ErrandStatus.Open) "Riders browsing see these." else null,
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

        if (status == ErrandStatus.Cancelled) {
            Spacer(Modifier.height(8.dp))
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
        if (status == ErrandStatus.Expired) {
            Text(
                text = "No offer was accepted in time, so riders stopped seeing it. Post it again whenever you're ready.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        if (status == ErrandStatus.DeliveringOrInProgress && ride && rider != null) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "Share trip",
                    icon = PatulodGlyphs.Share,
                    onClick = { context.shareTrip(errand) },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(text = "Safety", icon = PatulodGlyphs.Shield, onClick = onSafety, modifier = Modifier.weight(1f))
            }
        }

        Spacer(Modifier.height(12.dp))
        FareCard(errand)

        // The reference's last line: how you pay, and the way out while there still is one.
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            PaymentChip(errand)
            Spacer(Modifier.weight(1f))
            if (canCancel && status != ErrandStatus.Open) {
                TextButton(onClick = { cancelling = true }) {
                    Text("Cancel $noun", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.danger)
                }
            }
        }
        if (rider != null) {
            ProblemLink("Report or block ${rider.firstName}", onReport)
        }
        Spacer(Modifier.height(4.dp))
    }

    viewing?.let { photo ->
        PhotoViewer(
            errandId = errand.id,
            photo = photo,
            title = if (photo.kind == PhotoKind.Reference) "Your photo" else photo.kind.label,
            onDismiss = { viewing = null },
            onRemove = if (photo.kind == PhotoKind.Reference && status == ErrandStatus.Open) {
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

/** While open: what was asked for, and the customer's suggested price, like the reference's chosen car. */
@Composable
private fun RequestCard(errand: Errand) {
    val colors = PatulodTheme.colors
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 84.dp, height = 56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.mist)
                    .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                ArtImage(errand.category.art)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = if (errand.category.isRide) "Patulod ride" else errand.category.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                )
                Text(
                    text = listOfNotNull(
                        if (errand.category.isRide) "1 passenger" else null,
                        errand.paymentMethod,
                        errand.openUntil?.let { "open until ${it.timeLabel()}" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
            errand.suggestedBudget?.let { budget ->
                Column(horizontalAlignment = Alignment.End) {
                    Text("Your suggestion", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                    Text(budget.peso(), style = PatulodTextStyles.money, color = colors.ink)
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = colors.line)
        Text(
            text = when (errand.offerCount) {
                0 -> "Riders nearby are looking at your ${ErrandCopy.noun(errand.category)}. Their offers show up here."
                1 -> "1 rider has offered. Compare before you choose."
                else -> "${errand.offerCount} riders have offered. Compare their prices, ratings and notes."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
        )
    }
}

/** What the errand is: the description, and for pabili the budget and who pays first. */
@Composable
private fun DetailsCard(errand: Errand) {
    val colors = PatulodTheme.colors
    Spacer(Modifier.height(12.dp))
    OutlinedCard(Modifier.fillMaxWidth()) {
        Text(
            text = if (errand.category.isRide) "Note for your rider" else errand.category.label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
        )
        Text(errand.description, style = MaterialTheme.typography.bodyLarge, color = colors.ink, modifier = Modifier.padding(top = 2.dp))
        errand.dropoff.landmark?.let {
            Text("Landmark: $it", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, modifier = Modifier.padding(top = 6.dp))
        }
        errand.purchaseFunding?.let {
            Text(
                text = if (it == PurchaseFunding.CustomerFirst) "You send the purchase money first." else "Your rider pays first; you repay at the drop-off.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** The money, broken down: the rider's price, any purchase budget, Komyuter's ₱0, the total. */
@Composable
private fun FareCard(errand: Errand) {
    val colors = PatulodTheme.colors
    val feeWord = ErrandCopy.feeWord(errand.category)
    OutlinedCard(Modifier.fillMaxWidth()) {
        Text("Your ${feeWord}", style = MaterialTheme.typography.titleMedium, color = colors.ink)
        Spacer(Modifier.height(4.dp))
        val fee = errand.agreedFee
        if (fee != null) {
            InfoRow("Rider's $feeWord", fee.peso())
        } else {
            InfoRow("Your suggestion", errand.suggestedBudget?.peso() ?: "None: riders quote")
        }
        errand.purchaseBudget?.let { InfoRow("Purchase", "Up to ${it.peso()}") }
        InfoRow("Komyuter fee", errand.platformFee.peso())
        errand.totalToSettle?.let { total ->
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = colors.line)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Total", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.ink, modifier = Modifier.weight(1f))
                Text(
                    text = (if (errand.purchaseBudget != null) "Up to " else "") + total.peso(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink,
                )
            }
        }
        Text(
            text = "You pay your rider directly. Komyuter doesn't process or verify payments.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** "Cash | ₱70": how the customer pays, on a small grey pill, as the reference shows its card. */
@Composable
private fun PaymentChip(errand: Errand) {
    val colors = PatulodTheme.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.mist)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(PatulodGlyphs.Cash, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp))
        Text(
            text = errand.paymentMethod ?: "Cash",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
            modifier = Modifier.padding(start = 8.dp),
        )
        (errand.totalToSettle ?: errand.suggestedBudget)?.let {
            Box(
                Modifier
                    .padding(horizontal = 10.dp)
                    .size(width = 1.dp, height = 14.dp)
                    .background(colors.inkTertiary),
            )
            Text(it.peso(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
        fontWeight = FontWeight.SemiBold,
        color = colors.ink,
        modifier = Modifier.padding(top = 16.dp),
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

/** The one step the customer can take from here, pinned under the sheet, or null when there is none. */
private fun footerFor(
    errand: Errand,
    onCompareOffers: () -> Unit,
    onConfirmDone: () -> Unit,
    onAskToCancel: () -> Unit,
    onOpenSummary: () -> Unit,
): (@Composable ColumnScope.() -> Unit)? {
    val noun = ErrandCopy.noun(errand.category)
    return when {
        errand.status == ErrandStatus.Open -> {
            {
                if (errand.offerCount > 0) {
                    PrimaryButton(
                        text = if (errand.offerCount == 1) "See the offer" else "See ${errand.offerCount} offers",
                        onClick = onCompareOffers,
                    )
                    TextButton(onClick = onAskToCancel, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel request", style = MaterialTheme.typography.bodyMedium, color = PatulodTheme.colors.inkSecondary)
                    }
                } else {
                    SecondaryButton(text = "Cancel request", onClick = onAskToCancel, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        ErrandCopy.customerCanConfirm(errand.status) -> {
            { SlideToConfirm(text = ErrandCopy.customerConfirmAction(errand.category), onConfirmed = onConfirmDone) }
        }
        errand.status == ErrandStatus.Completed && errand.rider != null -> {
            { PrimaryButton(text = if (errand.category.isRide) "See trip summary" else "See $noun summary", onClick = onOpenSummary) }
        }
        else -> null
    }
}

/** The pill at the top of the map: what is happening, and a figure for it. */
private fun pillFor(errand: Errand, now: LocalDateTime): Pair<String, String?> {
    val ride = errand.category.isRide
    val minutes = minutesLeft(now, errand.estimatedDoneAt)?.let { "$it min" }
    return when (errand.status) {
        ErrandStatus.Open -> (if (ride) "Finding your rider" else "Finding a rider") to
            errand.offerCount.takeIf { it > 0 }?.let { if (it == 1) "1 offer" else "$it offers" }
        ErrandStatus.Assigned -> "Rider assigned" to minutes
        ErrandStatus.OnTheWay -> (if (ride) "Rider on the way" else ErrandCopy.statusLabel(errand.status, errand.category)) to minutes
        ErrandStatus.PickedUpOrPurchased -> (if (ride) "Rider has arrived" else ErrandCopy.statusLabel(errand.status, errand.category)) to
            (if (ride) "Now" else minutes)
        ErrandStatus.DeliveringOrInProgress -> (if (ride) "On trip" else ErrandCopy.statusLabel(errand.status, errand.category)) to
            errand.estimatedDoneAt?.let { "Arrive ${it.timeLabel()}" }
        ErrandStatus.Completed -> (if (ride) "You've arrived" else "Done") to errand.completedAt?.timeLabel()
        else -> ErrandCopy.statusLabel(errand.status, errand.category) to null
    }
}

/** The sheet's headline, in the reference's voice: "Jun is on the way", "Jun is here". */
private fun headlineFor(errand: Errand): String {
    val name = errand.rider?.firstName ?: "Your rider"
    val ride = errand.category.isRide
    return when (errand.status) {
        ErrandStatus.Open -> if (ride) "Finding your rider" else "Finding a rider"
        ErrandStatus.Assigned -> "$name accepted"
        ErrandStatus.OnTheWay -> if (ride) "$name is on the way" else ErrandCopy.customerHeadline(errand)
        ErrandStatus.PickedUpOrPurchased -> if (ride) "$name is here" else ErrandCopy.customerHeadline(errand)
        ErrandStatus.DeliveringOrInProgress -> if (ride) "Heading to ${errand.dropoff.label}" else ErrandCopy.customerHeadline(errand)
        ErrandStatus.Completed -> if (ride) "You've arrived" else "All done"
        else -> ErrandCopy.customerHeadline(errand)
    }
}

/** The line under the headline. */
private fun sublineFor(errand: Errand): String {
    val ride = errand.category.isRide
    return when (errand.status) {
        ErrandStatus.Open -> "Asking riders near ${errand.pickup.area}"
        ErrandStatus.Assigned, ErrandStatus.OnTheWay ->
            if (ride) "Meet at ${errand.pickup.label}" else "${ErrandCopy.title(errand)} · ${errand.pickup.label} to ${errand.dropoff.label}"
        ErrandStatus.PickedUpOrPurchased ->
            if (ride) "At ${errand.pickup.label}. Check the plate before you get on." else "Next: ${errand.dropoff.label}"
        ErrandStatus.DeliveringOrInProgress -> listOfNotNull(
            errand.dropoff.area,
            errand.distanceKm?.let { String.format(java.util.Locale.US, "%.1f km", it) },
        ).joinToString(" · ")
        ErrandStatus.Completed -> listOfNotNull(
            errand.dropoff.label,
            errand.completedAt?.let { "done ${it.timeLabel()}" },
            errand.distanceKm?.let { String.format(java.util.Locale.US, "%.1f km", it) },
        ).joinToString(" · ")
        else -> ErrandCopy.title(errand)
    }
}

/** The black badge's figure and caption, or null when there is nothing honest to show. */
private fun etaFor(errand: Errand, now: LocalDateTime): Pair<String, String>? {
    val at = errand.estimatedDoneAt
    return when (errand.status) {
        ErrandStatus.Assigned, ErrandStatus.OnTheWay -> minutesLeft(now, at)?.let { "$it" to "min" }
        ErrandStatus.PickedUpOrPurchased -> if (errand.category.isRide) "Now" to "here" else minutesLeft(now, at)?.let { "$it" to "min" }
        ErrandStatus.DeliveringOrInProgress -> at?.let { it.timeLabel() to "Arrival" }
        else -> null
    }
}

/** Whole minutes from [now] until [then], or null once it has passed. */
private fun minutesLeft(now: LocalDateTime, then: LocalDateTime?): Long? {
    if (then == null) return null
    return Duration.between(now, then).toMinutes().takeIf { it > 0 }
}

/** The pickup in red and the drop-off in blue, each with a line saying where it stands. */
@Composable
internal fun stopsFor(errand: Errand): List<RouteStop> {
    val colors = PatulodTheme.colors
    val status = errand.status
    val pickedUp = status == ErrandStatus.DeliveringOrInProgress || status == ErrandStatus.Completed ||
        (!errand.category.isRide && status == ErrandStatus.PickedUpOrPurchased)
    val pickupWhere = listOfNotNull(errand.pickup.address, errand.pickup.area).distinct().joinToString(", ")
    val dropoffWhere = listOfNotNull(errand.dropoff.address, errand.dropoff.area).distinct().joinToString(", ")
    return listOf(
        RouteStop(
            title = errand.pickup.label,
            detail = (if (pickedUp) "Picked up · " else "Pickup · ") + pickupWhere,
            color = colors.pickup,
            passed = pickedUp,
        ),
        RouteStop(
            title = errand.dropoff.label,
            detail = "${ErrandCopy.dropoffLabel(errand.category)} · $dropoffWhere",
            color = colors.dropoff,
        ),
    )
}

/** Hands the trip to a messaging app, so someone else knows where the passenger is. */
private fun Context.shareTrip(errand: Errand) {
    val rider = errand.rider
    val text = buildString {
        append("I'm on a Komyuter ride")
        if (rider != null) append(" with ${rider.name}${rider.plate?.let { " (plate $it)" }.orEmpty()}")
        append(", from ${errand.pickup.label} to ${errand.dropoff.label}.")
        errand.estimatedDoneAt?.let { append(" I should arrive around ${it.timeLabel()}.") }
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, "Share trip").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
