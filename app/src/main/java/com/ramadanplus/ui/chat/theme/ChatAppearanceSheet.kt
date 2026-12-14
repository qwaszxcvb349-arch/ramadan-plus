package com.ramadanplus.ui.chat.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.ramadanplus.ui.chat.ChatColors
import com.ramadanplus.ui.chat.ChatSurface
import com.ramadanplus.ui.chat.chatColors

/**
 * §14 X1/X2/X4: the appearance picker - the theme, the accent and the bubble's shape.
 *
 * It is drawn as one panel rather than three screens because the three choices are read together:
 * an accent is judged on the bubble it derives, and a shape is judged with the bubble already
 * coloured. Everything here applies the moment it is tapped, so the conversation behind the panel is
 * the preview, and the panel closes on "تمام" rather than on every pick.
 *
 * §18's wall paper is not duplicated here: the row at the bottom opens the sheet that already
 * exists, through [onOpenWallpaper]. Both choices are kept in the same store (see
 * [ChatCustomisationStore]), which is what makes them one setting in two places instead of two
 * settings.
 *
 * RTL: every edge is `start` or `end`, so the panel is the same code in Arabic and in English. The
 * one control that must not mirror is the switch - see [ChatAppearanceSwitch].
 */
@Composable
fun ChatAppearanceSheet(
    onDismiss: () -> Unit,
    onOpenWallpaper: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val customisation = rememberChatCustomisation()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ChatAppearancePanel(
            customisation = customisation,
            onChange = { choice -> ChatCustomisationMemory.write(context, choice) },
            onDismiss = onDismiss,
            onOpenWallpaper = onOpenWallpaper,
        )
    }
}

/**
 * The panel without the dialog around it, so a test or a preview can drive it with a value it holds
 * instead of with the store.
 */
@Composable
fun ChatAppearancePanel(
    customisation: ChatCustomisation,
    onChange: (ChatCustomisation) -> Unit,
    onDismiss: () -> Unit,
    onOpenWallpaper: (() -> Unit)? = null,
) {
    val copy = ChatCustomisationCopy.current()
    val chat = chatColors()
    val night = customisation.isNight(isSystemInDarkTheme())
    val panel = if (night) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.92f)

    Box(modifier = Modifier.fillMaxWidth().padding(Space.screen)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .background(panel, RoundedCornerShape(20.dp))
                .verticalScroll(rememberScrollState())
                .padding(Space.s)
                .testTag("chat_appearance_sheet"),
        ) {
            Header(copy = copy, chat = chat, onDismiss = onDismiss)

            // ---- X1: the theme ------------------------------------------------
            SectionLabel(text = copy.theme, chat = chat)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = copy.followSystem,
                    style = TextStyle(fontSize = ChatSurface.listPreviewSize),
                    color = chat.primaryText,
                    modifier = Modifier.weight(1f),
                )
                ChatAppearanceSwitch(
                    checked = customisation.followSystem,
                    onCheckedChange = { checked -> onChange(customisation.copy(followSystem = checked)) },
                    fill = chat.action,
                    track = chat.secondaryText.copy(alpha = 0.45f),
                    tag = "chat_appearance_follow_system",
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.s),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                ThemeCard(
                    copy = copy,
                    night = true,
                    selected = !customisation.followSystem && customisation.night,
                    enabled = !customisation.followSystem,
                    accent = customisation.accent,
                    chat = chat,
                    tag = "chat_appearance_theme_night",
                    onClick = { onChange(customisation.copy(followSystem = false, night = true)) },
                    modifier = Modifier.weight(1f),
                )
                ThemeCard(
                    copy = copy,
                    night = false,
                    selected = !customisation.followSystem && !customisation.night,
                    enabled = !customisation.followSystem,
                    accent = customisation.accent,
                    chat = chat,
                    tag = "chat_appearance_theme_day",
                    onClick = { onChange(customisation.copy(followSystem = false, night = false)) },
                    modifier = Modifier.weight(1f),
                )
            }

            // ---- §1.2: the message theme --------------------------------------
            SectionLabel(text = copy.messageTheme, chat = chat)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                for (theme in ChatMessageTheme.entries) {
                    MessageThemeCard(
                        copy = copy,
                        theme = theme,
                        night = night,
                        selected = theme == customisation.theme,
                        chat = chat,
                        tag = "chat_appearance_message_theme_" + theme.id,
                        onClick = { onChange(customisation.copy(theme = theme)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // ---- X1/X4: the accent --------------------------------------------
            SectionLabel(text = copy.accent, chat = chat)
            Text(
                text = copy.accentHint,
                style = TextStyle(fontSize = ChatSurface.metaSize),
                color = chat.secondaryText,
                modifier = Modifier.padding(top = Space.xxs),
            )
            AccentRow(customisation = customisation, night = night, chat = chat, onChange = onChange)
            DerivedBubbleRow(copy = copy, accent = customisation.accent, night = night, chat = chat)

            // ---- X2: the shape ------------------------------------------------
            SectionLabel(text = copy.bubbleShape, chat = chat)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                for (style in offeredShapes(customisation.accent, night)) {
                    ShapeCard(
                        copy = copy,
                        style = style,
                        selected = style == customisation.bubble,
                        accent = customisation.accent,
                        night = night,
                        chat = chat,
                        tag = "chat_appearance_bubble_" + style.id,
                        onClick = { onChange(customisation.copy(bubble = style)) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // ---- §18: the wall paper, opened rather than redrawn --------------
            if (onOpenWallpaper != null) {
                SectionLabel(text = copy.wallpaper, chat = chat)
                Text(
                    text = copy.wallpaper,
                    style = TextStyle(fontSize = ChatSurface.listPreviewSize),
                    color = chat.primaryText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenWallpaper)
                        .padding(vertical = Space.xs)
                        .testTag("chat_appearance_wallpaper"),
                )
            }

            // ---- X5: where this lives -----------------------------------------
            Text(
                text = copy.localOnly,
                style = TextStyle(fontSize = ChatSurface.metaSize),
                color = chat.secondaryText,
                modifier = Modifier.padding(top = Space.s),
            )
        }
    }
}

@Composable
private fun Header(copy: ChatCustomisationCopy, chat: ChatColors, onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = copy.title,
            style = TextStyle(fontSize = ChatSurface.listNameSize, fontWeight = FontWeight.SemiBold),
            color = chat.primaryText,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = copy.done,
            style = TextStyle(fontSize = ChatSurface.listPreviewSize, fontWeight = FontWeight.Medium),
            color = chat.action,
            modifier = Modifier
                .clickable(onClick = onDismiss)
                .padding(Space.xs)
                .testTag("chat_appearance_close"),
        )
    }
}

@Composable
private fun SectionLabel(text: String, chat: ChatColors) {
    Text(
        text = text,
        style = TextStyle(fontSize = ChatSurface.sectionHeaderSize, fontWeight = FontWeight.SemiBold),
        color = chat.secondaryText,
        modifier = Modifier.padding(top = Space.m),
    )
}

/**
 * §36's rule, drawn: the knob is on the end when the switch is on, in Arabic and in English.
 *
 * A Material switch mirrors with the paragraph, so in Arabic "on" would put the knob on the start
 * and read as "off" to anyone who has used either direction. This one pins its own layout to
 * left-to-right, so "on" is the same physical side in both languages.
 */
@Composable
private fun ChatAppearanceSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    fill: Color,
    track: Color,
    tag: String,
) {
    val width = 46.dp
    val height = 28.dp
    val thumb = 24.dp
    // The whole switch is pinned to a left-to-right layout so the knob's side is the same in Arabic
    // and in English, which is the rule this control exists for. Placing the thumb with an absolute
    // offset instead drew it past the track's edge on the 22:41 device frame and the clip cut it into
    // a crescent; aligning it inside a box that is told to read LTR keeps the same rule and the
    // geometry in one coordinate system.
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) {
        Box(
            modifier = Modifier
                .size(width = width, height = height)
                .clip(RoundedCornerShape(height / 2))
                .background(if (checked) fill else track)
                .clickable { onCheckedChange(!checked) }
                .padding(2.dp)
                .testTag(tag),
        ) {
            Box(
                modifier = Modifier
                    .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .size(thumb)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

/** One theme: a small conversation in it, so the two are compared by looking rather than by name. */
@Composable
private fun ThemeCard(
    copy: ChatCustomisationCopy,
    night: Boolean,
    selected: Boolean,
    enabled: Boolean,
    accent: ChatAccent,
    chat: ChatColors,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = if (night) NightPreview else DayPreview
    // The accent is shown on the bubble each theme would draw it on, which is the point of the pair.
    val outgoing = ChatContrast.bubbleFor(accent, night)?.let { Color(it) } ?: palette.outgoing
    Column(
        modifier = modifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(Space.xxs)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.wallpaper)
                .then(
                    if (selected) Modifier.border(2.dp, chat.action, RoundedCornerShape(14.dp)) else Modifier,
                ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(Space.xs),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(10.dp)
                        .background(palette.incoming, RoundedCornerShape(5.dp))
                        .align(Alignment.Start),
                )
                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .height(10.dp)
                        .background(outgoing, RoundedCornerShape(5.dp))
                        .align(Alignment.End),
                )
            }
        }
        Text(
            text = if (night) copy.night else copy.day,
            style = TextStyle(
                fontSize = ChatSurface.metaSize,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (enabled) chat.primaryText else chat.secondaryText,
            modifier = Modifier.padding(top = Space.xxs),
        )
    }
}

/**
 * X4 in the row itself: an accent whose derived bubble fails the floors is not in the list at all,
 * instead of being offered and then called unclear.
 */
@Composable
private fun AccentRow(
    customisation: ChatCustomisation,
    night: Boolean,
    chat: ChatColors,
    onChange: (ChatCustomisation) -> Unit,
) {
    val presets = remember(night) { ChatAccent.presets.filter { ChatContrast.bubbleFor(it, night) != null } }
    val ramp = remember(night) { ChatAccent.hueRamp().filter { ChatContrast.bubbleFor(it, night) != null } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = Space.xs)
            .testTag("chat_appearance_accents"),
        horizontalArrangement = Arrangement.spacedBy(Space.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (accent in presets) {
            AccentDot(
                accent = accent,
                selected = accent.id == customisation.accent.id,
                chat = chat,
                tag = "chat_appearance_accent_" + accent.id,
                onClick = { onChange(customisation.copy(accent = accent)) },
            )
        }
        // The ramp is what "a custom accent" means: a hue of the person's own, at the presets' weight.
        Box(modifier = Modifier.width(Space.xs).height(1.dp).background(chat.secondaryText.copy(alpha = 0.4f)))
        for (accent in ramp) {
            AccentDot(
                accent = accent,
                selected = accent.id == customisation.accent.id,
                chat = chat,
                tag = "chat_appearance_accent_" + accent.id,
                onClick = { onChange(customisation.copy(accent = accent)) },
            )
        }
    }
}

@Composable
private fun AccentDot(
    accent: ChatAccent,
    selected: Boolean,
    chat: ChatColors,
    tag: String,
    onClick: () -> Unit,
) {
    // The check has to be readable on whatever colour the dot is, so it is chosen by contrast too.
    val check = if (ChatContrast.ratio(accent.argb, 0xFFFFFFFF) >= ChatContrast.MIN_MARK) Color.White else Color.Black
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .then(if (selected) Modifier.border(2.dp, chat.primaryText, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(modifier = Modifier.size(28.dp).background(accent.color, CircleShape))
        if (selected) {
            Text(
                text = "\u2713",
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = check,
            )
        }
    }
}

/**
 * X4's derivation, shown: the two bubbles the chosen accent produces, each on its own theme, with
 * the ratios that decided whether it was allowed in the list.
 *
 * With the default accent there is nothing to derive - §14 keeps WhatsApp's own bubbles - so the
 * row says that instead of drawing two shades of the same green.
 */
@Composable
private fun DerivedBubbleRow(
    copy: ChatCustomisationCopy,
    accent: ChatAccent,
    night: Boolean,
    chat: ChatColors,
) {
    val nightBubble = ChatContrast.bubbleFor(accent, true)
    val dayBubble = ChatContrast.bubbleFor(accent, false)
    Column(modifier = Modifier.fillMaxWidth().padding(top = Space.xs)) {
        if (accent.isDefault || nightBubble == null || dayBubble == null) {
            Text(
                text = copy.defaultBubbleNote,
                style = TextStyle(fontSize = ChatSurface.metaSize),
                color = chat.secondaryText,
                modifier = Modifier.testTag("chat_appearance_bubble_note"),
            )
            return@Column
        }
        Text(
            text = copy.derivedBubble,
            style = TextStyle(fontSize = ChatSurface.metaSize),
            color = chat.secondaryText,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.xxs),
            horizontalArrangement = Arrangement.spacedBy(Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BubblePill(text = copy.night, bubble = nightBubble, isNight = true)
            BubblePill(text = copy.day, bubble = dayBubble, isNight = false)
            Text(
                text = copy.ratioLine(ChatContrast.textRatio(nightBubble, true), ChatContrast.markRatio(nightBubble)),
                style = TextStyle(fontSize = ChatSurface.metaSize),
                color = chat.secondaryText,
                modifier = Modifier.testTag("chat_appearance_contrast"),
            )
        }
    }
}

@Composable
private fun BubblePill(text: String, bubble: Long, isNight: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(bubble))
            .padding(horizontal = Space.s, vertical = Space.xxs),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = ChatSurface.metaSize),
            color = Color(ChatContrast.bubbleText(isNight)),
        )
    }
}

/**
 * X4 applied to the shapes: a shape changes the radius and the tail and nothing else, so the
 * combination is legible exactly when the bubble it is drawn in is. The filter is written out
 * anyway, because the rule is about what is offered, and a shape that later changes a colour should
 * fall out of this row without anyone remembering to remove it.
 */
private fun offeredShapes(accent: ChatAccent, night: Boolean): List<ChatBubbleStyle> =
    if (ChatContrast.bubbleFor(accent, night) == null) emptyList() else ChatBubbleStyle.entries.toList()

/**
 * §1.2's themes, each drawn as the thing it is: a canvas with one bubble of each kind on it.
 *
 * The swatch uses the palette's own colours in the mode the sheet is drawn in, so the choice is made
 * against what the thread will look like now, not against a picture of a light theme on a night
 * screen. Four fit in one row because the names are short and the swatch is the label's equal.
 */
@Composable
private fun MessageThemeCard(
    copy: ChatCustomisationCopy,
    theme: ChatMessageTheme,
    night: Boolean,
    selected: Boolean,
    chat: ChatColors,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ChatMessageThemes.palette(theme, night)
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(Space.xxs)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.canvas)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, chat.action, RoundedCornerShape(12.dp))
                    } else {
                        Modifier.border(1.dp, chat.secondaryText.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    },
                )
                .padding(6.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(12.dp)
                        .background(palette.incoming, RoundedCornerShape(4.dp))
                        .align(Alignment.Start),
                )
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(12.dp)
                        .background(palette.outgoing, RoundedCornerShape(4.dp))
                        .align(Alignment.End),
                )
            }
        }
        Text(
            text = copy.messageThemeName(theme),
            style = TextStyle(
                fontSize = ChatSurface.metaSize,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = chat.primaryText,
            modifier = Modifier.padding(top = Space.xxs),
        )
    }
}

/** One shape, drawn with the real silhouette and the bubble the accent derives. */
@Composable
private fun ShapeCard(
    copy: ChatCustomisationCopy,
    style: ChatBubbleStyle,
    selected: Boolean,
    accent: ChatAccent,
    night: Boolean,
    chat: ChatColors,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bubble = ChatContrast.bubbleFor(accent, night)?.let { Color(it) } ?: chat.outgoing
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(Space.xxs)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(chat.chrome)
                .then(
                    if (selected) Modifier.border(2.dp, chat.action, RoundedCornerShape(14.dp)) else Modifier,
                )
                .padding(Space.xs),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(18.dp)
                        .background(chat.incoming, chatBubbleShape(mine = false, style = style))
                        .align(Alignment.Start),
                )
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(18.dp)
                        .background(bubble, chatBubbleShape(mine = true, style = style))
                        .align(Alignment.End),
                )
            }
        }
        Text(
            text = copy.bubbleName(style),
            style = TextStyle(
                fontSize = ChatSurface.metaSize,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = chat.primaryText,
            modifier = Modifier.padding(top = Space.xxs),
        )
    }
}

/**
 * The preview's own copy of §1 and §2.
 *
 * The picker has to draw the theme the person is *not* in, and the token table only answers for the
 * one being drawn. Three colours per theme, named for the roles they stand in for; if §1 or §2
 * changes, these change with them.
 */
private data class PreviewPalette(val wallpaper: Color, val incoming: Color, val outgoing: Color)

private val NightPreview = PreviewPalette(
    wallpaper = Color(0xFF0B141A),
    incoming = Color(0xFF202C33),
    outgoing = Color(0xFF005C4B),
)

private val DayPreview = PreviewPalette(
    wallpaper = Color(0xFFECE5DD),
    incoming = Color(0xFFFFFFFF),
    outgoing = Color(0xFFD9FDD3),
)
