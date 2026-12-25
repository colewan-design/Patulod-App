package com.patulod.customer

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.patulod.core.auth.Session
import com.patulod.core.auth.SessionState
import com.patulod.core.designsystem.PatulodTheme
import com.patulod.core.testing.FakeApi
import com.patulod.core.testing.Json
import com.patulod.feature.account.ProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The profile's way to another email address, shared by both apps. */
@RunWith(RobolectricTestRunner::class)
class ChangeEmailTest {
    private val api = FakeApi()
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(api).around(compose)

    private lateinit var session: Session
    private val said = mutableListOf<String>()

    @Before
    fun openTheSheet() {
        session = api.signedIn(RuntimeEnvironment.getApplication(), Json.user())
        compose.setContent {
            val state by session.state.collectAsState()
            PatulodTheme {
                ProfileScreen(session, (state as SessionState.SignedIn).user, audience = "Riders see it.", onBack = {}, say = { said += it })
            }
        }
        compose.onNodeWithText("Change email").performScrollTo().performClick()
        compose.onNodeWithText("Email me a code").assertIsNotEnabled()
    }

    private fun waitFor(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun askForCode(email: String) {
        compose.onNodeWithText("New email address").performTextInput(email)
        compose.onNodeWithText("Email me a code").performClick()
    }

    @Test
    fun `the code sent to the new address moves the account and closes the sheet`() {
        api.on("POST me/email-code", """{"message":"Sent.","expires_in":600}""", 202)
        askForCode("ana.new@example.com")
        waitFor("We sent a 6-digit code to ana.new@example.com")
        assertTrue("ana.new@example.com" in api.sentTo("POST me/email-code").single().body)

        api.on("PUT me/email", """{"message":"No.","errors":{"code":["That code is wrong or has expired."]}}""", 422)
        compose.onNodeWithText("123456").performTextInput("111111")
        waitFor("That code is wrong or has expired.")

        // Going back for a typo in the address, then the right code.
        compose.onNodeWithText("Use a different address").performScrollTo().performClick()
        compose.onNodeWithText("Email me a code").performClick()
        waitFor("We sent a 6-digit code")
        api.on("PUT me/email", Json.user().replace("ana@example.com", "ana.new@example.com"))
        compose.onNodeWithText("123456").performTextInput("222222")
        compose.waitUntil(5_000) { said.isNotEmpty() }

        assertEquals(listOf("You now sign in with ana.new@example.com."), said)
        assertTrue("222222" in api.sentTo("PUT me/email").last().body)
        assertEquals("ana.new@example.com", (session.state.value as SessionState.SignedIn).user.email)
        compose.onNodeWithText("Check your new email").assertDoesNotExist()
        compose.onNodeWithText("ana.new@example.com").assertExists()
    }

    @Test
    fun `an address that can't be used says why and stays put`() {
        api.on("POST me/email-code", """{"message":"No.","errors":{"email":["Your account already uses this address."]}}""", 422)
        askForCode("ana@example.com")
        waitFor("Your account already uses this address.")
        compose.onNodeWithText("Email me a code").assertExists()
        assertTrue(said.isEmpty())
    }
}
