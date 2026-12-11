package com.ramadanplus.ui.home

/**
 * What a share of the khatma or an achievement says.
 *
 * Pure and Arabic, because the words a person sends to their family should not depend on which
 * screen they tapped: the same progress produces the same sentence from the home card and from the
 * rewards screen.
 *
 * Nothing here claims a reward from Allah for a number. It states the progress and stops, which is
 * the same rule the deeds and the points follow on screen.
 */
object ShareFormat {

    /** "قرأت ١٢٠ من ٦٠٤ صفحة في ختمة رمضان بلس. آخر موضع: البقرة ٥." */
    fun khatmaText(pagesRead: Int, pageCount: Int, lastPlaceAr: String?): String {
        val pages = ArabicCount.digits(pagesRead.coerceAtLeast(0))
        val total = ArabicCount.digits(pageCount.coerceAtLeast(1))
        val head = "قرأت $pages من $total صفحة في ختمة رمضان بلس."
        return if (lastPlaceAr.isNullOrBlank()) head else "$head آخر موضع: $lastPlaceAr."
    }

    /**
     * "أنا المستوى ٣ بـ ٢٤٠ نقطة في رمضان بلس."
     *
     * Built from the card's own two strings rather than from numbers, so the share cannot disagree
     * with what the person is looking at when they tap it.
     */
    fun achievementText(levelTextAr: String, pointsTextAr: String): String =
        "أنا $levelTextAr بـ $pointsTextAr في رمضان بلس."
}

/** Arabic-Indic digits, the way the rest of the app writes numbers. */
internal object ArabicCount {
    fun digits(value: Int): String = value.toString().map { character ->
        when (character) {
            in '0'..'9' -> '٠' + (character - '0')
            else -> character
        }
    }.joinToString("")
}
