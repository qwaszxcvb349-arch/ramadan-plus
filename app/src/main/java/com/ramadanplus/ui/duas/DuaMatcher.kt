package com.ramadanplus.ui.duas

/**
 * Which stored duas a question is asking for.
 *
 * This is a lookup, not an answer: the app only ever shows a duaa it already has, with the
 * reference printed under it, and it never composes a duaa of its own. That is the same rule the
 * server's assistant works under, applied to the part of the corpus the app carries itself - so a
 * question about the iftar duaa still gets the real text on a phone with no connection, and a
 * question the corpus knows nothing about gets nothing rather than a guess.
 *
 * Matching is on Arabic keywords after normalisation, which is what lets «دعاء الافطار» and
 * «ادعية الفطور» find the same rows without a language model.
 */
object DuaMatcher {

    /** Words that make a duaa relevant, per duaa id. Deliberately narrow: a false match is worse. */
    private val KEYWORDS: Map<String, List<String>> = mapOf(
        "hilal" to listOf("هلال", "رؤيه الهلال", "الشهر الجديد"),
        "iftar_dhahaba_az_zama" to listOf("افطار", "فطرت", "ذهب الظما", "ظمأ"),
        "iftar_rahma" to listOf("افطار", "فطرت", "برحمتك التي وسعت"),
        "before_food_bismillah" to listOf("قبل الطعام", "بسم الله قبل الاكل", "الاكل", "السحور"),
        "after_food_hamd" to listOf("بعد الطعام", "بعد الاكل", "الحمد لله الذي اطعمني"),
        "host_blessing" to listOf("الضيف", "صاحب الطعام", "بارك لهم فيما رزقتهم"),
        "iftar_at_host" to listOf("افطرت عند", "عند اهل بيت", "افطر عندكم"),
        "food_served_while_fasting" to listOf("حضر الطعام", "دعي الى طعام", "دعوه للطعام"),
        "qadr_afw" to listOf("ليله القدر", "القدر", "عفو", "العفو", "العشر الاواخر"),
    )

    /** Where the same duaa belongs to more than one occasion, the question can name the occasion. */
    private val OCCASIONS: Map<DuaOccasion, List<String>> = mapOf(
        DuaOccasion.HILAL to listOf("هلال", "الشهر"),
        DuaOccasion.IFTAR to listOf("افطار"),
        DuaOccasion.SUHOOR to listOf("سحور", "السحور"),
        DuaOccasion.QADR to listOf("ليله القدر", "القدر", "العشر الاواخر", "الوتر"),
        DuaOccasion.FOOD to listOf("الطعام", "الاكل", "قبل الاكل", "بعد الاكل"),
        DuaOccasion.GUEST to listOf("الضيف", "الضيافه", "عزيمه"),
    )

    /**
     * The duas a question asks for, best first: the rows whose own keywords appear, then the rows
     * of an occasion the question names. Empty when the question is about something else.
     */
    fun match(items: List<Dua>, question: String): List<Dua> {
        val asked = normalize(question)
        if (asked.isEmpty()) return emptyList()

        val direct = items.filter { duaa ->
            KEYWORDS[duaa.id].orEmpty().any { keyword -> asked.contains(normalize(keyword)) }
        }
        val byOccasion = OCCASIONS.entries
            .filter { (_, words) -> words.any { asked.contains(normalize(it)) } }
            .flatMap { (occasion, _) -> DuaCatalog.itemsFor(items, occasion) }

        return (direct + byOccasion).distinctBy { it.id }.sortedBy { it.order }
    }

    /**
     * Arabic as it is typed, not as it is printed: no diacritics, no tatweel, and the letters
     * people write interchangeably folded together, so «إفطار» and «افطار» are the same word.
     */
    fun normalize(text: String): String {
        val out = StringBuilder(text.length)
        for (character in text) {
            when (character) {
                in '\u064B'..'\u065F', '\u0670', '\u0640' -> Unit
                'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
                'ى' -> out.append('ي')
                'ة' -> out.append('ه')
                'ؤ' -> out.append('و')
                'ئ' -> out.append('ي')
                else -> out.append(character)
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }
}
