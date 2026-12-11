package com.ramadanplus.prayer

import com.ramadanplus.core.prayer.AsrMadhab
import com.ramadanplus.core.prayer.CalculationConvention
import com.ramadanplus.core.prayer.HighLatitudePolicy
import com.ramadanplus.core.prayer.PrayerSettings
import com.ramadanplus.ui.worship.PrayerSettingsLabels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The choices survive a restart, and an unreadable one does not take the others down with it.
 *
 * A stored preference is the one place a half-written or older value reaches the calculation, and
 * the failure would be silent: the person's Hanafi Asr quietly becoming the Shafi one because a
 * later version added a convention to the list.
 */
class PrayerSettingsCodecTest {

    @Test
    fun `every combination survives being written down and read back`() {
        CalculationConvention.entries.forEach { convention ->
            AsrMadhab.entries.forEach { madhab ->
                HighLatitudePolicy.entries.forEach { highLatitude ->
                    val settings = PrayerSettings(convention, madhab, highLatitude)
                    assertEquals(settings, PrayerSettingsCodec.decode(PrayerSettingsCodec.encode(settings)))
                }
            }
        }
    }

    @Test
    fun `nothing stored is the shipped default`() {
        assertEquals(PrayerSettings.DEFAULT, PrayerSettingsCodec.decode(null))
        assertEquals(PrayerSettings.DEFAULT, PrayerSettingsCodec.decode(""))
    }

    @Test
    fun `a name this build does not know falls back on its own`() {
        val stored = "EGYPTIAN|HANAFI|SOMETHING_NEW"
        val decoded = PrayerSettingsCodec.decode(stored)

        assertEquals("the madhab the person chose is kept", AsrMadhab.HANAFI, decoded.madhab)
        assertEquals("the unknown field falls back", HighLatitudePolicy.MIDDLE_OF_NIGHT, decoded.highLatitude)
        assertEquals(CalculationConvention.EGYPTIAN, decoded.convention)

        val short = PrayerSettingsCodec.decode("KARACHI")
        assertEquals(CalculationConvention.KARACHI, short.convention)
        assertEquals(PrayerSettings.DEFAULT.madhab, short.madhab)
        assertEquals(PrayerSettings.DEFAULT.highLatitude, short.highLatitude)
    }

    @Test
    fun `every choice has its own Arabic name on the screen`() {
        val conventions = CalculationConvention.entries.map { PrayerSettingsLabels.convention(it) }
        val madhabs = AsrMadhab.entries.map { PrayerSettingsLabels.madhab(it) }
        val rules = HighLatitudePolicy.entries.map { PrayerSettingsLabels.highLatitude(it) }

        listOf(conventions, madhabs, rules).forEach { labels ->
            labels.forEach { label ->
                assertTrue("a label must not be empty", label.isNotBlank())
                assertTrue(
                    "a label must be in Arabic, not a Latin enum name: $label",
                    label.any { character -> character in '\u0600'..'\u06FF' },
                )
            }
            assertEquals("two choices cannot share one name", labels.size, labels.distinct().size)
        }
        assertNotEquals(PrayerSettingsLabels.madhab(AsrMadhab.SHAFI), PrayerSettingsLabels.madhab(AsrMadhab.HANAFI))
    }
}
