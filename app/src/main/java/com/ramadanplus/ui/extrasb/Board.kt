package com.ramadanplus.ui.extrasb

/**
 * لوحة الإنجازات المشتركة - the shared achievements board.
 *
 * The board is a group's own points ranking, which the server already keeps
 * (`GET /groups/:id/leaderboard`): every member, their points, highest first. It is shared because
 * it is the same list for every member of that group, and it is achievements because points are
 * what this app awards for Fajr, deeds, adhkar and khatma progress.
 *
 * Two people on the same points share a rank, and the next person's rank skips the places the tie
 * took - the way a competition table reads. That is a decision, not an accident: numbering them
 * 1, 2, 3 in list order would tell one of them they were behind when they were not.
 */
data class BoardRow(
    val rank: Int,
    val userId: String,
    val nameAr: String,
    val points: Int,
)

object BoardRanking {

    /** The board as the screen draws it, ranked with ties sharing a place. */
    fun rows(entries: List<BoardEntry>): List<BoardRow> {
        val ordered = entries
            .filter { it.userId.isNotBlank() }
            .sortedWith(compareByDescending<BoardEntry> { it.points }.thenBy { it.displayName })
        val rows = ArrayList<BoardRow>(ordered.size)
        var rank = 0
        var previousPoints: Int? = null
        ordered.forEachIndexed { position, entry ->
            if (previousPoints == null || entry.points != previousPoints) {
                rank = position + 1
                previousPoints = entry.points
            }
            rows += BoardRow(
                rank = rank,
                userId = entry.userId,
                nameAr = entry.displayName.ifBlank { "عضو" },
                points = entry.points,
            )
        }
        return rows
    }

    /** The group's total, which is the number the board is really about. */
    fun total(rows: List<BoardRow>): Int = rows.sumOf { it.points }

    fun leader(rows: List<BoardRow>): BoardRow? = rows.firstOrNull()

    /** The rank a person holds, or null when they are not on this board. */
    fun rankOf(rows: List<BoardRow>, userId: String): Int? =
        rows.firstOrNull { it.userId == userId }?.rank
}
