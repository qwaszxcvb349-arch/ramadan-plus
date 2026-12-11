package com.ramadanplus.ui.extras

/**
 * The routes of the Phase 13 extras, in one place, next to the screens they open.
 *
 * `docs/NAVIGATION_CONTRACT.md` gives every route string in `ui/nav/Routes.kt` to the build
 * stream, and this stream does not edit that file. The names below are this area's own and the
 * registration is one call: `extrasGraph(...)`, added inside the `NavHost`. Nothing else in the
 * shell has to change for the six screens to open.
 */
object ExtrasRoutes {

    /** The hub: the six extras on one screen, each a row. */
    const val Hub = "extras"

    /** إذاعة القرآن. */
    const val Radio = "extras/radio"

    /** ملاحظات قرآنية شخصية. */
    const val Notes = "extras/notes"

    /** منظم رمضان. */
    const val Organiser = "extras/organiser"

    /** مفاجأة اليوم. */
    const val Surprise = "extras/surprise"

    /** حالات الأصدقاء. */
    const val Statuses = "extras/statuses"

    /** البحث الصوتي. */
    const val Voice = "extras/voice"
}
