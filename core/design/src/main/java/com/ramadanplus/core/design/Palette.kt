package com.ramadanplus.core.design

/**
 * The colours the owner approved on the Quran screens, as plain ARGB integers.
 *
 * They are integers, not `Color`s, on purpose: a palette is checkable without a device, and a
 * plain JVM test can hold each value still and measure the contrast between a pair. [Color.kt]
 * turns each one into the `Color` the screens draw with.
 *
 * Most of this is not a new colour. Cream, gold and navy come from this module, and the player
 * bar, the ayah highlight and the ayah-number gold come from the Quran screens, which had them as
 * private literals scattered across three files (`PlaybackBar.kt`, `QuranReaderScreen.kt`,
 * `PrintedPageBody.kt`). Moving those here changes no pixel; it gives them one home.
 *
 * Three values are new, and they are here because the theme had no value for the roles that
 * needed them: `CreamOutline`, `AlertRedSoft` and `AlertRedDeep`. Without them Material filled
 * those roles with its own baseline purple, which is how a lavender chip ended up in a gold app.
 */
object RamadanPalette {

    // Paper. The cream the approved screens are drawn on.
    val CreamBackground: Int = 0xFFF7F3EA.toInt()
    val CreamSurface: Int = 0xFFFFFFFF.toInt()
    val CreamLine: Int = 0xFFE4DCCB.toInt()

    /**
     * The edge of a control, as opposed to a separator: [CreamLine] is a hairline between two
     * blocks of cream and disappears when it has to outline something. This one reads as a line.
     */
    val CreamOutline: Int = 0xFFA99C82.toInt()

    // Ink on paper.
    val InkPrimary: Int = 0xFF16202E.toInt()
    val InkSecondary: Int = 0xFF4A5568.toInt()

    // Gold: soft for large areas, bright for light on navy, deep and ink for text on cream.
    val GoldSoft: Int = 0xFFD9B979.toInt()
    val GoldBright: Int = 0xFFF0D9A4.toInt()

    /** The gold of the approved screens. Decorative on cream, not a text colour: see [GoldInk]. */
    val GoldDeep: Int = 0xFFA98A4B.toInt()

    /**
     * The gold that carries text on paper.
     *
     * [GoldDeep] is the gold the approved screens show, and on the cream it measures 2.95:1, under
     * the 4.5:1 a body text needs. This is that same gold taken darker until it clears the bar on
     * both the cream background (4.95:1) and the white cards (5.48:1), so the next-prayer name, the
     * points total and the small labels can be read without touching the gold that any surface,
     * chip, highlight or bar is drawn with.
     */
    val GoldInk: Int = 0xFF7D6638.toInt()

    /** The gold on the player bar's played track, and the base of the ayah highlight. */
    val GoldAccent: Int = 0xFFC9A227.toInt()

    // Night: the dark counterpart.
    val NavyDeep: Int = 0xFF0B1526.toInt()
    val NavySurface: Int = 0xFF12203A.toInt()
    val NavySurfaceHigh: Int = 0xFF1A2C4A.toInt()
    val NavyLine: Int = 0xFF24395C.toInt()

    // States.
    val SuccessGreen: Int = 0xFF2E7D5B.toInt()
    val AlertRed: Int = 0xFFB3453B.toInt()
    /** The surface an error message sits on, and the red that can be read on it. */
    val AlertRedSoft: Int = 0xFFF3D9D6.toInt()
    val AlertRedDeep: Int = 0xFF8C2A22.toInt()

    // Reading.
    /** The band behind the ayah being recited: the accent gold at 20% over cream. */
    val AyahHighlight: Int = 0x33C9A227
    /** The single word inside that band, when the reciter publishes word timings. */
    val WordHighlight: Int = 0xFFFFE082.toInt()
    /** The ayah-end medallion and the number inside it. */
    val AyahNumberGold: Int = 0xFF8A6D1F.toInt()

    // The Water Glass player bar: charcoal, cream icons, gold for what has been played.
    val PlayerBarSurface: Int = 0xFF4A4A4A.toInt()
    val PlayerBarIcon: Int = 0xFFFFF3D6.toInt()
    val PlayerBarGold: Int = GoldAccent
    val PlayerBarTrack: Int = 0xFF6E6E6E.toInt()
    val PlayerBarMuted: Int = 0xFF9E9E9E.toInt()

    // Glass. The tints the frosted panes are filled with; the opacity is not here, because the same
    // tint is drawn at a different strength at each elevation and that table lives in [GlassLevel].
    // The night tints are the owner's reference of 13 December; the day tints are the same recipe
    // on the cream the approved screens were photographed on, where a white pane is the card the
    // screens already have, one hairline lighter.
    val GlassRowNight: Int = 0xFF0C1C31.toInt()
    val GlassHeroNight: Int = 0xFF0A1A30.toInt()
    val GlassBarNight: Int = 0xFF0B1A2E.toInt()
    val GlassRowDay: Int = 0xFFFFFFFF.toInt()
    val GlassHeroDay: Int = 0xFFFFFFFF.toInt()
    val GlassBarDay: Int = 0xFFFFFDF8.toInt()
}

/**
 * The two papers the bottom bar's glass moves between, and the gold that catches its top edge.
 *
 * They are here as plain integers so the pair can be measured without a device: [GlassBarTest]
 * holds the bar's label colours to 4.5:1 against both ends, which is the only way a surface
 * treatment can be checked before somebody looks at it.
 *
 * The light scheme's surface and background are exactly these two papers - the white card and the
 * cream page - so the gradient never invents a third tone. The dark scheme asks the theme for its
 * own navy pair instead; the composable reads the theme, this object records the light pair.
 */
object GlassBarStops {
    val lightTop: Int get() = RamadanPalette.CreamSurface
    val lightBottom: Int get() = RamadanPalette.CreamBackground
    val rim: Int get() = RamadanPalette.GoldSoft
}
