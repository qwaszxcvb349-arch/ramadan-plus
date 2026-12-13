package com.ramadanplus.ui.calls

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The numbers the reference gives for §٢٥, §٣٥ and §٣٨, in one place.
 *
 * Where the reference names a size it is that size. Where it does not, the value is the app's own
 * scale (56dp avatars, 52dp circles) rather than a guess at WhatsApp's, and the comment says so.
 * Colours the reference does not name are taken from the theme, so both schemes keep working.
 */
internal object CallsSkin {

    /**
     * How far a control that is drawn but not built is dimmed.
     *
     * One value for every such control, so "this is not available" reads the same on every call
     * screen instead of three slightly different greys.
     */
    const val inertAlpha = 0.38f

    // §٢٥ C1–C4: the calls tab.
    val segmentHeight = 34.dp
    val segmentText = 13.sp
    val linkRowHeight = 56.dp
    val rowAvatar = 48.dp
    val rowName = 16.sp
    val rowLine = 12.5.sp
    val rowHeight = 64.dp
    val infoGlyph = 18.dp

    // §٢٥ E1–E4: inside a call. The reference gives the structure and the 3×2 order; the sizes are
    // the app's own scale.
    val callAvatar = 96.dp
    val callName = 22.sp
    val callStatusLine = 13.sp
    val callTimer = 17.sp
    val controlCircle = 52.dp
    val controlGlyph = 20.dp
    val endCircle = 64.dp
    val controlGap = 22.dp

    // §٣٥ C1–C4: new call.
    val cardRadius = 14.dp
    val cardRowHeight = 52.dp
    val sectionTitle = 12.sp

    // §٣٥ S1–S4: picking members.
    val chipHeight = 30.dp
    val chipRadius = 15.dp
    val chipText = 12.5.sp
    val selectionCircle = 22.dp
    val selectionBorder = 1.5.dp

    // §٣٨ D1–D4: call details.
    val detailsAvatar = 72.dp
    val detailsName = 19.sp
    val actionCircle = 46.dp
    val participantAvatar = 36.dp
    val participantName = 15.sp
    val participantTime = 12.sp
}
