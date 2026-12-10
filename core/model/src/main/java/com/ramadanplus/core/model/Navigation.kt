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
    Challenges("challenges", "التحديات"),
    Account("account", "حسابي"),
    ;

    companion object {
        fun fromRoute(route: String?): TopDestination? = entries.firstOrNull { it.route == route }
    }
}
