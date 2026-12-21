package com.ramadanplus.web

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * What the app has armed, for the page's reminders list.
 *
 * `app.js` asks `app.nextReminders()` for the rows the page cannot know about - the adhan, the warning
 * before it, the iqama, the wird, the dhikr read aloud and the repeating dhikr - and prints them beside
 * its own dhikr log. Every row here comes from the same settings and the same stored timetable the
 * alarms themselves are placed from, so a row that says 05:21 is the row that rings at 05:21. Times
 * that have already passed are dropped: the list is what is coming, not a log.
 *
 * `at` is ISO-8601 with the phone's own offset, because the page reads it with `Date.parse` and turns
 * an unreadable value into a bare string. Nothing here throws: a phone with no city chosen, or a
 * settings file that cannot be read, answers an empty list rather than breaking the page's screen.
 */
object UpcomingReminders {

    private const val TAG = "RamadanPlusReminders"

    fun json(context: Context): String = runCatching { build(context) }.getOrElse { failure ->
        Log.w(TAG, "upcoming reminders could not be built: " + failure.message)
        "[]"
    }

    private fun build(context: Context): String {
        val now = System.currentTimeMillis()
        val rows = JSONArray()
        val stamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }

        fun add(id: String, title: String, kind: String, at: Long?) {
            if (at == null || at <= now) return
            rows.put(
                JSONObject().apply {
                    put("id", id)
                    put("title", title)
                    put("kind", kind)
                    put("at", stamp.format(Date(at)))
                },
            )
        }

        // The five prayers: the adhan itself, the warning before it when it is on, and the iqama when
        // the gap is more than zero - the same three things the app actually places alarms for.
        val settings = Reminders.settings(context)
        val timetable = runCatching {
            JSONObject(AdhanEngine.todayAsJson(context)).optJSONObject("at")
        }.getOrNull()
        for (name in Reminders.PRAYERS) {
            val adhanAt = timetable?.optLong(name, 0L) ?: 0L
            if (adhanAt <= 0L) continue
            val arabic = AdhanEngine.arabicName(name)
            add("adhan:" + name, "أذان " + arabic, "adhan", adhanAt)
            if (settings.soonOn) {
                val minutes = settings.soon[name] ?: 0
                if (minutes > 0) {
                    add("soon:" + name, "تنبيه قبل أذان " + arabic, "adhan_soon", adhanAt - minutes * 60_000L)
                }
            }
            val gap = settings.iqama[name] ?: 0
            if (gap > 0) add("iqama:" + name, "إقامة " + arabic, "iqama", adhanAt + gap * 60_000L)
        }

        WirdReminder.plan(context)?.optString("hhmm")?.takeIf { it.isNotBlank() }?.let { hhmm ->
            add("wird", "ورد القرآن", "wird", WirdReminder.nextAt(hhmm))
        }

        if (DhikrVoice.enabled(context)) {
            val title = DhikrVoice.title(context).ifBlank { "ذكر بصوت" }
            for (slot in DhikrVoice.slots(context).split(",")) {
                val hhmm = slot.trim()
                if (hhmm.isEmpty()) continue
                add("dhikr:" + hhmm, title, "dhikr", DhikrVoice.nextAt(hhmm))
            }
        }

        if (DhikrVoice.repeatEnabled(context)) {
            val text = DhikrVoice.repeatText(context).ifBlank { "ذكر متكرر" }
            add("dhikr:repeat", text, "dhikr", DhikrVoice.repeatNextAt(context))
        }

        return rows.toString()
    }
}
