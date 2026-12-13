package com.ramadanplus.core.design

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The spacing scale in the type Compose lays out with. The numbers live in [SpaceScale]; these are
 * the same values with their unit, plus the names a screen should use so two screens do not pad
 * their edges by different amounts.
 */
object Space {
    val hairline: Dp = SpaceScale.hairline.dp
    val xxs: Dp = SpaceScale.xxs.dp
    val xs: Dp = SpaceScale.xs.dp
    val s: Dp = SpaceScale.s.dp
    val sm: Dp = SpaceScale.sm.dp
    val m: Dp = SpaceScale.m.dp
    val l: Dp = SpaceScale.l.dp
    val xl: Dp = SpaceScale.xl.dp
    val xxl: Dp = SpaceScale.xxl.dp
    val xxxl: Dp = SpaceScale.xxxl.dp

    /** One touch target, and the gap the redesign leaves under the one raised object. */
    val touch: Dp = SpaceScale.touch.dp

    /** The screen edge: every screen pads its content by this, left and right. */
    val screen: Dp = SpaceScale.l.dp

    /** Inside a card, around its text. */
    val card: Dp = SpaceScale.l.dp

    /** Above and below a list row's text. */
    val rowVertical: Dp = SpaceScale.m.dp

    /** Between two sections of a screen. */
    val section: Dp = SpaceScale.l.dp

    /** Between the lines of one stack: a title over its detail, one field over the next. */
    val stack: Dp = SpaceScale.m.dp

    /** Between two chips on one row. */
    val chip: Dp = SpaceScale.s.dp
}

/** The sizes the screens draw, with their unit. The numbers live in [SizeScale]. */
object Sizes {
    val touchTarget: Dp = SizeScale.touchTarget.dp
    val playerControl: Dp = SizeScale.playerControl.dp
    val playerPlay: Dp = SizeScale.playerPlay.dp
    val playerSmallControl: Dp = SizeScale.playerSmallControl.dp
    val playerSliderHeight: Dp = SizeScale.playerSliderHeight.dp
    val medallion: Dp = SizeScale.medallion.dp
    val medallionLarge: Dp = SizeScale.medallionLarge.dp
    val starSmall: Dp = SizeScale.starSmall.dp
}
