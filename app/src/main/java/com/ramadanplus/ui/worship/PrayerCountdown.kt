package com.ramadanplus.ui.worship

import kotlin.math.roundToLong

/**
 * How the screen writes numbers and how much time is left.
 *
 * Kept apart from the composable so the arithmetic can be tested without a device: a countdown that
 * is one second wrong at the moment a prayer starts is the kind of thing nobody notices until it
 * matters.
 */

/** A number in Arabic-Indic digits, which is how every Egyptian phone and timetable prints them. */
internal fun arabicDigits(number: Int): String = arabicDigits(number.toString())

/** The same for a Long, which is what the countdown arithmetic produces. */
internal fun arabicDigits(number: Long): String = arabicDigits(number.toString())

/** The same for a string of Latin digits, leaving every other character alone. */
internal fun arabicDigits(text: String): String = text.map { arabicDigit(it) }.joinToString("")

private fun arabicDigit(character: Char): Char = when (character) {
    '0' -> '٠'
    '1' -> '١'
    '2' -> '٢'
    '3' -> '٣'
    '4' -> '٤'
    '5' -> '٥'
    '6' -> '٦'
    '7' -> '٧'
    '8' -> '٨'
    '9' -> '٩'
    else -> character
}

/**
 * "٢ س ١٤ د ٠٩ ث" - how long until the next prayer.
 *
 * Seconds are always shown, so the number visibly moves every second instead of sitting still for a
 * minute at a time, which reads as a frozen screen. Minutes and seconds are padded inside the hour
 * so the line does not jump sideways as it counts down.
 */
internal fun formatCountdown(remainingMillis: Long): String {
    val safe = remainingMillis.coerceAtLeast(0)
    val hours = safe / 3_600_000
    val minutes = (safe % 3_600_000) / 60_000
    val seconds = (safe % 60_000) / 1_000
    return when {
        hours > 0 -> "${arabicDigits(hours)} س ${arabicDigits(minutes)} د ${arabicDigits(pad(seconds))} ث"
        minutes > 0 -> "${arabicDigits(minutes)} د ${arabicDigits(pad(seconds))} ث"
        else -> "${arabicDigits(seconds)} ث"
    }
}

private fun pad(value: Long): String = value.toString().padStart(2, '0')

/**
 * Milliseconds left until [targetMillis], never negative.
 *
 * A negative reading is not clamped inside the string formatter alone: the screen also compares this
 * to zero to decide whether a prayer has started, so both read the same number.
 */
internal fun millisUntil(targetMillis: Long, nowMillis: Long): Long =
    (targetMillis - nowMillis).coerceAtLeast(0)

/** Rounds a remaining time to whole seconds the way the display does, for tests and logs. */
internal fun remainingSeconds(targetMillis: Long, nowMillis: Long): Long =
    (millisUntil(targetMillis, nowMillis) / 1_000.0).roundToLong()
