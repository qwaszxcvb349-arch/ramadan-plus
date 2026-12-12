package com.ramadanplus

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ramadanplus.ui.backup.BackupFormat
import com.ramadanplus.ui.backup.BackupStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The backup, end to end on a device with real values: write, export, wipe, import, compare.
 *
 * The point of the check is the comparison at the end, not the file. A backup that writes a file and
 * restores nothing looks identical from the outside, so the numbers have to come back and be read.
 *
 * The values are the kinds the app's own stores use - an int page, a long instant, a string surah
 * name, a set of favourites, a boolean switch and a float - because a backup that keeps strings and
 * loses ints would pass a string-only test.
 */
@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val storeName = "backup_roundtrip_check"

    private fun prefs() = context.getSharedPreferences(storeName, Context.MODE_PRIVATE)

    @Test
    fun aWipeAndARestoreBringEveryValueBack() {
        // What the app's stores would have written.
        prefs().edit()
            .putInt("last_page", 42)
            .putLong("last_at", 1_796_871_420_527L)
            .putString("last_surah", "البقرة")
            .putStringSet("favourites", setOf("dua_qadr", "dua_iftar"))
            .putBoolean("notifications_on", true)
            .putFloat("text_scale", 1.5f)
            .commit()

        val before = prefs().all
        assertTrue("the sample data has to be there before the check means anything", before.size == 6)

        val snapshot = BackupStore(context).snapshot()
        val file = BackupFormat.encode(snapshot, System.currentTimeMillis())
        assertTrue("the file carries the store", file.contains(storeName))

        // The wipe a reinstall does.
        prefs().edit().clear().commit()
        assertEquals("everything is gone", 0, prefs().all.size)

        val restored = BackupFormat.decode(file)
        val written = BackupStore(context).restore(restored)

        assertTrue("something was written back", written > 0)
        val after = prefs().all
        assertEquals("every key is back", before.keys, after.keys)
        assertEquals("the int is an int", 42, after["last_page"])
        assertEquals("the long is a long", 1_796_871_420_527L, after["last_at"])
        assertEquals("the string is the same words", "البقرة", after["last_surah"])
        assertEquals("the set is the same elements", setOf("dua_qadr", "dua_iftar"), after["favourites"])
        assertEquals("the switch is on", true, after["notifications_on"])
        assertEquals("the float kept its value", 1.5f, after["text_scale"])

        prefs().edit().clear().commit()
    }
}
