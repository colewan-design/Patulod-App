package com.patulod.core.network

import com.patulod.core.model.Boundary
import com.patulod.core.model.BoundingBox
import com.patulod.core.model.GeoPoint
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** The area's outline from its GeoJSON boundary; empty when there is none or it can't be read. */
val ServiceAreaDto.outline: Boundary
    get() {
        val geometry = boundary ?: return Boundary(emptyList())
        val coordinates = geometry["coordinates"] as? JsonArray ?: return Boundary(emptyList())
        val polygons = runCatching {
            when (geometry["type"]?.jsonPrimitive?.content) {
                "Polygon" -> listOf(coordinates.toRings())
                "MultiPolygon" -> coordinates.map { it.jsonArray.toRings() }
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
        return Boundary(polygons)
    }

/** The first area that contains [point], or null when it is outside every one. */
fun List<ServiceAreaDto>.areaAt(point: GeoPoint): ServiceAreaDto? = firstOrNull { it.outline.contains(point) }

/** "We're not there yet. Komyuter serves Baguio City and La Trinidad." */
val List<ServiceAreaDto>.notThereYet: String
    get() = "We're not there yet. Komyuter serves ${joinToString(" and ") { it.name }}."

/**
 * One box around every area and the towns next to it, for keeping a place
 * search local. A place just outside is still found, so the person hears that
 * Komyuter isn't there yet instead of seeing nothing. Null when no area has an outline.
 */
val List<ServiceAreaDto>.box: BoundingBox?
    get() = mapNotNull { it.outline.box }.reduceOrNull(BoundingBox::union)?.widened(NEXT_TOWN_DEGREES)

/** About 6 km. */
private const val NEXT_TOWN_DEGREES = 0.06

/** [[lng, lat], …] rings as GeoPoints. */
private fun JsonArray.toRings(): List<List<GeoPoint>> = map { ring ->
    ring.jsonArray.mapNotNull { position ->
        val lngLat = position.jsonArray
        val longitude = lngLat.getOrNull(0)?.jsonPrimitive?.doubleOrNull
        val latitude = lngLat.getOrNull(1)?.jsonPrimitive?.doubleOrNull
        if (longitude != null && latitude != null) GeoPoint(latitude, longitude) else null
    }
}
