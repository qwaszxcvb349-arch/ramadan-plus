package com.ramadanplus.ui.communities

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.ramadanplus.core.design.GlassLevel
import com.ramadanplus.core.design.GlassSurface
import com.ramadanplus.core.design.Space

/**
 * The pieces the five screens share: a page, a bar, a row, a card, a chip, a switch, a field, a
 * notice, a sheet, and the empty state the reference draws when there is nothing to show.
 *
 * Two rules run through all of them, and both come from the reference rather than from taste:
 *
 *  - **Nothing is placed by a side.** A leading control is `start`, a trailing one is `end`, and the
 *    only two things that consult the layout direction are the back chevron and the row chevron,
 *    because those are the two glyphs the reference mirrors (§34).
 *  - **Nothing here is a stock Material control.** The switch in particular: §36 rules that its knob
 *    stays on the right when it is on, in both directions, which a Material switch cannot do because
 *    it mirrors with the paragraph. So it is drawn, and its thumb is placed with an absolute offset.
 */

/** A page: the canvas, a bar that stays put, and the rest scrolling under it. */
@Composable
fun CommunitiesScaffold(
    colors: CommunitiesColors,
    tag: String,
    bar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize().background(colors.canvas).testTag(tag)) {
        bar()
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            content = content,
        )
    }
}

/**
 * §29 M1 / §38 D1: the bar at the top of a page - a way back at the reading edge, the page's name,
 * and the page's own actions at the far one.
 *
 * [title] is null where the reference draws none: a community's page puts the name under its avatar
 * instead of repeating it in the bar (§29 H1).
 */
@Composable
fun CommunitiesBar(
    colors: CommunitiesColors,
    copy: CommunitiesCopy,
    type: CommunitiesType,
    title: String? = null,
    onBack: (() -> Unit)? = null,
    backTag: String = "communities_back",
    leading: ImageVector? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CommunitiesSkin.barHeight)
            .padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            BarAction(
                icon = leading ?: backIcon(),
                contentDescription = copy.back,
                onClick = onBack,
                tint = colors.iconInk,
                tag = backTag,
            )
        }
        Text(
            text = title.orEmpty(),
            style = TextStyle(fontSize = type.title, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = Space.sm),
        )
        trailing()
    }
}

/** §7: a bar's glyph is 24 and its target is one touch: the two are not the same number. */
@Composable
fun BarAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color,
    tag: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(CommunitiesSkin.touch)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(CommunitiesSkin.barIcon),
        )
    }
}

/** The back glyph, mirrored with the paragraph: §34 allows the arrows and the chevrons to flip. */
@Composable
fun backIcon(): ImageVector = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
    Icons.Outlined.ChevronRight
} else {
    Icons.Outlined.ChevronLeft
}

/** The same rule for a row that opens something. */
@Composable
fun rowChevronIcon(): ImageVector = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
    Icons.Outlined.ChevronLeft
} else {
    Icons.Outlined.ChevronRight
}

/**
 * A square avatar with the reference's rounding: the community's is 84 (§29 H2), a row's is 48.
 *
 * The initials are drawn first and the picture over them, the same order the chat's round avatar
 * uses, so there is never an empty square: no picture, a picture still loading and a picture that
 * failed all show the initials.
 */
@Composable
fun SquareAvatar(
    name: String,
    imageUrl: String?,
    size: Dp,
    colors: CommunitiesColors,
    tag: String,
    corner: Dp = CommunitiesSkin.cornerAvatar,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(colors.iconInk.copy(alpha = 0.22f))
            .testTag(tag),
    ) {
        Text(
            text = CommunitiesFormat.initials(name),
            style = TextStyle(fontSize = (size.value / 2.6f).sp, fontWeight = FontWeight.Medium),
            color = colors.primaryText,
            maxLines = 1,
        )
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().testTag("${tag}_image"),
            )
        }
    }
}

/** §30: the verification mark is the accent green, and it is the same green as a selection. */
@Composable
fun VerifiedMark(colors: CommunitiesColors, label: String) {
    Box(
        contentAlignment = Alignment.Center,
        // The mark is a picture of a fact, so the fact is what a screen reader gets.
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(colors.accent)
            .semantics { contentDescription = label },
    ) {
        Text(
            text = "✓",
            style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = colors.onAccent,
        )
    }
}

/** §6: a section header is 13 at 600. */
@Composable
fun SectionLabel(text: String, colors: CommunitiesColors, type: CommunitiesType) {
    Text(
        text = text,
        style = TextStyle(fontSize = type.small, fontWeight = FontWeight.SemiBold),
        color = colors.secondaryText,
        modifier = Modifier.padding(horizontal = CommunitiesSkin.screenEdge, vertical = Space.sm),
    )
}

/** §29 M3: the reference's primary button - the accent green, one line, one action. */
@Composable
fun AccentButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(CommunitiesSkin.buttonHeight)
            .clip(RoundedCornerShape(CommunitiesSkin.buttonHeight / 2))
            .background(if (enabled) colors.accent else colors.accent.copy(alpha = 0.38f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.xxl)
            .testTag(tag),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = type.control, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent,
            maxLines = 1,
        )
    }
}

/** A secondary action in the accent colour: §29 M3's "شوف مجتمعات كمثال". */
@Composable
fun QuietAction(
    text: String,
    onClick: () -> Unit,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    enabled: Boolean = true,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = CommunitiesSkin.touch)
            .clip(RoundedCornerShape(CommunitiesSkin.touch / 2))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.m)
            .testTag(tag),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = type.control, fontWeight = FontWeight.Medium),
            color = if (enabled) colors.accent else colors.tertiaryText,
            maxLines = 1,
        )
    }
}

/** §29 K3: a filter chip. The selected one carries the accent, the others the icon ink. */
@Composable
fun CommunitiesChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(CommunitiesSkin.chipHeight)
            .clip(RoundedCornerShape(CommunitiesSkin.chipHeight / 2))
            .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.surface)
            .border(
                width = CommunitiesSkin.hairline,
                color = if (selected) colors.accent.copy(alpha = 0.4f) else colors.hairline,
                shape = RoundedCornerShape(CommunitiesSkin.chipHeight / 2),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = Space.m)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = type.control, fontWeight = FontWeight.Medium),
            color = if (selected) colors.accent else colors.secondaryText,
            maxLines = 1,
        )
    }
}

/**
 * §36's rule, drawn: the knob is on the right when the switch is on, in Arabic and in English.
 *
 * A Material switch mirrors with the paragraph, so in Arabic "on" would put the knob on the left and
 * read as "off" to anyone who has used either direction. This one places its thumb with
 * [absoluteOffset], which ignores the layout direction, and that is the whole point of it existing.
 */
@Composable
fun CommunitiesSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    colors: CommunitiesColors,
    tag: String,
) {
    val width = 46.dp
    val height = 28.dp
    val thumb = 24.dp
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(height / 2))
            .background(if (checked) colors.accent else colors.hairline)
            .clickable { onCheckedChange(!checked) }
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .absoluteOffset(x = if (checked) width - thumb - 2.dp else 2.dp, y = 2.dp)
                .size(thumb)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * One line about a failure, and the way to try again.
 *
 * It is drawn on the page rather than as a toast because the reference has no toast anywhere, and
 * because a line that stays is the only kind a person can read twice.
 */
@Composable
fun CommunitiesNotice(
    text: String,
    isError: Boolean,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    Row(
        // The notice is inset by the page's own edge, so a caller never has to remember to pad it.
        modifier = Modifier
            .padding(horizontal = CommunitiesSkin.screenEdge)
            .fillMaxWidth()
            .clip(RoundedCornerShape(Space.m))
            .background(if (isError) colors.danger.copy(alpha = 0.12f) else colors.surface)
            .padding(horizontal = Space.m, vertical = Space.sm)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = type.secondary),
            color = if (isError) colors.danger else colors.secondaryText,
            modifier = Modifier.weight(1f),
        )
        if (retryLabel != null && onRetry != null) {
            Spacer(Modifier.width(Space.sm))
            QuietAction(
                text = retryLabel,
                onClick = onRetry,
                colors = colors,
                type = type,
                tag = "${tag}_retry",
            )
        }
    }
}

/** A card on the page: the surface tone, the reference's rounding, and no shadow (§9). */
@Composable
fun RowCard(
    colors: CommunitiesColors,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CommunitiesSkin.cornerCard))
            .background(colors.surface),
        content = content,
    )
}

/**
 * §8's row: a picture or a glyph at the reading edge, a name over a line of detail, and whatever the
 * row carries at the far one.
 */
@Composable
fun CommunitiesRow(
    title: String,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    subtitle: String? = null,
    leading: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = CommunitiesSkin.rowHeight)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = Space.l, vertical = Space.sm)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(CommunitiesSkin.rowGap))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontSize = type.rowName, fontWeight = FontWeight.Medium),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = TextStyle(fontSize = type.secondary),
                    color = colors.secondaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Space.xxs),
                )
            }
        }
        trailing()
    }
}

/** §1/§2: the line between two rows inside one card. */
@Composable
fun RowDivider(colors: CommunitiesColors, startInset: Dp = Space.l) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(CommunitiesSkin.hairline)
            .background(colors.hairline),
    )
}

/**
 * §29 M4: the empty state's drawing - two rounded squares, one behind the other, in the icon ink on
 * a glass card.
 *
 * The reference is explicit that this is our own drawing rather than a copy of theirs ("the
 * inventory says illustration and never shows it"), so it is a plain geometric mark and nothing else.
 */
@Composable
fun CommunitiesIllustration(colors: CommunitiesColors, modifier: Modifier = Modifier) {
    GlassSurface(level = GlassLevel.Hero, modifier = modifier.size(CommunitiesSkin.illustrationCard)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .size(CommunitiesSkin.illustrationSquare)
                    .absoluteOffset(x = CommunitiesSkin.illustrationOverlap, y = -CommunitiesSkin.illustrationOverlap)
                    .border(
                        width = 1.5.dp,
                        color = colors.iconInk.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(CommunitiesSkin.illustrationCorner),
                    ),
            )
            Box(
                modifier = Modifier
                    .size(CommunitiesSkin.illustrationSquare)
                    .absoluteOffset(x = -CommunitiesSkin.illustrationOverlap, y = CommunitiesSkin.illustrationOverlap)
                    .border(
                        width = 1.5.dp,
                        color = colors.iconInk,
                        shape = RoundedCornerShape(CommunitiesSkin.illustrationCorner),
                    ),
            )
        }
    }
}

/** §29 M3: the drawing, the headline, the line under it, a quiet way to see an example, and a button. */
@Composable
fun CommunitiesEmptyState(
    copy: CommunitiesCopy,
    colors: CommunitiesColors,
    type: CommunitiesType,
    onSeeExamples: () -> Unit,
    onNewCommunity: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = CommunitiesSkin.screenEdge),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CommunitiesIllustration(colors = colors)
        Text(
            text = copy.emptyTitle,
            style = TextStyle(fontSize = type.pageTitle, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Space.xl).testTag("communities_empty_title"),
        )
        Text(
            text = copy.emptyBody,
            style = TextStyle(fontSize = type.secondary, lineHeight = type.bodyLine),
            color = colors.secondaryText,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Space.sm).testTag("communities_empty_body"),
        )
        QuietAction(
            text = copy.seeExamples,
            onClick = onSeeExamples,
            colors = colors,
            type = type,
            tag = "communities_examples",
        )
        Spacer(Modifier.height(Space.sm))
        AccentButton(
            text = copy.newCommunity,
            enabled = true,
            onClick = onNewCommunity,
            colors = colors,
            type = type,
            tag = "communities_new",
        )
    }
}

/**
 * A sheet from the bottom, over the page it belongs to.
 *
 * The reference draws two of them (the example communities, and §38's one-time consent), and both
 * sit on a dimmed page rather than in a dialog box in the middle. The card consumes its own taps, so
 * a tap on its text does not dismiss it the way a tap on the scrim does.
 */
@Composable
fun CommunitiesSheet(
    onDismiss: () -> Unit,
    colors: CommunitiesColors,
    tag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val night = colors.canvas.luminanceIsDark()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (night) 0.62f else 0.42f))
                .clickable(onClick = onDismiss)
                .testTag("${tag}_scrim"),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(colors.canvas)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding()
                    .padding(CommunitiesSkin.screenEdge)
                    .testTag(tag),
                content = content,
            )
        }
    }
}

/** A dark canvas is the night theme, and this is the one place that has to know it for the scrim. */
private fun Color.luminanceIsDark(): Boolean =
    (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f

/**
 * §29 K2: a search field on a glass card.
 *
 * The hint is the field's own placeholder rather than a text drawn behind it, so a screen-reader dump
 * carries it - the same reason the composer's hint is drawn that way in the chat.
 */
@Composable
fun CommunitiesSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
) {
    GlassSurface(level = GlassLevel.Row, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = CommunitiesSkin.buttonHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(Space.m))
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = colors.iconInk,
                modifier = Modifier.size(CommunitiesSkin.rowIcon),
            )
            Spacer(Modifier.width(Space.sm))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(colors.accent),
                textStyle = TextStyle(fontSize = type.body, color = colors.primaryText),
                modifier = Modifier.weight(1f).padding(end = Space.m).testTag(tag),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = hint,
                                style = TextStyle(fontSize = type.body),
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
}

/**
 * A text field on the skin: the surface tone, one hairline, and the accent as the caret.
 *
 * BasicTextField rather than a Material field because the Material one brings its own focus colour
 * and its own 56dp box, and this app's theme is cream and gold - a gold caret on a channel screen
 * would be the one thing on the page that is not the reference's.
 */
@Composable
fun CommunitiesField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    colors: CommunitiesColors,
    type: CommunitiesType,
    tag: String,
    singleLine: Boolean = true,
    minHeight: Dp = CommunitiesSkin.buttonHeight,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(Space.m))
            .background(colors.surface)
            .border(CommunitiesSkin.hairline, colors.hairline, RoundedCornerShape(Space.m))
            .padding(horizontal = Space.m, vertical = Space.sm),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 4,
            cursorBrush = SolidColor(colors.accent),
            textStyle = TextStyle(fontSize = type.body, color = colors.primaryText),
            modifier = Modifier.fillMaxWidth().testTag(tag),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = hint,
                            style = TextStyle(fontSize = type.body),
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

/** The chevron a row carries when it opens something, at the far edge in either direction. */
@Composable
fun RowChevron(colors: CommunitiesColors) {
    Icon(
        imageVector = rowChevronIcon(),
        contentDescription = null,
        tint = colors.iconInk,
        modifier = Modifier.size(CommunitiesSkin.rowIcon),
    )
}

/**
 * §36 M2 and §38 K2: the icon a community or a channel is being given, with the small edit badge on
 * its corner.
 *
 * The badge sits at the bottom end corner, which follows the paragraph, because it marks the picture
 * rather than pointing anywhere. It is only drawn when there is somewhere to go: [onEdit] null means
 * the icon cannot be changed yet, and a badge that opens nothing would be the half-built look the
 * owner keeps reporting.
 */
@Composable
fun CreatableIcon(
    name: String,
    colors: CommunitiesColors,
    tag: String,
    onEdit: (() -> Unit)?,
    editLabel: String,
    size: Dp = CommunitiesSkin.iconHero,
) {
    Box(contentAlignment = Alignment.BottomEnd, modifier = Modifier.size(size)) {
        SquareAvatar(
            name = name,
            imageUrl = null,
            size = size,
            colors = colors,
            tag = tag,
            corner = Space.xxl,
        )
        if (onEdit != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(CommunitiesSkin.editBadge)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable(onClick = onEdit)
                    .testTag("${tag}_edit"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = editLabel,
                    tint = colors.onAccent,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
