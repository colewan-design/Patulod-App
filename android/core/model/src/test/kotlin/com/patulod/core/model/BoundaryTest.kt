package com.patulod.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundaryTest {

    /** The seeded Baguio City box (backend ServiceAreaSeeder), with a hole cut out of one corner. */
    private val baguio = Boundary(
        listOf(
            listOf(
                ring(120.5438 to 16.3575, 120.6360 to 16.3575, 120.6360 to 16.4345, 120.5438 to 16.4345),
                ring(120.62 to 16.42, 120.63 to 16.42, 120.63 to 16.43, 120.62 to 16.43),
            ),
        ),
    )

    @Test
    fun `a pin in the city is inside, and one in Manila or in a hole is not`() {
        assertTrue(baguio.contains(GeoPoint(16.41458, 120.59445)))
        assertFalse(baguio.contains(GeoPoint(14.5995, 120.9842)))
        assertFalse(baguio.contains(GeoPoint(16.425, 120.625)))
    }

    @Test
    fun `the box spans the outer rings only`() {
        assertEquals(BoundingBox(120.5438, 16.3575, 120.6360, 16.4345), baguio.box)
        assertNull(Boundary(emptyList()).box)
    }

    @Test
    fun `boxes combine into one around both areas`() {
        val laTrinidad = BoundingBox(120.5436, 16.4286, 120.6591, 16.5137)
        assertEquals(BoundingBox(120.5436, 16.3575, 120.6591, 16.5137), baguio.box!!.union(laTrinidad))
    }

    private fun ring(vararg lngLat: Pair<Double, Double>): List<GeoPoint> =
        (lngLat.toList() + lngLat.first()).map { (lng, lat) -> GeoPoint(lat, lng) }
}
