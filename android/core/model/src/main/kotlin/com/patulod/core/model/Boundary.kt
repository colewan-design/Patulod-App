package com.patulod.core.model

/**
 * A service area's outline (plan §7): one or more polygons, each an outer
 * ring and any holes, in WGS84. The same test the API runs on a pin, so the
 * app can pick the right area for a place before it is posted.
 */
data class Boundary(val polygons: List<List<List<GeoPoint>>>) {

    /** Whether [point] is inside an outer ring and outside that polygon's holes. */
    fun contains(point: GeoPoint): Boolean = polygons.any { rings ->
        rings.isNotEmpty() && inRing(rings[0], point) && rings.drop(1).none { inRing(it, point) }
    }

    /** The smallest box around every ring: west, south, east, north. Null when empty. */
    val box: BoundingBox?
        get() {
            val points = polygons.flatMap { it.firstOrNull().orEmpty() }
            if (points.isEmpty()) return null
            return BoundingBox(
                west = points.minOf { it.longitude },
                south = points.minOf { it.latitude },
                east = points.maxOf { it.longitude },
                north = points.maxOf { it.latitude },
            )
        }

    private fun inRing(ring: List<GeoPoint>, point: GeoPoint): Boolean {
        var inside = false
        var j = ring.lastIndex
        for (i in ring.indices) {
            val (yi, xi) = ring[i]
            val (yj, xj) = ring[j]
            if ((yi > point.latitude) != (yj > point.latitude) &&
                point.longitude < (xj - xi) * (point.latitude - yi) / (yj - yi) + xi
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }
}

/** A rectangle in WGS84 degrees, e.g. to keep a place search inside the areas Komyuter serves. */
data class BoundingBox(val west: Double, val south: Double, val east: Double, val north: Double) {
    val center: GeoPoint get() = GeoPoint((south + north) / 2, (west + east) / 2)

    /** The same box with [degrees] more on every side. */
    fun widened(degrees: Double): BoundingBox = BoundingBox(west - degrees, south - degrees, east + degrees, north + degrees)

    fun union(other: BoundingBox): BoundingBox = BoundingBox(
        west = minOf(west, other.west),
        south = minOf(south, other.south),
        east = maxOf(east, other.east),
        north = maxOf(north, other.north),
    )
}
