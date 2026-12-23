package com.patulod.core.testing

import android.content.Context
import com.patulod.core.auth.Session
import com.patulod.core.database.CachedErrand
import com.patulod.core.database.CachedErrandDao
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.rules.ExternalResource

/** One request the app made: "POST errands/7/confirm", and what it sent. */
data class Sent(val line: String, val body: String, val authorization: String?)

/**
 * A pretend Komyuter API on this computer, for the length of one test. Say
 * what it answers with [on]; anything else is a 404. View models run on
 * [Dispatchers.Unconfined], so wait for what they show with [eventually].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FakeApi : ExternalResource() {
    private val server = MockWebServer()
    private val answers = ConcurrentHashMap<String, () -> MockResponse>()
    val sent = CopyOnWriteArrayList<Sent>()

    override fun before() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        FakeKeystore.install()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty().removePrefix("/api/v1/").substringBefore('?')
                val line = "${request.method} $path"
                sent += Sent(line, request.body.readUtf8(), request.getHeader("Authorization"))
                return answers[line]?.invoke() ?: MockResponse().setResponseCode(404).setBody("""{"message":"No $line in this test"}""")
            }
        }
        server.start()
    }

    override fun after() {
        server.shutdown()
        Dispatchers.resetMain()
    }

    fun on(line: String, body: String = "", status: Int = if (body.isEmpty()) 204 else 200) {
        answers[line] = { MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body) }
    }

    fun sentTo(line: String): List<Sent> = sent.filter { it.line == line }

    /** The server stops answering, as when the phone loses its connection. */
    fun goOffline() = server.shutdown()

    fun session(context: Context): Session = Session(context, server.url("/api/v1/").toString(), "Test")

    /** A session signed in as [user], through the real sign-in call. */
    fun signedIn(context: Context, user: String): Session {
        on("POST auth/verify", """{"token":"test-token","is_new":false,"user":$user}""")
        return session(context).also { runBlocking { it.verify("ana@example.com", "123456") } }
    }
}

/** Waits for work on other threads to show, up to five seconds. */
fun eventually(what: String, condition: () -> Boolean) {
    val until = System.currentTimeMillis() + 5_000
    while (!condition()) {
        if (System.currentTimeMillis() > until) throw AssertionError("Never happened: $what")
        Thread.sleep(10)
    }
}

/** The errand cache's table, in memory. */
class FakeErrandDao : CachedErrandDao {
    private val rows = CopyOnWriteArrayList<CachedErrand>()

    override suspend fun list(userId: Long, scope: String) =
        rows.filter { it.userId == userId && it.scope == scope }.sortedBy { it.position }

    override suspend fun clear(userId: Long, scope: String) {
        rows.removeAll { it.userId == userId && it.scope == scope }
    }

    override suspend fun insertAll(rows: List<CachedErrand>) {
        this.rows.addAll(rows)
    }

    override suspend fun clearAll() = rows.clear()
}

/** The API's JSON, as short as the apps can read it. */
object Json {
    fun user(id: Long = 7, rider: String = "null") =
        """{"id":$id,"name":"Ana Santos","email":"ana@example.com","mobile":"+639171234567","roles":["customer"],"profile_complete":true,"rider":$rider}"""

    fun errand(id: Long, status: String = "open", more: String = "") =
        """{"id":$id,"code":"PT-${1000 + id}","category":"parcel","status":"$status","description":"Documents",
           "pickup":{"label":"Office","address":"Session Rd","area":"Baguio City","service_area_id":1,"latitude":16.41312,"longitude":120.59666},
           "dropoff":{"label":"Home","address":"Kayang St","area":"Baguio City","service_area_id":1,"latitude":16.41458,"longitude":120.59445},
           "payment_method":"cash","posted_at":"2026-12-23T06:00:00+00:00"$more}"""

    /** A square around the middle of Baguio. */
    const val AREAS =
        """[{"id":1,"name":"Baguio City","slug":"baguio-city","boundary":{"type":"Polygon","coordinates":[[[120.55,16.37],[120.63,16.37],[120.63,16.43],[120.55,16.43],[120.55,16.37]]]}}]"""
}
