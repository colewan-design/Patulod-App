package com.patulod.customer

import com.patulod.core.auth.SessionState
import com.patulod.core.database.ErrandCache
import com.patulod.core.model.ErrandStatus
import com.patulod.core.model.GeoPoint
import com.patulod.core.model.Money
import com.patulod.core.network.NewErrand
import com.patulod.core.network.NewStop
import com.patulod.core.network.OfferDto
import com.patulod.core.network.toOffer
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CustomerViewModelTest {
    @get:Rule
    val api = FakeApi()

    private val cache = ErrandCache(FakeErrandDao())
    private val said = CopyOnWriteArrayList<String>()
    private lateinit var session: com.patulod.core.auth.Session

    @Before
    fun answers() {
        api.on("GET service-areas", Json.AREAS)
        api.on("GET me/places", "[]")
        api.on("GET notifications/unread", """{"unread":0}""")
        api.on("GET errands", "[${Json.errand(1)}]")
        session = api.signedIn(RuntimeEnvironment.getApplication(), Json.user())
    }

    private fun open(): CustomerViewModel {
        val vm = CustomerViewModel(session, Live(session, "http://localhost/"), cache, ridesEnabled = false)
        CoroutineScope(Dispatchers.Unconfined).launch { vm.messages.collect { said += it } }
        vm.refreshNow()
        eventually("the errands load") { vm.state.value.errands.isNotEmpty() && !vm.state.value.loading }
        return vm
    }

    private val stop = NewStop("Office", "Session Rd", serviceAreaId = 1, latitude = 16.41312, longitude = 120.59666)
    private val body = NewErrand("parcel", "Documents", stop, stop, paymentMethod = "cash")

    @Test
    fun `a posted errand shows at once, under the form's own key`() {
        val vm = open()
        api.on("POST errands", Json.errand(2), 201)
        var posted: Result<String>? = null
        vm.post(body, "key-0001") { posted = it }
        eventually("it is posted") { posted != null }

        assertEquals("2", posted!!.getOrThrow())
        assertEquals(listOf("2", "1"), vm.state.value.errands.map { it.id })
        assertEquals("Bearer test-token", api.sentTo("POST errands").single().authorization)
    }

    @Test
    fun `a refused post says why and leaves the list alone`() {
        val vm = open()
        api.on("POST errands", """{"message":"No.","errors":{"dropoff.latitude":["We're not there yet."]}}""", 422)
        var posted: Result<String>? = null
        vm.post(body, "key-0001") { posted = it }
        eventually("it is refused") { posted != null }

        val failure = posted!!.exceptionOrNull() as com.patulod.core.network.ApiException
        assertEquals("We're not there yet.", failure.fieldErrors["dropoff.latitude"])
        assertEquals(1, vm.state.value.errands.size)
    }

    @Test
    fun `accepting sends the fee the customer saw, and a changed offer is explained`() {
        val vm = open()
        val offer = OfferDto(id = 5, errandId = 1, status = "pending", fee = 9_000, minutes = 30).toOffer()
        api.on("GET errands/1/offers", "[]")
        api.on("POST errands/1/offers/5/accept", """{"message":"Jun changed their offer."}""", 409)
        var done: Boolean? = null
        vm.acceptOffer("1", offer) { done = it }
        eventually("it is refused") { done == false }
        eventually("the customer hears why") { "Jun changed their offer." in said }
        assertTrue(api.sentTo("POST errands/1/offers/5/accept").single().body.contains("\"fee\":9000"))

        api.on("POST errands/1/offers/5/accept", Json.errand(1, "assigned", ""","agreed_fee":9000"""))
        vm.acceptOffer("1", offer) { done = it }
        eventually("it is accepted") { done == true }
        assertEquals(ErrandStatus.Assigned, vm.state.value.find("1")!!.status)
        assertEquals(Money.pesos(90), vm.state.value.find("1")!!.agreedFee)
    }

    @Test
    fun `offline, the errands from last time stay on screen`() {
        open()
        eventually("they are saved") { kotlinx.coroutines.runBlocking { cache.read(7, ErrandCache.Scope.CustomerErrands) }.isNotEmpty() }
        api.goOffline()

        val vm = CustomerViewModel(session, Live(session, "http://localhost/"), cache, ridesEnabled = false)
        eventually("the saved errand shows") { vm.state.value.errands.map { it.code } == listOf("PT-1001") }
        vm.refreshNow()
        Thread.sleep(300)
        assertEquals(1, vm.state.value.errands.size)
        assertNull(vm.state.value.problem)
    }

    @Test
    fun `an expired sign-in goes back to signing in`() {
        val vm = open()
        api.on("GET errands", """{"message":"Unauthenticated."}""", 401)
        vm.refreshNow()
        eventually("signed out") { session.state.value == SessionState.SignedOut }
    }

    @Test
    fun `a saved place that can't be removed comes back`() {
        api.on("GET me/places", """[{"id":4,"name":"Home","label":"Home","address":"Kayang St","service_area_id":1,"area":"Baguio City"}]""")
        val vm = open()
        eventually("the places load") { vm.state.value.savedPlaces.size == 1 }
        api.on("DELETE me/places/4", """{"message":"Try later."}""", 409)
        vm.deleteSavedPlace("4")
        eventually("it says why") { "Try later." in said }
        assertEquals("Home", vm.state.value.savedPlaces.single().name)
    }

    @Test
    fun `a place outside is counted, and the rates come from the server`() {
        api.on("GET errand-rules", """{"fees":{"base":7000,"base_meters":2000,"per_km":1000},"items":{"max_weight_kg":15,"max_side_cm":45,"max_value":500000,"max_purchase_budget":250000}}""")
        api.on("POST outside-areas")
        val vm = open()
        eventually("the rates load") { vm.state.value.rules.fees.base == Money.pesos(70) }
        vm.countOutside(GeoPoint(16.4, 120.5))
        eventually("it is counted") { api.sentTo("POST outside-areas").size == 1 }
    }
}
