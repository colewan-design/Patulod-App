package com.patulod.rider

import android.app.NotificationManager
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.testing.FakeApi
import com.patulod.core.testing.Json
import com.patulod.feature.account.NoticesScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class NoticesScreenTest {
    private val api = FakeApi()
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(api).around(compose)

    private val app = RuntimeEnvironment.getApplication()

    private fun open(notificationsOn: Boolean) {
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(notificationsOn)
        api.on("GET notifications", """{"unread":0,"notifications":[]}""")
        val session = api.signedIn(app, Json.user())
        compose.setContent {
            PatulodTheme { NoticesScreen(session, app = "rider", onBack = null, onSeen = {}, onOpenErrand = null) }
        }
    }

    @Test
    fun `a rider with notifications off is told what they miss, and taken to the setting`() {
        open(notificationsOn = false)
        compose.onNodeWithText("You won't hear that a customer chose you unless the app is open.").assertExists()
        compose.onNodeWithText("Turn on").performClick()
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, opened.action)
        assertEquals(app.packageName, opened.getStringExtra(Settings.EXTRA_APP_PACKAGE))
    }

    @Test
    fun `nothing is said while they are on`() {
        open(notificationsOn = true)
        compose.onNodeWithText("Notifications are off on this phone").assertDoesNotExist()
    }
}
