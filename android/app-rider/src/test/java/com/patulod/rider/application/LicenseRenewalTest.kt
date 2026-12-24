package com.patulod.rider.application

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.patulod.core.auth.SessionState
import com.patulod.core.network.LicenseDto
import com.patulod.core.testing.FakeApi
import com.patulod.core.testing.Json
import com.patulod.core.testing.eventually
import com.patulod.feature.photos.Photo
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LicenseRenewalTest {
    @get:Rule
    val api = FakeApi()

    private fun rider(license: String) = Json.user(rider = """{"status":"approved","is_available":false,"license":$license}""")

    @Test
    fun `the notice follows the license`() {
        fun license(state: String, sent: Boolean = false, note: String? = null) = LicenseDto("2027-03-14", state, sent, note).notice()
        assertNull(license("ok"))
        assertNull(license("something new"))
        assertEquals("Your license expires on 14 Mar 2027", license("expiring")?.title)
        assertNotNull(license("expired")?.action)
        // Nothing to do while it's being checked.
        assertNull(license("expired", sent = true)?.action)
        assertTrue(license("expired", note = "Too blurry.")!!.body.startsWith("Too blurry."))
    }

    @Test
    fun `it sends the date and the photo, and the account shows it waiting`() {
        val context = RuntimeEnvironment.getApplication()
        val session = api.signedIn(context, rider("""{"expires_on":"2026-12-01","state":"expired"}"""))
        val vm = LicenseRenewalViewModel(session, context)
        vm.onExpiry(LocalDate.of(2031, 12, 1))
        assertFalse(vm.ready)
        vm.photo = Photo("jpeg".toByteArray(), Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap())
        assertTrue(vm.ready)

        api.on("POST rider/license", """{"message":"No.","errors":{"license_expires_on":["The old date."]}}""", 422)
        var sent = false
        vm.submit { sent = true }
        eventually("the problem shows") { vm.errors["license_expires_on"] == "The old date." && vm.ready }
        assertFalse(sent)

        api.on("POST rider/license", rider("""{"expires_on":"2026-12-01","state":"expired","renewal_sent":true}"""))
        vm.submit { sent = true }
        eventually("it is sent") { sent }
        val body = api.sentTo("POST rider/license").last().body
        assertTrue("2031-12-01" in body && "name=\"license_photo\"" in body)
        assertTrue((session.state.value as SessionState.SignedIn).user.rider!!.license!!.renewalSent)
    }
}
