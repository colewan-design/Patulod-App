package com.patulod.customer

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.SavedPlace
import com.patulod.core.network.ServiceAreaDto
import com.patulod.core.testing.Json
import com.patulod.customer.ui.PostErrandScreen
import com.patulod.customer.ui.StopForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2400dp")
class PostErrandScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val areas = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        .decodeFromString<List<ServiceAreaDto>>(Json.AREAS)

    private fun place(id: String, name: String, point: GeoPoint?) =
        SavedPlace(id, name, label = name, address = "Kayang St", landmark = null, locality = null, serviceAreaId = 1, area = "Baguio City", point = point)

    private fun show(category: ErrandCategory, places: List<SavedPlace> = emptyList()) = compose.setContent {
        PatulodTheme {
            PostErrandScreen(
                initialCategory = category,
                areas = areas,
                onBack = {},
                onPost = { _, _, _ -> },
                onPosted = {},
                say = {},
                savedPlaces = places,
            )
        }
    }

    @Test
    fun `the limits show, and an empty form can't be sent`() {
        show(ErrandCategory.Parcel)
        compose.onNodeWithText("Up to 15 kg", substring = true).assertExists()
        compose.onNodeWithText("Add what, from where and to where").assertIsNotEnabled()
    }

    @Test
    fun `an address without a pin isn't enough`() {
        show(ErrandCategory.Parcel, listOf(place("1", "Old place", null)))
        compose.onNode(hasSetTextAction() and hasText("Signed documents", substring = true)).performTextInput("Documents")
        compose.onAllNodesWithText("Old place")[0].performScrollTo().performClick()
        compose.onNodeWithText("Set the pin on the map").assertIsNotEnabled()
    }

    @Test
    fun `a pabili over the limit is caught while typing`() {
        show(ErrandCategory.Pabili)
        compose.onNode(hasSetTextAction() and hasText("₱", substring = true) and hasText("0")).performScrollTo().performTextInput("3001")
        compose.onNodeWithText("Between ₱1 and ₱3,000.").assertExists()
    }

    @Test
    fun `a stop is complete only with a pin inside an area`() {
        val stop = StopForm(label = "Home", address = "Kayang St")
        assertTrue(stop.needsOnlyPin)
        assertEquals("We're not there yet. Komyuter serves Baguio City.", stop.setPin(GeoPoint(16.40, 120.50), areas))
        assertNull(stop.pin)
        assertNull(stop.setPin(GeoPoint(16.41, 120.59), areas))
        assertNotNull(stop.pin)
        assertTrue(stop.isComplete)
    }

    @Test
    fun `a saved place whose pin is no longer served loses it`() {
        val stop = StopForm()
        stop.fillSaved(place("1", "Tuba", GeoPoint(16.40, 120.50)), areas)
        assertEquals("Tuba", stop.label)
        assertTrue(stop.needsOnlyPin)
    }
}
