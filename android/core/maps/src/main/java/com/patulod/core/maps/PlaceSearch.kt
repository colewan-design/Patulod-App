package com.patulod.core.maps

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.patulod.core.model.BoundingBox
import com.patulod.core.model.GeoPoint
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

/** One row of the dropdown: a place or address Mapbox thinks the person means. */
data class PlaceSuggestion(
    val id: String,
    /** "Mercury Drug", "12 Kayang Street". */
    val name: String,
    /** "Session Road, Baguio, Benguet": enough to tell look-alikes apart. */
    val detail: String?,
    /** A store, restaurant or landmark rather than a street address. */
    val isPlace: Boolean,
)

/**
 * A chosen suggestion: its pin, and the parts the form fills in. What
 * [PlaceSearch.retrieve] returns may be stored: the street, barangay and pin
 * come from Mapbox's permanent geocoding, not from Search Box.
 */
data class FoundPlace(
    val name: String,
    /** The street address: "Session Road", "12 Kayang Street". Null for a whole neighbourhood. */
    val address: String?,
    /** The barangay or neighbourhood, e.g. "Aurora Hill", when Mapbox knows it. */
    val locality: String?,
    val point: GeoPoint,
    val isPlace: Boolean,
)

/**
 * Place and address search for the post-errand form: the Mapbox Search Box
 * API's suggest, then retrieve for the one the person picks. Searches stay
 * inside the box around the areas Komyuter serves, nearest first.
 *
 * Search Box answers are for temporary use only, and Komyuter keeps the
 * places people choose (errands, saved places). So the spot a pick lands on
 * is looked up once more with the Geocoding API's permanent mode, whose
 * answers may be stored, and the street, barangay and pin come from that.
 *
 * One session token (any UUID) covers a run of typing and the retrieve that
 * ends it; Mapbox bills per session, so start a new one after each pick.
 * Like [Directions], it calls Mapbox from the app with the public token.
 */
class PlaceSearch internal constructor(private val token: String) {

    /** Up to six matches for [query]. Empty when there are none or Mapbox can't be reached. */
    suspend fun suggest(query: String, session: String, within: BoundingBox?): List<PlaceSuggestion> =
        withContext(Dispatchers.IO) {
            val params = buildMap {
                put("q", query)
                put("session_token", session)
                put("language", "en")
                put("country", "ph")
                put("limit", "6")
                put("types", "poi,address,street,neighborhood,locality,place")
                if (within != null) {
                    put("bbox", String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", within.west, within.south, within.east, within.north))
                    put("proximity", String.format(Locale.US, "%.5f,%.5f", within.center.longitude, within.center.latitude))
                }
            }
            get("$SEARCH_BOX/suggest", params)?.let(::parseSuggestions).orEmpty()
        }

    /**
     * [suggestion] as a place Komyuter may keep, or null when it can't be fetched.
     * Search Box finds the spot; a permanent reverse geocode there gives the
     * nearest address or street (usually within a block), and its pin. A store
     * or landmark keeps the name the person chose; anything else is named by
     * its street.
     */
    suspend fun retrieve(suggestion: PlaceSuggestion, session: String): FoundPlace? = withContext(Dispatchers.IO) {
        val spot = get("$SEARCH_BOX/retrieve/${URLEncoder.encode(suggestion.id, "UTF-8")}", mapOf("session_token" to session))
            ?.let(::parseRetrieved)
            ?: return@withContext null
        val params = mapOf(
            "longitude" to String.format(Locale.US, "%.6f", spot.point.longitude),
            "latitude" to String.format(Locale.US, "%.6f", spot.point.latitude),
            "types" to "address,street,neighborhood,locality,place",
            "language" to "en",
            "permanent" to "true",
        )
        val kept = get("$GEOCODING/reverse", params)?.let(::parseKept) ?: return@withContext null
        FoundPlace(
            name = if (spot.isPlace) spot.name else kept.address ?: spot.name,
            address = kept.address,
            locality = kept.locality,
            point = kept.point,
            isPlace = spot.isPlace,
        )
    }

    private fun get(url: String, params: Map<String, String>): String? {
        val query = (params + ("access_token" to token)).entries
            .joinToString("&") { (key, value) -> "$key=${URLEncoder.encode(value, "UTF-8")}" }
        val connection = URL("$url?$query").openConnection() as HttpURLConnection
        // Never log the URL: it carries the token.
        return try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                Log.w(TAG, "Mapbox search answered HTTP ${connection.responseCode}")
                null
            }
        } catch (e: IOException) {
            Log.w(TAG, "Mapbox search unreachable: ${e.javaClass.simpleName}")
            null
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "PatulodPlaceSearch"
        const val SEARCH_BOX = "https://api.mapbox.com/search/searchbox/v1"
        const val GEOCODING = "https://api.mapbox.com/search/geocode/v6"
    }
}

/** Place search with this build's Mapbox public token, or null when the build has none. */
@Composable
fun rememberPlaceSearch(): PlaceSearch? {
    val token = stringResource(R.string.mapbox_access_token)
    return remember(token) { token.trim().takeIf { it.isNotEmpty() }?.let(::PlaceSearch) }
}

private val lenient = Json { ignoreUnknownKeys = true }

/** A Search Box `suggest` answer as dropdown rows. Unreadable answers give no rows. */
internal fun parseSuggestions(json: String): List<PlaceSuggestion> = runCatching {
    val suggestions = lenient.parseToJsonElement(json).obj?.get("suggestions") as? JsonArray ?: return emptyList()
    suggestions.mapNotNull { element ->
        val item = element.obj ?: return@mapNotNull null
        val id = item.text("mapbox_id") ?: return@mapNotNull null
        val name = item.text("name") ?: return@mapNotNull null
        val street = item.text("address")?.takeIf { it != name }
        PlaceSuggestion(
            id = id,
            name = name,
            detail = listOfNotNull(street, item.text("place_formatted")).joinToString(", ").ifBlank { null },
            isPlace = item.text("feature_type") == "poi",
        )
    }
}.getOrDefault(emptyList())

/** A Search Box `retrieve` answer (a GeoJSON FeatureCollection) as the place to fill in. */
internal fun parseRetrieved(json: String): FoundPlace? = runCatching {
    val feature = (lenient.parseToJsonElement(json).obj?.get("features") as? JsonArray)?.firstOrNull()?.obj ?: return null
    val properties = feature["properties"]?.obj ?: return null
    val context = properties["context"]?.obj
    val type = properties.text("feature_type")
    val name = properties.text("name") ?: return null

    val lngLat = feature["geometry"]?.obj?.get("coordinates") as? JsonArray
    val longitude = lngLat?.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: properties["coordinates"]?.obj?.number("longitude")
    val latitude = lngLat?.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: properties["coordinates"]?.obj?.number("latitude")
    if (latitude == null || longitude == null) return null

    val street = properties.text("address")
        ?: context?.get("address")?.obj?.text("name")
        ?: context?.get("street")?.obj?.text("name")
        ?: name.takeIf { type == "address" || type == "street" }
    val locality = context?.get("neighborhood")?.obj?.text("name")
        ?: context?.get("locality")?.obj?.text("name")
        ?: name.takeIf { type == "neighborhood" || type == "locality" }

    FoundPlace(name = name, address = street, locality = locality, point = GeoPoint(latitude, longitude), isPlace = type == "poi")
}.getOrNull()

/** The storable part of a place: from a permanent geocode, never from Search Box. */
internal data class KeptPlace(
    /** "116 Session Road", "Lake Drive"; null when the nearest thing Mapbox knows is a barangay. */
    val address: String?,
    val locality: String?,
    val point: GeoPoint,
)

/**
 * A permanent reverse geocode (Geocoding API v6), most precise feature first,
 * as the address, barangay and pin to keep. An address reads number first, as
 * addresses are written here ("116 Session Road"), whatever order Mapbox uses.
 */
internal fun parseKept(json: String): KeptPlace? = runCatching {
    val feature = (lenient.parseToJsonElement(json).obj?.get("features") as? JsonArray)?.firstOrNull()?.obj ?: return null
    val properties = feature["properties"]?.obj ?: return null
    val context = properties["context"]?.obj
    val type = properties.text("feature_type")
    val name = properties.text("name")

    val lngLat = feature["geometry"]?.obj?.get("coordinates") as? JsonArray
    val longitude = lngLat?.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: properties["coordinates"]?.obj?.number("longitude")
    val latitude = lngLat?.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: properties["coordinates"]?.obj?.number("latitude")
    if (latitude == null || longitude == null) return null

    val address = when (type) {
        "address" -> {
            val parts = context?.get("address")?.obj
            val street = parts?.text("street_name") ?: context?.get("street")?.obj?.text("name")
            val number = parts?.text("address_number")
            if (street != null) listOfNotNull(number, street).joinToString(" ") else name
        }
        "street" -> name
        else -> null
    }
    val locality = context?.get("neighborhood")?.obj?.text("name")
        ?: context?.get("locality")?.obj?.text("name")
        ?: name.takeIf { type == "neighborhood" || type == "locality" }

    KeptPlace(address = address, locality = locality, point = GeoPoint(latitude, longitude))
}.getOrNull()

private val JsonElement.obj: JsonObject? get() = this as? JsonObject

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)
    ?.takeIf { it.isString }?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

private fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull
