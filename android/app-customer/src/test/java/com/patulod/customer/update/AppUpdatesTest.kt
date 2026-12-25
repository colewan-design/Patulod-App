package com.patulod.customer.update

import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class AppUpdatesTest {
    private val server = MockWebServer()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val apk = ByteArray(200_000) { (it % 251).toByte() }
    private var now = 0L

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.shutdown()

    private fun updates(installed: Int = 3, enabled: Boolean = true) =
        AppUpdates(context, server.url("/api/v1/").toString(), installed, enabled, clock = { now })

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun publish(code: Int, file: String = "komyuter-customer-0.4.0.apk", sha256: String = sha256(apk)) = server.enqueue(
        MockResponse().setBody(
            """{ "customer": { "versionCode": $code, "version": "0.4.0", "file": "$file", "bytes": ${apk.size}, "sha256": "$sha256" } }""",
        ),
    )

    private suspend fun AppUpdates.settled() = withTimeout(10_000) { state.first { it !is UpdateState.Downloading } }

    @Test
    fun `a newer version is offered, downloaded and checked`() = runBlocking {
        publish(4)
        val updates = updates()
        updates.check()
        assertTrue(updates.state.value is UpdateState.Available)
        assertEquals("/app-version.json", server.takeRequest().path)

        server.enqueue(MockResponse().setBody(Buffer().write(apk)))
        updates.download()
        val ready = updates.settled() as UpdateState.Ready
        assertArrayEquals(apk, ready.file.readBytes())
        assertEquals("/downloads/komyuter-customer-0.4.0.apk", server.takeRequest().path)

        // After a restart it isn't downloaded twice.
        publish(4)
        val restarted = updates()
        restarted.check()
        assertTrue(restarted.state.value is UpdateState.Ready)

        // Once installed, the file goes.
        publish(4)
        updates(installed = 4).check()
        assertFalse(ready.file.exists())
    }

    @Test
    fun `this version and older ones aren't offered`() = runBlocking {
        for (code in listOf(3, 2)) {
            publish(code)
            val updates = updates()
            updates.check()
            assertEquals(UpdateState.None, updates.state.value)
        }
    }

    @Test
    fun `a file that isn't the published one is refused, and can be tried again`() = runBlocking {
        publish(4, sha256 = sha256(byteArrayOf(1)))
        val updates = updates()
        updates.check()
        server.enqueue(MockResponse().setBody(Buffer().write(apk)))
        updates.download()
        assertTrue(updates.settled() is UpdateState.Failed)
        assertEquals(emptyList<File>(), File(context.cacheDir, "updates").listFiles().orEmpty().filter { it.name.endsWith(".apk") })
        server.enqueue(MockResponse().setResponseCode(503))
        updates.download()
        assertTrue(updates.settled() is UpdateState.Failed)
    }

    @Test
    fun `no answer, a web page or a path as the file name changes nothing, and the next look asks again`() = runBlocking {
        val updates = updates()
        server.enqueue(MockResponse().setResponseCode(500))
        updates.check()
        server.enqueue(MockResponse().setBody("<!doctype html>"))
        updates.check()
        publish(4, file = "../databases/x.apk")
        updates.check()
        assertEquals(UpdateState.None, updates.state.value)
        publish(4)
        updates.check()
        assertTrue(updates.state.value is UpdateState.Available)
    }

    @Test
    fun `later puts it off for a day`() = runBlocking {
        publish(4)
        val updates = updates()
        updates.check()
        updates.later()
        updates.check()
        assertEquals(UpdateState.None, updates.state.value)
        now += TimeUnit.DAYS.toMillis(1)
        publish(4)
        updates.check()
        assertTrue(updates.state.value is UpdateState.Available)
    }

    @Test
    fun `other builds never ask`() = runBlocking {
        val updates = updates(enabled = false)
        updates.check()
        assertEquals(0, server.requestCount)
    }
}
