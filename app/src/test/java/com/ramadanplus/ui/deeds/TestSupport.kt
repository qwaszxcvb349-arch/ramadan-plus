package com.ramadanplus.ui.deeds

/**
 * Test scaffolding for the worship loop. Nothing here is Android: the loop is driven by a
 * snapshot in memory and a clock the test decides on.
 */

/** A [WorshipStorage] that keeps the snapshot in memory and counts the writes. */
class FakeStorage(initial: WorshipSnapshot = WorshipSnapshot()) : WorshipStorage {

    var snapshot: WorshipSnapshot = initial
        private set

    var saveCount: Int = 0
        private set

    override fun load(): WorshipSnapshot = snapshot

    override fun save(snapshot: WorshipSnapshot) {
        this.snapshot = snapshot
        saveCount++
    }
}

/** +03:00, the offset Egypt runs on in summer time. */
const val OFFSET_SUMMER: Int = 3 * 3_600_000

/** +02:00, the offset Egypt runs on in winter time. */
const val OFFSET_WINTER: Int = 2 * 3_600_000

/** 2026-03-01, a Sunday. The numbers were checked against an independent date calculation. */
const val DAY_2026_03_01: Long = 20513L

/** 2026-03-02, a Monday. */
const val DAY_2026_03_02: Long = 20514L

/** A local wall-clock time on a given day, as epoch milliseconds. */
fun localMillis(
    day: Long,
    hour: Int = 0,
    minute: Int = 0,
    second: Int = 0,
    zoneOffsetMillis: Int = OFFSET_SUMMER,
): Long = day * DayKey.MILLIS_PER_DAY +
    hour * 3_600_000L +
    minute * 60_000L +
    second * 1_000L -
    zoneOffsetMillis

fun controllerOn(storage: FakeStorage, userId: String = "user-a"): WorshipController =
    WorshipController(storage = storage, userId = userId)
