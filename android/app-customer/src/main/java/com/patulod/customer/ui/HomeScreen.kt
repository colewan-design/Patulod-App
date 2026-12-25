package com.patulod.customer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.ArtTile
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.ListRow
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodGlyphs
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodMotion
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import com.patulod.core.designsystem.SectionHeader
import com.patulod.core.designsystem.StatusBarIcons
import com.patulod.core.designsystem.errand.CurrentErrandCardContent
import com.patulod.core.designsystem.errand.ErrandMiniCard
import com.patulod.core.designsystem.errand.art
import com.patulod.core.designsystem.errand.dayLabel
import com.patulod.core.designsystem.errand.tileLabel
import com.patulod.core.designsystem.errand.timeLabel
import com.patulod.core.designsystem.floating
import com.patulod.core.designsystem.pressScale
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.ErrandCopy
import com.patulod.core.model.SavedPlace
import com.patulod.customer.CustomerUiState
import java.time.LocalTime

/**
 * Home, after the ride reference: a greeting, one search bar for "where to?",
 * the customer's saved places under it, the errand in progress on a black
 * card, the services as illustrated tiles, then the errands still going and
 * a few ways to use Komyuter.
 *
 * With rides switched off (the RIDES_ENABLED build flag) the search bar starts a
 * parcel errand instead, and saved places become its drop-off.
 */
@Composable
fun HomeScreen(
    state: CustomerUiState,
    onOpenErrand: (String) -> Unit,
    onBookRide: () -> Unit,
    onPost: (ErrandCategory) -> Unit,
    onOpenErrands: (history: Boolean) -> Unit,
    onOpenNotices: () -> Unit = {},
    onOpenPlaces: () -> Unit = {},
    onGoTo: (SavedPlace) -> Unit = {},
) {
    val colors = PatulodTheme.colors
    StatusBarIcons()

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page)
            // Outside the scroll, so the page slides under a clear band rather than under the clock.
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            Modifier.padding(start = 20.dp, end = 16.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${greeting()}, ${state.customerName.substringBefore(' ').ifBlank { "there" }}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(PatulodIcons.Pin, contentDescription = null, tint = colors.inkSecondary, modifier = Modifier.size(14.dp))
                    Text(
                        text = state.areas.takeIf { it.isNotEmpty() }?.joinToString(" · ") { it.name } ?: "Baguio City · La Trinidad",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            CircleIconButton(
                icon = PatulodIcons.Notifications,
                description = if (state.unreadNotices > 0) "Notifications, ${state.unreadNotices} new" else "Notifications",
                onClick = onOpenNotices,
                badge = state.unreadNotices > 0,
            )
        }

        // The errand a rider is working on, first, on the black card. Posting or finishing one swaps it.
        AnimatedContent(
            targetState = state.current,
            contentKey = { it?.id },
            transitionSpec = { PatulodMotion.swap() },
            label = "current errand",
        ) { errand ->
            if (errand != null) {
                val shape = RoundedCornerShape(Radii.card + 4.dp)
                Column(
                    Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp)
                        .fillMaxWidth()
                        .floating(shape, 8.dp)
                        .clip(shape)
                        .background(colors.accent)
                        .clickable(role = Role.Button, onClickLabel = "Open ${ErrandCopy.title(errand)}") { onOpenErrand(errand.id) }
                        .padding(20.dp),
                ) {
                    CurrentErrandCardContent(
                        errand = errand,
                        label = "${ErrandCopy.title(errand)} · ${ErrandCopy.statusLabel(errand.status, errand.category)}",
                        headline = ErrandCopy.customerHeadline(errand),
                        startMeta = "Posted ${errand.postedAt.dayLabel()}",
                        endMeta = errand.estimatedDoneAt?.let { "Est. ${it.timeLabel()}" },
                        onOpen = { onOpenErrand(errand.id) },
                    )
                }
            } else {
                Spacer(Modifier.fillMaxWidth().height(0.dp))
            }
        }

        SearchBar(
            text = if (state.ridesEnabled) "Where to?" else "What do you need done?",
            onClick = if (state.ridesEnabled) onBookRide else ({ onPost(ErrandCategory.Parcel) }),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
        )
        state.problem?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = colors.danger,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        Spacer(Modifier.height(6.dp))
        val places = state.savedPlaces.take(2)
        if (places.isEmpty()) {
            ListRow(
                icon = PatulodIcons.Add,
                title = "Add a saved place",
                detail = "Home, work: fill a stop in one tap",
                onClick = onOpenPlaces,
                divider = false,
            )
        } else {
            places.forEachIndexed { index, place ->
                ListRow(
                    icon = place.glyph,
                    title = place.name,
                    detail = listOf(place.address, place.area).filter { it.isNotBlank() }.joinToString(", "),
                    onClick = { onGoTo(place) },
                    divider = index < places.lastIndex,
                )
            }
        }

        SectionDivider()

        SectionHeader(
            title = "Suggestions",
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, bottom = 12.dp),
        )
        val services = buildList {
            if (state.ridesEnabled) add(ErrandCategory.Ride)
            addAll(ErrandCategory.errands)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(services, key = { it.wire }) { category ->
                ArtTile(
                    art = category.art,
                    label = category.tileLabel,
                    onClick = { if (category.isRide) onBookRide() else onPost(category) },
                    modifier = Modifier.width(92.dp),
                )
            }
        }

        val others = state.active.filterNot { it.id == state.current?.id }
        if (others.isNotEmpty()) {
            SectionHeader(
                title = "Still going",
                action = "View all",
                onAction = { onOpenErrands(false) },
                modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(others, key = { it.id }) { errand ->
                    ErrandMiniCard(errand, onClick = { onOpenErrand(errand.id) }, modifier = Modifier.animateItem())
                }
            }
        }

        SectionHeader(
            title = "Ways to use Komyuter",
            modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
        )
        val ways = buildList {
            if (state.ridesEnabled) {
                add(Way("Riders quote, you choose", "Compare fares, then ride", PatulodArt.Scooter, Color(0xFFE9EEF8), onBookRide))
            }
            add(Way("Pabili", "Groceries, bought for you", PatulodArt.Pabili, Color(0xFFE6F2EA)) { onPost(ErrandCategory.Pabili) })
            add(Way("Queueing", "Hold your place in line", PatulodArt.Queueing, Color(0xFFFBEDE9)) { onPost(ErrandCategory.Queueing) })
            add(Way("Food pickup", "Takeout, brought home", PatulodArt.Food, Color(0xFFF7EFE2)) { onPost(ErrandCategory.FoodPickup) })
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(ways, key = { it.title }) { way -> WayCard(way) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** The grey bar the reference puts under its search: tap it to start. */
@Composable
private fun SearchBar(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(Radii.tile)
    Row(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.98f)
            .fillMaxWidth()
            .height(60.dp)
            .clip(shape)
            .background(colors.mist)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(PatulodGlyphs.Search, contentDescription = null, tint = colors.ink, modifier = Modifier.size(22.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = colors.ink,
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp),
        )
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(PatulodGlyphs.Clock, contentDescription = null, tint = colors.ink, modifier = Modifier.size(16.dp))
            Text("Now", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.ink, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** The reference's soft break between the search block and the rest. */
@Composable
private fun SectionDivider() {
    Box(
        Modifier
            .padding(vertical = 18.dp)
            .fillMaxWidth()
            .height(8.dp)
            .background(PatulodTheme.colors.mist.copy(alpha = 0.6f)),
    )
}

private data class Way(val title: String, val detail: String, val art: ImageVector, val tint: Color, val onClick: () -> Unit)

/** A large illustrated card with its title and a line under it: "Pabili ›". */
@Composable
private fun WayCard(way: Way) {
    val colors = PatulodTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .width(260.dp)
            .pressScale(interaction, pressedScale = 0.97f)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = way.onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(Radii.tile))
                .background(if (colors.isDark) colors.mist else way.tint)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            ArtImage(way.art, Modifier.fillMaxHeight())
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            Text(way.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.ink)
            Icon(PatulodIcons.ChevronRight, contentDescription = null, tint = colors.ink, modifier = Modifier.padding(start = 4.dp).size(16.dp))
        }
        Text(way.detail, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
    }
}

/** "Good morning" until noon, "Good afternoon" until six, then "Good evening". */
private fun greeting(now: LocalTime = LocalTime.now()): String = when (now.hour) {
    in 4..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

/** A saved place's glyph: a house for home, a briefcase for work, a heart for the rest. */
private val SavedPlace.glyph: ImageVector
    get() = when {
        name.contains("home", ignoreCase = true) || name.contains("bahay", ignoreCase = true) -> PatulodGlyphs.Home
        name.contains("work", ignoreCase = true) || name.contains("office", ignoreCase = true) -> PatulodGlyphs.Work
        else -> PatulodGlyphs.Heart
    }
