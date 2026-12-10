package com.ramadanplus.adhan

import com.ramadanplus.core.prayer.PrayerName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The adhan settings without a device.
 *
 * What is checked here is the rule, not Android: which prayers ring, what a stored setting survives,
 * what happens to a setting written by an older version of the app, and that the master switch the
 * engine reads stays in step with the one the screen shows.
 */
class AdhanSettingsTest {

    private class FakePrefs : KeyValuePrefs {
        val strings = mutableMapOf<String, String>()
        val booleans = mutableMapOf<String, Boolean>()
        override fun getString(key: String): String? = strings[key]
        override fun putString(key: String, value: String) { strings[key] = value }
        override fun getBoolean(key: String): Boolean? = booleans[key]
        override fun putBoolean(key: String, value: Boolean) { booleans[key] = value }
    }

    @Test
    fun `a fresh install rings every prayer and never sunrise`() {
        val settings = AdhanSettings.default()
        assertTrue(settings.masterEnabled)
        for (prayer in AdhanPrayers.all) {
            assertEquals("$prayer should ring", AdhanChoice.RING, settings.choiceFor(prayer))
            assertTrue(settings.rings(prayer))
            assertTrue(settings.notifies(prayer))
        }
        assertEquals(AdhanChoice.OFF, settings.choiceFor(PrayerName.SUNRISE))
        assertFalse("sunrise is not called", settings.notifies(PrayerName.SUNRISE))
        assertTrue(settings.ringsAnyPrayer)
    }

    @Test
    fun `the master switch silences every prayer without losing the choices`() {
        val off = AdhanSettings.default().withMaster(false)
        for (prayer in AdhanPrayers.all) {
            assertEquals(AdhanChoice.OFF, off.choiceFor(prayer))
            assertFalse(off.rings(prayer))
            assertFalse(off.notifies(prayer))
        }
        assertFalse(off.ringsAnyPrayer)
        assertFalse(off.notifiesAnyPrayer)
        val onAgain = off.withMaster(true)
        assertEquals(AdhanChoice.RING, onAgain.choiceFor(PrayerName.FAJR))
        val decoded = AdhanSettings.decode(off.encode(), legacyMasterEnabled = null)
        assertEquals(AdhanChoice.RING, decoded.storedChoice(PrayerName.FAJR))
        assertFalse(decoded.masterEnabled)
    }

    @Test
    fun `one prayer can be silent while the rest ring`() {
        val settings = AdhanSettings.default()
            .withChoice(PrayerName.FAJR, AdhanChoice.NOTIFY)
            .withChoice(PrayerName.ISHA, AdhanChoice.OFF)
        assertFalse("Fajr is silent", settings.rings(PrayerName.FAJR))
        assertTrue("Fajr still notifies", settings.notifies(PrayerName.FAJR))
        assertTrue(settings.rings(PrayerName.DHUHR))
        assertFalse("Isha does nothing", settings.notifies(PrayerName.ISHA))
        assertTrue(settings.ringsAnyPrayer)
        assertTrue(settings.notifiesAnyPrayer)
    }

    @Test
    fun `nothing ringing is reported when every prayer is off`() {
        var settings = AdhanSettings.default()
        for (prayer in AdhanPrayers.all) settings = settings.withChoice(prayer, AdhanChoice.OFF)
        assertFalse(settings.ringsAnyPrayer)
        assertFalse(settings.notifiesAnyPrayer)
    }

    @Test
    fun `every combination of choices survives being stored and read back`() {
        val options = AdhanChoice.entries
        var checked = 0
        for (master in listOf(true, false)) {
            for (code in 0 until 243) {
                var rest = code
                var settings = AdhanSettings.default(master)
                for (prayer in AdhanPrayers.all) {
                    settings = settings.withChoice(prayer, options[rest % options.size])
                    rest /= options.size
                }
                val decoded = AdhanSettings.decode(settings.encode(), legacyMasterEnabled = null)
                assertEquals("master=$master code=$code", settings, decoded)
                checked++
            }
        }
        assertEquals(486, checked)
    }

    @Test
    fun `nonsense in storage falls back to the default instead of throwing`() {
        val cases = listOf(null, "", "   ", ";;;", "garbage", "fajr=", "fajr=loud", "master=maybe", "=ring", "v1")
        for (stored in cases) {
            val settings = AdhanSettings.decode(stored, legacyMasterEnabled = null)
            assertTrue("master should default on for [$stored]", settings.masterEnabled)
            for (prayer in AdhanPrayers.all) {
                assertEquals("$prayer for [$stored]", AdhanChoice.RING, settings.choiceFor(prayer))
            }
        }
    }

    @Test
    fun `keys from another version are ignored and the ones we know are kept`() {
        val settings = AdhanSettings.decode(
            "v9;master=1;fajr=notify;dhuhr=off;volume=3;suhoor=on",
            legacyMasterEnabled = null,
        )
        assertEquals(AdhanChoice.NOTIFY, settings.choiceFor(PrayerName.FAJR))
        assertEquals(AdhanChoice.OFF, settings.choiceFor(PrayerName.DHUHR))
        assertEquals(AdhanChoice.RING, settings.choiceFor(PrayerName.ASR))
        assertTrue(settings.masterEnabled)
    }

    @Test
    fun `sunrise written into storage by hand still never rings`() {
        val settings = AdhanSettings.decode("master=1;sunrise=ring", legacyMasterEnabled = null)
        assertFalse(settings.rings(PrayerName.SUNRISE))
        assertFalse(settings.notifies(PrayerName.SUNRISE))
    }

    @Test
    fun `the old single switch decides only until the new settings are saved`() {
        assertFalse("an upgrade must not turn the adhan back on", AdhanSettings.decode(null, false).masterEnabled)
        assertTrue(AdhanSettings.decode(null, true).masterEnabled)
        assertTrue("default when nothing was ever written", AdhanSettings.decode(null, null).masterEnabled)
        assertTrue(
            "a saved setting wins over the old switch",
            AdhanSettings.decode("master=1;fajr=off", legacyMasterEnabled = false).masterEnabled,
        )
        assertFalse(
            "in the other direction too",
            AdhanSettings.decode("master=0", legacyMasterEnabled = true).masterEnabled,
        )
    }

    @Test
    fun `the store reads the old switch on first run and saves both keys`() {
        val own = FakePrefs()
        val prayer = FakePrefs()
        prayer.putBoolean(AdhanSettingsStore.KEY_MASTER, false)

        val store = AdhanSettingsStore(own, prayer)
        val loaded = store.load()
        assertFalse("the person had turned the adhan off in the old screen", loaded.masterEnabled)
        assertEquals(AdhanChoice.RING, loaded.storedChoice(PrayerName.FAJR))

        store.save(loaded.withMaster(true).withChoice(PrayerName.MAGHRIB, AdhanChoice.OFF))

        assertEquals("written for the engine", true, prayer.getBoolean(AdhanSettingsStore.KEY_MASTER))
        assertNotEquals(null, own.getString(AdhanSettingsStore.KEY_SETTINGS))
        val reread = store.load()
        assertTrue(reread.masterEnabled)
        assertEquals(AdhanChoice.OFF, reread.choiceFor(PrayerName.MAGHRIB))
        assertEquals(AdhanChoice.RING, reread.choiceFor(PrayerName.FAJR))
    }

    @Test
    fun `the mirrored key is the one the engine reads`() {
        // PrayerCityStore in com.ramadanplus.prayer reads "adhan_enabled" from the "prayer" file.
        // If that ever changes, this test is the one that says so.
        assertEquals("adhan_enabled", AdhanSettingsStore.KEY_MASTER)
        assertEquals("prayer", AdhanSettingsStore.PRAYER_FILE)
        assertNotEquals(AdhanSettingsStore.PRAYER_FILE, AdhanSettingsStore.OWN_FILE)
    }
}
