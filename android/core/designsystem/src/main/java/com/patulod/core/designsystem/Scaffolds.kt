package com.patulod.core.designsystem

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A home screen: the top bar, then one black card for what is going on right
 * now (the errand in progress, or the empty state), then the rest of the page.
 * Everything below the bar scrolls together.
 */
@Composable
fun HomeCardScaffold(
    topBar: @Composable () -> Unit,
    card: @Composable ColumnScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.page),
    ) {
        topBar()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            val shape = RoundedCornerShape(Radii.card + 4.dp)
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .floating(shape, 8.dp)
                    .clip(shape)
                    .background(colors.accent)
                    // An errand arriving or finishing changes the card's height: the page glides, not jumps.
                    .animateContentSize(tween(PatulodMotion.LONG, easing = PatulodMotion.Standard))
                    .padding(20.dp),
                content = card,
            )
            sheet()
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/**
 * The controls floating over the top of a map: a round button either side
 * and a status pill between them. Pads itself below the status bar.
 */
@Composable
fun MapTopBar(
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
    center: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        start()
        Box(Modifier.weight(1f)) { center() }
        end()
    }
}

/**
 * The tracking layout from the reference: the map fills the screen, under the
 * status bar too; [overlay] floats over its top (usually a [MapTopBar]); a
 * white sheet with a grab bar covers its bottom. The sheet's body scrolls when
 * tall; [footer] stays pinned beneath it, so the one action that moves things
 * on is always in reach.
 *
 * [map] draws what fills the space: `RouteMap` in the apps, or [RoutePreview].
 * It gets its modifier and how much of it the overlay and the sheet cover, so
 * it can keep the route in view.
 */
@Composable
fun MapSheetScaffold(
    overlay: @Composable () -> Unit,
    map: @Composable (modifier: Modifier, obscuredTop: Dp, obscuredBottom: Dp) -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    /** The most of the screen the sheet may take before its body scrolls. */
    sheetMaxFraction: Float = 0.64f,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    val colors = PatulodTheme.colors
    val density = LocalDensity.current
    var sheetHeight by remember { mutableStateOf(0.dp) }
    val statusBar = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    StatusBarIcons()

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(colors.page),
    ) {
        // The map fills the screen, so its corners show behind the sheet's rounded ones. It is told the
        // sheet's whole height: the Mapbox logo and attribution sit just above that and must stay in view.
        map(Modifier.fillMaxSize(), statusBar + 64.dp, sheetHeight)

        Box(Modifier.align(Alignment.TopCenter)) { overlay() }

        ContentSheet(
            handle = true,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .heightIn(max = maxHeight * sheetMaxFraction)
                .onSizeChanged { sheetHeight = with(density) { it.height.toDp() } },
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                sheet()
                if (footer == null) Spacer(Modifier.navigationBarsPadding().padding(bottom = 12.dp))
            }
            if (footer != null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(top = 12.dp, bottom = 12.dp),
                    content = footer,
                )
            }
        }
    }
}
