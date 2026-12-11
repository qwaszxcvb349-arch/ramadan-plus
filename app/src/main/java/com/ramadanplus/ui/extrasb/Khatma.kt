package com.ramadanplus.ui.extrasb

/**
 * رفيق الختمة الجماعية - the group khatma companion.
 *
 * A group khatma deals the mushaf's 604 pages across the members and asks each of them to read
 * their share. The server owns the deal and the progress (`POST /groups/:id/khatma`,
 * `GET /groups/:id/khatma`, `POST /groups/:id/khatma/progress`); the companion's job is to answer
 * the two questions a person actually has, from that data:
 *
 * - which pages are mine, and where do I continue from;
 * - how far has the group got, and who is carrying it.
 *
 * It never counts a page nobody reported: progress is the sum of what each member sent, and the
 * screen offers the next page rather than assuming one was read.
 */
data class KhatmaCompanionView(
    val totalPages: Int,
    val pagesRead: Int,
    val myAssignment: KhatmaAssignment?,
    val myPagesLeft: Int,
    val myNextPage: Int?,
    val percent: Int,
    val members: List<KhatmaAssignment>,
    val finished: Boolean,
) {
    val hasAssignment: Boolean get() = myAssignment != null

    /** The line under the progress bar: how much of the whole mushaf the group has read. */
    val progressAr: String
        get() = ExtrasBNumbers.digits(pagesRead.coerceAtLeast(0)) + " من " +
            ExtrasBNumbers.digits(totalPages.coerceAtLeast(0)) + " صفحة"

    /** What this person still owes, in their own words. */
    val mineAr: String
        get() = when {
            myAssignment == null -> "لم يُسند إليك جزء من هذه الختمة."
            myPagesLeft == 0 -> "أتممت نصيبك: الصفحات " +
                ExtrasBNumbers.digits(myAssignment.fromPage) + " إلى " +
                ExtrasBNumbers.digits(myAssignment.toPage) + "."
            else -> "نصيبك: الصفحات " +
                ExtrasBNumbers.digits(myAssignment.fromPage) + " إلى " +
                ExtrasBNumbers.digits(myAssignment.toPage) + "، وباقي " +
                ExtrasBNumbers.digits(myPagesLeft) + " صفحة."
        }
}

object KhatmaMath {

    fun view(khatma: GroupKhatma, myUserId: String): KhatmaCompanionView {
        val mine = khatma.assignments.firstOrNull { it.userId == myUserId }
        val left = if (mine == null) 0 else (mine.pages - mine.pagesRead).coerceAtLeast(0)
        val next = if (mine == null || left == 0) null else mine.fromPage + mine.pagesRead
        val total = if (khatma.totalPages <= 0) 1 else khatma.totalPages
        val read = khatma.pagesRead.coerceAtLeast(0)
        val percent = ((read.toLong() * 100L) / total.toLong()).coerceIn(0L, 100L).toInt()
        return KhatmaCompanionView(
            totalPages = khatma.totalPages,
            pagesRead = read,
            myAssignment = mine,
            myPagesLeft = left,
            myNextPage = next,
            percent = percent,
            members = khatma.assignments.sortedWith(
                compareByDescending<KhatmaAssignment> { it.pagesRead }.thenBy { it.fromPage },
            ),
            finished = khatma.assignments.isNotEmpty() && read >= khatma.totalPages,
        )
    }

    /**
     * How many pages the next tap reports.
     *
     * The server caps the number at the person's own share, so asking for more than is left is not
     * an error, it is the last page. The companion sends the smaller of the two, which keeps the
     * number it shows and the number the server stores the same.
     */
    fun pagesToReport(view: KhatmaCompanionView, step: Int): Int {
        if (step <= 0) return 0
        return step.coerceAtMost(view.myPagesLeft.coerceAtLeast(0))
    }

    /** The members who have not finished their share, fewest pages left first. */
    fun behind(khatma: GroupKhatma): List<KhatmaAssignment> = khatma.assignments
        .filter { it.pagesRead < it.pages }
        .sortedBy { it.pages - it.pagesRead }
}
