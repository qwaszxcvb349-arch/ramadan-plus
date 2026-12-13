package com.ramadanplus.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One switch per kind, and each one means something.
 *
 * The prompt asks for independent control of every kind of notification. What makes that honest is
 * the `deliverable` flag: a kind this app cannot deliver today is marked so, and the screen says it
 * rather than drawing a switch that changes nothing.
 */
class NotificationSettingsTest {

    private class FakePrefs : NotificationPrefs {
        val values = mutableMapOf<String, Boolean>()
        override fun getBoolean(key: String, fallback: Boolean): Boolean = values[key] ?: fallback
        override fun setBoolean(key: String, value: Boolean) {
            values[key] = value
        }
    }

    @Test
    fun `every kind in the prompt has a switch`() {
        val labels = NotificationKind.entries.map { it.labelAr }
        assertEquals("twelve kinds", 12, labels.size)
        assertTrue(labels.contains("مواقيت الصلاة والأذان"))
        assertTrue(labels.contains("السحور"))
        assertTrue(labels.contains("الإمساك"))
        assertTrue(labels.contains("الإفطار"))
        assertTrue(labels.contains("أذكار الصباح والمساء"))
        assertTrue(labels.contains("الورد القرآني"))
        assertTrue(labels.contains("رجال الفجر"))
        assertTrue(labels.contains("عمل اليوم"))
        assertTrue(labels.contains("الرسائل"))
        assertTrue(labels.contains("الهدايا"))
        assertTrue(labels.contains("تذكيرات المجموعات"))
        assertTrue(labels.contains("ليلة القدر"))
    }

    @Test
    fun `a kind nobody has touched is in its default state`() {
        val store = NotificationSettingsStore(FakePrefs())

        assertTrue(store.isOn(NotificationKind.Prayer))
        assertFalse("the Quran wird reminder is off until someone asks for it", store.isOn(NotificationKind.Wird))
        assertFalse(store.isOn(NotificationKind.Imsak))
    }

    @Test
    fun `turning one kind off leaves the others alone`() {
        val store = NotificationSettingsStore(FakePrefs())

        store.set(NotificationKind.Fajr, false)

        assertFalse(store.isOn(NotificationKind.Fajr))
        assertTrue("the prayer alarm is its own switch", store.isOn(NotificationKind.Prayer))
        assertTrue(store.isOn(NotificationKind.DailyDeed))
    }

    @Test
    fun `a setting survives a new store over the same storage`() {
        val prefs = FakePrefs()
        NotificationSettingsStore(prefs).set(NotificationKind.Adhkar, false)

        assertFalse(NotificationSettingsStore(prefs).isOn(NotificationKind.Adhkar))
    }

    @Test
    fun `the snapshot covers every kind exactly once`() {
        val snapshot = NotificationSettingsStore(FakePrefs()).snapshot()

        assertEquals(NotificationKind.entries.size, snapshot.size)
        assertEquals(NotificationKind.entries.toSet(), snapshot.keys)
    }

    @Test
    fun `kinds that need something from outside are marked as not deliverable yet`() {
        // The two that still need a server event the app does not receive. Marking them is what
        // stops the screen from promising a notification it cannot send.
        assertFalse(NotificationKind.Gifts.deliverable(PushChannel.None))
        assertFalse(NotificationKind.GroupReminders.deliverable(PushChannel.None))
        // Messages used to sit with them. The chat now holds a socket in a foreground service, so a
        // pushed message really does reach a notification and the switch now changes something.
        assertTrue(NotificationKind.Messages.deliverable(PushChannel.None))

        assertTrue(NotificationKind.Prayer.deliverable(PushChannel.None))
        assertTrue(NotificationKind.Suhoor.deliverable(PushChannel.None))
        assertTrue(NotificationKind.Iftar.deliverable(PushChannel.None))
        assertTrue(NotificationKind.Adhkar.deliverable(PushChannel.None))
        assertTrue(NotificationKind.Wird.deliverable(PushChannel.None))
        assertTrue(NotificationKind.Fajr.deliverable(PushChannel.None))
        assertTrue(NotificationKind.DailyDeed.deliverable(PushChannel.None))
    }

    @Test
    fun `keys are stable, because a stored preference outlives a release`() {
        assertEquals("prayer", NotificationKind.Prayer.key)
        assertEquals("daily_deed", NotificationKind.DailyDeed.key)
        assertEquals(NotificationKind.Prayer, NotificationKind.fromKey("prayer"))
        assertEquals(null, NotificationKind.fromKey("not_a_kind"))
    }
}
