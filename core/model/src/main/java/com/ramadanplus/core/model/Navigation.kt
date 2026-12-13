package com.ramadanplus.core.model

/**
 * The five top-level destinations of RAMADAN+ (spec Phase 2).
 * Routes and Arabic labels live here so they are unit-testable without Android.
 */
enum class TopDestination(
    val route: String,
    val labelAr: String,
) {
    Home("home", "الرئيسية"),
    Quran("quran", "القرآن"),
    Worship("worship", "العبادات"),
    Challenges("challenges", "التحديثات"),
    Account("account", "حسابي"),

    /**
     * The two destinations he added to the bar himself.
     *
     * Both screens already existed and were reachable from the account tab; he asked for them on the
     * bar, and the bar carries all seven rather than grouping any of them. The routes are the ones
     * the navigation graph already registers, so a slot opens the same screen the account tab opens.
     */
    Friends("friends", "الأصدقاء"),
    Assistant("assistant", "البوت"),
    ;

    companion object {
        fun fromRoute(route: String?): TopDestination? = entries.firstOrNull { it.route == route }
    }
}
