package com.ramadanplus.core.design

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The Water Glass surface, applied to a bar.
 *
 * A glass bar here is a gradient and a rim, not a blur, and both reasons are practical:
 *
 *  - **There is nothing behind it to blur.** The bottom bar is in the Scaffold's `bottomBar` slot,
 *    so the content is laid out above it rather than under it. A blur would sample the colour the
 *    bar is already drawn on, and cost a RenderEffect (API 31+, with a fallback path below it) for
 *    a change nobody could see.
 *  - **The two tones it moves between are the app's own two papers**, and both are already held to
 *    the text contrast the palette's test measures. So the labels keep the contrast they had
 *    before this was drawn, which is the one thing a surface treatment must not spend.
 *
 * [content] is laid out exactly as it was: no size, padding or position is touched, and this only
 * draws underneath it. That matters because the bar is under review screen by screen right now.
 */
@Composable
fun GlassBarSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val top = MaterialTheme.colorScheme.surface
    val bottom = MaterialTheme.colorScheme.background
    val rim = Color(GlassBarStops.rim)
    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .drawBehind {
                // The rim: one hairline at the top edge, where a glass edge catches the light. It
                // is drawn inside the box's own bounds, so it cannot add a pixel of height.
                val thickness = 1.dp.toPx()
                drawLine(
                    color = rim.copy(alpha = RIM_ALPHA),
                    start = Offset(0f, thickness / 2f),
                    end = Offset(size.width, thickness / 2f),
                    strokeWidth = thickness,
                )
            },
    ) {
        content()
    }
}

/**
 * The rim at 55%: visible as an edge on cream, and quiet enough that it does not read as a divider
 * drawn across the screen. A full-strength gold line on a bar that scrolls sideways pulls the eye
 * to the bar instead of the screen above it.
 */
private const val RIM_ALPHA: Float = 0.55f

/** A corner radius that means "as round as the height allows": a chip, a pill. */
private const val PILL_CORNER_DP = 999

/**
 * The frosted panes, as numbers first: one row per elevation, and only these rows.
 *
 * The values are the owner's reference of 13 December, written down so a screen cannot choose its
 * own opacity. The rule the table follows is the one that keeps a phone smooth: a blur is the most
 * expensive thing on this list, so it is allowed on the two surfaces that sit over moving content
 * (the bar and a chip on a photograph) and refused on rows, which must not shimmer while they
 * scroll.
 *
 * [Glass] turns a level into the values a composable draws with, and holds no Compose type, so a
 * plain JVM test can hold every number still and measure what the glass does to the text on it.
 */
enum class GlassLevel(
    /** Opacity of the tint, before the no-blur correction in [Glass.alpha]. */
    val alpha: Float,
    /** Opacity of the 1 dp edge. */
    val borderAlpha: Float,
    /** Backdrop blur for the layer behind the pane, in dp. 0 means the pane is a tint, not a blur. */
    val blurDp: Int,
    /** Corner radius in dp, or [PILL_CORNER_DP] for a fully round edge. */
    val cornerDp: Int,
    /** Light along the top edge, 0 when the level has none. */
    val topHighlightAlpha: Float = 0f,
) {
    /** A list row: a tint, no blur. Rows must not shimmer while they scroll. */
    Row(alpha = 0.72f, borderAlpha = 0.10f, blurDp = 0, cornerDp = 20),

    /** The one card a screen is built around. Nearly solid, because it carries the most text. */
    Hero(alpha = 0.92f, borderAlpha = 0.16f, blurDp = 0, cornerDp = 28),

    /** A chip on a photograph: the only small blurred surface. */
    Chip(alpha = 0.55f, borderAlpha = 0.18f, blurDp = 16, cornerDp = PILL_CORNER_DP),

    /** The bottom bar: the only large blurred surface, and the one pane over moving content. */
    Bar(alpha = 0.70f, borderAlpha = 0.14f, blurDp = 24, cornerDp = 28, topHighlightAlpha = 0.22f),

    /** A sheet or a dialog, over the screen it belongs to. */
    Sheet(alpha = 0.94f, borderAlpha = 0.12f, blurDp = 32, cornerDp = 28),
    ;

    val isPill: Boolean get() = cornerDp >= PILL_CORNER_DP
}

/**
 * What a [GlassLevel] becomes on a phone.
 *
 * Two rules that the numbers alone do not carry:
 *
 *  - A blur is a *backdrop* blur. [GlassLevel.blurDp] belongs to the layer that draws the ground
 *    behind the pane, never to the pane itself: `Modifier.blur` on the pane blurs the pane's own
 *    text, which is how a frosted card ends up unreadable. The safe default for a pane is the tint.
 *  - Translucency only reads as glass over something that varies. On a flat cream or navy ground
 *    the tint is invisible, and the pane is its hairline and, at night, its top light. That is why
 *    the bar, which sits over scrolling content, is the one place the effect is real.
 */
object Glass {

    /** `Modifier.blur` arrived in Android 12. Below it a pane keeps its tint and gains opacity. */
    const val MIN_BLUR_API = 31

    /** What a pane without a backdrop blur adds to its tint, so it still reads as a raised pane. */
    const val NO_BLUR_ALPHA_BOOST = 0.08f

    /**
     * The opacity a pane is actually drawn at.
     *
     * Below [MIN_BLUR_API] there is no blur to separate the pane from what is behind it, so the tint
     * is made a little more solid: the surface has to look intentional without the blur, not broken.
     */
    fun alpha(level: GlassLevel, backdropBlur: Boolean): Float {
        val boosted = level.alpha + if (backdropBlur) 0f else NO_BLUR_ALPHA_BOOST
        return boosted.coerceAtMost(1f)
    }

    /** The tint of a pane: navy glass at night, the cream the approved screens use by day. */
    fun tint(level: GlassLevel, night: Boolean): Int = when (level) {
        GlassLevel.Row, GlassLevel.Chip ->
            if (night) RamadanPalette.GlassRowNight else RamadanPalette.GlassRowDay
        GlassLevel.Hero ->
            if (night) RamadanPalette.GlassHeroNight else RamadanPalette.GlassHeroDay
        GlassLevel.Bar, GlassLevel.Sheet ->
            if (night) RamadanPalette.GlassBarNight else RamadanPalette.GlassBarDay
    }

    /**
     * The 1 dp edge, with its opacity already in the alpha channel, so a screen cannot draw the tint
     * at one strength and the edge at another.
     *
     * White at night, ink by day: a white edge on cream is invisible, and a dark edge on navy reads
     * as a shadow rather than as glass.
     */
    fun border(level: GlassLevel, night: Boolean): Int {
        val base = if (night) 0xFFFFFF else RamadanPalette.InkPrimary
        return withAlpha(base, level.borderAlpha)
    }

    /** The blur the layer behind the pane should use. Zero when the device cannot blur. */
    fun backdropBlurDp(level: GlassLevel, blurSupported: Boolean): Int =
        if (blurSupported) level.blurDp else 0

    /** [argb] with [alpha] written into its alpha channel, 0..1 to 0..255. */
    fun withAlpha(argb: Int, alpha: Float): Int {
        val channel = (alpha.coerceIn(0f, 1f) * 255f).toInt() and 0xFF
        return (channel shl 24) or (argb and 0x00FFFFFF)
    }
}

/**
 * A frosted pane at [level]: the tint, the light along the top edge when the level has one, and the
 * 1 dp edge, in that order.
 *
 * It draws and clips only; it blurs nothing, for the reason in [Glass]. A screen that wants a real
 * blur puts one on the ground behind the pane with [Glass.backdropBlurDp].
 *
 * The top light is a night reading: on cream a white highlight is invisible and a dark one would
 * read as a shadow, so the day pane is its hairline and nothing else.
 */
@Composable
fun GlassSurface(
    level: GlassLevel = GlassLevel.Row,
    modifier: Modifier = Modifier,
    night: Boolean = isSystemInDarkTheme(),
    backdropBlur: Boolean = Build.VERSION.SDK_INT >= Glass.MIN_BLUR_API,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = if (level.isPill) CircleShape else RoundedCornerShape(level.cornerDp.dp)
    val tint = Color(Glass.tint(level, night)).copy(alpha = Glass.alpha(level, backdropBlur))
    val edge = Color(Glass.border(level, night))
    val topLight = level.topHighlightAlpha
    Box(
        modifier = modifier
            .clip(shape)
            .background(tint)
            .drawBehind {
                if (night && topLight > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = topLight), Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.35f,
                        ),
                    )
                }
            }
            .border(Space.hairline, edge, shape),
        content = content,
    )
}
