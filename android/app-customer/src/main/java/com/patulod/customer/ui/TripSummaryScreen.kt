package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodGlyphs
import com.patulod.core.designsystem.PatulodTextField
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.designsystem.ProblemLink
import com.patulod.core.designsystem.RollingText
import com.patulod.core.designsystem.StarPicker
import com.patulod.core.designsystem.StarWords
import com.patulod.core.designsystem.StatusBarIcons
import com.patulod.core.designsystem.errand.art
import com.patulod.core.designsystem.errand.timeLabel
import com.patulod.core.designsystem.errand.vehicleKind
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCopy
import com.patulod.core.motorcycle3d.MotorcycleArt
import com.patulod.feature.photos.UserAvatar
import java.util.Locale

/**
 * After a finished ride or errand, the reference's summary: what it was (the
 * rider's motorcycle and plate, the two stops, distance and time), what it
 * cost, and the rating, all on one page. "Done" goes home.
 */
@Composable
fun TripSummaryScreen(
    errand: Errand,
    onDone: () -> Unit,
    onRate: (rating: Int, comment: String, onDone: (Boolean) -> Unit) -> Unit,
    onReport: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    val rider = errand.rider
    val ride = errand.category.isRide
    var stars by rememberSaveable { mutableIntStateOf(0) }
    var comment by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    StatusBarIcons()

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page)
            .statusBarsPadding(),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(28.dp))
            Text(
                text = if (ride) "You've arrived" else "All done",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = rider?.let { "Thanks for ${if (ride) "riding with" else "choosing"} ${it.firstName}" } ?: ErrandCopy.title(errand),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.inkSecondary,
            )
            Spacer(Modifier.height(20.dp))

            OutlinedCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (ride) rider?.vehicleKind ?: "Motorcycle" else errand.category.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.ink,
                        )
                        Text(
                            text = listOfNotNull(errand.code, rider?.plate).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                    }
                    if (ride) {
                        MotorcycleArt(rider?.motorcycle, rider?.year, rider?.color, Modifier.width(112.dp))
                    } else {
                        ArtImage(errand.category.art, Modifier.width(64.dp))
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = colors.line)
                StopLine("Pickup", errand.pickup.label, colors.pickup)
                StopLine(ErrandCopy.dropoffLabel(errand.category), errand.dropoff.label, colors.dropoff)
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = colors.line)
                Row(Modifier.fillMaxWidth()) {
                    Fact(errand.completedAt?.timeLabel() ?: "—", "Finished", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(40.dp).background(colors.line))
                    val distance = errand.distanceKm
                    if (distance != null) {
                        Fact(String.format(Locale.US, "%.1f km", distance), "Distance", Modifier.weight(1f))
                    } else {
                        Fact(errand.totalToSettle?.peso() ?: "₱0", "Paid ${errand.paymentMethod ?: "in cash"}", Modifier.weight(1f))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedCard(Modifier.fillMaxWidth()) {
                Text("Your ${ErrandCopy.feeWord(errand.category)}", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                Spacer(Modifier.height(6.dp))
                errand.agreedFee?.let { InfoRow(if (ride) "Trip fare" else "Rider's fee", it.peso()) }
                Text(
                    text = "Price agreed with ${rider?.firstName ?: "your rider"}" + (errand.distanceKm?.let { String.format(Locale.US, " · %.1f km", it) } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
                errand.purchaseBudget?.let { InfoRow("Purchase", "Up to ${it.peso()}") }
                InfoRow("Komyuter fee", errand.platformFee.peso())
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.line)
                errand.totalToSettle?.let { total ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Total", style = MaterialTheme.typography.titleMedium, color = colors.ink, modifier = Modifier.weight(1f))
                        Text(
                            text = (if (errand.purchaseBudget != null) "Up to " else "") + total.peso(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.ink,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
                    Icon(PatulodGlyphs.Cash, contentDescription = null, tint = colors.ink, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Paid ${errand.paymentMethod?.let { "by $it " } ?: ""}directly to ${rider?.firstName ?: "your rider"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.ink,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
                Text(
                    text = "Komyuter doesn't process or verify payments.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkTertiary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (rider != null) {
                Spacer(Modifier.height(14.dp))
                OutlinedCard(Modifier.fillMaxWidth(), padding = 20.dp) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        UserAvatar(rider.name, rider.avatarUrl, size = 72.dp)
                        val given = errand.myRating
                        Text(
                            text = if (given != null) "You rated ${rider.firstName}" else "How was it with ${rider.firstName}?",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                        if (given != null) {
                            StarPicker(rating = given, onRate = {}, size = 40.dp, modifier = Modifier.padding(top = 10.dp))
                            Text("Thank you.", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, modifier = Modifier.padding(top = 4.dp))
                        } else if (errand.canReview) {
                            StarPicker(
                                rating = stars,
                                onRate = { stars = it },
                                size = 44.dp,
                                arrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 10.dp),
                            )
                            RollingText(if (stars == 0) "Tap a star to rate" else StarWords[stars - 1], Modifier.padding(top = 4.dp)) { word ->
                                Text(word, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                            if (stars > 0) {
                                PatulodTextField(
                                    value = comment,
                                    onValueChange = { comment = it.take(500) },
                                    placeholder = "What went well, or what could be better (optional)",
                                    singleLine = false,
                                    minLines = 2,
                                    modifier = Modifier.padding(top = 14.dp),
                                )
                                Text(
                                    text = "Other customers see your stars and comment on ${rider.firstName}'s profile, without your name.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                    }
                }
                ProblemLink("Report or block ${rider.firstName}", onReport)
            }
            Spacer(Modifier.height(12.dp))
        }

        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            val rating = stars > 0 && errand.canReview && errand.myRating == null
            PrimaryButton(
                text = when {
                    sending -> "Sending…"
                    rating -> "Send rating"
                    else -> "Done"
                },
                enabled = !sending,
                onClick = {
                    if (rating) {
                        sending = true
                        onRate(stars, comment.trim()) { done ->
                            sending = false
                            if (done) onDone()
                        }
                    } else {
                        onDone()
                    }
                },
            )
        }
    }
}

/** "● Pickup ............ Session Road" */
@Composable
private fun StopLine(label: String, place: String, dot: androidx.compose.ui.graphics.Color) {
    val colors = PatulodTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(dot, androidx.compose.foundation.shape.CircleShape))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary, modifier = Modifier.padding(start = 12.dp).weight(1f))
        Text(place, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.ink, textAlign = TextAlign.End)
    }
}

/** One figure over its caption, centred: "20 min / Ride time". */
@Composable
private fun Fact(value: String, caption: String, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = colors.ink)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
    }
}
