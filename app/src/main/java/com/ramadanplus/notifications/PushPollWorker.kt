package com.ramadanplus.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.UserGift
import com.ramadanplus.ui.nav.AppDeps
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * The phone asks the server what is waiting, and says so if anything is.
 *
 * This is the channel that needs no credential from anyone: no project, no key, no second app. The
 * price is the delay, and the delay is measured rather than promised - every poll records the instant
 * it ran and how long the newest item had already waited, so the number reported to him is the number
 * his own phone saw.
 *
 * It reads endpoints that already exist (`GET /gifts/received`); chat has its own realtime service and
 * is not polled here. The first poll on a fresh install records a marker and says nothing, because
 * announcing gifts that arrived before the app was installed is noise, not a notification.
 */
class PushPollWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!AppDeps.session(context).signedIn()) {
            // Nothing to ask for. This is not a failure, and retrying would only burn battery.
            return Result.success()
        }
        // Before asking what is waiting, tell the server where it could reach this phone. This is
        // the call that was missing: the port, the registrar and the token store all existed, and
        // nothing ever handed the token over, so the instant channel had no address on the server.
        // Doing it here rather than at sign-in means it happens on every poll, so a rotated token or
        // a sign-in that happened while offline is repaired within the quarter hour.
        val push = AppDeps.push(context)
        if (push.channel == PushChannel.Fcm) {
            runCatching {
                push.register(
                    deviceId = AppDeps.deviceId(context),
                    registrar = DevicesPushRegistrar(
                        devices = AppDeps.data(context).devices,
                        device = AppDeps.deviceInfo(context),
                    ),
                )
            }
        }

        val seen = PushSeenStore(context)
        val page = AppDeps.data(context).gifts.received()
        val gifts = when (page) {
            is DataResult.Success -> page.value.items
            is DataResult.Failure -> return Result.retry()
        }
        val now = System.currentTimeMillis() / 1000
        val items = gifts.map { it.toPollItem() }
        val outcome = PushPollDecision.decide(
            items = items,
            lastSeenId = seen.lastId(),
            lastSeenAt = seen.lastAt(),
            now = now,
        )

        if (seen.lastAt() == 0L) {
            // First run: take a marker, announce nothing.
            seen.record(outcome.newestId, newestAt(items), now, delaySeconds = null)
            return Result.success()
        }
        if (outcome.hasSomethingToShow) {
            PushNotifier.show(applicationContext, outcome.fresh)
        }
        seen.record(outcome.newestId, newestAt(items), now, outcome.worstDelaySeconds)
        return Result.success()
    }

    private fun newestAt(items: List<PollItem>): Long = items.maxOfOrNull { it.createdAtEpochSeconds } ?: 0L
}

/** Which gift became a notification, and how late it was. */
private fun UserGift.toPollItem(): PollItem = PollItem(
    id = id,
    kind = NotificationKind.Gifts,
    title = "وصلتك هدية",
    body = (fromName ?: "صاحبك") + (giftNameAr?.let { " أرسل لك $it" } ?: " أرسل لك هدية"),
    createdAtEpochSeconds = PushIso.seconds(createdAt),
)

/**
 * The server's timestamps are ISO 8601. Parsed here with [Calendar] rather than `java.time` so the
 * app's minimum Android version can run it, and a timestamp it cannot read becomes 0 - which makes an
 * item look new rather than silently never notifying.
 */
object PushIso {

    fun seconds(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        val match = PATTERN.find(iso) ?: return 0L
        val (year, month, day, hour, minute, second) = match.destructured
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                year.toInt(), month.toInt() - 1, day.toInt(),
                hour.toInt(), minute.toInt(), second.toInt(),
            )
        }
        return calendar.timeInMillis / 1000
    }

    private val PATTERN = Regex("""(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})""")
}

/** What this phone has already been told about, and what the last poll actually saw. */
class PushSeenStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("push_poll", Context.MODE_PRIVATE)

    fun lastId(): String? = prefs.getString(KEY_ID, null)

    fun lastAt(): Long = prefs.getLong(KEY_AT, 0L)

    /** The measured delay of the last poll, for the report; null when it had nothing to show. */
    fun lastDelaySeconds(): Long? =
        if (prefs.contains(KEY_DELAY)) prefs.getLong(KEY_DELAY, 0L) else null

    fun record(id: String?, at: Long, polledAt: Long, delaySeconds: Long?) {
        prefs.edit().apply {
            if (id != null) putString(KEY_ID, id)
            putLong(KEY_AT, at)
            putLong(KEY_POLLED_AT, polledAt)
            if (delaySeconds != null) putLong(KEY_DELAY, delaySeconds)
        }.apply()
    }

    private companion object {
        const val KEY_ID = "last_id"
        const val KEY_AT = "last_at"
        const val KEY_POLLED_AT = "polled_at"
        const val KEY_DELAY = "last_delay_seconds"
    }
}

/**
 * Fifteen minutes is the platform's floor for periodic work, so it is the interval asked for and the
 * ceiling promised. A request below it is raised to fifteen silently, which is why promising anything
 * shorter would be a lie.
 */
object PushPollScheduler {

    const val WORK_NAME = "push-poll"
    const val INTERVAL_MINUTES = 15L

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<PushPollWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
