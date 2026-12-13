package com.patulod.rider.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.RouteStop
import com.patulod.core.designsystem.SecondaryButton
import com.patulod.core.designsystem.errand.art
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.Place

/** The category's drawing on a small grey tile: how a rider's card says what kind of errand it is. */
@Composable
internal fun CategoryArt(category: ErrandCategory, modifier: Modifier = Modifier) {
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
 * A card's first line in the rider app: the category's drawing, what it is and
 * a line under it, and on the right an amount with its caption ("₱90", "Your fee").
 */
@Composable
internal fun ErrandCardHeader(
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

/**
 * An errand's two stops as this rider may see them: the street once they were
 * chosen, otherwise only the area (a ride's pickup, and every drop-off).
 */
@Composable
internal fun riderStops(errand: Errand): List<RouteStop> {
    val colors = PatulodTheme.colors
    return listOf(
        errand.pickup.asStop(if (errand.category.isRide) "Pickup area" else "Pickup", colors.pickup),
        errand.dropoff.asStop("${ErrandCopy.dropoffLabel(errand.category)} area", colors.dropoff),
    )
}

private fun Place.asStop(areaOnly: String, color: Color): RouteStop =
    if (address != null) RouteStop(label, address, color) else RouteStop(area, areaOnly, color)

/**
 * What a list says while it has nothing to show: a drawing, a line in bold,
 * a sentence on what will appear here, and optionally a way to go and get some.
 */
@Composable
internal fun EmptyList(
    art: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ArtImage(art, Modifier.height(96.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (action != null) {
            SecondaryButton(action, onAction, Modifier.padding(top = 20.dp))
        }
    }
}

/**
 * A list's first item, a sliver of space that never changes. A lazy list keeps
 * its first visible item where it is when rows are inserted before it; with this
 * one always first, rows arriving at the top push the rest down and stay in view.
 */
@Composable
internal fun ListTop() {
    Spacer(Modifier.height(4.dp))
}

/** Room under a list for the navigation bar, where nothing else has taken it (a tab's bar has). */
@Composable
internal fun ListEnd() {
    Spacer(Modifier.navigationBarsPadding())
}
