package com.patulod.customer

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.customer.ui.SplashVideo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Robolectric never gives the video a surface, so here it can't start: the case where the app must open anyway. */
@RunWith(RobolectricTestRunner::class)
class SplashVideoTest {
    @get:Rule
    val compose = createComposeRule()

    private var finished = false

    private fun show() {
        compose.mainClock.autoAdvance = false
        compose.setContent { PatulodTheme { SplashVideo(onFinished = { finished = true }) } }
        compose.mainClock.advanceTimeBy(1_000)
        assertFalse(finished)
    }

    @Test
    fun `a video that never starts doesn't hold the app up`() {
        show()
        compose.mainClock.advanceTimeBy(1_500)
        assertTrue(finished)
    }

    @Test
    fun `a tap skips it`() {
        show()
        compose.onNodeWithContentDescription("Komyuter").performClick()
        assertTrue(finished)
    }
}
