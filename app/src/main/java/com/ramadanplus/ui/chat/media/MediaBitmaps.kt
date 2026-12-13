package com.ramadanplus.ui.chat.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import java.io.File

/**
 * Turning the bytes the session fetched into something a bubble can draw.
 *
 * The media endpoint refuses anyone who is not in the conversation, so nothing here takes a URL:
 * the bytes arrive through the session's own loader and this file only reads them. A decode that
 * fails returns null and the row says it could not load rather than drawing a broken picture.
 */
object MediaBitmaps {

    fun decode(bytes: ByteArray?): Bitmap? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
    }

    /** The picture's own ratio, read from its header without decoding the pixels. */
    fun aspectOf(bytes: ByteArray?): Float? {
        if (bytes == null || bytes.isEmpty()) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
        val width = options.outWidth
        val height = options.outHeight
        if (width <= 0 || height <= 0) return null
        return width.toFloat() / height.toFloat()
    }

    /** M5: the still a video bubble draws before it plays, which is its first frame. */
    fun videoFrame(context: Context, bytes: ByteArray?): Bitmap? = withTempFile(context, bytes, ".mp4") { path ->
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** M5: the length of a video whose message did not carry one in its metadata. */
    fun videoDurationMs(context: Context, bytes: ByteArray?): Long? = withTempFile(context, bytes, ".mp4") { path ->
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Writes the bytes where a player can read them, and returns the path.
     *
     * MediaPlayer reads a file or a URL and the URL needs the session's header, so the bytes go to
     * the app's cache first. The caller deletes the file when it is done with it.
     */
    fun writeTemp(context: Context, bytes: ByteArray?, suffix: String): String? {
        if (bytes == null || bytes.isEmpty()) return null
        val file = runCatching { File.createTempFile("media-", suffix, context.cacheDir) }.getOrNull()
            ?: return null
        return try {
            file.writeBytes(bytes)
            file.absolutePath
        } catch (failure: Exception) {
            file.delete()
            null
        }
    }

    fun deleteTemp(path: String?) {
        if (path == null) return
        runCatching { File(path).delete() }
    }

    private fun <T> withTempFile(
        context: Context,
        bytes: ByteArray?,
        suffix: String,
        block: (String) -> T?,
    ): T? {
        val path = writeTemp(context, bytes, suffix) ?: return null
        return try {
            block(path)
        } catch (failure: Exception) {
            null
        } finally {
            deleteTemp(path)
        }
    }
}
