package com.patulod.core.motorcycle3d

import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.patulod.core.designsystem.ArtImage
import com.patulod.core.designsystem.PatulodArt
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.Radii
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** The drawn scooter's proportions (PatulodArt.Scooter is 260 × 160), kept so layouts don't move. */
private const val ART_ASPECT = 260f / 160f

/** The still pose: nearly side on, nose to the right, like the drawn scooter it stands in for. */
private val STILL = Pose(yaw = 66f, pitch = 7f)

/** The turnable view's resting pose: front three-quarter, bars turned toward the camera. */
private val HERO = Pose(yaw = 38f, pitch = 11f, steer = -14f)

private val Settle = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/**
 * Which of Komyuter's 3D models a rider's "make and model" and model year
 * are, or null when there isn't one yet (`assets/motorcycles/catalog.json`).
 */
@Composable
fun rememberMotorcycleModel(makeAndModel: String?, year: Int?): MotorcycleModel? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current
    return remember(makeAndModel, year) { MotorcycleCatalog.find(context, makeAndModel, year) }
}

/**
 * The rider's motorcycle as a still picture, in its colour: the 3D model when
 * Komyuter has one of that bike, the drawn scooter otherwise. A drop-in for
 * `ArtImage(PatulodArt.Scooter)`, with the same proportions.
 */
@Composable
fun MotorcycleArt(
    makeAndModel: String?,
    year: Int?,
    color: String?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val model = rememberMotorcycleModel(makeAndModel, year)
    val ready = rememberStudio()
    if (model == null || ready == false) {
        ArtImage(PatulodArt.Scooter, modifier, contentDescription)
        return
    }
    val paint = remember(color) { MotorcyclePaint.parse(color) }
    Box(
        modifier
            .aspectRatio(ART_ASPECT)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
    ) {
        if (ready == true) {
            MotorcycleSurface(model, paint, { STILL }, showcase = false, Modifier.fillMaxSize())
        }
    }
}

/**
 * The rider's motorcycle, big and turnable: drag sideways to walk round it,
 * pinch to look closer, double-tap to put it back. Painted from what the rider
 * typed as its colour. Vertical drags still scroll the page around it.
 */
@Composable
fun MotorcycleShowcase(
    model: MotorcycleModel,
    color: String?,
    modifier: Modifier = Modifier,
) {
    val paint = remember(color) { MotorcyclePaint.parse(color) }
    val ready = rememberStudio()
    val yaw = remember { Animatable(HERO.yaw + 55f) }
    val pitch = remember { Animatable(HERO.pitch) }
    val zoom = remember { Animatable(1f) }
    val steer = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // It turns to face you once, then waits for a finger.
    LaunchedEffect(ready) {
        if (ready != true) return@LaunchedEffect
        launch { yaw.animateTo(HERO.yaw, tween(1200, easing = Settle)) }
        launch {
            delay(350)
            steer.animateTo(HERO.steer, tween(800, easing = Settle))
        }
    }

    fun reset() {
        scope.launch { yaw.animateTo(HERO.yaw, tween(600, easing = Settle)) }
        scope.launch { pitch.animateTo(HERO.pitch, tween(600, easing = Settle)) }
        scope.launch { zoom.animateTo(1f, tween(600, easing = Settle)) }
    }

    Box(
        modifier
            .semantics { contentDescription = "${model.name} in 3D. Drag sideways to turn it, double-tap to reset." }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { reset() }) }
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    // A drag across the whole view turns the bike a bit over half way round.
                    val degreesPerPx = 200f / size.width.coerceAtLeast(1)
                    awaitFirstDown(requireUnconsumed = false)
                    scope.launch { yaw.stop() }
                    val velocity = VelocityTracker()
                    var mine: Boolean? = null // null until it's clear whether this is a turn or a scroll
                    var travelled = Offset.Zero
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            mine = true
                            val factor = event.calculateZoom()
                            scope.launch { zoom.snapTo((zoom.value * factor).coerceIn(0.8f, 2.6f)) }
                            event.changes.forEach { it.consume() }
                        } else if (pressed.size == 1) {
                            val change = pressed.first()
                            val delta = change.positionChange()
                            if (mine == null) {
                                travelled += delta
                                if (abs(travelled.x) > slop && abs(travelled.x) > abs(travelled.y)) {
                                    mine = true
                                } else if (abs(travelled.y) > slop) {
                                    mine = false
                                }
                            }
                            if (mine == true) {
                                velocity.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    // The bike follows the finger: the camera walks the other way.
                                    yaw.snapTo(yaw.value + delta.x * degreesPerPx)
                                    pitch.snapTo((pitch.value + delta.y * degreesPerPx * 0.5f).coerceIn(2f, 38f))
                                }
                                change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                    if (mine == true) {
                        val fling = velocity.calculateVelocity().x * degreesPerPx
                        scope.launch { yaw.animateDecay(fling, exponentialDecay(frictionMultiplier = 2.2f)) }
                    }
                }
            },
    ) {
        if (ready == true) {
            MotorcycleSurface(
                model = model,
                paint = paint,
                pose = { Pose(yaw.value, pitch.value, zoom.value, steer.value) },
                showcase = true,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (ready == false) {
            ArtImage(PatulodArt.Scooter, Modifier.align(Alignment.Center).fillMaxWidth(0.7f))
        }
    }
}

/**
 * [MotorcycleShowcaseCard] for a screen's optional slot: null when Komyuter
 * has no 3D model of [makeAndModel], so the screen leaves no gap for it.
 */
@Composable
fun rememberMotorcycleShowcase(makeAndModel: String?, year: Int?, color: String?): (@Composable () -> Unit)? {
    val model = rememberMotorcycleModel(makeAndModel, year) ?: return null
    return remember(model, color) { { MotorcycleShowcaseCard(model, color) } }
}

/**
 * The turnable bike on a soft grey stage, with how to move it underneath: for
 * a rider's profile and the rider's own motorcycle settings.
 */
@Composable
fun MotorcycleShowcaseCard(
    model: MotorcycleModel,
    color: String?,
    modifier: Modifier = Modifier,
) {
    val colors = PatulodTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radii.card))
            .background(colors.mist),
    ) {
        MotorcycleShowcase(
            model = model,
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.55f),
        )
        Text(
            text = "Drag to turn · pinch to zoom",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        )
    }
}

/**
 * One-tap colours for the rider's motorcycle form. Picking one fills the colour
 * field with its name; the 3D model reads the same words back.
 */
@Composable
fun PaintSwatches(
    selected: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = PatulodTheme.colors
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        items(MotorcyclePaint.Swatches) { name ->
            val chosen = name.equals(selected.trim(), ignoreCase = true)
            val paint = remember(name) { MotorcyclePaint.parse(name) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radii.chip + 4.dp))
                    .border(if (chosen) 2.dp else 1.dp, if (chosen) colors.ink else colors.line, RoundedCornerShape(Radii.chip + 4.dp))
                    .selectable(selected = chosen, enabled = enabled, role = Role.RadioButton, onClick = { onPick(name) })
                    .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF000000.toInt() or (paint?.primary ?: 0)))
                        .border(1.dp, colors.line, CircleShape),
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.ink,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

/**
 * Filament, started off the first frame: null while it starts, then whether
 * this device can draw 3D at all (false means draw the scooter instead).
 */
@Composable
private fun rememberStudio(): Boolean? {
    if (LocalInspectionMode.current) return false
    var ready by remember { mutableStateOf(if (Studio.started) Studio.available else null) }
    LaunchedEffect(Unit) {
        if (ready == null) {
            withContext(Dispatchers.Default) { Studio.prepare() }
            ready = Studio.start()
        }
    }
    return ready
}

@Composable
private fun MotorcycleSurface(
    model: MotorcycleModel,
    paint: MotorcyclePaint?,
    pose: () -> Pose,
    showcase: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    BoxWithConstraints(modifier) {
        // Fewer triangles where they'd be smaller than a pixel: LOD0 big, LOD2 in a list row.
        val px = with(LocalDensity.current) { maxOf(maxWidth, maxHeight).toPx() }
        val lod = when {
            px >= 700f -> 0
            px >= 300f -> 1
            else -> 2
        }.coerceAtMost(model.lods.lastIndex)
        val path = model.lods[lod]
        val files by produceState<Pair<ByteArray, ByteArray>?>(null, path) {
            value = withContext(Dispatchers.IO) {
                runCatching { Studio.glb(context, path) to Studio.glb(context, model.shadow) }.getOrNull()
            }
        }
        val loaded = files
        if (loaded != null) {
            // Early returns inside key() trip the Compose compiler (a NON_LOCAL_RETURN class D8
            // rejects), so this stays an if/else.
            key(path) {
                val renderer = remember {
                    runCatching {
                        MotorcycleRenderer(TextureView(context).apply { alpha = 0f }, model, loaded.first, loaded.second, showcase)
                    }.getOrNull()
                }
                if (renderer == null) {
                    ArtImage(PatulodArt.Scooter, Modifier.fillMaxSize())
                } else {
                    MotorcycleTexture(renderer, paint, pose)
                }
            }
        }
    }
}

@Composable
private fun MotorcycleTexture(renderer: MotorcycleRenderer, paint: MotorcyclePaint?, pose: () -> Pose) {
    val currentPaint by rememberUpdatedState(paint)
    DisposableEffect(renderer) {
        renderer.onFirstFrame = { renderer.textureView.animate().alpha(1f).setDuration(180).start() }
        onDispose { renderer.destroy() }
    }
    LaunchedEffect(renderer) {
        launch { snapshotFlow { currentPaint }.collect { renderer.setPaint(it) } }
        snapshotFlow { pose() }.collect { renderer.setPose(it) }
    }
    AndroidView(factory = { renderer.textureView }, modifier = Modifier.fillMaxSize())
}

