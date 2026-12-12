package com.ramadanplus.ui.media

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.media.MediaTypes

/**
 * What a picture has to be before it is uploaded, checked on the phone.
 *
 * The service checks the bytes itself and is the authority; this is the same rule applied early so a
 * person learns their file is too large or is not an image before spending their data on it. The
 * sentences are Arabic because they are read by a person, not by a log.
 */
object AvatarRules {

    const val MAX_BYTES: Int = MediaTypes.MAX_IMAGE_BYTES

    /** What is wrong with this file, or null when it can be sent. */
    fun problem(bytes: ByteArray, declaredMime: String?): String? {
        if (bytes.isEmpty()) return "الملف فاضي. اختار صورة تانية."
        if (bytes.size > MAX_BYTES) {
            val mb = MAX_BYTES / (1024 * 1024)
            return "الصورة كبيرة: الحد $mb ميجابايت."
        }
        val real = MediaTypes.sniff(bytes)
            ?: return "الملف ده مش صورة. اختار صورة JPG أو PNG أو WebP."
        if (real !in MediaTypes.allowedMime(MediaTypes.IMAGE)) {
            return "نوع الصورة مش مدعوم. JPG أو PNG أو WebP بس."
        }
        // The declared type is only a claim; a file that lies about itself is refused here for the
        // same reason the server refuses it.
        if (declaredMime != null && declaredMime !in MediaTypes.allowedMime(MediaTypes.IMAGE)) {
            return "نوع الصورة مش مدعوم. JPG أو PNG أو WebP بس."
        }
        return null
    }

    fun fileNameFor(bytes: ByteArray): String = when (MediaTypes.sniff(bytes)) {
        "image/png" -> "avatar.png"
        "image/webp" -> "avatar.webp"
        else -> "avatar.jpg"
    }
}

/**
 * The media id behind a picture URL, which is what `avatar_media_id` takes.
 *
 * The server builds `.../media/<id>` and the client has no other way back to the id, so the last
 * segment is read from the URL it was given. A URL with nothing after the slash answers null and the
 * old file is simply left alone - deleting the wrong thing is worse than leaving a file behind.
 */
fun mediaIdFromUrl(url: String?): String? {
    val trimmed = url?.trim()?.trimEnd('/') ?: return null
    val last = trimmed.substringAfterLast('/').substringBefore('?')
    // A URL that ends at the collection - `.../media` with no id - has no id to give back. The first
    // version returned the word "media" here, which would have deleted the wrong thing.
    if (last.isBlank() || last == "media" || last.length >= 128) return null
    return last
}

/** A picture read through the session, decoded once and remembered for this screen. */
class AvatarImageLoader(private val media: MediaApi) {

    private val cache = mutableMapOf<String, ImageBitmap?>()

    suspend fun load(url: String): ImageBitmap? {
        cache[url]?.let { return it }
        val bytes = when (val answer = media.download(url)) {
            is com.ramadanplus.data.DataResult.Success -> answer.value
            is com.ramadanplus.data.DataResult.Failure -> null
        }
        val decoded = bytes?.let { decodeScaled(it, 256) }
        cache[url] = decoded
        return decoded
    }

    private fun decodeScaled(bytes: ByteArray, maxSide: Int): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxSide && bounds.outHeight / (sample * 2) >= maxSide) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }
}

/**
 * A round picture, or the person's first letter while there is none.
 *
 * A picture is read through the session rather than handed to an image loader: media URLs are not
 * public, and an anonymous fetch would answer 404 rather than a picture.
 */
@Composable
fun AvatarCircle(
    url: String?,
    media: MediaApi,
    size: Dp,
    fallbackText: String,
    tag: String,
) {
    val loader = remember(media) { AvatarImageLoader(media) }
    var picture by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        picture = url?.takeIf { it.isNotBlank() }?.let { loader.load(it) }
    }
    Box(
        modifier = Modifier
            .size(size)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CircleShape)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        val image = picture
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.size(size).testTag("${tag}_picture"),
            )
        } else {
            Text(
                text = fallbackText.trim().take(1).ifBlank { "؟" },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * The row under a picture: change it, remove it, and whatever the last attempt said.
 *
 * The picker is the system's own photo picker, so the app never asks for permission to read a
 * person's whole gallery: it is handed the one picture they chose and nothing else.
 */
@Composable
fun AvatarControls(
    currentUrl: String?,
    busy: Boolean,
    message: String?,
    messageIsError: Boolean,
    onPick: (Uri) -> Unit,
    onRemove: () -> Unit,
    tagPrefix: String,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPick(uri)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                enabled = !busy,
                modifier = Modifier.testTag("${tagPrefix}_change"),
            ) { Text(if (currentUrl == null) "حط صورة" else "غيّر الصورة") }
            if (currentUrl != null) {
                TextButton(
                    onClick = onRemove,
                    enabled = !busy,
                    modifier = Modifier.testTag("${tagPrefix}_remove"),
                ) { Text("امسح الصورة") }
            }
        }
        if (busy) {
            Text(
                text = "جارٍ الرفع…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("${tagPrefix}_busy"),
            )
        }
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = if (messageIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("${tagPrefix}_message"),
            )
        }
    }
}
