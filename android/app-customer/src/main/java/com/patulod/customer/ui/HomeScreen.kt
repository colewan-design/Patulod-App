package com.patulod.customer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ActionTile
import com.patulod.core.designsystem.CircleButtonStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTopBar
import androidx.compose.material.icons.outlined.Notifications
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.LimeCardScaffold
import com.patulod.core.designsystem.LogoPill
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.SectionHeader
import com.patulod.core.designsystem.errand.CurrentErrandCardContent
import com.patulod.core.designsystem.errand.ErrandMiniCard
import com.patulod.core.designsystem.errand.dayLabel
import com.patulod.core.designsystem.errand.icon
import com.patulod.core.designsystem.errand.timeLabel
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.customer.CustomerUiState

@Composable
fun HomeScreen(
    state: CustomerUiState,
    onOpenMenu: () -> Unit,
    onOpenErrand: (String) -> Unit,
    onBookRide: () -> Unit,
    onPost: (ErrandCategory) -> Unit,
    onOpenErrands: (history: Boolean) -> Unit,
    onOpenNotices: () -> Unit = {},
) {
    val colors = PatulodTheme.colors

    LimeCardScaffold(
        topBar = {
            FrameTopBar(
                start = { CircleIconButton(Icons.Filled.Menu, "Menu", onClick = onOpenMenu) },
                end = {
                    CircleIconButton(
                        icon = Icons.Outlined.Notifications,
                        description = if (state.unreadNotices > 0) "Notifications, ${state.unreadNotices} new" else "Notifications",
                        onClick = onOpenNotices,
                        badge = state.unreadNotices > 0,
                    )
                },
            ) { LogoPill() }
        },
        card = {
            val errand = state.current
            if (errand != null) {
                CurrentErrandCardContent(
                    errand = errand,
                    label = "Current errand · ${ErrandCopy.statusLabel(errand.status, errand.category)}",
                    headline = ErrandCopy.customerHeadline(errand),
                    startMeta = "Posted ${errand.postedAt.dayLabel()}",
                    endMeta = errand.estimatedDoneAt?.let { "Est. ${it.timeLabel()}" },
                    onOpen = { onOpenErrand(errand.id) },
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("No errand in progress", style = MaterialTheme.typography.headlineSmall, color = colors.onLime)
                        Text(
                            state.problem ?: "Post one and riders nearby will send you their offers.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onLimeMuted,
                        )
                    }
                    CircleIconButton(
                        icon = Icons.Filled.Add,
                        description = "Post an errand",
                        onClick = { onPost(ErrandCategory.Parcel) },
                        style = CircleButtonStyle.Paper,
                    )
                }
            }
        },
        sheet = {
            Spacer(Modifier.height(20.dp))
            if (state.ridesEnabled) {
                RideBanner(
                    onClick = onBookRide,
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 10.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionTile(Icons.Filled.AddBox, "Post errand", { onPost(ErrandCategory.Parcel) }, Modifier.weight(1f))
                ActionTile(Icons.Filled.ShoppingBasket, "Pabili", { onPost(ErrandCategory.Pabili) }, Modifier.weight(1f))
                ActionTile(Icons.Filled.History, "History", { onOpenErrands(true) }, Modifier.weight(1f))
            }

            if (state.active.isNotEmpty()) {
                SectionHeader(
                    title = "Active errands",
                    action = "View all",
                    onAction = { onOpenErrands(false) },
                    modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.active, key = { it.id }) { errand ->
                        ErrandMiniCard(errand, onClick = { onOpenErrand(errand.id) })
                    }
                }
            }

            SectionHeader(
                title = "Start an errand",
                modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ErrandCategory.errands, key = { it.wire }) { category ->
                    CategoryCard(category, onClick = { onPost(category) })
                }
            }
            Spacer(Modifier.height(24.dp))
        },
    )
}

/**
 * The way into a ride: a black card on the white sheet, the reference's
 * floating-card style, with the motorcycle on a lime disc.
 */
@Composable
private fun RideBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.tile))
            .background(Color.Black)
            .border(1.dp, colors.frameOutline.copy(alpha = if (colors.isDark) 0.3f else 0f), RoundedCornerShape(Radii.tile))
            .clickable(role = Role.Button, onClickLabel = "Book a Patulod ride", onClick = onClick)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconDisc(ErrandCategory.Ride.icon, size = 48.dp, container = colors.lime, tint = Color.Black)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
        ) {
            Text(ErrandCategory.Ride.label, style = MaterialTheme.typography.headlineSmall, color = colors.lime)
            Text(
                text = "Motorcycle ride around Baguio and La Trinidad. Riders quote, you choose.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onFrameMuted,
            )
        }
        CircleIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            description = "Book a ride",
            onClick = onClick,
            style = CircleButtonStyle.Lime,
        )
    }
}

@Composable
private fun CategoryCard(category: ErrandCategory, onClick: () -> Unit) {
    val colors = PatulodTheme.colors
    OutlinedCard(modifier = Modifier.width(156.dp), onClick = onClick) {
        IconDisc(category.icon, size = 48.dp, container = colors.mist)
        Spacer(Modifier.height(14.dp))
        Text(category.label, style = MaterialTheme.typography.titleSmall, color = colors.ink)
        Text(
            text = category.blurb,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary,
            minLines = 2,
            maxLines = 2,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
