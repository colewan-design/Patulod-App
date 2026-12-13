package com.patulod.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The kit every screen is built from. Nothing in this file knows about
 * errands; errand-aware pieces live in the `errand` package beside it.
 */

/**
 * The black bar a screen opens with: a round button either side and a centred
 * title or logo. It paints under the status bar itself.
 */
@Composable
fun FrameTopBar(
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
    center: @Composable () -> Unit,
) {
    StatusBarIcons(darkIcons = false)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PatulodTheme.colors.frame)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.CenterStart) { start() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { center() }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.CenterEnd) { end() }
    }
}

/** A centred title for [FrameTopBar]. */
@Composable
fun FrameTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = PatulodTheme.colors.onFrame,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() },
    )
}

enum class CircleButtonStyle {
    /** A thin ring on the black frame: menu, back, search. */
    OnFrame,

    /** A white disc: the arrow on the lime card, call on a highlight block. */
    Paper,

    /** A lime disc: the expand button on the estimate card. */
    Lime,
}

/**
 * A round icon button, 44 dp, inside a 48 dp touch target. [badge] puts a
 * small dot on its shoulder: something new behind it, such as unread messages.
 * Say so in [description] too, for people who can't see the dot.
 */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: CircleButtonStyle = CircleButtonStyle.OnFrame,
    size: Dp = 44.dp,
    badge: Boolean = false,
) {
    val colors = PatulodTheme.colors
    val (container, content, border) = when (style) {
        CircleButtonStyle.OnFrame -> Triple(Color.Transparent, colors.onFrame, colors.frameOutline)
        CircleButtonStyle.Paper -> Triple(White, Black, Color.Transparent)
        CircleButtonStyle.Lime -> Triple(colors.lime, colors.onLime, Color.Transparent)
    }
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(container)
                .border(1.dp, border, CircleShape)
                .clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = description, tint = content, modifier = Modifier.size(size * 0.48f))
        }
        if (badge) BadgeDot(Modifier.align(Alignment.TopEnd))
    }
}

/** The "something new" dot: lime, ringed in black so it reads on the frame, on lime and on white. */
@Composable
fun BadgeDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(PatulodTheme.colors.lime)
            .border(2.dp, Black, CircleShape),
    )
}

/**
 * The Komyuter mark: a crowned rider on a scooter, in one colour. It is sized by
 * [height] and the width follows the drawing. Give it a [contentDescription]
 * only where it stands alone; beside the wordmark it is decoration.
 */
@Composable
fun PatulodMark(
    modifier: Modifier = Modifier,
    height: Dp = 32.dp,
    tint: Color = PatulodTheme.colors.ink,
    contentDescription: String? = null,
) {
    val painter = painterResource(R.drawable.patulod_mark)
    Icon(
        painter = painter,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .height(height)
            .aspectRatio(painter.intrinsicSize.width / painter.intrinsicSize.height),
    )
}

/**
 * The lockup for the frame: the mark in lime, then the wordmark in black type on
 * a lime tag. An optional [suffix] sits beside it.
 */
@Composable
fun LogoPill(modifier: Modifier = Modifier, suffix: String? = null) {
    val colors = PatulodTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PatulodMark(height = 28.dp, tint = colors.lime)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Komyuter",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onLime,
            modifier = Modifier
                .clip(RoundedCornerShape(Radii.chip))
                .background(colors.lime)
                .padding(horizontal = 8.dp, vertical = 1.dp),
        )
        if (suffix != null) {
            Text(
                text = suffix,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onFrame,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/** A person as an initial in a lime disc, ringed in white so it reads on the frame. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = PatulodTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.lime)
            .border(2.dp, White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).uppercase().ifBlank { "P" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onLime,
        )
    }
}

/** The one button a screen wants pressed: black (lime in dark theme), full width, 60 dp. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Override only where the ground is fixed, e.g. black on the always-lime onboarding. */
    containerColor: Color = PatulodTheme.colors.action,
    contentColor: Color = PatulodTheme.colors.onAction,
) {
    val colors = PatulodTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
        shape = RoundedCornerShape(Radii.tile),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = colors.mist,
            disabledContentColor = colors.inkTertiary,
        ),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** A compact action inside a card: "Make offer". Same colours as [PrimaryButton], a third the size. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = PatulodTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (enabled) colors.onAction else colors.inkTertiary,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) colors.action else colors.mist)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    )
}

/** What a chip is saying. One colour per meaning across both apps. */
enum class ChipTone {
    /** In progress: lime. */
    Active,

    /** Finished: black with lime type. */
    Done,

    /** Waiting, cancelled, expired, self-reported: grey. */
    Neutral,

    /** Reported or failed: red. */
    Alert,
}

@Composable
fun StatusChip(text: String, tone: ChipTone, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    val chip = when (tone) {
        ChipTone.Active -> ChipColors(colors.lime, colors.onLime)
        ChipTone.Done -> ChipColors(if (colors.isDark) colors.mist else Black, colors.lime)
        ChipTone.Neutral -> ChipColors(colors.mist, colors.inkSecondary)
        ChipTone.Alert -> ChipColors(colors.dangerSoft, colors.danger)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = chip.content,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(Radii.chip))
            .background(chip.container)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** A square-ish shortcut on mist: an icon over a word. Used three to a row. [badge] dots the icon. */
@Composable
fun ActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Boolean = false,
) {
    val colors = PatulodTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radii.tile))
            .background(colors.mist)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 18.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(34.dp))
            if (badge) BadgeDot(Modifier.align(Alignment.TopEnd))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Active errands ............ View all" */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = PatulodTheme.colors.ink,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (action != null) {
            Text(
                text = action,
                style = MaterialTheme.typography.bodyLarge,
                color = PatulodTheme.colors.inkSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radii.chip))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }
}

/** A label on the left and its value on the right: "Address ... 12 Kayang St". */
@Composable
fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    emphasize: Boolean = false,
) {
    val colors = PatulodTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.inkSecondary,
            modifier = Modifier.width(112.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Medium,
            color = colors.ink,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The lime block on a tracking sheet: a label over a large value, with an optional round action. */
@Composable
fun HighlightBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = PatulodTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.tile))
            .background(colors.lime)
            .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onLimeMuted)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onLime,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) trailing()
    }
}

/** A card on mist: list items, tiles that carry more than a word. */
@Composable
fun MistCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radii.tile))
            .background(PatulodTheme.colors.mist)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp),
        content = content,
    )
}

/** A white card with a hairline border, for things that sit beside mist cards. */
@Composable
fun OutlinedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(Radii.tile),
        color = PatulodTheme.colors.surface,
        border = BorderStroke(1.dp, PatulodTheme.colors.line),
    ) {
        Column(
            modifier = Modifier
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(14.dp),
            content = content,
        )
    }
}

/**
 * The white sheet that rides up over a lime card or a map, rounded at the top
 * only. [handle] draws the small grab bar the tracking sheet shows.
 */
@Composable
fun ContentSheet(
    modifier: Modifier = Modifier,
    handle: Boolean = false,
    /** Zero when a child scrolls sideways to the screen edge and pads itself. */
    horizontalPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = PatulodTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet))
            .background(colors.surface)
            .padding(horizontal = horizontalPadding),
    ) {
        if (handle) {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .align(Alignment.CenterHorizontally)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.line),
            )
        }
        content()
    }
}

/**
 * The black card that floats over a map: "Estimated arrival · 25 min · from
 * Jun's offer", with a round lime action.
 */
@Composable
fun EstimateCard(
    label: String,
    value: String,
    detail: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = PatulodTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.tile))
            .background(Black)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onFrameMuted)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = PatulodTextStyles.estimate,
                    color = colors.lime,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onFrame,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp, bottom = 5.dp),
                    )
                }
            }
        }
        if (trailing != null) trailing()
    }
}

/** The quiet way to say something is wrong ("Report or block Jun"), under what it is about. */
@Composable
fun ProblemLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = PatulodTheme.colors.inkSecondary,
        textDecoration = TextDecoration.Underline,
        modifier = modifier
            .clip(RoundedCornerShape(Radii.chip))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

/** A small round icon on a white disc: the category marker on mist cards. */
@Composable
fun IconDisc(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    container: Color = PatulodTheme.colors.surface,
    tint: Color = PatulodTheme.colors.ink,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}
