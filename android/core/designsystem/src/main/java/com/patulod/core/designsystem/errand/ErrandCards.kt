package com.patulod.core.designsystem.errand

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.RollingText
import com.patulod.core.designsystem.RouteProgress
import com.patulod.core.model.Errand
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
