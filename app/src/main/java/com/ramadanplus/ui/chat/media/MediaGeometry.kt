package com.ramadanplus.ui.chat.media

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Section 13's numbers, each next to the row it came from.
 *
 * A value the doc states is the doc's and is not rounded to look tidier. A value the doc does not
 * state is marked CHOSEN in its own comment and taken from the app's 4-unit grid (§8), so a
 * reviewer can replace it without hunting for where the number came from.
 */
object MediaGeometry {

    // ---- the picture (M1) ---------------------------------------------------

    /**
     * M1: a picture is the bubble. No padding at all, the bubble's own 15 radius, the corner that
     * carries the tail squared, and at most 80% of the conversation's width (§3).
     */
    val maxWidthFraction = 0.80f
    val radius: Dp = 15.dp

    // ---- the caption (M2) and the meta line (§3, §6) ------------------------

    /** M2: a caption is bubble text, so it is 17 on a 23 line. */
    val captionSize = 17.sp
    val captionLineHeight = 23.sp

    /** §3: the padding a bubble uses, which only the caption half of a media bubble uses. */
    val bubblePadH: Dp = 12.dp
    val bubblePadV: Dp = 8.dp

    /** §6: a bubble's time is 11. */
    val metaSize = 11.sp

    /** CHOSEN (grid 4): between the time and whatever sits beside it. */
    val metaGap: Dp = 4.dp

    // ---- the scrim (M3) -----------------------------------------------------

    /**
     * M3: the time and the tick sit on the picture itself, over a real vertical gradient that runs
     * from 0% at the top to 45% black at the bottom edge and is 86 tall. Measured on the render:
     * the darkening climbs from 0.000 to 0.447 across those 86, with no jump anywhere.
     */
    val scrimHeight: Dp = 86.dp
    const val scrimTopAlpha = 0f
    const val scrimBottomAlpha = 0.45f
    val scrimColor: Color = Color.Black

    /** CHOSEN (grid 8 and 4): the meta line's inset from the picture's edge. */
    val scrimInsetH: Dp = 8.dp
    val scrimInsetV: Dp = 6.dp

    // ---- loading (M4) -------------------------------------------------------

    /** M4: a picture still loading is a rectangle at the picture's own ratio with a loading disc. */
    val loadingDisc: Dp = 36.dp

    /** CHOSEN: a ratio to hold the space when neither the header nor the file states one. */
    const val defaultAspect = 4f / 3f

    // ---- the video (M5, M6) -------------------------------------------------

    /** CHOSEN (grid 56): the play disc in the middle of the still. */
    val playDisc: Dp = 56.dp

    /** CHOSEN (grid 20): the triangle inside that disc. */
    val playGlyph: Dp = 20.dp

    /** CHOSEN (grid 4, 2 and 4): the length pill at the still's edge. */
    val durationPillPadH: Dp = 6.dp
    val durationPillPadV: Dp = 2.dp
    val durationPillRadius: Dp = 4.dp

    // ---- the sticker (M7, M8) ----------------------------------------------

    /**
     * M7: a sticker has a fixed size and no bubble behind it. The doc gives the fixed size but no
     * number for it; this is the width the app already drew a sticker at, kept rather than invented.
     */
    val stickerSize: Dp = 148.dp

    /** M7: the time is written under the sticker, on the wallpaper, at the bubble's own 11. */
    val stickerTimeGap: Dp = 2.dp

    /**
     * M11: the opened row's one line. §6 has no size for a row that is not a bubble; 15 is the
     * list's preview size, which is the size the app already uses for a line of quiet text.
     */
    val openedRowSize = 15.sp

    // ---- view once (M9, M13) -----------------------------------------------

    /** M9: the "١" marker in a circle. CHOSEN (grid 20): big enough for a digit at 11. */
    val onceBadge: Dp = 20.dp

    /** CHOSEN (grid 6): how far the marker sits inside the bubble's edge. */
    val onceBadgeInset: Dp = 6.dp

    /**
     * CHOSEN (grid 72): the closed bubble's body.
     *
     * The server keeps a sealed file's url, bytes and dimensions to itself, so there is nothing to
     * size the row by and nothing to draw inside it. A compact block that says "there is media
     * here, sealed" is the honest drawing, which is what M10 asks for.
     */
    val sealedPlaceholderHeight: Dp = 72.dp

    /** CHOSEN: the marker's fill and its ring, which is dotted rather than solid (M9 correction). */
    val onceBadgeFill: Color = Color.Black.copy(alpha = 0.42f)
    val onceBadgeRing: Color = Color.White.copy(alpha = 0.9f)
    val onceBadgeTextSize = 11.sp

    /** M13: the chosen file's small preview above the field. CHOSEN (grid 72 and 10). */
    val previewSize: Dp = 72.dp
    val previewRadius: Dp = 10.dp

    /** M13: the "١" toggle and the cancel control beside it. CHOSEN (grid 32 and 8). */
    val controlDisc: Dp = 32.dp
    val controlGap: Dp = 8.dp

    // ---- the sticker sheet (M14) -------------------------------------------

    /** CHOSEN (grid 64 and 8): one tile in the sheet, and the gaps between tiles. */
    val stickerTile: Dp = 64.dp
    val stickerTileGap: Dp = 8.dp
    val stickerSheetRadius: Dp = 16.dp
}

/**
 * M1: the silhouette of a media bubble.
 *
 * Three corners take the bubble's 15 and the corner nearest the sender is square, exactly as the
 * doc says. There is no tail triangle: the doc draws the picture as the bubble, and a tail drawn
 * outside it would be the one place a picture and a bubble disagree.
 *
 * The squared corner follows the layout direction, never a fixed side: my own message sits at the
 * end of the row, theirs at the start, and start and end swap when the app runs in English.
 */
class MediaBubbleShape(private val mine: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { MediaGeometry.radius.toPx() }
        val squaredOnStart = if (layoutDirection == LayoutDirection.Rtl) mine else !mine
        val corner = CornerRadius(radius)
        val square = CornerRadius(0f)
        val body = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    topLeftCornerRadius = corner,
                    topRightCornerRadius = corner,
                    bottomLeftCornerRadius = if (squaredOnStart) square else corner,
                    bottomRightCornerRadius = if (squaredOnStart) corner else square,
                ),
            )
        }
        return Outline.Generic(body)
    }
}

/** The shape a media bubble of this sender draws with. */
fun mediaBubbleShape(mine: Boolean): Shape = MediaBubbleShape(mine = mine)
