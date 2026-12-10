package com.ramadanplus.core.points

/**
 * The points table from the specification (Phase 9). These numbers are his, not ours:
 * quran page 5, morning adhkar 10, evening adhkar 10, daily deed 15, ward completion 20,
 * Fajr 25, khatma completion 200.
 */
enum class AwardKind(val points: Int) {
    QuranPage(5),
    MorningAdhkar(10),
    EveningAdhkar(10),
    DailyDeed(15),
    WardCompletion(20),
    Fajr(25),
    KhatmaCompletion(200),
}
