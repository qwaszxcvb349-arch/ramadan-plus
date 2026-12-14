package com.ramadanplus.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The groups surface: the numbers and the colours sections 20, 27, 35 and 36 of
 * `docs/WHATSAPP_IOS_SKIN.md` draw the groups screens with.
 *
 * Every value names the section it came from, so a number can be argued with instead of hunted.
 * Where the doc has no value the field says so in its own comment and the value is a choice, not a
 * specification.
 *
 * **Direction.** Section 34 makes the flip a mode and not a design: nothing here uses a fixed side.
 * Every row, gap and alignment is written with `start`/`end`, `spacedBy` or an `Alignment` that
 * follows the layout direction, so the same code draws the Arabic screen and its English mirror.
 * The one place a direction-bearing glyph appears is a back arrow, and it is an auto-mirrored icon,
 * which is exactly the exception section 34 keeps for arrows and chevrons.
 *
 * The tokens live here rather than in `core/design` because that module is the religious half's
 * cream-and-gold identity and section 11 keeps the two palettes apart on purpose: the chat skin
 * replaces the colour scheme on the chat, channel, groups and friends screens only.
 */
object GroupsSkin {

    // ---- the grid (doc §8) --------------------------------------------------

    /** §8: the screen edge is 16, and every screen pads its content by it. */
    val screenEdge: Dp = 16.dp

    val hairline: Dp = 1.dp

    // ---- the list row (doc §20 G8) -----------------------------------------

    /** G8: the card's radius is 18, its padding 11 by 13, and the gap between two cards is 8. */
    val cardRadius: Dp = 18.dp
    val cardPadV: Dp = 11.dp
    val cardPadH: Dp = 13.dp
    val cardGap: Dp = 8.dp

    /** G8: the picture is a 46 circle, the name 16.5 at 600, the line under it 13 at 500. */
    val rowAvatar: Dp = 46.dp
    val nameSize = 16.5.sp
    val rowMetaSize = 13.sp

    /** G8: the time is 12 at the far end of the row. */
    val rowTimeSize = 12.sp

    /** §8: 12 between the picture and the text. */
    val rowGap: Dp = 12.dp

    // ---- the two buttons over the list (doc §20 G7) -------------------------

    /** G7: both are 46 tall with a 23 radius; one is filled with the accent, one is glass. */
    val buttonHeight: Dp = 46.dp
    val buttonRadius: Dp = 23.dp
    val buttonLabelSize = 15.sp

    // ---- the page bar (doc §4, §27 G1, §35 S1, §36 N1) ----------------------

    /** §4: the bar is 56 tall, its circles 38, and they sit 8 from the edge. */
    val barHeight: Dp = 56.dp
    val glassCircle: Dp = 38.dp
    val barInset: Dp = 8.dp

    /** §4/§6: the title in a bar is 17 at 600. */
    val barTitleSize = 17.sp
    val barGlyph: Dp = 18.dp

    // ---- the group's own block (doc §27 G2) --------------------------------

    /** G2: the group's picture is 84, its name 21, the line under it a small label. */
    val groupAvatar: Dp = 84.dp
    val groupNameSize = 21.sp

    /** §6: a small label is 12.5 in Arabic. */
    val smallLabelSize = 12.5.sp

    /** G1: the measured colour of that line is in [GroupsColors.subtitle], at weight 500. */
    val groupMetaWeight = FontWeight.Medium

    // ---- the action row (doc §27 G3) ---------------------------------------

    /**
     * G3: four glass circles, no size given. 48 is the app's touch target and the size a thumb
     * hits without aiming, so the row uses it.
     */
    val actionCircle: Dp = 48.dp
    val actionGlyph: Dp = 20.dp
    val actionGap: Dp = 12.dp

    // ---- the type scale (doc §6) -------------------------------------------

    /** §6: a large list title is 34 at 700. */
    val largeTitleSize = 34.sp

    /** §6: a section header is 13 at 600. */
    val sectionHeaderSize = 13.sp

    /** §6: a settings row's label is 17 at 400. */
    val rowLabelSize = 17.sp

    /** §6: a micro label is 11. */
    val microSize = 11.sp

    // ---- the member rows (doc §27 G6) --------------------------------------

    /**
     * G6 draws an avatar, a name and an admin tag per member, with no size of its own. The list
     * row's 48 picture would crowd a card whose padding is 13, so the row uses 44 with the row's
     * own 8 above and below.
     */
    val memberAvatar: Dp = 44.dp
    val memberRowPad: Dp = 8.dp

    // ---- selection (doc §35 S4, §36 A2) ------------------------------------

    /** S4: a selection circle - filled accent when chosen, an outline when not. */
    val selectionCircle: Dp = 22.dp
    val selectionStroke: Dp = 1.5.dp
    val selectionCheck: Dp = 14.dp

    // ---- the chips of chosen people (doc §27 N2, §35 S2) -------------------

    /** N2/S2: a chip carries a name and an X. No height is given; 32 holds a 13 label. */
    val chipHeight: Dp = 32.dp
    val chipRadius: Dp = 16.dp
    val chipLabelSize = 13.sp
    val chipMaxWidth: Dp = 180.dp

    // ---- the search field (doc §35 S2) -------------------------------------

    val searchHeight: Dp = 36.dp
    val searchRadius: Dp = 18.dp
    val searchLabelSize = 15.sp
}

/**
 * The skin's colours by theme, from sections 1 and 2 of the doc.
 *
 * The groups screens do not sit on the app's cream: section 11 says the chat skin replaces the
 * scheme on the chat, channel, groups and friends screens, and the navy-and-gold identity stays on
 * the rest of the app until the owner decides otherwise.
 */
data class GroupsColors(
    /** §1/§2: the app canvas behind the page. */
    val canvas: Color,
    /** The card: §1 surface 1 (`#F7F8FA`) on the white canvas, §2 surface 1 (`#202C33`). */
    val surface: Color,
    /** A raised row inside a card, and the chip behind a chosen person's name. */
    val surfaceHigh: Color,
    /** §1 `#E9EDEF` / §2 `#222D34`: the hairline between two rows. */
    val separator: Color,
    /** §1 `#111B21` / §2 `#E9EDEF`: names, titles, bubble text. */
    val primaryText: Color,
    /** §1 `#667781` / §2 `#8696A0`: the preview, the time, the line under a title. */
    val secondaryText: Color,
    /** §1/§2 `#8696A0`: the placeholder, the unavailable thing. */
    val tertiaryText: Color,
    /** §1/§2 `#25D366`: the send button, the recording circle, the active tab - and here, the
     *  filled action button and the chosen selection circle. */
    val action: Color,
    /** What reads on [action]: white. */
    val onAction: Color,
    /** §1/§2 `#F15C6D`: a failure, a deletion. Never an action. */
    val danger: Color,
    /** §30: `--iconink`, the ink a row's icon is drawn in. */
    val iconInk: Color,
    /** §30: `--accentink`, for selection and text links only. */
    val accentInk: Color,
    /** §4: the glass a bar's circle is filled with - white at 72% by day, white at 10% at night. */
    val glassFill: Color,
    /** §4: the hairline on that glass - the separator by day, white at 14% at night. */
    val glassBorder: Color,
    /** §36 A1: the dark scrim a sheet sits on. */
    val scrim: Color,
    /** §27 G1: the measured colour of the line under a group's name, on the glass. */
    val subtitle: Color,
)

/** §1 light, §2 dark, and §30's two inks. */
@Composable
fun groupsColors(night: Boolean = isSystemInDarkTheme()): GroupsColors = if (night) {
    GroupsColors(
        canvas = Color(0xFF111B21),
        surface = Color(0xFF202C33),
        surfaceHigh = Color(0xFF2A3942),
        separator = Color(0xFF222D34),
        primaryText = Color(0xFFE9EDEF),
        secondaryText = Color(0xFF8696A0),
        tertiaryText = Color(0xFF8696A0),
        action = Color(0xFF25D366),
        onAction = Color(0xFFFFFFFF),
        danger = Color(0xFFF15C6D),
        iconInk = Color(0xFF8696A0),
        accentInk = Color(0xFF53BDEB),
        glassFill = Color(0x1AFFFFFF),
        glassBorder = Color(0x24FFFFFF),
        scrim = Color(0x99000000),
        subtitle = Color(0xFFB9C6CE),
    )
} else {
    GroupsColors(
        canvas = Color(0xFFFFFFFF),
        surface = Color(0xFFF7F8FA),
        surfaceHigh = Color(0xFFE9EDEF),
        separator = Color(0xFFE9EDEF),
        primaryText = Color(0xFF111B21),
        secondaryText = Color(0xFF667781),
        tertiaryText = Color(0xFF8696A0),
        action = Color(0xFF25D366),
        onAction = Color(0xFFFFFFFF),
        danger = Color(0xFFF15C6D),
        iconInk = Color(0xFF667781),
        accentInk = Color(0xFF17618F),
        glassFill = Color(0xB8FFFFFF),
        glassBorder = Color(0xFFE9EDEF),
        scrim = Color(0x99000000),
        subtitle = Color(0xFF3E4A52),
    )
}

/**
 * §27 G1, §35 S1 and §36 N1: the bar a page opens with - a glass circle carrying the way out, the
 * title, and the page's own action at the far end.
 *
 * The action is a slot because the two pages that use it want different things in it: the picker's
 * "التالي" and the naming page's "إنشاء" are both a text that lights up, and the group info page
 * puts its more menu there.
 */
@Composable
fun GroupsPageBar(
    title: String,
    // Null when the screen is a tab root: there is nothing behind a root, and a control that pops
    // out of the whole mode is a trap (main, 14 December). Pushed screens still pass one.
    backIcon: ImageVector? = null,
    backTag: String = "back",
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = groupsColors()
    Row(
        modifier = modifier.fillMaxWidth().height(GroupsSkin.barHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null && backIcon != null) {
            GlassCircleButton(diameter = GroupsSkin.glassCircle, tag = backTag, onClick = onBack) {
                Icon(
                    imageVector = backIcon,
                    contentDescription = "رجوع",
                    tint = colors.primaryText,
                    modifier = Modifier.size(GroupsSkin.barGlyph),
                )
            }
        } else {
            // The same width either way, so a root title stays centred.
            Box(Modifier.size(GroupsSkin.glassCircle))
        }
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.barTitleSize, fontWeight = FontWeight.SemiBold),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).padding(horizontal = GroupsSkin.barInset),
        )
        if (action != null) {
            action()
        } else {
            // The empty slot keeps the title centred whether or not the page has an action.
            Box(Modifier.size(GroupsSkin.glassCircle))
        }
    }
}

/** §4: one of a bar's floating controls - a glass circle with the pane's fill and hairline. */
@Composable
fun GlassCircleButton(
    diameter: Dp,
    tag: String,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = groupsColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(diameter)
            .background(colors.glassFill, CircleShape)
            .border(GroupsSkin.hairline, colors.glassBorder, CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .testTag(tag),
    ) {
        content()
    }
}

/**
 * §20 G7: one of the two buttons over the list. `filled` is the accent one ("مجموعة جديدة") and the
 * other is the glass one ("الانضمام بكود").
 */
@Composable
fun SkinButton(
    text: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
) {
    val colors = groupsColors()
    val shape = RoundedCornerShape(GroupsSkin.buttonRadius)
    // A disabled button is a flat grey, not a faded green: white on 40% green reads as nothing.
    val fill = when {
        filled && enabled -> colors.action
        filled -> colors.surfaceHigh
        else -> colors.glassFill
    }
    val ink = when {
        filled && enabled -> colors.onAction
        enabled -> colors.primaryText
        else -> colors.tertiaryText
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(GroupsSkin.buttonHeight)
            .background(fill, shape)
            .then(
                if (filled) Modifier else Modifier.border(GroupsSkin.hairline, colors.glassBorder, shape),
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = GroupsSkin.buttonLabelSize, fontWeight = FontWeight.SemiBold),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A text action, in the accent when it is usable.
 *
 * §35 S1: "التالي بيلوّن لما يكون فيه مختارين" - the colour is the state, so the unusable one is the
 * tertiary grey rather than a dimmed green.
 */
@Composable
fun SkinTextAction(
    text: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = groupsColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(GroupsSkin.barHeight - 16.dp)
            .padding(horizontal = GroupsSkin.barInset)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = text,
            style = TextStyle(fontSize = GroupsSkin.buttonLabelSize, fontWeight = FontWeight.SemiBold),
            color = if (enabled) colors.action else colors.tertiaryText,
            maxLines = 1,
        )
    }
}

/** §20 G8: a card - radius 18, padding 11 by 13, and a column inside it. */
@Composable
fun GroupsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = groupsColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface, RoundedCornerShape(GroupsSkin.cardRadius))
            .padding(horizontal = GroupsSkin.cardPadH, vertical = GroupsSkin.cardPadV),
        content = content,
    )
}

/** §6: a section header - 13 at 600, in the second text colour. */
@Composable
fun GroupsSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = TextStyle(fontSize = GroupsSkin.sectionHeaderSize, fontWeight = FontWeight.SemiBold),
        color = groupsColors().secondaryText,
        modifier = modifier,
    )
}

/** §1/§2: the hairline between two rows of one card. */
@Composable
fun GroupsDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(GroupsSkin.hairline).background(groupsColors().separator))
}

/**
 * §35 S4 and §36 A2: the circle at the end of a row that says whether a person is chosen.
 *
 * Filled with the accent and carrying a check when chosen, an outline when not. The row around it
 * is also tappable, so a thumb that lands on the name works the same way.
 */
@Composable
fun SelectionCircle(
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = groupsColors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(GroupsSkin.selectionCircle)
            .background(if (selected) colors.action else Color.Transparent, CircleShape)
            .border(
                width = if (selected) 0.dp else GroupsSkin.selectionStroke,
                color = if (selected) Color.Transparent else colors.tertiaryText,
                shape = CircleShape,
            )
            .clickable(role = Role.Checkbox, onClick = onClick)
            .testTag(tag),
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = colors.onAction,
                modifier = Modifier.size(GroupsSkin.selectionCheck),
            )
        }
    }
}

/** §27 N2 and §35 S2: one chosen person, with the X that takes them back out. */
@Composable
fun MemberChip(
    name: String,
    tag: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .height(GroupsSkin.chipHeight)
            .widthIn(max = GroupsSkin.chipMaxWidth)
            .background(colors.surfaceHigh, RoundedCornerShape(GroupsSkin.chipRadius))
            .padding(start = 12.dp, end = 4.dp)
            .testTag(tag),
    ) {
        Text(
            text = name,
            style = TextStyle(fontSize = GroupsSkin.chipLabelSize),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onRemove)
                .testTag("${tag}_remove"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "شيل $name",
                tint = colors.secondaryText,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** A failed or finished call, as one line under whatever caused it. */
@Composable
fun GroupsNoticeLine(
    text: String?,
    isError: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
) {
    if (text == null) return
    val colors = groupsColors()
    Text(
        text = text,
        style = TextStyle(fontSize = GroupsSkin.smallLabelSize),
        color = if (isError) colors.danger else colors.secondaryText,
        modifier = modifier.testTag(tag),
    )
}

/**
 * §27 G4/G5: one row of a group's info card - an outlined icon, the label, and whatever the row
 * carries at its far end.
 *
 * A row with no [onClick] is drawn as a status row and not as a control, so nothing here looks
 * pressable that is not.
 */
@Composable
fun InfoRow(
    icon: ImageVector,
    title: String,
    tag: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = groupsColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(vertical = 10.dp)
            .testTag(tag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.iconInk,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            style = TextStyle(fontSize = GroupsSkin.rowLabelSize),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        if (trailing != null) trailing()
    }
}

/**
 * What a row carries when the thing behind it is not in this build.
 *
 * It is a word, not a button: the alternative was a row that opens nothing, which is the fake
 * control the project's own spec forbids.
 */
@Composable
fun UnavailableTag(modifier: Modifier = Modifier) {
    Text(
        text = "مش في الإصدار ده",
        style = TextStyle(fontSize = GroupsSkin.microSize),
        color = groupsColors().tertiaryText,
        maxLines = 1,
        modifier = modifier,
    )
}

/**
 * §35 S2: the field a picker filters its people by.
 *
 * It is a `BasicTextField` behind a rounded surface rather than an `OutlinedTextField`, because the
 * outline is Material's shape and not the skin's pill.
 */
@Composable
fun GroupsSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = groupsColors()
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = GroupsSkin.searchLabelSize, color = colors.primaryText),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.action),
        modifier = modifier.fillMaxWidth().testTag(tag),
        decorationBox = { field ->
            // The placeholder is stacked under the field, not beside it, so the pill holds one line
            // whether or not somebody has typed into it.
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(GroupsSkin.searchHeight)
                    .background(colors.surface, RoundedCornerShape(GroupsSkin.searchRadius))
                    .padding(horizontal = 12.dp),
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = TextStyle(fontSize = GroupsSkin.searchLabelSize),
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
