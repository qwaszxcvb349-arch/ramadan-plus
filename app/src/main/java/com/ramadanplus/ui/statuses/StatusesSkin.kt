package com.ramadanplus.ui.statuses

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Every number and colour the skin reference gives for §٢٣ and §٢٤, in one place.
 *
 * They are here rather than sprinkled through the composables because they are the part a person
 * compares against WhatsApp: a ring of 3dp and an avatar of 52dp is a spec, not a taste, and two
 * screens that each pick their own 56 is how a tray stops looking like one tray. Where the reference
 * names a colour it is that colour; where it does not (the status backgrounds) the value comes from
 * the app's own theme so both schemes keep working.
 */
internal object StatusesSkin {

    // §٢٣ U1: my own row.
    val myAvatar = 56.dp
    val myBadge = 21.dp
    val myName = 16.5.sp
    val myHint = 12.5.sp

    // §٢٣ U2: one author's row.
    val rowAvatar = 52.dp
    val ring = 3.dp
    val rowName = 16.5.sp
    val rowTime = 12.5.sp

    // §٢٣ U6–U8: writing a status.
    val composerText = 27.sp
    val composerLine = 38.sp
    val glassCircle = 38.dp
    val colourDot = 26.dp
    val contactsButton = 36.dp
    val sendButton = 52.dp

    /**
     * The audience chips under the composer. A pill rather than a square corner, so the two values
     * read as a choice on the gradient and not as two buttons competing with the send button.
     */
    val chipRadius = 18.dp

    // §٢٣ U10–U11: watching one.
    val progressBar = 3.dp
    val progressRestAlpha = 0.34f
    val viewerAvatar = 32.dp
    val viewerName = 14.5.sp
    val viewerTime = 12.sp
    val replyField = 44.dp
    val heartButton = 44.dp

    // §٢٤ V1–V3: my own status and who saw it.
    val myStatusText = 19.sp
    val myStatusLine = 26.sp
    val caption = 12.sp
    val statRadius = 16.dp
    val statPaddingVertical = 11.dp
    val statPaddingHorizontal = 13.dp
    val statNumber = 16.5.sp
    val statLabel = 11.5.sp
    val viewerRowAvatar = 38.dp
    val viewerRowName = 15.5.sp
    val viewerRowTime = 12.sp
    val viewerRowHeart = 19.dp

    // §3.2: who saw it. The sheet is 60% of the screen at most, 28dp top corners, and its rows are
    // 60dp with a 42dp face - the numbers the reference gives, so the sheet matches the tray above it.
    val seenBySheetRadius = 28.dp
    val seenByCount = 12.sp
    val seenByRow = 60.dp
    val seenByAvatar = 42.dp
    val seenByName = 15.sp
    val seenByNameLine = 20.sp
    val seenByTime = 12.sp
    val seenByTimeLine = 16.sp

    /** The divider starts where the name does, not at the screen edge: 1dp, inset past the face. */
    val seenByDividerInset = 70.dp

    /** 60% of the screen, the cap the reference puts on the sheet. */
    fun seenBySheetHeight(screen: androidx.compose.ui.unit.Dp) = screen * 0.6f

    /** The sheet's own shape: rounded at the top, square where it meets the bottom of the screen. */
    val seenBySheetShape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = seenBySheetRadius,
        topEnd = seenBySheetRadius,
    )

    /** The ring of a status nobody has opened yet. Named in the reference. */
    val ringNew = Color(0xFF25D366)

    /** The ring of one that has been opened: the reference gives a value for each scheme. */
    val ringSeenDark = Color(0xFF5A6A73)
    val ringSeenLight = Color(0xFFB6C0C6)

    /** The heart in the viewer, and the smaller one beside a person who reacted. */
    val heart = Color(0xFFFF4E6A)
    val viewerHeart = Color(0xFFFF3B4E)
}
