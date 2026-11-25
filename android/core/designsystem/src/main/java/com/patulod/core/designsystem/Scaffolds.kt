package com.patulod.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
 * The home layout from the reference: a black frame, a lime card with rounded
 * top corners, and a white sheet that rides up over the card's bottom edge.
 * The whole thing scrolls together under a fixed top bar.
 */
@Composable
fun LimeCardScaffold(
    topBar: @Composable () -> Unit,
    card: @Composable ColumnScope.() -> Unit,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        topBar()
        Column(
            Modifier
                .fillMaxSize()
                // The sheet's own colour, so the gap its overlap leaves at the
                // bottom is invisible in both themes.
                .background(colors.surface)
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(colors.frame),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
                        .background(colors.lime)
                        .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 22.dp + Radii.sheet),
                    content = card,
                )
            }
            // Drawn a sheet-radius higher than it is laid out, so it overlaps the card.
            ContentSheet(
                modifier = Modifier.offset(y = -Radii.sheet),
                horizontalPadding = 0.dp,
            ) {
                sheet()
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

/**
 * The tracking layout: a map under the black frame, an optional floating card
 * at its top, and a white sheet over its bottom. The sheet's body scrolls when
 * tall; [footer] stays pinned beneath it, so the one action that moves the
 * errand on is always in reach.
 *
 * [map] draws what fills the space: `RouteMap` in the apps, or [RoutePreview].
 * It gets its modifier (size and rounded top corners) and how much of it the
 * floating card and the sheet cover, so it can keep the route in view.
 */
@Composable
fun MapSheetScaffold(
    topBar: @Composable () -> Unit,
    floating: (@Composable () -> Unit)?,
    map: @Composable (modifier: Modifier, obscuredTop: Dp, obscuredBottom: Dp) -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    sheet: @Composable ColumnScope.() -> Unit,
) {
    val colors = PatulodTheme.colors
    val density = LocalDensity.current
    var sheetHeight by remember { mutableStateOf(0.dp) }
    val floatingInset: Dp = if (floating != null) 96.dp else 0.dp

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.frame),
    ) {
        topBar()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            map(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(topStart = Radii.sheet - 4.dp, topEnd = Radii.sheet - 4.dp)),
                floatingInset,
                sheetHeight,
            )

            if (floating != null) {
                Box(
                    Modifier
                        .padding(horizontal = 20.dp)
                        .padding(top = 10.dp),
                ) { floating() }
            }

            ContentSheet(
                handle = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .heightIn(max = maxHeight * 0.6f)
                    .onSizeChanged { sheetHeight = with(density) { it.height.toDp() } },
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    sheet()
                    if (footer == null) Spacer(Modifier.navigationBarsPadding())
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
}
