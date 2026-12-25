package com.patulod.core.designsystem.errand

import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.RollingText
import com.patulod.core.designsystem.RouteProgress
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.ErrandStatus

/**
 * The contents of the black card on both home screens: what the errand is up
 * to, one line of news, the progress bars and two small facts. Goes inside
 * [com.patulod.core.designsystem.HomeCardScaffold]'s card slot.
 */
@Composable
fun ColumnScope.CurrentErrandCardContent(
    errand: Errand,
    label: String,
    headline: String,
    startMeta: String,
    endMeta: String?,
    onOpen: () -> Unit,
) {
    val colors = PatulodTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onAccentMuted)
            RollingText(headline, Modifier.padding(top = 2.dp)) { shown ->
                Text(text = shown, style = MaterialTheme.typography.headlineSmall, color = colors.onAccent)
            }
        }
        CircleIconButton(
            icon = PatulodIcons.Forward,
            description = "Open errand ${errand.code}",
            onClick = onOpen,
            style = CircleButtonStyle.Paper,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
    val marker = ErrandCopy.markerIndex(errand.status)
    if (marker != null) {
        Spacer(Modifier.height(16.dp))
        RouteProgress(
            steps = ErrandStatus.TRACK.size,
            current = marker,
            tint = colors.onAccent,
            track = colors.onAccent.copy(alpha = 0.22f),
            description = ErrandCopy.statusLabel(errand.status, errand.category),
        )
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth()) {
        Text(startMeta, style = MaterialTheme.typography.bodySmall, color = colors.onAccentMuted, modifier = Modifier.weight(1f))
        if (endMeta != null) {
            Text(endMeta, style = MaterialTheme.typography.bodySmall, color = colors.onAccentMuted)
        }
    }
}

/** A compact errand in a sideways row: category, status, the two ends, the code. */
@Composable
fun ErrandMiniCard(
    errand: Errand,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = PatulodTheme.colors
    MistCard(modifier = modifier.width(212.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconDisc(errand.category.icon)
            Spacer(Modifier.weight(1f))
            ErrandStatusChip(errand)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "${errand.pickup.label} → ${errand.dropoff.label}",
            style = MaterialTheme.typography.titleSmall,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = ErrandCopy.title(errand),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** The category's drawing on a small grey tile: how a card says what kind of errand it is. */
@Composable
fun CategoryArt(category: ErrandCategory, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(width = 56.dp, height = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PatulodTheme.colors.mist)
            .padding(5.dp),
        contentAlignment = Alignment.Center,
    ) {
        ArtImage(category.art)
    }
}

/**
 * An errand card's first line: the category's drawing, what it is and
 * a line under it, and on the right an amount with its caption ("₱90", "Your fee").
 */
@Composable
fun ErrandCardHeader(
    category: ErrandCategory,
    title: String,
    detail: String,
    amount: String? = null,
    caption: String? = null,
) {
    val colors = PatulodTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        CategoryArt(category)
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (amount != null) {
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                Text(amount, style = PatulodTextStyles.money, color = colors.ink)
                caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary) }
            }
        }
    }
}
