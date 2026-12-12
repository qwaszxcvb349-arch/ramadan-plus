package com.ramadanplus.core.design

/**
 * One step of the type scale as plain numbers, so a JVM test can hold the approved sizes still.
 * [weight] is the FontWeight value: 400 normal, 500 medium, 600 semibold.
 */
data class TypeStep(
    val slot: String,
    val sizeSp: Float,
    val lineHeightSp: Float,
    val weight: Int,
)

/**
 * The type the Quran screens are already set in.
 *
 * Only the slots the app uses are listed here. The others keep the Material default, which is what
 * those screens show today, so this file adds no new look - it writes down the look that exists.
 *
 * The line heights are the approved ones: Arabic carrying its marks needs the extra leading, so
 * 16sp body sits on a 26sp line and 14sp body on 22sp.
 *
 * Letter spacing is zero on every step. Material's defaults are cut for Latin (0.15sp on a title,
 * 0.4sp on small body, 0.5sp on a small label); on Arabic those push the joined letters apart, and
 * Arabic is not letter-spaced. That is the one deliberate difference from the library defaults, and
 * the reason the scale is written out instead of left to `MaterialTheme`.
 */
object TypeScale {
    val displaySmall = TypeStep("displaySmall", sizeSp = 30f, lineHeightSp = 40f, weight = 600)
    val headlineMedium = TypeStep("headlineMedium", sizeSp = 24f, lineHeightSp = 34f, weight = 600)
    val headlineSmall = TypeStep("headlineSmall", sizeSp = 24f, lineHeightSp = 32f, weight = 400)
    val titleLarge = TypeStep("titleLarge", sizeSp = 20f, lineHeightSp = 28f, weight = 500)
    val titleMedium = TypeStep("titleMedium", sizeSp = 16f, lineHeightSp = 24f, weight = 500)
    val bodyLarge = TypeStep("bodyLarge", sizeSp = 16f, lineHeightSp = 26f, weight = 400)
    val bodyMedium = TypeStep("bodyMedium", sizeSp = 14f, lineHeightSp = 22f, weight = 400)
    val bodySmall = TypeStep("bodySmall", sizeSp = 12f, lineHeightSp = 16f, weight = 400)
    val labelLarge = TypeStep("labelLarge", sizeSp = 14f, lineHeightSp = 20f, weight = 500)
    val labelMedium = TypeStep("labelMedium", sizeSp = 12f, lineHeightSp = 16f, weight = 500)
    val labelSmall = TypeStep("labelSmall", sizeSp = 11f, lineHeightSp = 16f, weight = 500)

    /**
     * The two slots the approved redesign adds, and the only ones at weight 700.
     *
     * The next prayer's number is the loudest thing on the home screen and the prayer's name sits
     * above it, so both need a weight the rest of the scale does not use. They are written here
     * rather than set inline on the screen for the same reason as every other step: a size that
     * lives in one screen drifts, and a number that changes with it changes the whole screen.
     */
    val heroNumeral = TypeStep("heroNumeral", sizeSp = 56f, lineHeightSp = 60f, weight = 700)
    val heroName = TypeStep("heroName", sizeSp = 40f, lineHeightSp = 48f, weight = 700)

    /** Every step, in the order Material lists them. */
    val all: List<TypeStep> = listOf(
        displaySmall,
        headlineMedium,
        headlineSmall,
        titleLarge,
        titleMedium,
        bodyLarge,
        bodyMedium,
        bodySmall,
        labelLarge,
        labelMedium,
        labelSmall,
        heroNumeral,
        heroName,
    )
}
