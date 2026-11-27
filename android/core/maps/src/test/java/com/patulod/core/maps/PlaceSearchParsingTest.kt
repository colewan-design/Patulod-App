package com.patulod.core.maps

import com.patulod.core.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Search Box answers, shaped as the API documents them, read into what the form fills in. */
class PlaceSearchParsingTest {

    @Test
    fun `suggestions become dropdown rows with a store marked as a place`() {
        val rows = parseSuggestions(
            """
            {"suggestions":[
              {"name":"Mercury Drug","mapbox_id":"dXJuOm1ieHBvaTpt","feature_type":"poi","address":"Session Road",
               "full_address":"Session Road, Baguio, Benguet, Philippines","place_formatted":"Baguio, Benguet, Philippines"},
              {"name":"12 Kayang Street","mapbox_id":"dXJuOm1ieGFkcjpr","feature_type":"address","address":"12 Kayang Street",
               "place_formatted":"Baguio, Benguet 2600, Philippines"},
              {"name":"no id, skipped"}
            ],"attribution":"© 2026 Mapbox and its suppliers."}
            """,
        )

        assertEquals(2, rows.size)
        assertEquals(PlaceSuggestion("dXJuOm1ieHBvaTpt", "Mercury Drug", "Session Road, Baguio, Benguet, Philippines", isPlace = true), rows[0])
        assertEquals("Baguio, Benguet 2600, Philippines", rows[1].detail)
        assertEquals(false, rows[1].isPlace)
    }

    @Test
    fun `a retrieved store gives its street, barangay and pin`() {
        val place = parseRetrieved(
            """
            {"type":"FeatureCollection","features":[{"type":"Feature",
              "geometry":{"type":"Point","coordinates":[120.59586,16.41366]},
              "properties":{"name":"Mercury Drug","feature_type":"poi","address":"Session Road",
                "context":{"neighborhood":{"name":"Session Road Area"},"place":{"name":"Baguio"},"street":{"name":"Session Road"}}}}]}
            """,
        )

        assertEquals(FoundPlace("Mercury Drug", "Session Road", "Session Road Area", GeoPoint(16.41366, 120.59586), isPlace = true), place)
    }

    @Test
    fun `a street address keeps its own name as the address`() {
        val place = parseRetrieved(
            """
            {"features":[{"geometry":{"coordinates":[120.59445,16.41458]},
              "properties":{"name":"12 Kayang Street","feature_type":"address",
                "context":{"locality":{"name":"Aurora Hill"}}}}]}
            """,
        )!!

        assertEquals("12 Kayang Street", place.address)
        assertEquals("Aurora Hill", place.locality)
        assertTrue(!place.isPlace)
    }

    @Test
    fun `answers without a pin or that can't be read give nothing`() {
        assertNull(parseRetrieved("""{"features":[{"properties":{"name":"Somewhere"}}]}"""))
        assertNull(parseRetrieved("not json"))
        assertEquals(emptyList<PlaceSuggestion>(), parseSuggestions("<html>"))
    }
}
