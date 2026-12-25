package com.patulod.customer.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** This app's file in FileProvider's terms. A class of its own, as the camera already uses the plain one. */
class UpdateFileProvider : FileProvider()

/** One published version of this app, as the website's app-version.json describes it. */
@Serializable
data class Release(
    val versionCode: Int,
    val version: String,
    val file: String,
    val bytes: Long,
    val sha256: String,
)

@Serializable
private data class Published(val customer: Release)

/** Where an update stands. Home shows a prompt for all but [None]. */
sealed interface UpdateState {
    data object None : UpdateState

    data class Available(val release: Release) : UpdateState

    data class Downloading(val release: Release, val percent: Int) : UpdateState

    data class Failed(val release: Release) : UpdateState

    /** Downloaded and checked. Android's installer does the rest. */
    data class Ready(val release: Release, val file: File) : UpdateState
}

/**
 * Updates for people who installed the app from komyuter.com. The website says
 * what the newest version is (app-version.json, written by
 * deploy/publish-apps.sh and live from the next deploy). When that's newer
 * than this one, the app downloads it and hands it to Android's installer,
 * which asks the person, and refuses anything not signed with Komyuter's key.
 *
 * Off ([enabled] false) in every other build: Google Play updates the apps it
 * installs, and doesn't allow them to do it themselves.
 */
class AppUpdates(
    context: Context,
    baseUrl: String,
    private val installed: Int,
    private val enabled: Boolean,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private val context = context.applicationContext
    private val site: HttpUrl = baseUrl.toHttpUrl()
    private val folder = File(this.context.cacheDir, "updates")
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }

    /** The download carries on while the person uses the rest of the app. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.None)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    /** Not before this moment on [clock]: just checked, or told "Later". */
    @Volatile
    private var nextCheck = Long.MIN_VALUE

    /** The installer takes a second to appear. Taps on "Install" until then mustn't open another. */
    private var installerDue = Long.MIN_VALUE

    /** Looks for a newer version, unless it did a moment ago. Home calls it each time it comes to the screen. */
    fun look() {
        if (enabled) scope.launch { check() }
    }

    /** Asks the website what's newest. Says nothing when that fails: the next look tries again. */
    internal suspend fun check() {
        if (!enabled || _state.value != UpdateState.None || clock() < nextCheck) return
        nextCheck = clock() + CHECK_EVERY
        val release = withContext(Dispatchers.IO) { runCatching { newest() }.getOrNull() }
        if (release == null) {
            nextCheck = Long.MIN_VALUE
            return
        }
        if (release.versionCode <= installed) {
            withContext(Dispatchers.IO) { folder.deleteRecursively() }
            return
        }
        val file = fileOf(release)
        val downloaded = withContext(Dispatchers.IO) { file.exists() && file.sha256() == release.sha256 }
        val found = if (downloaded) UpdateState.Ready(release, file) else UpdateState.Available(release)
        _state.compareAndSet(UpdateState.None, found)
    }

    fun download() {
        val release = when (val now = _state.value) {
            is UpdateState.Available -> now.release
            is UpdateState.Failed -> now.release
            else -> return
        }
        _state.value = UpdateState.Downloading(release, 0)
        scope.launch {
            _state.value = try {
                UpdateState.Ready(release, fetch(release))
            } catch (_: IOException) {
                UpdateState.Failed(release)
            }
        }
    }

    /** Puts it off until tomorrow, or until the app is next started afresh. */
    fun later() {
        nextCheck = clock() + ASK_AGAIN
        _state.value = UpdateState.None
    }

    /**
     * Opens Android's installer on the downloaded file. The first time, it
     * asks the person to allow installs from Komyuter. [from] is the activity.
     */
    fun install(from: Context) {
        val ready = _state.value as? UpdateState.Ready ?: return
        if (clock() < installerDue) return
        installerDue = clock() + INSTALLER_OPENS
        // Android may have cleared the cache since.
        if (!ready.file.exists()) {
            _state.value = UpdateState.Available(ready.release)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", ready.file)
        try {
            from.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            )
        } catch (_: ActivityNotFoundException) {
            _state.value = UpdateState.Failed(ready.release)
        }
    }

    private fun newest(): Release {
        val request = Request.Builder()
            .url(site.newBuilder().encodedPath("/app-version.json").build())
            .cacheControl(CacheControl.FORCE_NETWORK)
            .build()
        return http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val release = json.decodeFromString<Published>(response.body!!.string()).customer
            // It becomes a path on this phone, so nothing but a plain name.
            if (!release.file.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]*\\.apk"))) throw SerializationException("Bad file name")
            release
        }
    }

    private fun fetch(release: Release): File {
        folder.deleteRecursively()
        if (!folder.mkdirs()) throw IOException("No folder")
        val part = File(folder, "part")
        val request = Request.Builder().url(site.newBuilder().encodedPath("/downloads/${release.file}").build()).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            part.outputStream().use { out ->
                val input = response.body!!.byteStream()
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    done += read
                    if (done > release.bytes) throw IOException("Longer than published")
                    _state.value = UpdateState.Downloading(release, (done * 100 / release.bytes).toInt())
                }
            }
        }
        if (part.sha256() != release.sha256) throw IOException("Not the published file")
        return fileOf(release).also { if (!part.renameTo(it)) throw IOException("Can't rename") }
    }

    private fun fileOf(release: Release) = File(folder, release.file)

    private fun File.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        val INSTALLER_OPENS = TimeUnit.SECONDS.toMillis(3)
        val CHECK_EVERY = TimeUnit.MINUTES.toMillis(15)
        val ASK_AGAIN = TimeUnit.DAYS.toMillis(1)
    }
}
