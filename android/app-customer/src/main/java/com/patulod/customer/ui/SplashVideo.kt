package com.patulod.customer.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import com.patulod.core.designsystem.StatusBarIcons
import com.patulod.customer.R
import kotlinx.coroutines.delay
import java.io.IOException

/** The logo has settled by 5.0 s. The rest of the video is a still, so the app takes over from there. */
private const val PLAY_MS = 5_200L

/** A phone that hasn't shown the first frame by now isn't going to: open the app. */
private const val START_TIMEOUT_MS = 2_000L

/**
 * The animated logo (design/brand/motion), shown while the app opens. It has
 * no sound. A tap skips it, and so does leaving the app. A phone that can't
 * play it goes straight on: whatever happens, [onFinished] is called.
 *
 * The logo is black, so the page is the video's own paper in dark theme too.
 */
@Composable
fun SplashVideo(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)
    val paper = colorResource(R.color.splash_paper)
    var playing by remember { mutableStateOf(false) }

    LaunchedEffect(playing) {
        delay(if (playing) PLAY_MS else START_TIMEOUT_MS)
        finish()
    }
    LifecycleStartEffect(Unit) { onStopOrDispose { finish() } }
    StatusBarIcons(darkIcons = true)

    Box(
        Modifier
            .fillMaxSize()
            .background(paper)
            .clickable(interactionSource = null, indication = null, onClickLabel = "Skip") { finish() }
            .semantics { contentDescription = "Komyuter" },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { context -> VideoView(context, onStarted = { playing = true }, onFailed = { finish() }) },
            onRelease = VideoView::release,
            modifier = Modifier
                .aspectRatio(9f / 16f)
                .blendEdges(paper),
        )
    }
}

/**
 * Phones are taller than the video, so paper shows above and below it.
 * Decoders differ by a shade or so: fading into the paper hides the join.
 */
private fun Modifier.blendEdges(paper: Color) = drawWithContent {
    drawContent()
    drawRect(
        Brush.verticalGradient(
            0f to paper,
            0.12f to paper.copy(alpha = 0f),
            0.88f to paper.copy(alpha = 0f),
            1f to paper,
        ),
    )
}

/** Plays res/raw/splash.mp4 once. See-through until the first frame, and it keeps the last one. */
private class VideoView(
    context: Context,
    private val onStarted: () -> Unit,
    private val onFailed: () -> Unit,
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var player: MediaPlayer? = null

    init {
        isOpaque = false
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        val player = MediaPlayer().also { this.player = it }
        val surface = Surface(texture)
        try {
            resources.openRawResourceFd(R.raw.splash).use { player.setDataSource(it) }
            player.setSurface(surface)
            player.setOnPreparedListener { it.start() }
            player.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) onStarted()
                false
            }
            player.setOnErrorListener { _, _, _ ->
                onFailed()
                true
            }
            player.prepareAsync()
        } catch (_: IOException) {
            onFailed()
        } finally {
            surface.release() // The player holds its own reference.
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    fun release() {
        player?.release()
        player = null
    }
}
