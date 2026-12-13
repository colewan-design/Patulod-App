package com.patulod.core.maps

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import com.patulod.core.model.GeoPoint
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/** A road route: the line to draw, how long it is, and how long it takes by road (Mapbox's driving estimate). */
data class Route internal constructor(
    internal val points: List<GeoPoint>,
    val distanceMeters: Double,
    val durationSeconds: Double,
) {
    /** "12.4 km" */
    val distanceLabel: String get() = String.format(Locale.US, "%.1f km", distanceMeters / 1000)

    /** "about 28 min", never less than a minute. */
    val durationLabel: String get() = "about ${(durationSeconds / 60).roundToInt().coerceAtLeast(1)} min"
}

/**
 * The road route from [from] to [to], fetched once and shared: the map draws it and
 * a screen can show its distance and time. Null until it arrives, and whenever it
 * can't be had (a stop without a pin, no Mapbox token in this build, a preview).
 */
@Composable
fun rememberRoute(from: GeoPoint?, to: GeoPoint?): Route? {
    val token = stringResource(R.string.mapbox_access_token)
    val inPreview = LocalInspectionMode.current
    val route by produceState<Route?>(initialValue = null, from, to, token) {
        value = if (from == null || to == null || token.isBlank() || inPreview) null else Directions.route(from, to, token)
    }
    return route
}

/**
 * Asks the Mapbox Directions API for the road between two points.
 *
 * Mapbox has no motorcycle profile, so this uses `driving`, which keeps to
 * roads a motorcycle can take as well. Routes are kept for the life of the
 * process, so reopening an errand or turning the phone does not ask again.
 *
 * It calls Mapbox straight from the app with the public token for now. Once
 * the Laravel API exists, routes and ETAs should come from there (stack.md:
 * route-based ETA), and this becomes a client of it.
 */
internal object Directions {
    private const val TAG = "PatulodDirections"
    private val cache = ConcurrentHashMap<Pair<GeoPoint, GeoPoint>, Route>()

    /** The route from [from] to [to], or null when Directions can't be reached or finds none. */
    suspend fun route(from: GeoPoint, to: GeoPoint, token: String): Route? {
        val key = from to to
        cache[key]?.let { return it }
        return withContext(Dispatchers.IO) { fetch(from, to, token) }?.also { cache[key] = it }
    }

    private fun fetch(from: GeoPoint, to: GeoPoint, token: String): Route? {
        val url = URL(
            "https://api.mapbox.com/directions/v5/mapbox/driving/${from.lngLat()};${to.lngLat()}" +
                "?geometries=geojson&overview=full&access_token=${URLEncoder.encode(token, "UTF-8")}",
        )
        val connection = url.openConnection() as HttpURLConnection
        // Never log the URL: it carries the token.
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                parse(connection.inputStream.bufferedReader().use { it.readText() })
            } else {
                Log.w(TAG, "Directions answered HTTP ${connection.responseCode}")
                null
            }
        } catch (e: IOException) {
            Log.w(TAG, "Directions unreachable: ${e.javaClass.simpleName}")
            null
        } catch (e: JSONException) {
            Log.w(TAG, "Directions sent an unreadable route")
            null
        } finally {
            connection.disconnect()
        }
    }

    /** The first route in a Directions response asked for with `geometries=geojson`. */
    private fun parse(json: String): Route? {
        val route = JSONObject(json).optJSONArray("routes")?.optJSONObject(0) ?: return null
        val coordinates = route.getJSONObject("geometry").getJSONArray("coordinates")
        val points = List(coordinates.length()) { i ->
            val lngLat = coordinates.getJSONArray(i)
            GeoPoint(latitude = lngLat.getDouble(1), longitude = lngLat.getDouble(0))
        }
        return if (points.size >= 2) Route(points, route.optDouble("distance", 0.0), route.optDouble("duration", 0.0)) else null
    }

    private fun GeoPoint.lngLat(): String = String.format(Locale.US, "%.6f,%.6f", longitude, latitude)
}
