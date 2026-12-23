package com.patulod.core.maps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mapbox.common.MapboxOptions
import com.mapbox.geojson.Point
import com.mapbox.maps.Style
import com.mapbox.maps.extension.compose.ComposeMapInitOptions
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.mapbox.maps.extension.compose.style.MapStyle
import com.patulod.core.designsystem.CircleIconButton
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.PrimaryButton
import com.patulod.core.model.Boundary
import com.patulod.core.model.GeoPoint

/** Close enough to tell one gate from the next, and far enough to find the street. */
private const val AT_A_PIN = 16.5
private const val TO_LOOK_AROUND = 12.5

/**
 * Choosing a spot by moving the map under a fixed pin, for the many homes no
 * search knows. Opens on [pin], or on [center] when there is none yet. The
 * areas Komyuter serves are outlined. Needs a Mapbox token, like [PlaceSearch].
 */
@Composable
fun PinPicker(
    title: String,
    pin: GeoPoint?,
    center: GeoPoint,
    areas: List<Boundary>,
    onPick: (GeoPoint) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = PatulodTheme.colors
    val density = LocalDensity.current
    val token = stringResource(R.string.mapbox_access_token)
    // Set during composition, as RouteMap does: the MapView reads it when it is made.
    if (MapboxOptions.accessToken != token) MapboxOptions.accessToken = token

    val from = pin ?: center
    val viewport = rememberMapViewportState {
        setCameraOptions {
            center(Point.fromLngLat(from.longitude, from.latitude))
            zoom(if (pin != null) AT_A_PIN else TO_LOOK_AROUND)
        }
    }
    val outlines = remember(areas) {
        areas.flatMap { it.polygons }.mapNotNull { rings -> rings.firstOrNull()?.map { Point.fromLngLat(it.longitude, it.latitude) } }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(colors.surface)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(PatulodIcons.Close, "Close", onDismiss)
                Column(Modifier.padding(start = 10.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
                    Text("Move the map until the pin is on the spot.", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                MapboxMap(
                    modifier = Modifier.fillMaxSize(),
                    composeMapInitOptions = remember(density) { ComposeMapInitOptions(pixelRatio = density.density, textureView = true) },
                    mapViewportState = viewport,
                    scaleBar = {},
                    style = { MapStyle(style = if (colors.isDark) Style.DARK else Style.STANDARD) },
                ) {
                    outlines.forEach { outline ->
                        PolylineAnnotation(points = outline) {
                            lineColor = colors.inkSecondary
                            lineWidth = 2.0
                        }
                    }
                }
                // Its tip, not its middle, marks the spot.
                Icon(PatulodIcons.Pin, contentDescription = null, tint = colors.danger, modifier = Modifier.size(44.dp).offset(y = (-19).dp))
            }
            PrimaryButton(
                text = "Use this spot",
                onClick = {
                    val spot = viewport.cameraState?.center
                    onPick(if (spot == null) from else GeoPoint(spot.latitude(), spot.longitude()))
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}
