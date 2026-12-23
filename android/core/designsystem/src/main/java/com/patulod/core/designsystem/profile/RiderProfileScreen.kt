package com.patulod.core.designsystem.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.Avatar
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTitle
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.InfoRow
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.ProblemLink
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.model.RiderProfile
import com.patulod.core.model.RiderReview
import com.patulod.core.designsystem.errand.motorcycleLine
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MonthYear: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
private val DayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

/**
 * A rider's profile (plan §5.1, §5.2): verified or not, how long they have
 * ridden with Komyuter, how many errands they finished, how their stars
 * spread, and what recent customers wrote, without names. Customers open it
 * from an offer; riders see their own, with what they earned on top.
 * [profile] is null while it loads. [avatar] draws the photo at a size.
 * [motorcycle], when given, shows their bike under the name (the apps pass
 * the 3D model from core/motorcycle3d). [onReport] adds the way to report
 * or block this rider at the end.
 */
@Composable
fun RiderProfileScreen(
    profile: RiderProfile?,
    onBack: () -> Unit,
    avatar: @Composable (size: Dp) -> Unit = { size -> profile?.let { Avatar(it.rider.name, size = size) } },
    title: String = "Rider",
    footer: String? = null,
    motorcycle: (@Composable () -> Unit)? = null,
    onReport: (() -> Unit)? = null,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        FrameTopBar(
            start = { CircleIconButton(PatulodIcons.Back, "Back", onBack) },
        ) { FrameTitle(title) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                .background(colors.surface),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (profile == null) {
                item {
                    Text("Loading the profile…", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                }
                return@LazyColumn
            }
            val rider = profile.rider

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    avatar(56.dp)
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(rider.name, style = MaterialTheme.typography.headlineMedium, color = colors.ink)
                            if (rider.verified) StatusChip("Verified", ChipTone.Active, Modifier.padding(start = 8.dp))
                        }
                        Text(
                            text = listOfNotNull(
                                rider.motorcycleLine,
                                profile.ridingSince?.let { "riding with Komyuter since ${it.format(MonthYear)}" },
                            ).joinToString(" · ").replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                        )
                    }
                }
            }

            motorcycle?.let { item { it() } }

            profile.earnings?.let { earnings ->
                item {
                    MistCard(Modifier.fillMaxWidth()) {
                        Text("Your errands", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                        Text(
                            text = "Fees you agreed with customers. Komyuter takes nothing and never handles the money.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary,
                        )
                        InfoRow("Last 7 days", "${earnings.earned7d.peso()} · ${earnings.completed7d} done")
                        InfoRow("Last 30 days", "${earnings.earned30d.peso()} · ${earnings.completed30d} done")
                        InfoRow("All time", earnings.earnedTotal.peso(), emphasize = true)
                    }
                }
            }

            item {
                MistCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = rider.ratingAverage?.let { String.format(Locale.US, "%.1f", it) } ?: "–",
                                style = PatulodTextStyles.money,
                                color = colors.ink,
                            )
                            Text(
                                text = when (rider.ratingCount) {
                                    0 -> "No ratings yet"
                                    1 -> "from 1 rating"
                                    else -> "from ${rider.ratingCount} ratings"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${rider.completedErrands}", style = PatulodTextStyles.money, color = colors.ink)
                            Text("errands done", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                        }
                    }
                    if (rider.ratingCount > 0) {
                        Spacer(Modifier.height(12.dp))
                        (5 downTo 1).forEach { stars -> StarBar(stars, profile) }
                    }
                }
            }

            item {
                Text(
                    text = if (profile.reviews.isEmpty()) "No reviews yet" else "What customers said",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (profile.reviews.isEmpty()) {
                    Text(
                        text = if (profile.earnings != null) {
                            "No ratings yet. Customers can rate you once an errand is done."
                        } else {
                            "${rider.firstName} hasn't been rated yet. Every rider is checked by Komyuter before their first errand."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                    )
                }
            }
            items(profile.reviews) { review -> ReviewRow(review) }

            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.line)
                if (footer == null) {
                    InfoRow("Plate and number", "Shown once you choose ${rider.firstName}")
                }
                Text(
                    text = footer ?: "Reviews come from customers ${rider.firstName} did errands for. Their names are left out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkTertiary,
                )
                if (onReport != null) {
                    ProblemLink("Report or block ${rider.firstName}", onReport)
                }
            }
        }
    }
}

/** "5 ★ ▓▓▓▓▓░░ 12": one row of the star breakdown. */
@Composable
private fun StarBar(stars: Int, profile: RiderProfile) {
    val colors = PatulodTheme.colors
    val count = profile.breakdown[stars] ?: 0
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = "$stars stars: $count" },
    ) {
        Text("$stars ★", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, modifier = Modifier.width(32.dp))
        Box(
            Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.line),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(profile.share(stars))
                    .background(colors.accent),
            )
        }
        Text(
            text = "$count",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            modifier = Modifier
                .width(32.dp)
                .padding(start = 8.dp),
        )
    }
}

@Composable
private fun ReviewRow(review: RiderReview) {
    val colors = PatulodTheme.colors
    MistCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "★".repeat(review.rating) + "☆".repeat(5 - review.rating),
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                modifier = Modifier.clearAndSetSemantics { contentDescription = "${review.rating} out of 5 stars" },
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = listOfNotNull(review.category?.label, review.at.format(DayMonth)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
        }
        review.comment?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.ink, modifier = Modifier.padding(top = 6.dp))
        }
    }
}
