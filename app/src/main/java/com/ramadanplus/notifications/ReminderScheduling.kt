package com.ramadanplus.notifications

/**
 * Which reminders to set, and which to take away, for one moment in time.
 *
 * This is the decision, kept apart from the alarm manager so it can be tested without Android: given
 * the person's switches, the schedules they have edited, today's prayer times and the clock, it says
 * one thing per kind - set an alarm at this moment, or leave no alarm at all.
 *
 * The rules it encodes, in the order they matter:
 * - a kind that is switched off, or that this app cannot deliver, has no alarm;
 * - a reminder whose time has already passed today has no alarm, rather than one that fires at once;
 * - a reminder whose anchor prayer time is not known has no alarm, rather than one at the wrong time.
 */
data class PlannedReminder(val kind: NotificationKind, val fireAtMillis: Long?)

object ReminderScheduling {

    fun plan(
        settings: Map<NotificationKind, Boolean>,
        schedules: List<ReminderSchedule>,
        anchors: Map<ReminderAnchor, Long?>,
        nowMillis: Long,
        zoneOffsetMillis: Int,
    ): List<PlannedReminder> = schedules.map { schedule ->
        val kind = schedule.kind
        val on = settings[kind] ?: kind.defaultOn
        if (!on || !kind.deliverable) {
            return@map PlannedReminder(kind, null)
        }
        val result = ReminderPlanner.next(
            schedule = schedule,
            anchorMillis = anchors[schedule.anchor],
            nowMillis = nowMillis,
            zoneOffsetMillis = zoneOffsetMillis,
        )
        PlannedReminder(kind, (result as? ReminderPlanner.Result.At)?.epochMillis)
    }

    /**
     * Applies a plan: [schedule] for a kind with a time, [cancel] for one without.
     *
     * Two callbacks rather than an Android dependency, so the same code path is exercised by a test
     * that records what would have happened.
     */
    fun apply(
        plan: List<PlannedReminder>,
        schedule: (NotificationKind, Long) -> Unit,
        cancel: (NotificationKind) -> Unit,
    ) {
        for (item in plan) {
            val at = item.fireAtMillis
            if (at == null) cancel(item.kind) else schedule(item.kind, at)
        }
    }
}
