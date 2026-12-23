package com.patulod.rider.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.MapStatusPill
import com.patulod.core.designsystem.MapTopBar
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.RouteProgress
import com.patulod.core.designsystem.RouteStop
import com.patulod.core.designsystem.RouteStops
import com.patulod.core.designsystem.SecondaryButton
import com.patulod.core.designsystem.errand.timeLabel
import androidx.compose.foundation.layout.Column
import com.patulod.core.designsystem.HighlightBlock
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.MapSheetScaffold
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.ProblemLink
import com.patulod.core.designsystem.RateSheet
import com.patulod.core.designsystem.ReasonDialog
import com.patulod.core.designsystem.SlideToConfirm
import com.patulod.core.designsystem.dial
import com.patulod.core.designsystem.errand.ErrandStatusChip
import com.patulod.core.designsystem.errand.routeFraction
import com.patulod.core.designsystem.openMaps
import com.patulod.core.maps.RouteMap
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.mapsQuery
import com.patulod.core.model.ErrandPhoto
import com.patulod.core.model.PhotoKind
import com.patulod.core.model.proofKindNow
import com.patulod.feature.photos.PhotoAdd
import com.patulod.feature.photos.PhotoStrip
import com.patulod.feature.photos.PhotoViewer
import com.patulod.feature.photos.rememberPhotoTaker
import android.net.Uri
import java.time.LocalDateTime

/**
 * The errand a rider is carrying: where to go next, what it pays, who it is
 * for, and the one slide that moves it on. "Navigate" hands the trip to the
 * maps app the rider already uses (plan §5.2). Optional proof photos, from
 * the camera only: of the goods or receipt at pickup, of the hand-over at the
 * drop-off (plan §4, step 7).
 */
@Composable
fun ActiveErrandScreen(
    errand: Errand,
    onBack: () -> Unit,
    onAdvance: () -> Unit,
    onCancel: (reason: String) -> Unit,
    onMessage: () -> Unit,
    onRate: (rating: Int, comment: String, onDone: (Boolean) -> Unit) -> Unit,
    say: (String) -> Unit,
    stepping: Boolean = false,
    now: LocalDateTime = LocalDateTime.now(),
    onAddProof: (Uri) -> Unit = {},
    uploadingProof: Boolean = false,
    onReport: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    var cancelling by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<ErrandPhoto?>(null) }
    val camera = rememberPhotoTaker(
        name = "proof",
        onPicked = onAddProof,
        onNoCamera = { say("There's no camera app on this phone.") },
    )
    var rating by rememberSaveable { mutableStateOf(false) }
    var sendingRating by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val stop = errand.nextStop
    val customerFirst = errand.customerName?.substringBefore(' ')
    val ride = errand.category.isRide
    val noun = ErrandCopy.noun(errand.category)

    MapSheetScaffold(
        overlay = {
            MapTopBar(
                start = { CircleIconButton(PatulodIcons.Back, "Back", onBack, style = CircleButtonStyle.Paper) },
                end = {
                    if (customerFirst != null && errand.canMessage) {
                        val unread = errand.unreadMessages
                        CircleIconButton(
                            icon = PatulodIcons.Chat,
                            description = if (unread > 0) "Message $customerFirst, $unread unread" else "Message $customerFirst",
                            onClick = onMessage,
                            style = CircleButtonStyle.Paper,
                            badge = unread > 0,
                        )
                    }
                },
            ) {
                MapStatusPill(
                    text = stop?.let { place ->
                        if (place == errand.pickup) "Next: pickup" else "Next: ${ErrandCopy.dropoffLabel(errand.category).lowercase()}"
                    } ?: ErrandCopy.statusLabel(errand.status, errand.category),
                    trailing = errand.estimatedDoneAt?.takeIf { !errand.status.isTerminal }?.let { "by ${it.timeLabel()}" },
                )
            }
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
        footer = footerFor(errand, onAdvance, onBack, onAskToCancel = { cancelling = true }, onAskToRate = { rating = true }, stepping = stepping),
    ) {
        Spacer(Modifier.height(14.dp))
        ErrandCopy.markerIndex(errand.status)?.let { marker ->
            RouteProgress(
                steps = ErrandStatus.TRACK.size,
                current = marker,
                description = ErrandCopy.statusLabel(errand.status, errand.category),
            )
            Spacer(Modifier.height(18.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = ErrandCopy.riderHeadline(errand),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.ink,
                )
                Text(
                    text = ErrandCopy.title(errand),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            ErrandStatusChip(errand, Modifier.padding(start = 12.dp))
        }
        Spacer(Modifier.height(16.dp))
        stop?.let { place ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                RouteStops(
                    listOf(
                        RouteStop(
                            title = errand.pickup.label,
                            detail = "Pickup · " + listOfNotNull(errand.pickup.address, errand.pickup.area).distinct().joinToString(", "),
                            color = colors.pickup,
                            passed = place != errand.pickup,
                        ),
                        RouteStop(
                            title = errand.dropoff.label,
                            detail = ErrandCopy.dropoffLabel(errand.category) + " · " + (errand.dropoff.address ?: errand.dropoff.area),
                            color = colors.dropoff,
                        ),
                    ),
                )
                SecondaryButton(
                    text = "Navigate to ${place.label}",
                    icon = PatulodIcons.Navigate,
                    onClick = { if (!context.openMaps(place.mapsQuery, place.point)) say("No maps app to open") },
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        errand.agreedFee?.let { fee ->
            HighlightBlock(
                label = "Your ${ErrandCopy.feeWord(errand.category)} · yours in full",
                value = fee.peso(),
                trailing = errand.customerPhone?.let { phone ->
                    {
                        CircleIconButton(
                            icon = PatulodIcons.Call,
                            description = "Call ${customerFirst ?: "the customer"}",
                            onClick = { if (!context.dial(phone)) say("No phone app to call with") },
                            style = CircleButtonStyle.Paper,
                        )
                    }
                },
            )
        }

        Spacer(Modifier.height(10.dp))
        errand.customerName?.let { InfoRow(if (ride) "Passenger" else "Customer", it) }
        if (errand.customerPrefersMessages && !errand.status.isTerminal) {
            Text(
                text = "${customerFirst ?: "The customer"} takes messages only, so their number isn't shown.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
        }
        InfoRow("Pickup", listOfNotNull(errand.pickup.label, errand.pickup.address).joinToString(", "))
        InfoRow(ErrandCopy.dropoffLabel(errand.category), errand.dropoff.address ?: errand.dropoff.area)
        errand.dropoff.landmark?.let { InfoRow("Landmark", it) }
        val describedAs = when {
            ride -> "Notes"
            errand.category.isPurchase -> "To buy"
            else -> "Errand"
        }
        InfoRow(describedAs, errand.description)

        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.line)

        errand.purchaseBudget?.let { InfoRow("Purchase", "Up to ${it.peso()}, customer's money") }
        InfoRow("Komyuter fee", errand.platformFee.peso())
        errand.totalToSettle?.let { total ->
            val upTo = if (errand.purchaseBudget != null) "Up to " else ""
            val method = errand.paymentMethod?.let { " · $it" }.orEmpty()
            InfoRow("You collect", "$upTo${total.peso()}$method", emphasize = true)
        }
        Text(
            text = when {
                errand.category.isPurchase ->
                    "Agree with ${customerFirst ?: "the customer"} how the purchase is paid for before you buy. " +
                        "You never have to use your own money."
                ride -> "Your passenger pays you directly. Hand them the spare helmet before you set off."
                else -> "The customer pays you directly. Komyuter doesn't process or verify payments."
            },
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkTertiary,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (errand.status == ErrandStatus.Cancelled) {
            InfoRow(
                "Cancelled by",
                when (errand.cancelledBy) {
                    "rider" -> "You"
                    "patulod" -> "Komyuter"
                    else -> customerFirst ?: "The customer"
                },
            )
            errand.cancelReason?.let { InfoRow("Reason", it) }
        }

        if (errand.referencePhotos.isNotEmpty()) {
            SectionLabel("${customerFirst ?: "The customer"}'s photos")
            PhotoStrip(
                errandId = errand.id,
                photos = errand.referencePhotos,
                onOpen = { viewing = it },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        val proofKind = errand.proofKindNow(now)
        if (errand.proofPhotos.isNotEmpty() || proofKind != null) {
            SectionLabel("Your photos")
            Text(
                text = "Optional: the goods or the receipt at pickup, the hand-over at the drop-off. " +
                    "Only ${customerFirst ?: "the customer"} sees them. Leave people's faces out.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
            PhotoStrip(
                errandId = errand.id,
                photos = errand.proofPhotos,
                onOpen = { viewing = it },
                add = proofKind?.let { kind ->
                    PhotoAdd(
                        label = if (kind == PhotoKind.Pickup) "Pickup photo" else "Completion photo",
                        busy = uploadingProof,
                        onClick = camera::take,
                    )
                },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        ProblemLink("Report or block ${customerFirst ?: "the customer"}", onReport, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(8.dp))
    }

    viewing?.let { photo ->
        PhotoViewer(
            errandId = errand.id,
            photo = photo,
            title = if (photo.kind == PhotoKind.Reference) "${customerFirst ?: "Customer"}'s photo" else photo.kind.label,
            onDismiss = { viewing = null },
        )
    }

    if (rating) {
        val who = customerFirst ?: "the customer"
        RateSheet(
            title = "Rate $who",
            message = "How was it working with $who? Your rating helps Komyuter spot problems early.",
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

    if (cancelling) {
        ReasonDialog(
            title = "Cancel this $noun?",
            message = "${customerFirst ?: "The customer"} will see your reason. Cancel only if you can't do it: they are counting on you. " +
                "Cancelling often puts your account up for review.",
            reasons = listOf("My motorcycle broke down", "I can't reach the pickup in time", "The details don't match what was posted"),
            confirmLabel = "Cancel $noun",
            onConfirm = { reason ->
                cancelling = false
                onCancel(reason)
            },
            onDismiss = { cancelling = false },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = PatulodTheme.colors.ink,
        modifier = Modifier.padding(top = 14.dp),
    )
}

/**
 * The slide that moves the errand on, and the rarer way out beneath it.
 * Cancelling is a text link, never a second filled button beside the slide.
 */
private fun footerFor(
    errand: Errand,
    onAdvance: () -> Unit,
    onBack: () -> Unit,
    onAskToCancel: () -> Unit,
    onAskToRate: () -> Unit,
    stepping: Boolean,
): (@Composable ColumnScope.() -> Unit)? {
    val action = ErrandCopy.riderSlideAction(errand.status, errand.category)
    return when {
        action != null -> {
            {
                SlideToConfirm(text = action, onConfirmed = onAdvance, enabled = !stepping)
                if (errand.status == ErrandStatus.Assigned || errand.status == ErrandStatus.OnTheWay) {
                    TextButton(
                        onClick = onAskToCancel,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Cancel this ${ErrandCopy.noun(errand.category)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PatulodTheme.colors.inkSecondary,
                        )
                    }
                }
            }
        }
        errand.status == ErrandStatus.Completed && errand.canReview -> {
            {
                PrimaryButton(text = "Rate ${errand.customerName?.substringBefore(' ') ?: "the customer"}", onClick = onAskToRate)
                TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                    Text("Back to home", style = MaterialTheme.typography.bodyMedium, color = PatulodTheme.colors.inkSecondary)
                }
            }
        }
        errand.status.isTerminal -> {
            { PrimaryButton(text = "Back to home", onClick = onBack) }
        }
        else -> null
    }
}
