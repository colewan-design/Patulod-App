package com.patulod.customer

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.model.Errand
import com.patulod.core.model.sample.SampleData
import com.patulod.customer.ui.MyErrandsScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w412dp-h1600dp")
class MyErrandsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun show(errands: List<Errand>) = compose.setContent {
        val state = CustomerUiState(customerName = "Ana", errands = errands, now = SampleData.now, ridesEnabled = true, loading = false)
        PatulodTheme { MyErrandsScreen(state, startOnHistory = false, onBack = null, onOpenErrand = { opened += it }) }
    }

    @Test
    fun `a card says the fee and the latest news, a new message first, and opens its errand`() {
        val pabili = SampleData.customerErrands.first { it.code == "PT-1042" }
        val food = SampleData.customerErrands.first { it.code == "PT-1044" }
        show(listOf(pabili, food.copy(unreadMessages = 2)))

        compose.onNodeWithText("₱100").assertExists()
        compose.onNodeWithText("Jun is on the way to you").assertExists()
        compose.onNodeWithText("2 new messages").assertExists()
        compose.onNodeWithText("Jun is on the way to you").performClick()
        assertEquals(listOf(pabili.id), opened)
    }

    @Test
    fun `an empty list says what will be there`() {
        show(emptyList())
        compose.onNodeWithText("Nothing going right now").assertExists()
        compose.onNodeWithText("History (0)").performClick()
        compose.onNodeWithText("No past errands yet").assertExists()
    }
}
