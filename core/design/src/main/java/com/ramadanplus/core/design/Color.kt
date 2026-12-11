package com.ramadanplus.core.design

import androidx.compose.ui.graphics.Color

// Navy night + soft gold (spec Phase 2). No pure black, no saturated gold.
//
// Every value comes from [RamadanPalette]; this file only gives it the type Compose draws with, so
// the numbers live in one place and a JVM test can assert them.

val NavyDeep = Color(RamadanPalette.NavyDeep)
val NavySurface = Color(RamadanPalette.NavySurface)
val NavySurfaceHigh = Color(RamadanPalette.NavySurfaceHigh)
val NavyLine = Color(RamadanPalette.NavyLine)

val GoldSoft = Color(RamadanPalette.GoldSoft)
val GoldBright = Color(RamadanPalette.GoldBright)
val GoldDeep = Color(RamadanPalette.GoldDeep)

/** The gold text is drawn in on paper: darker than [GoldDeep] so it clears 4.5:1 on cream. */
val GoldInk = Color(RamadanPalette.GoldInk)

val CreamBackground = Color(RamadanPalette.CreamBackground)
val CreamSurface = Color(RamadanPalette.CreamSurface)
val CreamLine = Color(RamadanPalette.CreamLine)
val CreamOutline = Color(RamadanPalette.CreamOutline)
val InkPrimary = Color(RamadanPalette.InkPrimary)
val InkSecondary = Color(RamadanPalette.InkSecondary)

val SuccessGreen = Color(RamadanPalette.SuccessGreen)
val AlertRed = Color(RamadanPalette.AlertRed)
val AlertRedSoft = Color(RamadanPalette.AlertRedSoft)
val AlertRedDeep = Color(RamadanPalette.AlertRedDeep)

/** The gold of the played part of a track, and the base of the ayah highlight. */
val GoldAccent = Color(RamadanPalette.GoldAccent)

/** The band behind the ayah being recited. Already transparent; do not apply alpha again. */
val AyahHighlightFill = Color(RamadanPalette.AyahHighlight)

/** The one word being recited, inside that band. */
val WordHighlightFill = Color(RamadanPalette.WordHighlight)

/** The ayah-end medallion and the number it holds. */
val AyahNumberGold = Color(RamadanPalette.AyahNumberGold)

// The Water Glass player bar.
val PlayerBarSurface = Color(RamadanPalette.PlayerBarSurface)
val PlayerBarIcon = Color(RamadanPalette.PlayerBarIcon)
val PlayerBarGold = Color(RamadanPalette.PlayerBarGold)
val PlayerBarTrack = Color(RamadanPalette.PlayerBarTrack)
val PlayerBarMuted = Color(RamadanPalette.PlayerBarMuted)
