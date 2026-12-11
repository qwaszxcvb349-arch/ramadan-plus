package com.ramadanplus.core.selfheal

/**
 * Test doubles that behave like the Android APIs they stand in for, including the way those APIs
 * fail. `RecordingNotificationSurface.post` throws the same `IllegalArgumentException` with the
 * same message `NotificationManager` throws when a channel is missing, so a test that "fixes" a
 * notification crash is fixing the real failure mode and not a convenient one.
 */
class RecordingNotificationSurface : NotificationSurface {

    val channels = linkedSetOf<String>()
    val posted = mutableListOf<String>()

    override fun channelExists(id: String): Boolean = id in channels

    override fun ensureChannel(id: String) {
        channels.add(id)
    }

    fun post(channelId: String) {
        if (channelId !in channels) {
            throw IllegalArgumentException("No Channel found for pkg com.ramadanplus, channelId=$channelId")
        }
        posted.add(channelId)
    }
}

/**
 * The app's adhan path as it was before the fix in dd5d18d: the notification is posted and the
 * channel is created somewhere else, so a fresh install posts into a channel that does not exist.
 */
class AdhanPath(private val surface: RecordingNotificationSurface) {
    fun show() = surface.post("adhan")
}

class RecordingCacheSurface(private var corrupt: Boolean = true) : CacheSurface {
    var clears = 0

    override fun readable(): Boolean = !corrupt

    override fun clear() {
        clears += 1
        corrupt = false
    }

    /** Used to put the corruption back, to test the loop a second time. */
    fun corruptAgain() {
        corrupt = true
    }
}

/** A cache whose clear does nothing: the repair runs, the verification must still fail. */
class StuckCacheSurface : CacheSurface {
    override fun readable(): Boolean = false
    override fun clear() = Unit
}

fun crash(
    type: String = "java.lang.IllegalArgumentException",
    message: String = "No Channel found for pkg com.ramadanplus, channelId=adhan",
    frame: String = "com.ramadanplus.prayer.AdhanNotifier.show(AdhanNotifier.kt:74)",
    at: Long = 1_000L,
    version: String = "0.1.0-scaffold",
): CrashReport = CrashReport(type, message, frame, version, at)
