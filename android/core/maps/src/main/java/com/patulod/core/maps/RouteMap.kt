package com.patulod.core.maps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mapbox.common.MapboxOptions
import com.mapbox.geojson.Geometry
import com.mapbox.geojson.LineString
import com.mapbox.geojson.MultiPoint
import com.mapbox.geojson.Point
import com.mapbox.maps.EdgeInsets
import com.mapbox.maps.Style
import com.mapbox.maps.extension.compose.ComposeMapInitOptions
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.extension.compose.annotation.ViewAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.CircleAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.CircleAnnotationState
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.mapbox.maps.extension.compose.style.MapStyle
import com.mapbox.maps.plugin.viewport.data.OverviewViewportStateOptions
import com.mapbox.maps.viewannotation.geometry
import com.mapbox.maps.viewannotation.viewAnnotationOptions
import com.patulod.core.designsystem.PatulodIcons
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.designsystem.RoutePreview
import com.patulod.core.model.GeoPoint
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot

/** How much clear map to leave around the route when framing it. */
private val FramePadding = 40.dp

/**
 * The tracking map: Mapbox streets with the errand's road route in black from
 * the pickup (red stop) to the drop-off (blue stop), and the rider where they
 * are known to be.
 *
 * It takes the same slots as [RoutePreview] and falls back to that drawing
 * whenever a real map can't be drawn: no Mapbox token in this build, a stop
 * nobody has placed yet (a typed destination), or a Compose preview. While
 * the route loads, or when Directions can't be reached, the two stops show
 * on their own.
 *
 * [riderAt] is how far along the route the rider is, from 0 (the pickup) to
 * 1 (the drop-off), or null to leave them off. With no live GPS yet the apps
 * pass only 0 or 1, so the rider is shown only at a stop they have confirmed.
 * [obscuredTop] and [obscuredBottom] are the parts covered by the floating
 * card and the sheet; the route is framed in what is left, and the Mapbox
 * logo and attribution sit above the sheet, where they stay visible.
 */
@Composable
fun RouteMap(
    pickup: GeoPoint?,
    dropoff: GeoPoint?,
    modifier: Modifier = Modifier,
    riderAt: Float? = null,
    obscuredTop: Dp = 0.dp,
    obscuredBottom: Dp = 0.dp,
    description: String = "Route from pickup to drop-off",
) {
    val token = stringResource(R.string.mapbox_access_token)
    if (pickup == null || dropoff == null || token.isBlank() || LocalInspectionMode.current) {
        RoutePreview(modifier, riderAt, obscuredTop, obscuredBottom, description)
    } else {
        // Set during composition, not in a SideEffect: the MapView below is created before
        // side effects run, and it reads the token when it is made. The write is idempotent.
        if (MapboxOptions.accessToken != token) MapboxOptions.accessToken = token
        val route by produceState<Route?>(initialValue = null, pickup, dropoff) {
            value = Directions.route(pickup, dropoff, token)
        }
        MapboxRouteMap(pickup, dropoff, route, modifier, riderAt, obscuredTop, obscuredBottom, description)
    }
}

@Composable
private fun MapboxRouteMap(
    pickup: GeoPoint,
    dropoff: GeoPoint,
    route: Route?,
    modifier: Modifier,
    riderAt: Float?,
    obscuredTop: Dp,
    obscuredBottom: Dp,
    description: String,
) {
    val colors = PatulodTheme.colors
    val density = LocalDensity.current
    val start = pickup.toPoint()
    val end = dropoff.toPoint()
    val line: List<Point>? = remember(route) { route?.points?.map { it.toPoint() } }

    val viewport = rememberMapViewportState {
        setCameraOptions {
            center(Point.fromLngLat((start.longitude() + end.longitude()) / 2, (start.latitude() + end.latitude()) / 2))
            zoom(13.0)
        }
    }
    // Frame the route, or both stops until it arrives, in the part of the map nothing covers.
    LaunchedEffect(route, obscuredTop, obscuredBottom) {
        val geometry: Geometry = line?.let { LineString.fromLngLats(it) } ?: MultiPoint.fromLngLats(listOf(start, end))
        val padding = with(density) {
            EdgeInsets(
                (obscuredTop + FramePadding).toPx().toDouble(),
                FramePadding.toPx().toDouble(),
                (obscuredBottom + FramePadding).toPx().toDouble(),
                FramePadding.toPx().toDouble(),
            )
        }
        viewport.transitionToOverviewState(
            OverviewViewportStateOptions.Builder()
                .geometry(geometry)
                .padding(padding)
                .maxZoom(16.0)
                .build(),
        )
    }

    val spoken = route?.let { "$description, ${String.format(Locale.US, "%.1f", it.distanceMeters / 1000)} km by road" }
        ?: description

    MapboxMap(
        modifier = modifier.semantics { contentDescription = spoken },
        // A TextureView, unlike the default SurfaceView, is clipped by the rounded corners it sits in.
        composeMapInitOptions = remember(density) { ComposeMapInitOptions(pixelRatio = density.density, textureView = true) },
        mapViewportState = viewport,
        compass = { Compass(contentPadding = PaddingValues(top = obscuredTop + 8.dp, end = 8.dp)) },
        scaleBar = {},
        logo = { Logo(contentPadding = PaddingValues(start = 8.dp, bottom = obscuredBottom + 8.dp)) },
        attribution = { Attribution(contentPadding = PaddingValues(start = 96.dp, bottom = obscuredBottom + 8.dp)) },
        style = { MapStyle(style = if (colors.isDark) Style.DARK else Style.LIGHT) },
    ) {
        if (line != null) {
            PolylineAnnotation(points = line) {
                lineColor = colors.ink
                lineWidth = 5.0
            }
        }
        CircleAnnotation(point = start) { stop(fill = colors.pickup, ring = Color.White) }
        CircleAnnotation(point = end) { stop(fill = colors.dropoff, ring = Color.White) }

        if (riderAt != null) {
            val at = remember(line, riderAt) {
                when {
                    riderAt <= 0f -> start
                    riderAt >= 1f -> end
                    else -> pointAlong(line ?: listOf(start, end), riderAt)
                }
            }
            ViewAnnotation(
                options = viewAnnotationOptions {
                    geometry(at)
                    allowOverlap(true)
                },
            ) { RiderBadge(colors.ink) }
        }
    }
}

/** A stop: a filled disc with a ring, as [RoutePreview] draws them. */
private fun CircleAnnotationState.stop(fill: Color, ring: Color) {
    circleRadius = 8.0
    circleColor = fill
    circleStrokeColor = ring
    circleStrokeWidth = 3.0
}

/** The rider: a motorcycle on a white disc ringed in black, matching [RoutePreview]. */
@Composable
private fun RiderBadge(ring: Color) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(ring)
            .padding(2.dp)
            .clip(CircleShape)
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Icon(PatulodIcons.Ride, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
    }
}

private fun GeoPoint.toPoint(): Point = Point.fromLngLat(longitude, latitude)

/** The point [fraction] of the way along [line], measured on a flat projection (close enough across a city). */
private fun pointAlong(line: List<Point>, fraction: Float): Point {
    val kx = cos(Math.toRadians(line.first().latitude()))
    val lengths = line.zipWithNext { a, b -> hypot((b.longitude() - a.longitude()) * kx, b.latitude() - a.latitude()) }
    var remaining = lengths.sum() * fraction
    lengths.forEachIndexed { i, length ->
        if (remaining <= length && length > 0.0) {
            val t = remaining / length
            val a = line[i]
            val b = line[i + 1]
            return Point.fromLngLat(
                a.longitude() + (b.longitude() - a.longitude()) * t,
                a.latitude() + (b.latitude() - a.latitude()) * t,
            )
        }
        remaining -= length
    }
    return line.last()
}
