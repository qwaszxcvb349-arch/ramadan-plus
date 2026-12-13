package com.ramadanplus.ui.invite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The sizes the §37 screens are drawn with.
 *
 * §37 names what each frame holds and never a measurement, so every number here is a choice, and
 * each one says so. The ones that are not choices are read from §7 and §8 and named with the line
 * they come from: a touch target of 48, a bar of 56, the screen edge of 16, the 4/8/12/16 steps.
 */
object InviteSkin {

    /** §8: the bar at the top of a page, and the screen's own edge. */
    val barHeight: Dp = 56.dp
    val screenEdge: Dp = 16.dp

    /** §8: one touch target, so no control on these screens is smaller than a thumb. */
    val touch: Dp = 48.dp

    /**
     * [CHOSEN] §37 Q2's camera area. The doc draws it as the biggest thing on the page under the
     * bar; 340 leaves the guidance line and the two actions under it on a 640-tall phone.
     */
    val scanPanel: Dp = 340.dp

    /** [CHOSEN] the frame inside the camera area: a square that four open corners can frame. */
    val scanFrame: Dp = 232.dp

    /** [CHOSEN] how long one arm of an open corner is, and how thick the stroke is. */
    val cornerArm: Dp = 28.dp
    val cornerStroke: Dp = 3.dp

    /** [CHOSEN] the scan line the reference draws across the frame. */
    val scanLine: Dp = 2.dp

    /** [CHOSEN] the white card the QR sits on, and the symbol inside it. */
    val qrCard: Dp = 248.dp
    val qrSymbol: Dp = 216.dp

    /** [CHOSEN] the person's own picture above their code. */
    val avatarHero: Dp = 72.dp

    /** [CHOSEN] §37 U3's card: wide enough for a name and a follower count beside it. */
    val channelCard: Dp = 152.dp
    val channelAvatar: Dp = 56.dp
    val cornerCard: Dp = 20.dp

    /** [CHOSEN] a sheet's rounding, the same one the group screens use. */
    val cornerSheet: Dp = 20.dp

    /** §37 Q2: the camera area is dark in both themes, the way the reference draws it. */
    val cameraGround: Color = Color(0xFF111B21)

    /** The QR symbol: black on white, never themed - a scanner needs the contrast, not the palette. */
    val qrDark: Color = Color(0xFF000000)
    val qrLight: Color = Color(0xFFFFFFFF)
}
