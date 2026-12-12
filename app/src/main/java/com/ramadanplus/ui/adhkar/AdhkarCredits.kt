package com.ramadanplus.ui.adhkar

/**
 * The credit the adhkar screen shows. A licence condition in spirit, not decoration: the text is
 * somebody else's book, and the app has to say whose.
 *
 * These strings are asserted by `AdhkarCreditsTest`, so a refactor cannot quietly drop the author
 * or the source. The full provenance note, including what the source's terms do and do not grant,
 * is `assets/adhkar/PROVENANCE.md`.
 */
object AdhkarCredits {

    const val BOOK = "حصن المسلم من أذكار الكتاب والسنة"
    const val AUTHOR = "د. سعيد بن علي بن وهف القحطاني"
    const val SECTION = "القسم ٢٧: أذكار الصباح والمساء"
    const val DIGITAL_SOURCE = "المكتبة الشاملة (shamela.ws)، الكتاب ٣١٣٠٧، الصفحات ٥٣-٦٧"
    const val POST_PRAYER_SOURCE =
        "أذكار بعد الصلاة: صحيح مسلم ٥٩١ و٥٩٦أ و٥٩٧أ، بترقيم sunnah.com، " +
            "والألفاظ كما وردت في الحديث."
    const val RETRIEVED = "أُخذ النص في ١٠ ديسمبر ٢٠٢٦"
    const val REFERENCES_NOTE = "تخريج كل ذكر هو تخريج المؤلف نفسه، ويظهر تحت الذكر."
    const val RIGHTS_NOTE =
        "شروط المكتبة الشاملة لا تمنح رخصة لإعادة استخدام النص، والحقوق لأصحابها. " +
            "النص مضمَّن داخل التطبيق وحده، منسوبًا إلى كتابه ومؤلفه ومصدره الرقمي، ولا يُعاد نشره ولا يُبَاع."

    /** Shown, in order, in the sources card at the end of the screen. */
    val lines: List<String> = listOf(
        BOOK,
        AUTHOR,
        SECTION,
        DIGITAL_SOURCE,
        POST_PRAYER_SOURCE,
        RETRIEVED,
        REFERENCES_NOTE,
        RIGHTS_NOTE,
    )
}
