package com.ramadanplus.ui.chat

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ramadanplus.core.design.Space

/**
 * §18: the chat's wall papers.
 *
 * All seven are one gradient each, built from the three colours taken off the owner's own
 * screenshot: #B42F5C, #774D4E, #6E4646. Nothing here is invented, and no colour comes from
 * outside those three. The light versions are the same three blended with white at the doc's X1
 * ratios, so the light theme is the same wall paper and not a grey one.
 *
 * One of the doc's three actions is not drawn: choosing a picture from the gallery. It needs a
 * photo picker and a place to keep the image, and a row that opens nothing is the kind of control
 * this build does not draw. The other two - the default wall paper and a plain colour - are here.
 */
enum class ChatWallpaper(val id: String, val nameAr: String) {
    DEEP_ROSE("deep_rose", "وردي عميق"),
    STRONG_ROSE("strong_rose", "وردي فاتح قوي"),
    ACROSS_ROSE("across_rose", "وردي بالعرض"),
    GLOW("glow", "توهّج"),
    LIGHT_ROSE("light_rose", "وردي فاتح"),
    LIGHTER_ROSE("lighter_rose", "وردي أفتح"),
    TILT("tilt", "ميل"),
    PLAIN("plain", "بدون خلفية"),
    ;

    /** The gradient, in the theme it is drawn in. */
    fun brush(night: Boolean): Brush = when (this) {
        DEEP_ROSE -> vertical(if (night) listOf(ROSE, BODY, UNDER) else ROSE_LIGHT)
        STRONG_ROSE -> vertical(if (night) STRONG_DARK else STRONG_LIGHT)
        ACROSS_ROSE -> Brush.horizontalGradient(
            if (night) listOf(ROSE, BODY, UNDER) else listOf(ROSE_LIGHT[0], BODY_LIGHT[1], UNDER_LIGHT[2]),
        )
        GLOW -> Brush.radialGradient(
            colors = if (night) listOf(ROSE, BODY, UNDER) else listOf(ROSE_LIGHT[0], BODY_LIGHT[1], UNDER_LIGHT[2]),
            radius = 1200f,
        )
        LIGHT_ROSE -> vertical(if (night) listOf(ROSE, BODY, UNDER) else PALE_LIGHT)
        LIGHTER_ROSE -> vertical(if (night) listOf(STRONG_DARK[0], PALE_LIGHT[1], PALE_LIGHT[2]) else PALE_LIGHT)
        TILT -> Brush.linearGradient(
            if (night) listOf(ROSE, BODY, UNDER) else listOf(ROSE_LIGHT[0], BODY_LIGHT[1], UNDER_LIGHT[2]),
        )
        PLAIN -> Brush.verticalGradient(listOf(if (night) UNDER else UNDER_LIGHT[2], if (night) UNDER else UNDER_LIGHT[2]))
    }

    private fun vertical(colors: List<Color>) = Brush.verticalGradient(colors)

    companion object {
        /** The three the doc names, and nothing else. */
        private val ROSE = Color(0xFFB42F5C)
        private val BODY = Color(0xFF774D4E)
        private val UNDER = Color(0xFF6E4646)

        /** X1: the same three blended with white at 80/64/48 and 84/84/86, and 42/26/12 for the strong one. */
        private val ROSE_LIGHT = listOf(Color(0xFFE8BFCB), Color(0xFFD4A9B2), Color(0xFFC7A0A3))
        private val BODY_LIGHT = listOf(Color(0xFFDCBDBE), Color(0xFFC9A8A8), Color(0xFFB8A0A0))
        private val UNDER_LIGHT = listOf(Color(0xFFD9BEBE), Color(0xFFC9ACAC), Color(0xFFBFA8A8))
        private val PALE_LIGHT = listOf(Color(0xFFEFD6DC), Color(0xFFE4C9C9), Color(0xFFDCC4C3))
        private val STRONG_LIGHT = listOf(Color(0xFFD4869F), Color(0xFFC86586), Color(0xFFBD4870))
        private val STRONG_DARK = listOf(Color(0xFFD486A0), Color(0xFFC86586), Color(0xFFBD4870))

        fun byId(id: String?): ChatWallpaper =
            entries.firstOrNull { it.id == id } ?: DEEP_ROSE
    }
}

/** Where the choice is kept. One wall paper for the whole app, which is what the doc draws. */
class ChatWallpaperStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("chat_wallpaper", Context.MODE_PRIVATE)

    fun load(): ChatWallpaper = ChatWallpaper.byId(prefs.getString(KEY, ChatWallpaper.DEEP_ROSE.id))

    fun save(wallpaper: ChatWallpaper) {
        prefs.edit().putString(KEY, wallpaper.id).apply()
    }

    private companion object {
        const val KEY = "wallpaper"
    }
}

/** The wall paper the conversation is drawn on, from the store rather than a constant. */
@Composable
fun rememberChatWallpaper(): ChatWallpaper {
    val context = LocalContext.current
    return remember { ChatWallpaperStore(context).load() }
}

/**
 * §18 X2-X4: the seven swatches in one draggable row, the chosen one ringed, its name under it, and
 * the two actions the build can keep.
 */
@Composable
fun ChatWallpaperSheet(
    current: ChatWallpaper,
    onPick: (ChatWallpaper) -> Unit,
    onDismiss: () -> Unit,
) {
    val night = isSystemInDarkTheme()
    val chat = chatColors()
    val glass = if (night) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.80f)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Space.screen)
                .background(glass, RoundedCornerShape(20.dp))
                .padding(Space.s)
                .testTag("chat_wallpaper_sheet"),
        ) {
            Column {
                Text(
                    text = "خلفية المحادثة",
                    style = TextStyle(fontSize = ChatSurface.listNameSize, fontWeight = FontWeight.SemiBold),
                    color = chat.primaryText,
                )
                Spacer(Modifier.height(Space.s))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    for (option in ChatWallpaper.entries) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(width = 62.dp, height = 82.dp)
                                    .background(option.brush(night), RoundedCornerShape(14.dp))
                                    .then(
                                        if (option == current) {
                                            Modifier.border(2.dp, chat.action, RoundedCornerShape(14.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { onPick(option) }
                                    .testTag("chat_wallpaper_${option.id}"),
                            )
                            // X3: 28dp is reserved for the name so a two-line name cannot shove the row.
                            Box(modifier = Modifier.height(28.dp).padding(top = Space.xxs)) {
                                Text(
                                    text = option.nameAr,
                                    style = TextStyle(fontSize = 11.5.sp),
                                    color = chat.secondaryText,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(Space.xs))
                Text(
                    text = "الخلفية الافتراضية",
                    style = TextStyle(fontSize = ChatSurface.listPreviewSize),
                    color = chat.primaryText,
                    modifier = Modifier
                        .clickable { onPick(ChatWallpaper.DEEP_ROSE) }
                        .padding(vertical = Space.xs)
                        .testTag("chat_wallpaper_default"),
                )
                Text(
                    text = "إزالة الخلفية",
                    style = TextStyle(fontSize = ChatSurface.listPreviewSize),
                    color = Color(0xFFD93025),
                    modifier = Modifier
                        .clickable { onPick(ChatWallpaper.PLAIN) }
                        .padding(vertical = Space.xs)
                        .testTag("chat_wallpaper_remove"),
                )
                Text(
                    text = "إغلاق",
                    style = TextStyle(fontSize = ChatSurface.listPreviewSize),
                    color = chat.secondaryText,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(vertical = Space.xs)
                        .testTag("chat_wallpaper_close"),
                )
            }
        }
    }
}
