package com.ramadanplus.ui.communities

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.ui.chat.chatColors

/**
 * The numbers the community pages and the channel pages are drawn with.
 *
 * Every value is a line of `docs/WHATSAPP_IOS_SKIN.md` and names the section it came from, so a
 * number can be argued with instead of hunted. Where the doc has no value, the field says so in its
 * own comment and the value is a choice, labelled as one - the same rule `ui/chat/ChatSurface.kt`
 * follows for the conversation screens.
 */
object CommunitiesSkin {

    // ---- the grid (doc §8) -------------------------------------------------

    /** §8: the screen's edge. The community and channel pages pad by this, not by the chat's 8. */
    val screenEdge: Dp = 16.dp

    /** §4/§8: the bar at the top of a page. */
    val barHeight: Dp = 56.dp

    /** §8: a list row, and the picture in it at 48 with 16 from the edge and 12 to the text. */
    val rowHeight: Dp = 72.dp
    val rowGap: Dp = 12.dp
    val avatarRow: Dp = 48.dp

    /** §29 H2: the community's own avatar is a rounded square 84 across. */
    val avatarHero: Dp = 84.dp

    /** §36 M2: the community's icon while it is being created is 96. */
    val iconHero: Dp = 96.dp

    /** §7: a row's glyph is 16-18, a bar's is 22-24. */
    val rowIcon: Dp = 18.dp
    val barIcon: Dp = 24.dp

    /** §8: one touch target, so a bar control is never smaller than this even when its glyph is 24. */
    val touch: Dp = 48.dp

    /** [CHOSEN] the doc gives no corner for a square avatar or a row card; 20 is the glass row's. */
    val cornerCard: Dp = 20.dp
    val cornerAvatar: Dp = 20.dp

    /** §29 K3/K4 and §36: the controls the reference draws as pills. Height from the 4 grid. */
    val chipHeight: Dp = 32.dp
    val buttonHeight: Dp = 44.dp

    /** §29 M4: the illustration's card, and the two squares inside it. */
    val illustrationCard: Dp = 120.dp
    val illustrationSquare: Dp = 64.dp
    val illustrationOverlap: Dp = 10.dp
    val illustrationCorner: Dp = 18.dp

    /** §36 M2: the small edit badge on the icon while creating. */
    val editBadge: Dp = 28.dp

    /** §29/§38: the hairline that separates two rows inside one card. */
    val hairline: Dp = 1.dp
}

/**
 * The colours these five screens are drawn with, by theme.
 *
 * The conversation screens already carry the reference's palette in [chatColors], so this reads that
 * one for every role it names and adds only the four the chat never draws: the page's own surface,
 * the hairline between rows, the icon ink of a row, and the red the doc reserves for destructive
 * actions. The app's cream and gold stay where they are - §11 says the skin replaces the palette of
 * the chat, group, friends and channel screens, and nothing else.
 */
data class CommunitiesColors(
    /** §1 `#FFFFFF`, §2 `#111B21`: the page. */
    val canvas: Color,
    /** §1 `#F7F8FA`, §2 `#2A3942`: a card on the page, and the segment's track. */
    val surface: Color,
    /** §1 `#E9EDEF`, §2 `#222D34`: the line between two rows. */
    val hairline: Color,
    /** §1 `#111B21`, §2 `#E9EDEF`. */
    val primaryText: Color,
    /** §1 `#667781`, §2 `#8696A0`: a preview, a time, the line under a name. */
    val secondaryText: Color,
    /** §1/§2 `#8696A0`: a placeholder, a disabled label. */
    val tertiaryText: Color,
    /** §1/§2 `#25D366`: the one status colour - verification, the selected segment, a send. */
    val accent: Color,
    /**
     * §7's default icon grey `#8696A0`, in both themes.
     *
     * §30 gives every row icon `--iconink`, but the doc never prints that token's value; §7 does
     * print the icon colour, so that is what stands in for it here rather than a value invented to
     * fill the gap.
     */
    val iconInk: Color,
    /** §1 `#F15C6D`: a destructive action. §2 lists no red, so the same one is used at night. */
    val danger: Color,
    /** §30's one deliberate exception: the heart keeps `#FF3B4E` because it is a reaction, not a status. */
    val heart: Color,
    /** The label on the accent green: white, as the send button is. */
    val onAccent: Color,
)

/** The five screens' colours for the theme the phone is in. */
@Composable
fun communitiesColors(): CommunitiesColors {
    val night = isSystemInDarkTheme()
    val chat = chatColors(night)
    return CommunitiesColors(
        canvas = if (night) Color(0xFF111B21) else Color(0xFFFFFFFF),
        surface = if (night) Color(0xFF2A3942) else Color(0xFFF7F8FA),
        hairline = if (night) Color(0xFF222D34) else Color(0xFFE9EDEF),
        primaryText = chat.primaryText,
        secondaryText = chat.secondaryText,
        tertiaryText = chat.tertiaryText,
        accent = chat.action,
        iconInk = Color(0xFF8696A0),
        danger = Color(0xFFF15C6D),
        heart = Color(0xFFFF3B4E),
        onAccent = Color.White,
    )
}

/**
 * The type sizes, per script.
 *
 * §6 measures the reference's own sizes and §34 rules that each script keeps its own ladder: the
 * Arabic step is the one the frames were drawn at and the English one is a point smaller, because
 * Latin at the Arabic size reads loose. Nothing here carries letter spacing: §34 forbids it on
 * Arabic outright, since negative tracking breaks the joined letters.
 */
class CommunitiesType(arabic: Boolean) {
    /** §6: a screen title in a bar, and a name in a row: 17 at 600. §34: 16 in English. */
    val title: TextUnit = if (arabic) 17.sp else 16.sp

    /** §34: the largest line on a page - the empty state's headline. */
    val pageTitle: TextUnit = if (arabic) 21.sp else 20.sp

    /** §34: a name in a row is 16.5-17 in Arabic and 16 in English. */
    val rowName: TextUnit = if (arabic) 16.5.sp else 16.sp

    /** §34: the line under a name. */
    val secondary: TextUnit = if (arabic) 13.5.sp else 13.sp

    /** §34: a small label - a section header, a counter. */
    val small: TextUnit = if (arabic) 12.5.sp else 12.sp

    /** §34: the micro step - a time at the end of a row. */
    val micro: TextUnit = if (arabic) 11.5.sp else 11.sp

    /** §6: a channel update's text. The doc's own body size, one line shorter than a bubble. */
    val body: TextUnit = if (arabic) 15.sp else 14.sp
    val bodyLine: TextUnit = if (arabic) 22.sp else 20.sp

    /** §6: the label inside a control - a chip, a button. */
    val control: TextUnit = if (arabic) 14.sp else 13.sp
}
