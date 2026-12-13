package com.ramadanplus.ui.chat.media

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * M6: the video plays inside the bubble, not on another screen.
 *
 * Two choices are worth naming. The view is a [TextureView] and not a `VideoView`: a `SurfaceView`
 * is drawn in its own layer and ignores the rounded clip a bubble applies, so the corners would
 * square off the moment the video started. And the file is written to the cache off the main
 * thread before the player is built, so a long clip does not stall the conversation while it is
 * copied.
 */
class BubbleVideoPlayer {

    private var player: MediaPlayer? = null
    private var surface: Surface? = null

    /** Builds the player over an already written file. Playback starts as soon as it is prepared. */
    fun start(
        path: String,
        texture: TextureView,
        onEnded: () -> Unit,
        onError: () -> Unit,
    ): Boolean {
        stop()
        val textureSurface = texture.surfaceTexture ?: return false
        return try {
            val created = MediaPlayer()
            val attached = Surface(textureSurface)
            created.setDataSource(path)
            created.setSurface(attached)
            created.isLooping = false
            created.setOnPreparedListener { prepared -> prepared.start() }
            created.setOnCompletionListener {
                stop()
                onEnded()
            }
            created.setOnErrorListener { _, _, _ ->
                stop()
                onError()
                true
            }
            created.setOnVideoSizeChangedListener { _, width, height ->
                fitCenter(texture, width, height)
            }
            created.prepareAsync()
            player = created
            surface = attached
            true
        } catch (failure: Exception) {
            release()
            false
        }
    }

    fun stop() {
        val active = player
        player = null
        runCatching { active?.stop() }
        runCatching { active?.release() }
        surface?.release()
        surface = null
    }

    fun release() = stop()

    /**
     * The player does not scale a TextureView, so the frame is fitted by hand: scaled to the
     * smaller of the two ratios and centred, never stretched.
     */
    private fun fitCenter(texture: TextureView, videoWidth: Int, videoHeight: Int) {
        val viewWidth = texture.width.toFloat()
        val viewHeight = texture.height.toFloat()
        if (videoWidth <= 0 || videoHeight <= 0 || viewWidth <= 0f || viewHeight <= 0f) return
        val scale = minOf(viewWidth / videoWidth.toFloat(), viewHeight / videoHeight.toFloat())
        val dx = (viewWidth - videoWidth * scale) / 2f
        val dy = (viewHeight - videoHeight * scale) / 2f
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(dx, dy)
        }
        texture.setTransform(matrix)
    }
}

/**
 * The playing surface of one video bubble.
 *
 * It owns the player for as long as it is on screen: leaving the row, scrolling it away or closing
 * the conversation releases the player and deletes the copied file, so a watched video leaves
 * nothing behind.
 */
@Composable
fun InBubbleVideo(
    bytes: ByteArray,
    modifier: Modifier = Modifier,
    onEnded: () -> Unit = {},
    onError: () -> Unit = {},
) {
    val context = LocalContext.current
    val player = remember { BubbleVideoPlayer() }
    val ended by rememberUpdatedState(onEnded)
    val failed by rememberUpdatedState(onError)
    var source by remember(bytes) { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(bytes) {
        source = withContext(Dispatchers.IO) { MediaBitmaps.writeTemp(context, bytes, ".mp4") }
    }

    DisposableEffect(source) {
        onDispose {
            player.release()
            MediaBitmaps.deleteTemp(source)
        }
    }

    val path = source
    if (path == null) {
        // The file is still being copied: the bubble keeps its own shape and draws nothing over it.
        Box(modifier = modifier)
        return
    }

    AndroidView(
        factory = { ctx ->
            val view = TextureView(ctx)
            view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                    player.start(path, view, onEnded = { ended() }, onError = { failed() })
                }

                override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                    player.stop()
                    return true
                }

                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
            view
        },
        modifier = modifier,
    )
}
