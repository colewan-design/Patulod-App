package com.patulod.core.network

import com.patulod.core.model.ErrandCategory
import com.patulod.core.model.Money
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiClientTest {
    private val server = MockWebServer()
    private var token: String? = "secret"
    private var refused = 0
    private lateinit var api: PatulodApi

    @Before
    fun start() {
        server.start()
        api = PatulodApiFactory.create(server.url("/api/v1/").toString(), "Test/1", { token }, { refused++ })
    }

    @After
    fun stop() = server.shutdown()

    private fun answer(status: Int, body: String) = server.enqueue(MockResponse().setResponseCode(status).setBody(body))

    private fun failure(call: suspend () -> Any?): ApiException = runBlocking {
        try {
            apiCall { call() }
            throw AssertionError("It should have failed")
        } catch (e: ApiException) {
            e
        }
    }

    @Test
    fun `the token goes with every request, and none does when signed out`() = runBlocking {
        answer(200, "[]")
        api.errands()
        assertEquals("Bearer secret", server.takeRequest().getHeader("Authorization"))

        token = null
        answer(200, "[]")
        api.serviceAreas()
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `a refused token signs the person out, a wrong code before sign-in doesn't`() {
        answer(401, """{"message":"Unauthenticated."}""")
        assertEquals(401, failure { api.me() }.status)
        assertEquals(1, refused)

        token = null
        answer(401, "{}")
        failure { api.me() }
        assertEquals(1, refused)
    }

    @Test
    fun `field problems keep their names and first message`() {
        answer(422, """{"message":"Pin the pickup on the map. (and 1 more error)","errors":{"pickup.latitude":["Pin the pickup on the map.","x"],"description":["Too short."]}}""")
        val failure = failure { api.errands() }
        assertEquals(mapOf("pickup.latitude" to "Pin the pickup on the map.", "description" to "Too short."), failure.fieldErrors)
    }

    @Test
    fun `conflicts say what the server said, overload and crashes say something calmer`() {
        answer(409, """{"message":"This errand already has a rider."}""")
        assertEquals("This errand already has a rider.", failure { api.errands() }.message)
        answer(429, """{"message":"Too Many Attempts."}""")
        assertEquals("Too many tries. Wait a minute and try again.", failure { api.errands() }.message)
        answer(500, "<html>nginx</html>")
        assertEquals("Komyuter is having trouble right now. Try again in a moment.", failure { api.errands() }.message)
    }

    @Test
    fun `a call that may answer with nothing still reports a failure`() = runBlocking {
        answer(204, "")
        assertNull(apiCall { api.activeErrand() }.body())
        // Not "you carry no errand": the server couldn't say.
        answer(500, "")
        assertEquals(500, failure { api.activeErrand() }.status)
        answer(409, """{"message":"Try later."}""")
        assertEquals("Try later.", failure { api.deleteSavedPlace(4) }.message)
    }

    @Test
    fun `no connection and a Wi-Fi sign-in page are failures, not crashes`() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertTrue(failure { api.errands() }.unreachable)
        answer(200, "<html>Sign in to Free WiFi</html>")
        assertTrue(failure { api.errands() }.unreachable)
        answer(200, """[{"id":1}]""")
        assertTrue(failure { api.errands() }.unreachable)
    }

    @Test
    fun `an errand from a newer server still opens, with a withheld number left out`() = runBlocking {
        answer(200, """[{"id":3,"code":"PT-1003","category":"teleport","status":"assigned","description":"x","brand_new":{"a":1},
            "pickup":{"area":"Baguio City","service_area_id":1},"dropoff":{"area":"La Trinidad","service_area_id":2},
            "agreed_fee":9000,"posted_at":"2026-12-23T06:00:00+00:00",
            "rider":{"id":9,"name":"Jun","mobile":null,"prefers_messages":true,"plate_number":"NBC 1234"},
            "photos":[{"id":1,"kind":"hologram","added_at":"2026-12-23T06:00:00+00:00"}]}]""")
        val errand = api.errands().single().toErrand()
        assertEquals(ErrandCategory.Custom, errand.category)
        assertEquals(Money.pesos(90), errand.agreedFee)
        assertNull(errand.rider!!.phone)
        assertTrue(errand.rider!!.prefersMessages)
        assertTrue(errand.photos.isEmpty())
        assertFalse(errand.canMessage)
    }

    @Test
    fun `the server's rates and limits replace the app's`() = runBlocking {
        answer(200, """{"fees":{"base":8000,"base_meters":1000,"per_km":1500,"extras":{"pabili":2000,"teleport":1}},
            "items":{"max_weight_kg":10,"max_side_cm":40,"max_value":300000,"max_purchase_budget":200000}}""")
        val rules = api.errandRules().toRules()
        assertEquals(Money.pesos(130), rules.fees.suggest(3_000.0, ErrandCategory.Pabili))
        assertEquals(Money.pesos(2_000), rules.items.maxPurchaseBudget)
    }
}
