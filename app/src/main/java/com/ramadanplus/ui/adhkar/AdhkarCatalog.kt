package com.ramadanplus.ui.adhkar

/**
 * Reads the bundled adhkar table (`assets/adhkar/adhkar.tsv`).
 *
 * The table is tab-separated with a comment header, the same shape as the Quran index the app
 * already ships, and it is parsed here in plain Kotlin so the parser can be unit-tested without an
 * Android device. Nothing is defaulted: a line with the wrong number of columns, an unparseable
 * number or an unknown time value is an error, because a dhikr that loads with half its fields is
 * worse than one that fails loudly at build time.
 */
object AdhkarCatalog {

    /** Column order, in the order the file declares them. */
    val COLUMNS: List<String> = listOf(
        "order",
        "id",
        "times",
        "repeat",
        "title",
        "reference",
        "note",
        "printedRepeat",
        "sourcePage",
        "text",
        "eveningText",
        "eveningQuote",
    )

    /** The asset paths, so a caller cannot invent one. */
    const val DATA_ASSET = "adhkar/adhkar.tsv"

    /**
     * The post-prayer set, in its own file rather than appended to the book's section 27.
     *
     * `adhkar.tsv` is a transcription of one printed section, and `AdhkarCatalogTest` pins it at 24
     * items with orders 1..24 so a missing line cannot pass as a short session. These are different
     * words from different hadiths, said at a different moment, so they are their own table.
     */
    const val POST_PRAYER_ASSET = "adhkar/post_prayer.tsv"
    const val TAKHRIJ_ASSET = "adhkar/takhrij_source_pages.txt"

    fun parse(raw: String): List<Dhikr> {
        val items = mutableListOf<Dhikr>()
        raw.lineSequence().forEachIndexed { index, rawLine ->
            val line = rawLine.trimEnd('\r')
            if (line.isBlank() || line.startsWith("#")) return@forEachIndexed
            val fields = line.split('\t')
            val where = "adhkar.tsv line ${index + 1}"
            require(fields.size == COLUMNS.size) {
                "$where: expected ${COLUMNS.size} columns, found ${fields.size}"
            }
            val order = fields[0].toIntOrNull()
                ?: throw IllegalArgumentException("$where: order '${fields[0]}' is not a number")
            val repeat = fields[3].toIntOrNull()
                ?: throw IllegalArgumentException("$where: repeat '${fields[3]}' is not a number")
            val sourcePage = fields[8].toIntOrNull()
                ?: throw IllegalArgumentException("$where: sourcePage '${fields[8]}' is not a number")
            val times = parseTimes(fields[2], where)
            items += Dhikr(
                order = order,
                id = fields[1],
                times = times,
                repeat = repeat,
                title = fields[4],
                reference = fields[5],
                note = fields[6],
                printedRepeat = fields[7],
                sourcePage = sourcePage,
                text = fields[9],
                eveningText = fields[10].ifBlank { null },
                eveningQuote = fields[11],
            )
        }
        require(items.isNotEmpty()) { "adhkar.tsv parsed to nothing" }
        val duplicateIds = items.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(duplicateIds.isEmpty()) { "adhkar.tsv repeats ids: $duplicateIds" }
        return items.sortedBy { it.order }
    }

    /** The items of one time of day, in the order the book prints them. */
    fun itemsFor(items: List<Dhikr>, time: AdhkarTime): List<Dhikr> =
        items.filter { it.inTime(time) }.sortedBy { it.order }

    /** How many taps the whole session takes, which is the denominator of the progress bar. */
    fun totalTaps(items: List<Dhikr>, time: AdhkarTime): Int =
        itemsFor(items, time).sumOf { it.repeat }

    private fun parseTimes(value: String, where: String): Set<AdhkarTime> = when (value.trim()) {
        "both" -> setOf(AdhkarTime.MORNING, AdhkarTime.EVENING)
        "morning" -> setOf(AdhkarTime.MORNING)
        "evening" -> setOf(AdhkarTime.EVENING)
        "after_prayer" -> setOf(AdhkarTime.POST_PRAYER)
        else -> throw IllegalArgumentException("$where: unknown times value '$value'")
    }
}
