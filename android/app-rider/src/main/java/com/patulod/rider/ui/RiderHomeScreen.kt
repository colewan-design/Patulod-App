package com.patulod.rider.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ActionTile
import com.patulod.core.designsystem.Arrival
import com.patulod.core.designsystem.ChipTone
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.FrameTopBar
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.IconDisc
import com.patulod.core.designsystem.OutlinedCard
import com.patulod.core.designsystem.RouteStop
import com.patulod.core.designsystem.RouteStops
import com.patulod.core.designsystem.errand.art
import com.patulod.core.designsystem.HomeCardScaffold
import com.patulod.core.designsystem.LogoPill
import com.patulod.core.designsystem.MistCard
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodMotion
import com.patulod.core.designsystem.PatulodTextStyles
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PillButton
import com.patulod.core.designsystem.SectionHeader
import com.patulod.core.designsystem.StatusChip
import com.patulod.core.designsystem.errand.CurrentErrandCardContent
import com.patulod.core.designsystem.errand.ageLabel
import com.patulod.core.designsystem.errand.icon
import com.patulod.core.designsystem.errand.timeLabel
import com.patulod.core.designsystem.pressScale
import com.patulod.core.designsystem.rememberSettled
import com.patulod.core.model.Errand
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.rider.RiderUiState
import com.patulod.rider.SentOffer
import java.time.LocalDateTime
import java.util.Locale

@Composable
fun RiderHomeScreen(
    state: RiderUiState,
    onOpenMenu: () -> Unit,
    onOpenActive: () -> Unit,
    onSetAvailable: (Boolean) -> Unit,
    onMakeOffer: (Errand) -> Unit,
    onOpenOffers: () -> Unit,
    onOpenMessages: () -> Unit,
    onFilter: (ErrandCategory?) -> Unit,
    onOpenNotices: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val colors = PatulodTheme.colors
    // Errands that reach the feed after the screen opened lift in; those already there just show.
    val settled = rememberSettled()

    HomeCardScaffold(
        topBar = {
            FrameTopBar(
                start = { CircleIconButton(PatulodIcons.Menu, "Menu", onClick = onOpenMenu) },
                end = {
                    CircleIconButton(
                        icon = PatulodIcons.Notifications,
                        description = if (state.unreadNotices > 0) "Notifications, ${state.unreadNotices} new" else "Notifications",
                        onClick = onOpenNotices,
                        badge = state.unreadNotices > 0,
                    )
                },
            ) { LogoPill(suffix = "Rider") }
        },
        card = {
            // Being chosen for an errand, or finishing one, swaps the card's content.
            AnimatedContent(
                targetState = state.active?.takeIf { !it.status.isTerminal },
                contentKey = { it?.id },
                transitionSpec = { PatulodMotion.swap() },
                label = "active errand",
            ) { active ->
                Column(Modifier.fillMaxWidth()) {
                    if (active != null) {
                        CurrentErrandCardContent(
                            errand = active,
                            label = "Active errand · ${ErrandCopy.statusLabel(active.status, active.category)}",
                            headline = ErrandCopy.riderHeadline(active),
                            startMeta = active.agreedFee
                                ?.let { "Your ${ErrandCopy.feeWord(active.category)} ${it.peso()} · yours in full" }
                                .orEmpty(),
                            endMeta = active.estimatedDoneAt?.let { "Est. ${it.timeLabel()}" },
                            onOpen = onOpenActive,
                        )
                    } else {
                        Text("No active errand", style = MaterialTheme.typography.headlineSmall, color = colors.onAccent)
                        Text(
                            text = "Send offers on errands below. When a customer picks yours, it shows up here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onAccentMuted,
                        )
                    }
                }
            }
        },
        sheet = {
            Spacer(Modifier.height(20.dp))
            AvailabilityCard(
                available = state.available,
                onChange = onSetAvailable,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionTile(PatulodIcons.Offers, "My offers", onOpenOffers, Modifier.weight(1f))
                ActionTile(PatulodIcons.Messages, "Messages", onOpenMessages, Modifier.weight(1f), badge = state.hasUnread)
            }

            SectionHeader(
                title = "Open errands nearby",
                modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 24.dp, bottom = 10.dp),
                action = state.areaName ?: "All areas",
                onAction = onOpenSettings,
            )
            if (state.available) {
                FeedFilter(
                    selected = state.filter,
                    ridesEnabled = state.ridesEnabled,
                    onSelect = onFilter,
                )
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.feed.isEmpty()) {
                        Text(
                            text = when {
                                state.loading -> "Looking for errands…"
                                state.filter != null -> "No open ${state.filter.label.lowercase()} errands right now."
                                else -> "No open errands right now. New ones show up here as customers post them."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                        )
                    }
                    state.feed.forEach { errand ->
                        key(errand.id) {
                            Arrival(animate = settled) {
                                FeedCard(
                                    errand = errand,
                                    now = state.now,
                                    sent = state.offers[errand.id]?.takeIf { it.isPending },
                                    onMakeOffer = { onMakeOffer(errand) },
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "You're unavailable, so new errands are hidden. Switch on when you're ready to take one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        },
    )
}

/** The plan's Available / Unavailable toggle. The whole card is the switch's touch target. */
@Composable
private fun AvailabilityCard(available: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val dot by animateColorAsState(if (available) colors.accent else colors.line, PatulodMotion.change(), label = "dot")
    val ring by animateColorAsState(if (available) colors.ink else colors.inkTertiary, PatulodMotion.change(), label = "ring")
    MistCard(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.98f)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .toggleable(
                value = available,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Switch,
                onValueChange = onChange,
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dot)
                    .border(1.dp, ring, CircleShape),
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = if (available) "Available for errands" else "You're unavailable",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.ink,
                )
                Text(
                    text = if (available) {
                        "New errands nearby show below. You choose which ones to offer on."
                    } else {
                        "Customers won't see new offers from you."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
            Switch(
                checked = available,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent,
                    checkedBorderColor = Color.Transparent,
                ),
            )
        }
    }
}

/**
 * One open errand as a rider decides on it: what kind, what the customer
 * suggested, where it starts, which area it ends in, and any purchase.
 * Never the customer's name, number or street; those arrive with an assignment.
 */
@Composable
private fun FeedCard(
    errand: Errand,
    now: LocalDateTime,
    sent: SentOffer?,
    onMakeOffer: () -> Unit,
) {
    val colors = PatulodTheme.colors
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(width = 56.dp, height = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.mist)
                    .padding(5.dp),
                contentAlignment = Alignment.Center,
            ) {
                ArtImage(errand.category.art)
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(errand.category.label, style = MaterialTheme.typography.titleSmall, color = colors.ink)
                Text(
                    text = listOfNotNull(
                        "Ride".takeIf { errand.category.isRide },
                        errand.postedAt.ageLabel(now),
                        errand.code,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val budget = errand.suggestedBudget
                if (budget != null) {
                    Text(budget.peso(), style = PatulodTextStyles.money, color = colors.ink)
                    Text("Customer's budget", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                } else {
                    Text("Your price", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                    Text("No budget set", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        // A withheld pickup (a ride from somebody's home) shows its area only, like the drop-off.
        RouteStops(
            listOf(
                RouteStop(
                    title = errand.pickup.address?.let { errand.pickup.label } ?: errand.pickup.area,
                    detail = errand.pickup.address ?: if (errand.category.isRide) "Pickup area" else "Pickup",
                    color = colors.pickup,
                ),
                RouteStop(
                    title = errand.dropoff.area,
                    detail = "${ErrandCopy.dropoffLabel(errand.category)} area · street shared once you're chosen",
                    color = colors.dropoff,
                ),
            ),
        )

        errand.purchaseBudget?.let {
            StatusChip(
                text = "Buy up to ${it.peso()} · customer's money",
                tone = ChipTone.Neutral,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        errand.purchaseFunding?.let {
            Text(
                text = it.riderLabel,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Text(
            text = errand.description,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val facts = listOfNotNull(
                errand.distanceKm?.let { String.format(Locale.US, "%.1f km", it) },
                when {
                    errand.category.isRide -> "1 passenger"
                    errand.itemCount > 0 -> "${errand.itemCount} item${if (errand.itemCount == 1) "" else "s"}"
                    else -> null
                },
                errand.referencePhotos.size.takeIf { it > 0 }?.let { "$it photo${if (it == 1) "" else "s"}" },
                errand.openUntil?.let { "open until ${it.timeLabel()}" },
            )
            Text(
                text = facts.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                modifier = Modifier.weight(1f),
            )
            if (sent != null) {
                StatusChip("Offer sent · ${sent.fee.peso()}", ChipTone.Active)
            } else {
                PillButton("Make offer", onMakeOffer)
            }
        }
    }
}

@Composable
private fun StopLine(icon: ImageVector, text: String) {
    val colors = PatulodTheme.colors
    Row(
        modifier = Modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** "All", then each category, as a sideways row of pills. Rides only where they are on. */
@Composable
private fun FeedFilter(selected: ErrandCategory?, ridesEnabled: Boolean, onSelect: (ErrandCategory?) -> Unit) {
    val colors = PatulodTheme.colors
    val options: List<ErrandCategory?> = listOf(null) + ErrandCategory.entries.filter { ridesEnabled || !it.isRide }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.selectableGroup(),
    ) {
        items(options, key = { it?.wire ?: "all" }) { category ->
            val chosen = category == selected
            val interaction = remember { MutableInteractionSource() }
            val container by animateColorAsState(if (chosen) colors.accent else colors.surface, PatulodMotion.change(), label = "filter")
            val content by animateColorAsState(if (chosen) colors.onAccent else colors.ink, PatulodMotion.change(), label = "filter text")
            val outline by animateColorAsState(if (chosen) colors.accent else colors.line, PatulodMotion.change(), label = "filter outline")
            Text(
                text = category?.label ?: "All",
                style = MaterialTheme.typography.labelLarge,
                color = content,
                modifier = Modifier
                    .pressScale(interaction)
                    .clip(RoundedCornerShape(12.dp))
                    .background(container)
                    .border(1.dp, outline, RoundedCornerShape(12.dp))
                    .selectable(
                        selected = chosen,
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        role = Role.RadioButton,
                        onClick = { onSelect(category) },
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}
