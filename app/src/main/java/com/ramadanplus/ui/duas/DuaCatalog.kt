package com.ramadanplus.ui.duas

import android.content.Context

/**
 * When a duaa is said. The keys are the ones the data file uses, so a typo in the file fails the
 * build instead of producing a duaa that never shows under any heading.
 */
enum class DuaOccasion(val key: String, val titleAr: String) {
    HILAL("hilal", "رؤية الهلال"),
    IFTAR("iftar", "الإفطار"),
    SUHOOR("suhoor", "السحور"),
    QADR("qadr", "ليلة القدر"),
    FOOD("food", "الطعام"),
    GUEST("guest", "الضيافة"),
    ;

    companion object {
        fun fromKey(key: String): DuaOccasion? = entries.firstOrNull { it.key == key }
    }
}

/**
 * One duaa of Ramadan: the wording exactly as the book prints it, the occasion, and the hadith
 * reference the book gives for it.
 *
 * [text] is never edited, re-vocalised or shortened. It came out of the fetched page by script, and
 * `DuaCatalogTest` checks that it still appears there verbatim, because a duaa that has drifted
 * from its source is the one mistake this screen cannot make.
 */
data class Dua(
    val order: Int,
    val id: String,
    val occasions: Set<DuaOccasion>,
    val title: String,
    val text: String,
    val reference: String,
    val note: String,
    val sourcePage: Int,
)

/**
 * Reads the bundled Ramadan duaa table (`assets/duas/duas.tsv`).
 *
 * Parsed in plain Kotlin so it can be tested without a device, and strict: a line with the wrong
 * number of columns, an unparseable number or an unknown occasion is an error, because a duaa that
 * loads with half its fields is worse than one that fails loudly at build time.
 */
object DuaCatalog {

    /** Column order, in the order the file declares them. */
    val COLUMNS: List<String> = listOf(
        "order",
        "id",
        "occasions",
        "title",
        "text",
        "reference",
        "note",
        "sourcePage",
    )

    const val DATA_ASSET = "duas/duas.tsv"
    const val TAKHRIJ_ASSET = "duas/takhrij_source_pages.txt"

    fun parse(raw: String): List<Dua> {
        val items = mutableListOf<Dua>()
        raw.lineSequence().forEachIndexed { index, rawLine ->
            val line = rawLine.trimEnd('\r')
            if (line.isBlank() || line.startsWith("#")) return@forEachIndexed
            val fields = line.split('\t')
            val where = "duas.tsv line ${index + 1}"
            require(fields.size == COLUMNS.size) {
                "$where: expected ${COLUMNS.size} columns, found ${fields.size}"
            }
            val order = fields[0].toIntOrNull()
                ?: throw IllegalArgumentException("$where: order '${fields[0]}' is not a number")
            val sourcePage = fields[7].toIntOrNull()
                ?: throw IllegalArgumentException("$where: sourcePage '${fields[7]}' is not a number")
            val occasions = fields[2].split(',').map { key ->
                DuaOccasion.fromKey(key.trim())
                    ?: throw IllegalArgumentException("$where: unknown occasion '${key.trim()}'")
            }.toSet()
            require(occasions.isNotEmpty()) { "$where: no occasions" }
            items += Dua(
                order = order,
                id = fields[1],
                occasions = occasions,
                title = fields[3],
                text = fields[4],
                reference = fields[5],
                note = fields[6],
                sourcePage = sourcePage,
            )
        }
        require(items.isNotEmpty()) { "duas.tsv parsed to nothing" }
        val duplicateIds = items.groupBy { it.id }.filterValues { it.size > 1 }.keys
        require(duplicateIds.isEmpty()) { "duas.tsv repeats ids: $duplicateIds" }
        return items.sortedBy { it.order }
    }

    /** The duas of one occasion, in the order the book prints them. */
    fun itemsFor(items: List<Dua>, occasion: DuaOccasion): List<Dua> =
        items.filter { occasion in it.occasions }.sortedBy { it.order }
}

/**
 * The bundled duas, read once from the APK.
 *
 * They are in the assets because iftar and the last ten nights are exactly when a phone may have no
 * connection. Loading is lazy: the screen asks for the catalog when it opens.
 */
class DuaRepository(context: Context) {

    private val appContext = context.applicationContext

    private val items: List<Dua> by lazy {
        val raw = appContext.assets.open(DuaCatalog.DATA_ASSET)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        DuaCatalog.parse(raw)
    }

    fun items(): List<Dua> = items
}
