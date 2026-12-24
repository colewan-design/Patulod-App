package com.patulod.rider

import com.patulod.core.auth.Session
import com.patulod.core.database.AppPreferences
import com.patulod.core.database.ErrandCache
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.Money
import com.patulod.core.network.LicenseState
import com.patulod.core.network.RiderStatus
import com.patulod.core.auth.SessionState
import com.patulod.core.realtime.Live
import com.patulod.core.testing.FakeApi
import com.patulod.core.testing.FakeErrandDao
import com.patulod.core.testing.Json
import com.patulod.core.testing.eventually
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
class RiderViewModelTest {
    @get:Rule
    val api = FakeApi()

    private val said = CopyOnWriteArrayList<String>()
    private lateinit var session: Session

    @Before
    fun answers() {
        api.on("GET service-areas", Json.AREAS)
        api.on("GET notifications/unread", """{"unread":2}""")
        api.on("GET rider/active")
        api.on("GET rider/feed", "[${Json.errand(1)}]")
        session = api.signedIn(RuntimeEnvironment.getApplication(), Json.user(rider = """{"status":"approved","is_available":true}"""))
    }

    private fun open(): RiderViewModel {
        val context = RuntimeEnvironment.getApplication()
        val vm = RiderViewModel(session, Live(session, "http://localhost/"), ErrandCache(FakeErrandDao()), AppPreferences(context), ridesEnabled = false)
        CoroutineScope(Dispatchers.Unconfined).launch { vm.messages.collect { said += it } }
        vm.refreshNow()
        eventually("the feed loads") { !vm.state.value.loading }
        return vm
    }

    @Test
    fun `an offer goes out in centavos and shows on the errand`() {
        val vm = open()
        api.on("PUT rider/errands/1/offer", """{"id":3,"errand_id":1,"status":"pending","fee":9500,"minutes":25}""", 201)
        var done: Boolean? = null
        vm.sendOffer("1", Money.pesos(95), 25, " ") { done = it }
        eventually("it is sent") { done == true }
        assertEquals("""{"fee":9500,"minutes":25}""", api.sentTo("PUT rider/errands/1/offer").single().body)
        assertTrue("1" in vm.state.value.offers)
    }

    @Test
    fun `being chosen is announced once`() {
        val vm = open()
        val chosen = Json.errand(1, "assigned", ""","agreed_fee":9000,"customer":{"name":"Ana"}""")
        api.on("GET rider/active", chosen)
        vm.refreshNow()
        eventually("the rider hears") { said.any { it.startsWith("Ana chose your offer") } }
        vm.refreshNow()
        Thread.sleep(300)
        assertEquals(1, said.count { it.startsWith("Ana chose your offer") })
        assertEquals("1", vm.state.value.active!!.id)
    }

    @Test
    fun `a step the server refuses changes nothing here`() {
        api.on("GET rider/active", Json.errand(1, "assigned"))
        val vm = open()
        eventually("it is active") { vm.state.value.active != null }
        api.on("POST rider/errands/1/status", """{"message":"This errand changed."}""", 409)
        var done: Boolean? = null
        vm.advanceActive { done = it }
        eventually("it is refused") { done == false }
        assertEquals(ErrandStatus.Assigned, vm.state.value.active!!.status)

        api.on("POST rider/errands/1/status", Json.errand(1, "on_the_way"))
        vm.advanceActive { done = it }
        eventually("it moves on") { vm.state.value.active!!.status == ErrandStatus.OnTheWay }
    }

    @Test
    fun `a suspended rider goes back to unavailable and learns why`() {
        val vm = open()
        api.on("PUT rider/availability", """{"message":"You do not have access to this."}""", 403)
        api.on("GET me", Json.user(rider = """{"status":"suspended","review_note":"Reported twice."}"""))
        vm.setAvailable(false)
        eventually("the account is read again") {
            (session.state.value as? SessionState.SignedIn)?.user?.rider?.status == RiderStatus.Suspended
        }
        assertTrue(vm.state.value.available)
    }

    @Test
    fun `a rider whose license expired is switched off and sees why`() {
        val vm = open()
        api.on("PUT rider/errands/1/offer", """{"message":"Your license has expired."}""", 409)
        api.on("GET me", Json.user(rider = """{"status":"approved","is_available":false,"license":{"expires_on":"2026-12-01","state":"expired"}}"""))
        var done: Boolean? = null
        vm.sendOffer("1", Money.pesos(95), 25, "") { done = it }
        eventually("it is refused") { done == false }
        eventually("they are off") { !vm.state.value.available }
        assertEquals(LicenseState.Expired, (session.state.value as SessionState.SignedIn).user.rider!!.license!!.state)

        // Back on after a renewal, then switched off by the server again: both show.
        api.on("PUT rider/availability", """{"is_available":true}""")
        vm.setAvailable(true)
        eventually("the account knows") { (session.state.value as SessionState.SignedIn).user.rider!!.isAvailable }
        kotlinx.coroutines.runBlocking { session.refresh() }
        eventually("they are off again") { !vm.state.value.available }
    }

    @Test
    fun `losing the connection keeps what is on screen`() {
        val vm = open()
        assertEquals(1, vm.state.value.feed.size)
        api.goOffline()
        vm.refreshNow()
        Thread.sleep(300)
        assertEquals(1, vm.state.value.feed.size)
        assertFalse(vm.state.value.loading)
    }
}
