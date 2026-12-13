package com.patulod.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * How Komyuter moves. Every animation shows what changed. A pressed control
 * gives under the finger. A new screen slides in over the old one. A new
 * arrival lifts in. A changed value rolls over. Only the slide-to-confirm hint
 * repeats; everything else plays once and stops.
 *
 * Compose's animation clock follows Android's animator duration scale, so with
 * "Remove animations" switched on, every one of these finishes at once.
 */
object PatulodMotion {
    /** A colour or a small control changing in place. */
    const val SHORT = 150

    /** Something appearing or a value changing. */
    const val MEDIUM = 250

    /** A screen or a card moving a long way. */
    const val LONG = 350

    /** Arrivals start fast and settle gently (Material's emphasized decelerate). */
    val Enter: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Departures start slowly and leave fast (emphasized accelerate). */
    val Exit: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** A change in place: a colour, a size. */
    val Standard: Easing = FastOutSlowInEasing

    /** How far a pressed button or tile gives. Round buttons give more, wide cards less. */
    const val PRESSED_SCALE = 0.96f

    /** The give and spring-back of a press. A little bounce, settling fast. */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)

    /** A pop for something new: a badge, a ticked step. It overshoots once. */
    fun <T> pop(): SpringSpec<T> = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)

    /** A colour or size changing in place. */
    fun <T> change(): TweenSpec<T> = tween(MEDIUM, easing = Standard)

    // Screens stack like cards. Opening one slides it in from the right edge
    // over the current screen, which stays still underneath. Going back slides
    // the top screen off to the right again. Both screens stay opaque and
    // overlap the whole time, so the window behind never shows. A NavHost draws
    // the new screen above the old one going forward and below it going back,
    // which is what this needs.

    /** How long a screen takes to slide in or out. */
    const val SCREEN = 300

    /** Screens move off fast and settle gently (Material 3's standard curve). */
    val ScreenEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    private fun <T> screenSpec() = tween<T>(SCREEN, easing = ScreenEasing)

    /**
     * Holds the covered screen in place, unseen, while the new one slides over
     * it. A fade to 99% can't be seen, but it keeps the screen up for as long
     * as it runs. That is longer than the slide, because the slide only starts
     * once the new screen is built (see [PushedScreen]).
     */
    val screenCovered: ExitTransition = fadeOut(tween(SCREEN * 2 + 100), targetAlpha = 0.99f)

    /**
     * Going back: the top screen slides off to the right, starting gently and
     * leaving fast. The gentle start matters. The screen beneath is rebuilt as
     * the move begins, which can hold the first ~100 ms, and NavHost's clock
     * runs on through that. A slow start means little of the move is lost.
     * The predictive back gesture scrubs this.
     */
    val screenPopExit: ExitTransition = slideOutHorizontally(tween(SCREEN, easing = Exit)) { it }

    /** Keeps a screen still and on screen while another fades up over it. */
    private val holdStill: ExitTransition = fadeOut(tween(LONG), targetAlpha = 0.99f)

    /** Whole-screen steps outside a NavHost, such as email then code: forward... */
    fun screenForward(): ContentTransform = slideInHorizontally(screenSpec()) { it } togetherWith holdStill

    /** ...and back, with the leaving step kept on top while it slides away. */
    fun screenBack(): ContentTransform = ContentTransform(EnterTransition.None, screenPopExit, targetContentZIndex = -1f)

    /** One screen replacing another with no direction, such as signing in: the new one fades up over the old. */
    fun screenFade(): ContentTransform = fadeIn(tween(LONG, easing = Standard)) togetherWith holdStill

    /**
     * Content swapping inside a card, such as "No errand in progress" turning
     * into the errand: the old content fades out, then the new content fades and
     * grows in. The card's own size animation handles the height.
     */
    fun swap(): ContentTransform = ContentTransform(
        targetContentEnter = fadeIn(tween(MEDIUM, delayMillis = 90)) +
            scaleIn(tween(MEDIUM, delayMillis = 90, easing = Enter), initialScale = 0.94f),
        initialContentExit = fadeOut(tween(90)),
        sizeTransform = null,
    )
}

/**
 * Shrinks the element a little while [interactionSource] is pressed, then
 * springs it back. Put it first in the chain so the background and content
 * shrink together, and pass the same source to the element's `clickable`.
 */
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = PatulodMotion.PRESSED_SCALE,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = PatulodMotion.press(),
        label = "press",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * False while a screen draws its first frame, true from then on. A list uses
 * it so that items arriving later animate in. Items already there when the
 * screen opened just show.
 */
@Composable
fun rememberSettled(): Boolean {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { settled = true }
    return settled
}

/**
 * Lifts [content] in the first time it joins the screen: it fades up and the
 * space opens beneath it. If [animate] is false it just shows. Give each item
 * its own key, so a new item is a new arrival.
 */
@Composable
fun Arrival(
    animate: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = remember { MutableTransitionState(!animate).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = fadeIn(tween(PatulodMotion.MEDIUM, delayMillis = 60)) +
            expandVertically(tween(PatulodMotion.LONG, easing = PatulodMotion.Enter), expandFrom = Alignment.Top) +
            slideInVertically(tween(PatulodMotion.LONG, easing = PatulodMotion.Enter)) { it / 3 },
        exit = ExitTransition.None,
    ) {
        content()
    }
}

/**
 * A screen that slides in from the right edge the first time it opens.
 *
 * NavHost's own enter animation counts time from the tap. A newly opened
 * screen keeps the main thread busy for a moment while it is built (around
 * 200 ms in a debug build on the emulator). So that clock skips the first
 * half of the slide, and the screen jumps in partway. This slide runs on its
 * own clock, which starts at the first frame drawn after the screen is
 * built, so the whole slide always shows. Coming back to the screen later
 * shows it in place; the saved flag survives navigation and rotation.
 */
@Composable
fun PushedScreen(content: @Composable () -> Unit) {
    var entered by rememberSaveable { mutableStateOf(false) }
    val offset = remember { Animatable(if (entered) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!entered) {
            entered = true
            offset.animateTo(0f, tween(PatulodMotion.SCREEN, easing = PatulodMotion.ScreenEasing))
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = offset.value * size.width },
    ) {
        content()
    }
}
