package com.ramadanplus.ui.statuses

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.ui.media.AvatarCircle

/**
 * One avatar inside its status ring: 3dp of green when there is something unopened, grey when there
 * is not, exactly as §٢٣ U2 draws it.
 *
 * The ring is a border on a box the size of the avatar plus the ring, so the picture itself stays the
 * size the reference asks for and the ring sits outside it rather than eating into it.
 */
@Composable
internal fun StatusRing(
    url: String?,
    media: MediaApi,
    avatar: Dp,
    unseen: Boolean,
    fallbackText: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val night = isSystemInDarkTheme()
    val colour = when {
        unseen -> StatusesSkin.ringNew
        night -> StatusesSkin.ringSeenDark
        else -> StatusesSkin.ringSeenLight
    }
    Box(
        modifier = modifier
            .size(avatar + StatusesSkin.ring * 2)
            .border(StatusesSkin.ring, colour, CircleShape)
            .padding(StatusesSkin.ring),
        contentAlignment = Alignment.Center,
    ) {
        AvatarCircle(
            url = url,
            media = media,
            size = avatar,
            fallbackText = fallbackText,
            tag = "${tag}_avatar",
        )
    }
}
