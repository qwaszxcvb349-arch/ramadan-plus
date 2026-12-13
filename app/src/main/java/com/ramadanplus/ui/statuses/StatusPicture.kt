package com.ramadanplus.ui.statuses

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The picture of a status that has one.
 *
 * A picture status was drawn as a card with the word «صورة» in it: the screen said what it was not
 * showing, and the file was never fetched even though the server had already sent its
 * `media_url`. This draws the file itself.
 *
 * It is read through the session, not handed to an image loader: a status picture's URL is not
 * public, and an anonymous fetch answers 404 rather than a picture. The same reason the chat's
 * avatar loader takes the [MediaApi].
 *
 * The decode is sampled down, so a 12-megapixel phone photo does not land in memory at full size
 * just to fill one screen.
 */
@Composable
internal fun StatusPicture(
    url: String,
    media: MediaApi,
    modifier: Modifier = Modifier,
    contentDescription: String = "صورة الحالة",
) {
    var picture by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url, media) {
        picture = null
        failed = false
        when (val answer = media.download(url)) {
            is DataResult.Success -> {
                val decoded = withContext(Dispatchers.IO) { decodeScaled(answer.value, MAX_SIDE) }
                picture = decoded
                failed = decoded == null
            }
            is DataResult.Failure -> failed = true
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(StatusesSkin.statRadius))
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val image = picture
        when {
            image != null -> Image(
                bitmap = image,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(
                        if (image.height > 0) image.width.toFloat() / image.height.toFloat() else 1f,
                    ),
            )

            failed -> Text(
                text = "الصورة مش راضية تتحمّل.",
                fontSize = StatusesSkin.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Space.card).testTag("status_picture_failed"),
            )

            else -> Text(
                text = "بنجيب الصورة…",
                fontSize = StatusesSkin.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Space.card).testTag("status_picture_loading"),
            )
        }
    }
}

/** The longest side a decoded status picture is kept at: one screen's worth, not a camera roll. */
private const val MAX_SIDE = 1440

/** Decode at a power-of-two sample, so a large photo costs memory in proportion to what is shown. */
private fun decodeScaled(bytes: ByteArray, maxSide: Int): ImageBitmap? {
    if (bytes.isEmpty()) return null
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
