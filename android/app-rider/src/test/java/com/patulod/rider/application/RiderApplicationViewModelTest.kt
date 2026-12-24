package com.patulod.rider.application

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.patulod.core.testing.FakeApi
import com.patulod.core.testing.Json
import com.patulod.core.testing.eventually
import com.patulod.feature.photos.Photo
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RiderApplicationViewModelTest {
    @get:Rule
    val api = FakeApi()

    private lateinit var vm: RiderApplicationViewModel
    private val photo by lazy { Photo("jpeg".toByteArray(), Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()) }

    @Before
    fun open() {
        api.on("GET rider/application")
        api.on("GET me", Json.user())
        val context = RuntimeEnvironment.getApplication()
        vm = RiderApplicationViewModel(api.signedIn(context, Json.user()), context)
        vm.onModel("Honda Beat")
        vm.onColor("Red")
        vm.onYear("2024")
        vm.onPlate("nbc 1234")
        vm.onLicenseNumber("n01-23-456789")
        vm.onExpiry(LocalDate.now().plusYears(1))
        listOf(PhotoSlot.License, PhotoSlot.Orcr, PhotoSlot.Selfie).forEach { vm.photos[it] = photo }
    }

    @Test
    fun `it needs an adult and an answer about the owner`() {
        assertFalse(vm.ready)
        vm.onAdult(true)
        assertFalse(vm.ready)
        vm.onOwnsMotorcycle(true)
        assertTrue(vm.ready)

        vm.onOwnsMotorcycle(false)
        assertFalse(vm.ready)
        vm.photos[PhotoSlot.OwnerAuthorization] = photo
        assertTrue(vm.ready)
    }

    @Test
    fun `it sends what the server asks for`() {
        vm.onAdult(true)
        vm.onOwnsMotorcycle(false)
        vm.photos[PhotoSlot.OwnerAuthorization] = photo
        api.on("POST rider/application", """{"status":"pending","vehicle_type":"motorcycle","plate_number":"NBC 1234","license_number":"N01","license_expires_on":"2027-12-31","submitted_at":"2026-12-23T06:00:00+00:00"}""", 201)
        vm.submit()
        eventually("it is sent") { vm.application != null }

        val body = api.sentTo("POST rider/application").single().body
        fun field(name: String) = Regex("name=\"$name\"[^\\n]*\\r\\n(?:[^\\r\\n]+\\r\\n)*\\r\\n([^\\r\\n]*)").find(body)?.groupValues?.get(1)
        assertEquals("1", field("is_adult"))
        assertEquals("0", field("owns_motorcycle"))
        assertEquals("NBC 1234", field("plate_number"))
        assertEquals("2024", field("vehicle_year"))
        listOf("license_photo", "orcr_photo", "selfie", "owner_authorization").forEach { assertEquals(it, "jpeg", field(it)) }
        assertTrue(vm.photos.isEmpty())
    }

    @Test
    fun `an own motorcycle sends no letter, even one taken earlier`() {
        vm.onAdult(true)
        vm.photos[PhotoSlot.OwnerAuthorization] = photo
        vm.onOwnsMotorcycle(true)
        api.on("POST rider/application", """{"message":"No.","errors":{"plate_number":["Use letters."]}}""", 422)
        vm.submit()
        eventually("the problem shows") { vm.errors["plate_number"] == "Use letters." }
        assertFalse("owner_authorization" in api.sentTo("POST rider/application").single().body)
        assertEquals(3, vm.photos.count { it.key != PhotoSlot.OwnerAuthorization })
    }
}
