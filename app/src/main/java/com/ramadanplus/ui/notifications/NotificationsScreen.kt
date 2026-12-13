package com.ramadanplus.ui.notifications

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.chat.ChatEvent
import com.ramadanplus.ui.chat.ChatColors
import com.ramadanplus.ui.chat.ChatFormat
import com.ramadanplus.ui.chat.ChatRealtimeHub
import com.ramadanplus.ui.chat.ChatSurface
import com.ramadanplus.ui.chat.chatColors
import com.ramadanplus.ui.chat.rememberChatWallpaper
import com.ramadanplus.ui.nav.AppDeps
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * §19 of the skin reference: the in-app notifications, drawn over the conversation's own wallpaper.
 *
 * One screen, one list, every conversation in it (§19 N5). The background is the wall paper the
 * person chose in §18 - the same one the conversation draws - dimmed and blurred, so the screen
 * reads as sitting on top of the chat rather than on a flat colour (§19, N6's replacement for the
 * system notification shade, which an app may not redraw).
 *
 * The numbers are the doc's, and each one names its clause:
 *
 *  - N1 header: the app name with a count under it, and at the other edge the glass "show less"
 *    pill and a ✕.
 *  - N2 card: radius 20, padding 11 top / 13 sides / 13 bottom, 8 between cards, glass.
 *  - N3 inside the card: the app icon at 19, the app name at 10.5 with 0.6 letter spacing, the
 *    relative time at 11.5, the bold line at 15/700 and the text at 15 on a 21 line.
 *  - N4 no buttons on the card: a tap opens the conversation, a horizontal swipe hides the card.
 *
 * The bold line is the sender in a direct chat, which is the doc's own word for it. In a group it
 * is the group's name and the sender's name opens the text line instead: the doc's one line cannot
 * carry both, and a group card titled with a member's name is a card you cannot tell from a direct
 * chat with that member.
 *
 * Two of the doc's numbers cannot be taken literally in Compose, and both are stated rather than
 * quietly changed:
 *
 *  - The card's backdrop blur is not per-card. Compose has no backdrop filter, so the screen's one
 *    background layer is the blurred, saturated wall paper (§19 N2's blur 20 / saturate 1.3) and
 *    the card is the glass that sits on it. The pixels the doc asks for are behind the card either
 *    way; what is missing is a second, independent blur per card.
 *  - `Modifier.blur` only renders from Android 12 (API 31). Below that the wall paper is drawn
 *    sharp and the dim carries the separation on its own, which is why the dim is not decorative.
 *
 * Wiring is the integrator's, not this package's: see the note at the end of this file.
 */
@Composable
fun NotificationsScreen(
    onOpenConversation: (conversationId: String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lang = remember { NoticeLang.of(Locale.getDefault().language) }
    val api = remember(context) { AppDeps.data(context).chat }
    val controller = remember(api) { NotificationsController(api) }
    var state by remember { mutableStateOf<NoticesUiState>(NoticesUiState.Loading) }
    var reloadKey by remember { mutableStateOf(0) }

    // The first read is the only one that blanks the screen. A retry and a live event reload over
    // the cards that are already there, so nothing the person is reading disappears and comes back.
    LaunchedEffect(controller, reloadKey) {
        if (reloadKey == 0) state = NoticesUiState.Loading
        state = controller.load()
    }

    // A message, a deletion or a read changes what a card says. The list is re-read rather than
    // patched: the card's preview, its time and its unread count all come from the same answer.
    DisposableEffect(controller) {
        val listener: (ChatEvent) -> Unit = { event ->
            when (event) {
                is ChatEvent.NewMessage,
                is ChatEvent.MessageDeleted,
                is ChatEvent.ReadReceipt,
                -> reloadKey += 1
                else -> Unit
            }
        }
        ChatRealtimeHub.addListener(listener)
        onDispose { ChatRealtimeHub.removeListener(listener) }
    }

    NotificationsContent(
        state = state,
        lang = lang,
        onOpenConversation = onOpenConversation,
        onClose = onClose,
        onRetry = {
            state = NoticesUiState.Loading
            reloadKey += 1
        },
    )
}

/** The same screen without the wiring, so it can be drawn from a fixed state. */
@Composable
fun NotificationsContent(
    state: NoticesUiState,
    lang: NoticeLang,
    onOpenConversation: (conversationId: String) -> Unit,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val night = isSystemInDarkTheme()
    val colors = chatColors(night)

    // §4's glass, which is the same pane the header's controls use: white at 72% by day, white at
    // 10% with a 14% edge at night. On a blurred wall paper the day version is what keeps the dark
    // text legible and the night version is what keeps the card from reading as a slab.
    val glass = if (night) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.72f)
    val glassEdge = if (night) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f)

    var expanded by remember { mutableStateOf(true) }
    var hidden by remember { mutableStateOf<Set<String>>(emptySet()) }

    // The relative time on a card is a claim that goes stale while the screen is open, so it is
    // re-read once a minute instead of once per visit.
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MINUTE_MILLIS)
            nowMillis = System.currentTimeMillis()
        }
    }

    // The launcher icon the card draws (§19 N3), read once for the whole list rather than per card.
    val launcherIcon = rememberLauncherIcon(APP_ICON_SIZE)
    val cards = (state as? NoticesUiState.Ready)?.cards.orEmpty().filterNot { it.conversationId in hidden }
    val hasOlder = (state as? NoticesUiState.Ready)?.hasOlder == true
    val shown = if (expanded) cards else cards.take(1)
    val unread = cards.count { it.unreadCount > 0 }

    Box(modifier = modifier.fillMaxSize().testTag("screen_notifications")) {
        NotificationsWallpaper()

        Column(modifier = Modifier.fillMaxSize()) {
            NoticesHeader(
                total = cards.size,
                unread = unread,
                collapsible = cards.size > 1,
                expanded = expanded,
                onToggle = { expanded = !expanded },
                onClose = onClose,
                lang = lang,
                colors = colors,
                glass = glass,
                glassEdge = glassEdge,
            )

            when (state) {
                NoticesUiState.Loading -> NoticeLine(
                    text = NotificationsText.loading(lang),
                    color = colors.secondaryText,
                    tag = "notifications_loading",
                )

                NoticesUiState.Empty -> NoticePanel(
                    title = NotificationsText.emptyTitle(lang),
                    body = NotificationsText.emptyBody(lang),
                    actionLabel = null,
                    onAction = {},
                    colors = colors,
                    glass = glass,
                    glassEdge = glassEdge,
                    tag = "notifications_empty",
                )

                is NoticesUiState.Failed -> NoticePanel(
                    title = NotificationsText.failedTitle(lang),
                    // The Arabic line is the app's own reason table; English says the one thing
                    // that is always true, because that table has no English twin yet.
                    body = when (lang) {
                        NoticeLang.Arabic -> ChatFormat.loadErrorLabel(state.error)
                        NoticeLang.English -> NotificationsText.failedBody(lang)
                    },
                    actionLabel = NotificationsText.retry(lang),
                    onAction = onRetry,
                    colors = colors,
                    glass = glass,
                    glassEdge = glassEdge,
                    tag = "notifications_error",
                )

                // Every card swiped away is the same screen as nothing having arrived: a blank
                // list would read as a screen that failed to draw.
                is NoticesUiState.Ready -> if (cards.isEmpty()) {
                    NoticePanel(
                        title = NotificationsText.emptyTitle(lang),
                        body = NotificationsText.emptyBody(lang),
                        actionLabel = null,
                        onAction = {},
                        colors = colors,
                        glass = glass,
                        glassEdge = glassEdge,
                        tag = "notifications_empty",
                    )
                } else LazyColumn(
                    modifier = Modifier.weight(1f).testTag("notifications_list"),
                    contentPadding = PaddingValues(
                        start = Space.screen,
                        end = Space.screen,
                        top = Space.sm,
                        bottom = Space.xxl,
                    ),
                    // §19 N2: 8 between the cards.
                    verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                ) {
                    items(items = shown, key = { card -> card.conversationId }) { card ->
                        NoticeCardView(
                            card = card,
                            launcherIcon = launcherIcon,
                            lang = lang,
                            nowMillis = nowMillis,
                            colors = colors,
                            glass = glass,
                            glassEdge = glassEdge,
                            onOpen = { onOpenConversation(card.conversationId) },
                            onDismiss = { hidden = hidden + card.conversationId },
                        )
                    }
                    if (!expanded && cards.size > 1) {
                        item(key = "notifications_hidden") {
                            NoticeLine(
                                text = NotificationsText.moreHidden(cards.size - 1, lang),
                                color = colors.secondaryText,
                                tag = "notifications_hidden",
                            )
                        }
                    }
                    if (hasOlder) {
                        item(key = "notifications_older") {
                            NoticeLine(
                                text = NotificationsText.olderHint(lang),
                                color = colors.secondaryText,
                                tag = "notifications_older",
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * §19: the conversation's own wall paper, dimmed and blurred, as the screen's only background.
 *
 * It is the same [rememberChatWallpaper] the conversation draws, in the same theme, so choosing a
 * new one in §18 changes this screen too without anything being copied here.
 *
 * `Modifier.blur` is the API the doc's blur 20 asks for and it is marked experimental in this
 * Compose version, so the opt-in sits on this function where the reason is visible.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NotificationsWallpaper() {
    val night = isSystemInDarkTheme()
    val wallpaper = rememberChatWallpaper()
    val brush = remember(wallpaper, night) { wallpaper.brush(night) }
    val dim = if (night) DIM_NIGHT else DIM_DAY

    Box(
        modifier = Modifier
            .fillMaxSize()
            .blur(WALLPAPER_BLUR)
            .testTag("notifications_wallpaper"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // §19 N2: saturate 1.3, as a colour matrix over the gradient itself.
                    drawRect(brush = brush, colorFilter = ColorFilter.colorMatrix(SATURATED))
                },
        )
        // The doc says the wall paper is dimmed and gives no value for it. This is the chosen one:
        // enough to hold a glass card and two lines of text, not so much that the wall paper the
        // person picked stops being visible. Below API 31 there is no blur, and this dim is what
        // keeps the screen readable on its own.
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    }
}

/**
 * §19 N3: the app's own launcher icon, at the size the card draws it.
 *
 * It is asked of the package manager rather than loaded from `R.mipmap.ic_launcher`: that name is
 * an adaptive-icon XML from Android 8 up and a bitmap below it, and the application icon is the one
 * call that returns the same picture the launcher shows on every version. Null when the system has
 * no icon to give, and the card then draws without it rather than with a placeholder.
 */
@Composable
private fun rememberLauncherIcon(size: Dp): ImageBitmap? {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { size.roundToPx() }.coerceAtLeast(1)
    return remember(context, sizePx) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(context.packageName)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}

/** §19 N1: the app name with a count under it, and the doc's two controls at the other edge. */
@Composable
private fun NoticesHeader(
    total: Int,
    unread: Int,
    collapsible: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onClose: () -> Unit,
    lang: NoticeLang,
    colors: ChatColors,
    glass: Color,
    glassEdge: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen, vertical = Space.sm)
            .testTag("notifications_header"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = NotificationsText.appName(lang),
                fontSize = ChatSurface.listNameSize,
                fontWeight = FontWeight.SemiBold,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = NotificationsText.countLine(total, unread, lang),
                fontSize = ChatSurface.headerSubtitle,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // The pill exists only when there is something to fold: a "show less" that has nothing to
        // hide is a control that does nothing, and the doc draws the header without one for a
        // single card.
        if (collapsible) {
            Box(
                modifier = Modifier
                    .height(SHOW_LESS_HEIGHT)
                    .clip(RoundedCornerShape(SHOW_LESS_RADIUS))
                    .background(glass)
                    .border(Space.hairline, glassEdge, RoundedCornerShape(SHOW_LESS_RADIUS))
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 10.dp)
                    .testTag("notifications_show_less"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (expanded) {
                        NotificationsText.showLess(lang)
                    } else {
                        NotificationsText.showAll(lang)
                    },
                    fontSize = 12.5.sp,
                    color = colors.primaryText,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(Space.sm))
        }

        // §4: the header's controls are 38 glass circles, and the doc gives the ✕ no size of its
        // own, so it is the same circle as the rest of the header's chrome.
        Box(
            modifier = Modifier
                .size(CLOSE_DIAMETER)
                .clip(CircleShape)
                .background(glass)
                .border(Space.hairline, glassEdge, CircleShape)
                .clickable(onClick = onClose)
                .testTag("notifications_close"),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "✕", fontSize = 16.sp, color = colors.primaryText)
        }
    }
}

/**
 * §19 N2-N4: one card.
 *
 * A tap opens the conversation. A horizontal swipe carries the card off the edge and hides it for
 * this visit - §19 N4's "السحب بيخفي الكارت". It hides only the card: nothing on the server changes,
 * because a swipe on this screen is not a delete and the doc does not make it one.
 */
@Composable
private fun NoticeCardView(
    card: NoticeCard,
    launcherIcon: ImageBitmap?,
    lang: NoticeLang,
    nowMillis: Long,
    colors: ChatColors,
    glass: Color,
    glassEdge: Color,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val offsetX = remember(card.conversationId) { Animatable(0f) }
    var widthPx by remember(card.conversationId) { mutableStateOf(0) }
    val relative = remember(card.createdAtMillis, nowMillis, lang) {
        NotificationsText.relative(
            millis = card.createdAtMillis,
            nowMillis = nowMillis,
            zone = TimeZone.getDefault(),
            lang = lang,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { size -> widthPx = size.width }
            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .graphicsLayer {
                val width = widthPx.coerceAtLeast(1).toFloat()
                alpha = 1f - (abs(offsetX.value) / width).coerceIn(0f, 0.7f)
            }
            .pointerInput(card.conversationId) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val width = widthPx.toFloat()
                        if (width > 0f && abs(offsetX.value) > width * SWIPE_DISMISS_FRACTION) {
                            val edge = if (offsetX.value < 0f) -width else width
                            scope.launch {
                                offsetX.animateTo(edge, tween(SWIPE_MS))
                                onDismiss()
                            }
                        } else {
                            scope.launch { offsetX.animateTo(0f, tween(SWIPE_MS)) }
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        val width = widthPx.toFloat()
                        scope.launch {
                            offsetX.snapTo((offsetX.value + dragAmount).coerceIn(-width, width))
                        }
                    },
                )
            }
            .clip(RoundedCornerShape(CARD_RADIUS))
            .background(glass)
            .border(Space.hairline, glassEdge, RoundedCornerShape(CARD_RADIUS))
            .clickable(onClick = onOpen)
            .padding(start = 13.dp, end = 13.dp, top = 11.dp, bottom = 13.dp)
            .testTag("notification_card_" + card.conversationId),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // §19 N3: the real launcher icon from the repo, at 19.
                if (launcherIcon != null) {
                    Image(
                        bitmap = launcherIcon,
                        contentDescription = null,
                        modifier = Modifier.size(APP_ICON_SIZE),
                    )
                }
                Spacer(Modifier.width(Space.xs))
                Text(
                    text = NotificationsText.appName(lang),
                    fontSize = 10.5.sp,
                    // §34: Arabic takes no letter spacing at all; the doc's 0.6 is the Latin row's.
                    letterSpacing = if (lang == NoticeLang.English) 0.6.sp else 0.sp,
                    color = colors.secondaryText,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                if (relative.isNotEmpty()) {
                    Text(
                        text = relative,
                        fontSize = 11.5.sp,
                        color = colors.secondaryText,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(Space.xxs))
            Text(
                text = card.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.xxs))
            Text(
                text = card.body,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                color = colors.primaryText,
                // The doc gives the text 15 on a 21 line and no maximum; three lines is what fits
                // under the header row without one card growing into the next.
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One quiet line on the glass: loading, the hidden count, the older-conversations note. */
@Composable
private fun NoticeLine(text: String, color: Color, tag: String) {
    Text(
        text = text,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen, vertical = Space.sm)
            .testTag(tag),
    )
}

/** A glass card with a heading, a line, and at most one action - the screen's own two states. */
@Composable
private fun NoticePanel(
    title: String,
    body: String,
    actionLabel: String?,
    onAction: () -> Unit,
    colors: ChatColors,
    glass: Color,
    glassEdge: Color,
    tag: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.screen)
            .clip(RoundedCornerShape(CARD_RADIUS))
            .background(glass)
            .border(Space.hairline, glassEdge, RoundedCornerShape(CARD_RADIUS))
            .padding(start = 13.dp, end = 13.dp, top = 11.dp, bottom = 13.dp)
            .testTag(tag),
    ) {
        Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.primaryText)
        Spacer(Modifier.height(Space.xs))
        Text(text = body, fontSize = 15.sp, lineHeight = 21.sp, color = colors.secondaryText)
        if (actionLabel != null) {
            Spacer(Modifier.height(Space.sm))
            Text(
                text = actionLabel,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.action,
                modifier = Modifier
                    .clickable(onClick = onAction)
                    .padding(vertical = Space.xs)
                    .testTag(tag + "_action"),
            )
        }
    }
}

// --- the doc's numbers, in one place so a later pass can point at them ------------------------

/** §19 N2: the card's corner radius. */
private val CARD_RADIUS = 20.dp

/** §19 N2: 8 between two cards. */
private val CARD_GAP = 8.dp

/** §19 N3: the app icon is 19. */
private val APP_ICON_SIZE = 19.dp

/** §19 N1: the "show less" pill. The doc calls it a glass pill and gives it no numbers. */
private val SHOW_LESS_HEIGHT = 28.dp
private val SHOW_LESS_RADIUS = 14.dp

/** §4: the header's chrome is 38 across. */
private val CLOSE_DIAMETER = 38.dp

/** §19: blur 20 on the wall paper behind everything. */
private val WALLPAPER_BLUR = 20.dp

/** §19: "معتمة" - the doc gives no value, so this is the chosen dim, and it is labelled as one. */
private const val DIM_NIGHT = 0.45f
private const val DIM_DAY = 0.32f

/** A swipe past this share of the card's width hides it; anything shorter springs back. */
private const val SWIPE_DISMISS_FRACTION = 0.35f
private const val SWIPE_MS = 160

private const val MINUTE_MILLIS = 60_000L

/**
 * §19 N2: saturate 1.3, as a 5x4 row-major matrix around Rec.709 luminance.
 *
 * Written out rather than built with a helper so the one number the doc gives is visible in the
 * code that applies it.
 */
private val SATURATED = ColorMatrix(
    floatArrayOf(
        1.2361f, -0.2145f, -0.0216f, 0f, 0f,
        -0.0639f, 1.0855f, -0.0216f, 0f, 0f,
        -0.0639f, -0.2145f, 1.2784f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ),
)

/**
 * Wiring, for the integrator - this package draws the screen and does not edit navigation:
 *
 * ```
 * // ui/nav/Routes.kt
 * const val Notifications = "notifications"
 *
 * // ui/RamadanPlusApp.kt, inside the NavHost
 * composable(Routes.Notifications) {
 *     NotificationsScreen(
 *         onOpenConversation = { id -> navController.navigate(Routes.chatThread(id)) },
 *         onClose = { navController.popBackStack() },
 *     )
 * }
 * ```
 *
 * and one way in: the chat list's ⋮ menu (the same menu that opens the wall paper sheet) is the
 * natural door, since the screen is about the conversations that menu sits over.
 */
