package com.ramadanplus.ui.home

import com.ramadanplus.ui.duas.Dua
import com.ramadanplus.ui.duas.DuaOccasion

/**
 * Which supplication the home card may show on a given day.
 *
 * The catalogue is a Ramadan catalogue, and its occasions are not interchangeable: a duaa for the
 * last ten nights on an ordinary December evening is out of season, and a phone that shows it has
 * not understood the day it is in. So the pool is filtered by the season first, and only then is one
 * picked by the calendar day.
 *
 * Pure on purpose: the rule is the part worth testing, and it is tested without a device.
 */
object HomeDuaChoice {

    /**
     * The longest text the home card takes.
     *
     * The card is one glance on a scrolling screen, and the longest supplications in the catalogue
     * run to several lines that would push the rest of the home out of sight. The full text is on
     * the worship tab, which is where a person reads a long duaa anyway.
     */
    const val MAX_HOME_CHARS = 240

    /**
     * Whether [dua] belongs on the home card when the day is (or is not) in Ramadan and is (or is
     * not) one of the last ten nights.
     */
    fun fits(dua: Dua, inRamadan: Boolean, lastTenNights: Boolean): Boolean {
        if (dua.text.length > MAX_HOME_CHARS) return false
        return when {
            // The last ten nights are the season the qadr duaa was said in, so everything fits.
            lastTenNights -> true
            inRamadan -> DuaOccasion.QADR !in dua.occasions
            // Outside Ramadan only the occasions that happen all year: eating, and hosting a guest.
            else -> dua.occasions.all { it == DuaOccasion.FOOD || it == DuaOccasion.GUEST }
        }
    }

    /** The supplications the home card may use today, in catalogue order. */
    fun pool(items: List<Dua>, inRamadan: Boolean, lastTenNights: Boolean): List<Dua> =
        items.filter { fits(it, inRamadan, lastTenNights) }

    /**
     * The day's supplication: stable for one day, different the next.
     *
     * [dayOfYear] rather than a random number, because a person who opens the app twice in one
     * evening must read the same duaa both times.
     */
    fun pick(pool: List<Dua>, dayOfYear: Int): Dua? = pool.getOrNull(Math.floorMod(dayOfYear, pool.size.coerceAtLeast(1)))
}
