package com.ramadanplus.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.chat.theme.rememberChatCustomisation
import com.ramadanplus.ui.chat.theme.themed
import com.ramadanplus.ui.chat.media.StickerSheetTrigger

/**
 * The chat surface: the numbers and the colours a conversation is drawn with.
 *
 * Every value here comes from `docs/WHATSAPP_IOS_SKIN.md` and names the section it came from, so a
 * number can be argued with instead of hunted. Where the doc has no value, the field says so in its
 * own comment and the value is the app's previous one - a choice, labelled as one, not a
 * specification.
 */
object ChatSurface {

    // ---- bubbles (doc §3) ---------------------------------------------------

    /** §3: the radius of every corner except the sender's, which is squared. Measured 14.6dp. */
    val bubbleRadius: Dp = 15.dp

    /** §3: the tail triangle is 9 wide by 13 tall and closes on the squared corner. */
    val tailWidth: Dp = 9.dp
    val tailHeight: Dp = 13.dp

    /** §3: a bubble is at most 80% of the conversation's width. */
    val bubbleMaxWidthFraction: Float = 0.80f

    /** §3: 8 above and below, 12 right and left. */
    val bubblePadV: Dp = 8.dp
    val bubblePadH: Dp = 12.dp

    /** §3: 2 between two bubbles from one person, 8 between two people. */
    val gapSameSender: Dp = 2.dp
    val gapOtherSender: Dp = 8.dp

    /** §3: the bubble sits 8 from the screen edge, narrower than the app's 16. */
    val bubbleEdge: Dp = 8.dp

    /** §3 + tokens: text 17 on a 23 line at weight 400; the time 11, secondary colour. */
    val bubbleTextSize = 17.sp
    val bubbleLineHeight = 23.sp
    val bubbleTimeSize = 11.sp

    // ---- composer (doc §16, measured off the iPhone render) -----------------

    /** §16: the "+" circle is 30, the pill 33 tall with a 17 radius. */
    val composerPlus: Dp = 30.dp
    /**
     * The pill's height and radius now come from §1.5 through [ComposerPillGeometry]: 48dp at one
     * line growing to 136dp, 24dp radius tightening to 20. These two are kept as the old §16 values
     * for anything that still asks for them, and the composer no longer does.
     */
    val composerPillHeight: Dp = 33.dp
    val composerPillRadius: Dp = 17.dp

    /** §16: the mic circle is 36. The camera is 30 with a 9 radius and is not drawn here (below). */
    val composerMic: Dp = 36.dp

    /** §16: the gaps between the parts are 4, 7 and 9. */
    val composerGapPlus: Dp = 4.dp
    val composerGapCamera: Dp = 7.dp
    val composerGapMic: Dp = 9.dp

    /** tokens: the field's border by day. */
    val composerFieldBorderLight = Color(0xFFE9EDEF)

    /**
     * The composer's light. §4 draws the pane lit from above: the pill is lifted off the bar so its
     * shadow falls underneath, and the only highlight is a short line along its top edge. The 13
     * December frame had this the other way round - the bright rim ran along the bottom - and that
     * is what read as light coming from the floor.
     */
    val composerPillLift: Dp = 2.dp
    val composerTopHighlight = Color.White.copy(alpha = 0.55f)

    /** §8: the composer pads by the app's own small step. */
    val composerPadding: Dp = Space.sm

    // ---- the tab bar (doc §5) ----------------------------------------------

    /** §5: icon 24, label 10 at weight 500, active the accent green, everything else grey. */
    val tabIcon: Dp = 24.dp
    val tabLabel = 10.sp
    val tabActive = Color(0xFF25D366)
    val tabInactive = Color(0xFF8696A0)

    // ---- the conversation list's row (doc §8) ------------------------------

    /** §8: a row is 72 tall, with the picture 48 at 16 from the edge. */
    /**
     * The room a scrolling tab's list keeps under its last row.
     *
     * Main saw the last call row sliced by the bottom bar in the 0.19 frame: a partial row and a cut
     * avatar arc above the bar. The Scaffold already keeps the content above the bar, but a list that
     * ends flush against that edge leaves its final row clipped while it is being scrolled. This is
     * the clearance that lets the last row finish above the edge instead.
     */
    val listBottomClearance: Dp = 12.dp

    /** §2.1 of the messaging spec: 76 tall, picture 50, 16 from the edge. */
    val listRowHeight: Dp = 76.dp
    val listRowEdge: Dp = 16.dp
    val listAvatar: Dp = 50.dp

    // ---- the chat list's filters (spec §2.2) --------------------------------
    /** Stadium chips, 32 tall, 11 inside, label 13 medium, 6 apart. */
    val filterHeight: Dp = 32.dp
    val filterRadius: Dp = 16.dp
    val filterPad: Dp = 11.dp
    val filterGap: Dp = 6.dp
    val filterLabel = 13.sp
    val filterBorder: Dp = 1.25.dp

    /** §8: 12 between the picture and the text. */
    val listRowGap: Dp = 12.dp

    /** §8: the time and the badge hold one column at the leading edge. */
    val listTimeColumn: Dp = 56.dp

    /** §3/§16: the small text - the row's time, a bubble's time. 11. */
    val metaSize = 11.sp

    /**
     * [CHOSEN] the disc behind a row's initials. The doc gives no value for it; the renders draw a
     * grey-blue disc, and this is the mid-tone read off them by eye. Replace when a token arrives.
     */
    val listAvatarFill = Color(0xFF7D8B93)

    // ---- header (doc §4), for the pass that skins it ------------------------

    val headerHeight: Dp = 56.dp
    val headerGlassCircle: Dp = 38.dp
    val headerAvatar: Dp = 45.dp

    /** §4: the circles sit 8 from the screen edge. */
    val headerInset: Dp = 8.dp

    /** §4: the call capsule is 38 tall with a 19 radius, two 38-wide halves, glyphs 18. */
    val headerCallHeight: Dp = 38.dp
    val headerCallWidth: Dp = 76.dp
    val headerCallGlyph: Dp = 18.dp

    /** §4: the line under the name is 12.5 in Arabic. */
    val headerSubtitle = 12.5.sp

    // ---- the type scale (doc §6) -------------------------------------------
    //
    // WhatsApp ships no font of its own: it takes the system face at fixed sizes. These are the
    // sizes, and the chat draws them directly rather than through the app's type roles, because the
    // app's roles are the religious half's and carry its own scale.

    /** §6: a name in the conversation list, and a screen title: 17 at 600. */
    val listNameSize = 17.sp
    /** §6: the row's preview line: 15 at 400. */
    val listPreviewSize = 15.sp
    /** §6: the time in the list: 12 at 400. */
    val listTimeSize = 12.sp
    /** §6: a group's sender name: 13 at 600. */
    val senderNameSize = 13.sp
    /** §6: a section header: 13 at 600. */
    val sectionHeaderSize = 13.sp
    /** §6: a system line inside a conversation: 12 at 500. */
    val systemLineSize = 12.sp
    /** §6: the composer's placeholder: 16 at 400. */
    val composerHintSize = 16.sp

    // ---- the voice row (doc §16b) ------------------------------------------

    /** §16b: the bubble is 284 wide and 62 tall, and the row inside fills it. */
    val voiceWidth: Dp = 284.dp
    val voiceHeight: Dp = 62.dp

    /** §16b: the sender's disc is 46, with a 12 by 20 mic badge at radius 6 on its corner. */
    val voiceAvatar: Dp = 46.dp
    val voiceMicBadgeW: Dp = 12.dp
    val voiceMicBadgeH: Dp = 20.dp
    val voiceMicBadgeRadius: Dp = 6.dp

    /** §16b: the wave column is 172 wide, 40 bars of 2 with 2 between, the tallest 28. */
    val voiceWaveColumn: Dp = 172.dp
    val voiceBarCount: Int = 40
    val voiceBarWidth: Dp = 2.dp
    val voiceBarGap: Dp = 2.dp
    val voiceBarMax: Dp = 28.dp

    /** §16b: the play head is a 12 dot, and the play triangle is 30 in the doc's own grey. */
    val voiceDot: Dp = 12.dp
    val voiceTriangle: Dp = 30.dp
    val voiceTriangleColor = Color(0xFF7D8B93)

    /** §16b: the time and the length sit under the wave inside the same column, at 11. */
    val voiceMetaSize = 11.sp

    // ---- motion (doc §9) ---------------------------------------------------

    /** §9: the send button presses to 0.92 of its size. */
    const val pressScale: Float = 0.92f
    /** §9: a tick turns from grey to blue over 200ms. */
    const val tickMs: Int = 200
}

/**
 * The chat's own colours, by theme.
 *
 * The chat is not drawn on the app's cream: WhatsApp has its own wall paper and its own two bubble
 * colours, and the doc gives both palettes by role. They live here rather than in the app palette
 * because they belong to this one surface, and because the theme picker will replace them.
 */
data class ChatColors(
    val wallpaper: Color,
    val incoming: Color,
    val outgoing: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val tickRead: Color,
    val tickDelivered: Color,
    val action: Color,
    val chrome: Color,
)

/** §1 light, §2 dark, before §14's customisation is applied. */
@Composable
internal fun existingChatColors(night: Boolean = isSystemInDarkTheme()): ChatColors = if (night) {
    ChatColors(
        wallpaper = Color(0xFF0B141A),
        incoming = Color(0xFF202C33),
        outgoing = Color(0xFF005C4B),
        primaryText = Color(0xFFE9EDEF),
        secondaryText = Color(0xFF8696A0),
        tertiaryText = Color(0xFF8696A0),
        tickRead = Color(0xFF53BDEB),
        tickDelivered = Color(0xFF8696A0),
        action = Color(0xFF25D366),
        chrome = Color(0xFF202C33),
    )
} else {
    ChatColors(
        wallpaper = Color(0xFFECE5DD),
        incoming = Color(0xFFFFFFFF),
        outgoing = Color(0xFFD9FDD3),
        primaryText = Color(0xFF111B21),
        secondaryText = Color(0xFF667781),
        tertiaryText = Color(0xFF8696A0),
        tickRead = Color(0xFF53BDEB),
        tickDelivered = Color(0xFF8696A0),
        action = Color(0xFF25D366),
        chrome = Color(0xFFFFFFFF),
    )
}

/**
 * The chat's colours with §14's customisation applied: the accent the person chose, and the bubble
 * fill that follows from it. With the default accent and the WhatsApp bubble style this returns
 * exactly what [existingChatColors] returns, so nothing changes until somebody chooses.
 */
@Composable
fun chatColors(night: Boolean = isSystemInDarkTheme()): ChatColors =
    existingChatColors(night).themed(rememberChatCustomisation(), night)

/**
 * A bubble's silhouette: a rounded rectangle with the corner nearest its sender squared, and the
 * tail triangle closing on that corner.
 *
 * The tail is drawn as part of the same outline rather than as a separate composable, so it takes
 * the bubble's own colour and cannot drift from it, and it costs one path either way.
 */
class ChatBubbleShape(private val mine: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { ChatSurface.bubbleRadius.toPx() }
        val tailWidth = with(density) { ChatSurface.tailWidth.toPx() }
        val tailHeight = with(density) { ChatSurface.tailHeight.toPx() }

        // The sender's corner is the bottom one nearest the screen edge: my own message sits at the
        // end of the row, theirs at the start, and end/start follow the layout direction. So the
        // tail is on the left when I wrote it in Arabic, on the right when they did.
        val tailOnLeft = if (layoutDirection == LayoutDirection.Rtl) mine else !mine
        val bodyLeft = if (tailOnLeft) tailWidth else 0f
        val bodyRight = if (tailOnLeft) size.width else size.width - tailWidth

        // The body keeps a square corner on the tail's side and the full radius everywhere else.
        val body = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = bodyLeft,
                    top = 0f,
                    right = bodyRight,
                    bottom = size.height,
                    topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                    topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                    bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        if (tailOnLeft) 0f else radius,
                    ),
                    bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        if (tailOnLeft) radius else 0f,
                    ),
                ),
            )
        }

        // The tail is part of the same path, not a shape beside it: it starts on the body's own
        // squared corner and fills the strip the body left for it, so the fill is continuous and the
        // outline closes. Drawn as a sibling it floated outside the bubble, which is what the
        // device frame of 13 December showed.
        val tail = Path().apply {
            val edge = if (tailOnLeft) bodyLeft else bodyRight
            val outer = if (tailOnLeft) 0f else size.width
            moveTo(edge, size.height - tailHeight)
            lineTo(outer, size.height)
            lineTo(edge, size.height)
            close()
        }
        body.addPath(tail)
        return Outline.Generic(body)
    }
}

/** The shape a bubble with this sender draws with. */
@Composable
fun bubbleShape(
    mine: Boolean,
    position: com.ramadanplus.ui.chat.theme.BubbleRadii.Position =
        com.ramadanplus.ui.chat.theme.BubbleRadii.Position.SINGLE,
): Shape =
    // §14: the shape the person chose, defaulting to this surface's own 15dp WhatsApp shape.
    com.ramadanplus.ui.chat.theme.chatBubbleShape(mine, rememberChatCustomisation().bubble, position)

/**
 * The line under a conversation where a message is written.
 *
 * The doc's composer, from §16: a "+" circle, a gap, one pill holding the field, then the mic when
 * there is nothing to send and the send button when there is. Two deliberate differences, both
 * stated rather than hidden:
 *
 *  - There is no separate camera button. This app takes pictures from the gallery, not from a
 *    camera, so a camera circle would be a control that opens the wrong thing. The "+" carries the
 *    picture action and keeps its tag.
 *  - The pill is one field, so the sticker button the doc draws inside it has no counterpart yet.
 */
@Composable
fun ChatComposerRow(
    state: ChatThreadUiState,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickImage: () -> Unit,
    onRecordToggle: () -> Unit,
    recording: Boolean,
    stickersOpen: Boolean = false,
    onToggleStickers: () -> Unit = {},
) {
    val colors = chatColors()
    // §1.5: the pill is one line tall until the text wraps, the radius tightens when it does, and the
    // border is the accent while the field has focus. The numbers are in ComposerPillGeometry.
    val lines = ComposerPillGeometry.lineCount(state.draft)
    val pillHeight = ComposerPillGeometry.height(lines)
    val pillRadius = ComposerPillGeometry.radius(lines)
    var fieldFocused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ChatSurface.composerPadding, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // §13 M14: the sticker sheet is reached from its own icon, so the sheet itself can stay
        // closed until it is asked for instead of sitting open above the composer.
        StickerSheetTrigger(open = stickersOpen, onToggle = onToggleStickers)
        Spacer(Modifier.width(ChatSurface.composerGapPlus))
        CircleControl(
            diameter = ChatSurface.composerPlus,
            fill = colors.chrome,
            enabled = state.canPost,
            onClick = onPickImage,
            tag = "chat_attach_image",
        ) {
            PlusGlyph(color = colors.secondaryText)
        }
        Spacer(Modifier.width(ChatSurface.composerGapPlus))
        Surface(
            color = colors.chrome,
            shape = RoundedCornerShape(pillRadius),
            border = when {
                fieldFocused -> BorderStroke(ComposerPillGeometry.FOCUS_BORDER, colors.action)
                isSystemInDarkTheme() -> null
                else -> BorderStroke(Space.hairline, ChatSurface.composerFieldBorderLight)
            },
            modifier = Modifier
                .weight(1f)
                .height(pillHeight)
                // §4's light comes from above: the shadow is cast under the pill, and the highlight
                // sits on its top edge. The first version drew the light the other way round - the
                // rim read brighter along the bottom - which is the "lit from below" Ahmed saw in
                // the 13 December frame.
                .shadow(
                    elevation = ChatSurface.composerPillLift,
                    shape = RoundedCornerShape(pillRadius),
                    clip = false,
                )
                .drawWithContent {
                    drawContent()
                    drawLine(
                        color = ChatSurface.composerTopHighlight,
                        start = Offset(size.width * 0.18f, 1f),
                        end = Offset(size.width * 0.82f, 1f),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round,
                    )
                },
        ) {
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = ChatSurface.bubblePadH)) {
                BasicTextField(
                    value = state.draft,
                    onValueChange = onDraftChange,
                    enabled = state.canPost,
                    textStyle = TextStyle(
                        fontSize = ChatSurface.bubbleTextSize,
                        lineHeight = ChatSurface.bubbleLineHeight,
                        color = colors.primaryText,
                    ),
                    maxLines = ComposerPillGeometry.MAX_LINES,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 20.dp)
                        .onFocusChanged { fieldFocused = it.isFocused }
                        .testTag("chat_draft"),
                    // §6: the hint is 16. It is drawn as the field's own placeholder rather than as
                    // a text behind it, because the screen-reader hierarchy is what the capture
                    // harness reads: a hint that exists only in pixels is a hint nobody's dump shows.
                    decorationBox = { field ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (state.draft.isEmpty()) {
                                Text(
                                    text = ChatFormat.DRAFT_HINT,
                                    style = TextStyle(fontSize = ChatSurface.composerHintSize),
                                    color = colors.tertiaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            field()
                        }
                    },
                )
            }
        }
        Spacer(Modifier.width(ChatSurface.composerGapMic))
        if (state.draft.isNotBlank()) {
            CircleControl(
                diameter = ChatSurface.composerMic,
                fill = colors.action,
                enabled = state.canSend,
                onClick = onSend,
                tag = "chat_send",
            ) {
                SendGlyph(color = Color.White)
            }
        } else {
            CircleControl(
                diameter = ChatSurface.composerMic,
                fill = colors.action,
                enabled = state.canPost,
                onClick = onRecordToggle,
                tag = "chat_record",
            ) {
                if (recording) StopGlyph(color = Color.White) else MicGlyph(color = Color.White)
            }
        }
    }
}

/**
 * The composer's glyphs, drawn as geometry instead of typed as characters.
 *
 * The first version used the characters "🎙" and "➤". An emoji is a picture with its own colours,
 * its own shading and its own idea of where the light comes from, so the mic sat in the green circle
 * looking like a sticker rather than a control, and the send arrow was whatever the device's emoji
 * font drew that week. These are paths on the control's own canvas, in the control's own colour.
 */
@Composable
private fun MicGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val capsuleWidth = w * 0.30f
        val capsuleHeight = h * 0.46f
        val left = (w - capsuleWidth) / 2f
        drawRoundRect(
            color = color,
            topLeft = Offset(left, h * 0.10f),
            size = Size(capsuleWidth, capsuleHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(capsuleWidth / 2f),
        )
        // The cradle: an arc under the capsule, then the stem and the base.
        drawArc(
            color = color,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.22f, h * 0.28f),
            size = Size(w * 0.56f, h * 0.44f),
            style = Stroke(width = w * 0.075f, cap = StrokeCap.Round),
        )
        drawLine(
            color = color,
            start = Offset(w / 2f, h * 0.72f),
            end = Offset(w / 2f, h * 0.86f),
            strokeWidth = w * 0.075f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.34f, h * 0.88f),
            end = Offset(w * 0.66f, h * 0.88f),
            strokeWidth = w * 0.075f,
            cap = StrokeCap.Round,
        )
    }
}

/** The send control: a paper plane, filled, pointing along the direction the thread flows. */
@Composable
private fun SendGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val plane = Path().apply {
            moveTo(w * 0.12f, h * 0.50f)
            lineTo(w * 0.88f, h * 0.14f)
            lineTo(w * 0.62f, h * 0.86f)
            lineTo(w * 0.50f, h * 0.58f)
            close()
        }
        drawPath(plane, color)
    }
}

/** The stop square while a voice note is being recorded. */
@Composable
private fun StopGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val side = size.width * 0.36f
        drawRoundRect(
            color = color,
            topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f),
            size = Size(side, side),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.06f),
        )
    }
}

/** The "+" on the composer's leading edge, drawn so it has the same stroke as the other glyphs. */
@Composable
private fun PlusGlyph(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val c = size.width / 2f
        val arm = size.width * 0.30f
        val stroke = size.width * 0.09f
        drawLine(color, Offset(c - arm, c), Offset(c + arm, c), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(c, c - arm), Offset(c, c + arm), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

/** A round control of one size, used by the composer for the "+", the mic and the send. */
@Composable
private fun CircleControl(
    diameter: Dp,
    fill: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
    content: @Composable () -> Unit,
) {
    // §9: the control presses in to 0.92 and comes back, which is the only motion the composer has.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) ChatSurface.pressScale else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "press_scale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(diameter)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(color = if (enabled) fill else fill.copy(alpha = 0.5f), shape = CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .testTag(tag),
    ) {
        content()
    }
}

/**
 * §4: one of the header's floating controls - a 38dp glass circle with the pane's own fill and
 * hairline. It draws nothing else: what goes inside is the caller's, so a search glyph and a back
 * chevron are the same control.
 */
@Composable
fun GlassCircle(
    diameter: Dp,
    tag: String,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = chatColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(diameter)
            .background(
                color = colors.primaryText.copy(alpha = if (isSystemInDarkTheme()) 0.10f else 0.72f),
                shape = CircleShape,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(tag),
    ) {
        content()
    }
}
