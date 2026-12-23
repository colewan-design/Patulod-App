package com.patulod.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/*
 * The kit every screen is built from. Nothing in this file knows about
 * errands; errand-aware pieces live in the `errand` package beside it.
 */

/**
 * The soft shadow the reference puts under anything that floats: cards over
 * the map, the sheet, the round buttons on a map. Drawn before the clip.
 */
fun Modifier.floating(shape: Shape, elevation: Dp = 10.dp): Modifier =
    shadow(elevation = elevation, shape = shape, ambientColor = Color(0x14000000), spotColor = Color(0x22000000))

/**
 * The bar a plain screen opens with: a round button either side and a centred
 * title or logo, on the white page. It pads itself below the status bar.
 */
@Composable
fun FrameTopBar(
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
    center: @Composable () -> Unit,
) {
    StatusBarIcons()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PatulodTheme.colors.frame)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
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
    /** A grey disc on the page: back, close, notifications. */
    OnFrame,

    /** A white disc with a soft shadow, floating on a map or a photo. */
    Paper,

    /** A black disc (white in dark theme): the one round action that matters, such as send. */
    Ink,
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
    val (container, content) = when (style) {
        CircleButtonStyle.OnFrame -> colors.mist to colors.ink
        CircleButtonStyle.Paper -> colors.surface to colors.ink
        CircleButtonStyle.Ink -> colors.accent to colors.onAccent
    }
    val interaction = remember { MutableInteractionSource() }
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .pressScale(interaction, pressedScale = 0.88f)
                .size(size)
                .then(if (style == CircleButtonStyle.Paper) Modifier.floating(CircleShape, 6.dp) else Modifier)
                .clip(CircleShape)
                .background(container)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClickLabel = description,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = description, tint = content, modifier = Modifier.size(size * 0.46f))
        }
        BadgeDot(visible = badge, modifier = Modifier.align(Alignment.TopEnd))
    }
}

/**
 * The "something new" dot that pops in when [visible] turns true and shrinks
 * away when it turns false. Shown from the start, it just sits there.
 */
@Composable
fun BadgeDot(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(PatulodMotion.pop()) + fadeIn(tween(PatulodMotion.SHORT)),
        exit = scaleOut(tween(PatulodMotion.SHORT)) + fadeOut(tween(PatulodMotion.SHORT)),
    ) {
        BadgeDot()
    }
}

/** The "something new" dot: red, ringed in the page colour so it reads on grey, white and black. */
@Composable
fun BadgeDot(modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    Box(
        modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(colors.pickup)
            .border(2.dp, colors.surface, CircleShape),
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
 * The lockup: the mark on a tile, then the wordmark, matching the app's
 * launcher icon. The customer app's is a black mark on white; the rider app
 * passes [inverted] for the reverse, white on black. A hairline keeps the
 * tile's edge where it is the page's own colour. An optional [suffix] sits
 * beside it.
 */
@Composable
fun LogoPill(modifier: Modifier = Modifier, suffix: String? = null, inverted: Boolean = false) {
    val colors = PatulodTheme.colors
    val tile = RoundedCornerShape(10.dp)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(32.dp)
                .clip(tile)
                .background(if (inverted) Black else White)
                .border(1.dp, colors.line, tile),
            contentAlignment = Alignment.Center,
        ) {
            PatulodMark(height = 20.dp, tint = if (inverted) White else Black)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Komyuter",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
        )
        if (suffix != null) {
            Text(
                text = suffix,
                style = MaterialTheme.typography.titleLarge,
                color = colors.inkSecondary,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

/** A person as an initial on a grey disc, for anyone without a photo. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = PatulodTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.mist),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.trim().take(1).uppercase().ifBlank { "K" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.ink,
        )
    }
}

/** The one button a screen wants pressed: black (near-white in dark theme), full width, 56 dp. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Override only where the ground is fixed, such as white on the black ride hero. */
    containerColor: Color = PatulodTheme.colors.action,
    contentColor: Color = PatulodTheme.colors.onAction,
) {
    val colors = PatulodTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.97f)
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(Radii.tile),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = colors.mist,
            disabledContentColor = colors.inkTertiary,
        ),
    ) {
        // "Email me a code" to "Sending…": the label crossfades rather than jumps.
        AnimatedContent(
            targetState = text,
            transitionSpec = { fadeIn(tween(PatulodMotion.SHORT)) togetherWith fadeOut(tween(PatulodMotion.SHORT)) },
            label = "button label",
        ) { label ->
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The quieter button beside or under the primary one: "Decline", "Cancel
 * search", "Share". Grey, the same size. [icon] leads the label.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = PatulodTheme.colors.ink,
) {
    val colors = PatulodTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.97f)
            .height(56.dp)
            .clip(RoundedCornerShape(Radii.tile))
            .background(colors.mist)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (enabled) contentColor else colors.inkTertiary
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    val interaction = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (enabled) colors.action else colors.mist, PatulodMotion.change(), label = "pill")
    val content by animateColorAsState(if (enabled) colors.onAction else colors.inkTertiary, PatulodMotion.change(), label = "pill text")
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = content,
        modifier = modifier
            .pressScale(interaction)
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
    )
}

/** What a chip is saying. One look per meaning across both apps. */
enum class ChipTone {
    /** In progress, or the best of several: black. */
    Active,

    /** Finished: grey with dark type. */
    Done,

    /** Waiting, cancelled, expired: an outline. */
    Neutral,

    /** Reported or failed: red. */
    Alert,
}

@Composable
fun StatusChip(text: String, tone: ChipTone, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    val chip = when (tone) {
        ChipTone.Active -> ChipColors(colors.accent, colors.onAccent)
        ChipTone.Done -> ChipColors(colors.mist, colors.ink)
        ChipTone.Neutral -> ChipColors(colors.surface, colors.inkSecondary)
        ChipTone.Alert -> ChipColors(colors.dangerSoft, colors.danger)
    }
    // "Offer sent" turning "Accepted": the chip changes colour over a moment, not in a blink.
    val container by animateColorAsState(chip.container, PatulodMotion.change(), label = "chip")
    val content by animateColorAsState(chip.content, PatulodMotion.change(), label = "chip text")
    val shape = RoundedCornerShape(Radii.chip)
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = content,
        maxLines = 1,
        modifier = modifier
            .clip(shape)
            .background(container)
            .then(if (tone == ChipTone.Neutral) Modifier.border(1.dp, colors.line, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** A square-ish shortcut on grey: an icon over a word. Used three or four to a row. [badge] dots the icon. */
@Composable
fun ActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Boolean = false,
) {
    val colors = PatulodTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(Radii.tile))
            .background(colors.mist)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(vertical = 16.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(28.dp))
            BadgeDot(visible = badge, modifier = Modifier.align(Alignment.TopEnd))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The reference's suggestion tile: an illustration on a grey tile, its name
 * underneath. Used in a sideways row on the home screen.
 */
@Composable
fun ArtTile(
    art: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileHeight: Dp = 76.dp,
) {
    val colors = PatulodTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(RoundedCornerShape(Radii.tile))
            .clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(tileHeight)
                .clip(RoundedCornerShape(Radii.tile))
                .background(colors.mist)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            ArtImage(art, Modifier.fillMaxHeight())
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        )
    }
}

/** One of [PatulodArt]'s drawings, scaled to fit and never tinted. */
@Composable
fun ArtImage(art: ImageVector, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val painter = rememberVectorPainter(art)
    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.aspectRatio(painter.intrinsicSize.width / painter.intrinsicSize.height),
    )
}

/** "Suggestions ............ View all" */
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
            style = MaterialTheme.typography.titleLarge,
            color = PatulodTheme.colors.ink,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (action != null) {
            Text(
                text = action,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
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
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = colors.ink,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * A grey block on a sheet: a label over a value, with an optional round
 * action, such as "Your trip PIN" in the reference.
 */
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
            .background(colors.mist)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
            RollingText(value) { shown ->
                Text(
                    text = shown,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) trailing()
    }
}

/** A card on grey: list items, tiles that carry more than a word. */
@Composable
fun MistCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.pressScale(interaction, pressedScale = 0.98f) else Modifier)
            .clip(RoundedCornerShape(Radii.tile))
            .background(PatulodTheme.colors.mist)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(16.dp),
        content = content,
    )
}

/**
 * The reference's card: white, a hairline border and the faintest shadow.
 * The rider card, the stops, the fare. [padding] is inside the border.
 */
@Composable
fun OutlinedCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(Radii.card)
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.pressScale(interaction, pressedScale = 0.98f) else Modifier)
            .floating(shape, 2.dp),
        shape = shape,
        color = PatulodTheme.colors.surface,
        border = BorderStroke(1.dp, PatulodTheme.colors.line),
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (onClick != null) {
                        Modifier.clickable(interactionSource = interaction, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .padding(padding),
            content = content,
        )
    }
}

/**
 * The white sheet that rides over a map or a hero, rounded at the top only,
 * with a soft shadow. [handle] draws the small grab bar.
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
    val shape = RoundedCornerShape(topStart = Radii.sheet, topEnd = Radii.sheet)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .floating(shape, 16.dp)
            .clip(shape)
            .background(colors.surface)
            .padding(horizontal = horizontalPadding),
    ) {
        if (handle) {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.line),
            )
        }
        content()
    }
}

/**
 * The black card for one big number with its label: "Estimated arrival ·
 * 25 min". Kept for screens that float a figure; tracking sheets use
 * [EtaBadge] and [MapStatusPill].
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
            .background(colors.accent)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onAccentMuted)
            Row(verticalAlignment = Alignment.Bottom) {
                RollingText(value, Modifier.weight(1f, fill = false)) { shown ->
                    Text(
                        text = shown,
                        style = PatulodTextStyles.estimate,
                        color = colors.onAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (detail != null) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onAccentMuted,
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

/**
 * The black badge beside a sheet's headline: "2" over "min", or "9:25 PM"
 * over "Arrival". The value rolls over when it changes.
 */
@Composable
fun EtaBadge(value: String, caption: String, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 64.dp)
            .clip(RoundedCornerShape(Radii.tile))
            .background(colors.accent)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        RollingText(value) { shown ->
            Text(shown, style = PatulodTextStyles.estimate, color = colors.onAccent, maxLines = 1)
        }
        Text(caption, style = MaterialTheme.typography.bodySmall, color = colors.onAccentMuted, maxLines = 1)
    }
}

/**
 * The white pill floating at the top of a map: a dot, what is happening, and
 * an optional figure at the end. "● Rider on the way ........ 5 min"
 */
@Composable
fun MapStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    dot: Color = PatulodTheme.colors.ink,
) {
    val colors = PatulodTheme.colors
    val shape = RoundedCornerShape(Radii.tile)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .floating(shape, 8.dp)
            .clip(shape)
            .background(colors.surface)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dot),
        )
        RollingText(text, Modifier.padding(start = 10.dp).weight(1f)) { shown ->
            Text(shown, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.ink,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

/**
 * A plate number as it looks on the bike: a rounded outline, a small line of
 * capitals over the number. What a passenger checks before getting on.
 */
@Composable
fun PlateBadge(plate: String, modifier: Modifier = Modifier, region: String = "PILIPINAS", compact: Boolean = false) {
    val colors = PatulodTheme.colors
    val shape = RoundedCornerShape(if (compact) 8.dp else 10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(if (compact) 1.5.dp else 2.dp, colors.ink, shape)
            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 2.dp else 4.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Plate $plate" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(region, style = PatulodTextStyles.overline, color = colors.inkSecondary)
        Text(
            text = plate,
            // Compact: small enough to sit inside an offer card beside the bike's name.
            style = if (compact) PatulodTextStyles.plate.copy(fontSize = 16.sp, lineHeight = 20.sp) else PatulodTextStyles.plate,
            color = colors.ink,
            maxLines = 1,
        )
    }
}

/** The blue tick after a verified rider's name. */
@Composable
fun VerifiedTick(modifier: Modifier = Modifier, size: Dp = 16.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(PatulodTheme.colors.dropoff),
        contentAlignment = Alignment.Center,
    ) {
        Icon(PatulodIcons.Check, contentDescription = "Verified", tint = White, modifier = Modifier.size(size * 0.7f))
    }
}

/**
 * A person on a card: their photo, name (with the verified tick), one line
 * under it, and round actions at the end, such as call and message.
 */
@Composable
fun PersonRow(
    name: String,
    detail: String?,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    verified: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = PatulodTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        avatar()
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (verified) VerifiedTick(Modifier.padding(start = 6.dp))
            }
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** One stop on a route: what it is called, one line under it, and its colour. */
data class RouteStop(
    val title: String,
    val detail: String?,
    val color: Color,
    /** A stop already passed: drawn grey. */
    val passed: Boolean = false,
)

/**
 * The stops of a route, top to bottom, joined by a thin line: the red pickup
 * and the blue drop-off. Stops already passed turn grey.
 */
@Composable
fun RouteStops(stops: List<RouteStop>, modifier: Modifier = Modifier) {
    val colors = PatulodTheme.colors
    Column(modifier.fillMaxWidth()) {
        stops.forEachIndexed { index, stop ->
            Row(Modifier.height(IntrinsicSize.Min)) {
                Column(
                    Modifier
                        .width(20.dp)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (stop.passed) colors.inkTertiary else stop.color),
                    )
                    if (index < stops.lastIndex) {
                        Box(
                            Modifier
                                .padding(vertical = 4.dp)
                                .width(1.5.dp)
                                .weight(1f)
                                .background(colors.line),
                        )
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 10.dp, bottom = if (index < stops.lastIndex) 14.dp else 0.dp),
                ) {
                    Text(
                        text = stop.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (stop.passed) colors.inkSecondary else colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (stop.detail != null) {
                        Text(stop.detail, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * A row in a list: an icon on a grey disc, a title, a line under it, and a
 * hairline beneath the words. The reference's saved places.
 */
@Composable
fun ListRow(
    icon: ImageVector,
    title: String,
    detail: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    divider: Boolean = true,
    plainIcon: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = PatulodTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (plainIcon) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(22.dp))
            }
        } else {
            IconDisc(icon, size = 44.dp, container = colors.mist)
        }
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Row(Modifier.heightIn(min = 68.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (detail != null) {
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (trailing != null) trailing()
            }
            if (divider) HorizontalDivider(color = colors.line)
        }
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

/** A small round icon on a disc: the category marker on cards, the icon in a list row. */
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
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/**
 * Shows [value] through [content] and rolls it over when it changes: the old
 * value slides up and out as the new one comes up from below, like a counter.
 * For a figure that updates in place, such as an arrival time or the next stop.
 */
@Composable
fun RollingText(
    value: String,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = {
            val spec = tween<IntOffset>(PatulodMotion.MEDIUM, easing = PatulodMotion.Enter)
            (slideInVertically(spec) { it } + fadeIn(tween(PatulodMotion.MEDIUM))) togetherWith
                (slideOutVertically(spec) { -it } + fadeOut(tween(PatulodMotion.SHORT)))
        },
        label = "rolling text",
    ) { shown ->
        content(shown)
    }
}
