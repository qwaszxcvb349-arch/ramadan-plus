package com.ramadanplus.data.model

import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string

/**
 * The group features beyond the roster: the shared board, challenges, the group khatma and
 * reminders. Shapes are the ones `API_SPECIFICATION.md` section 5 freezes for the deployed
 * service, read from the same JSON envelope as everything else in [Group].
 *
 * Kept in their own file so the four feature streams never edit the same model file.
 */

/** One row of the shared board: `GET /groups/{id}/leaderboard`. */
data class GroupStanding(
    val userId: String,
    val displayName: String,
    val avatarUrl: String?,
    val points: Int,
) {
    companion object {
        fun read(json: JsonValue): GroupStanding = GroupStanding(
            userId = json.string("user_id") ?: json.requiredString("id"),
            displayName = json.string("display_name") ?: "",
            avatarUrl = json.string("avatar_url"),
            points = json.int("points"),
        )
    }
}

/** One participant's progress inside a challenge. */
data class ChallengeProgress(
    val userId: String,
    val displayName: String,
    val progress: Int,
) {
    companion object {
        fun read(json: JsonValue): ChallengeProgress = ChallengeProgress(
            userId = json.string("user_id") ?: json.requiredString("id"),
            displayName = json.string("display_name") ?: "",
            progress = json.int("progress"),
        )
    }
}

/**
 * A group challenge: a shared target the members chase together.
 *
 * [targetType] is one of [TARGET_TYPES] - the server's enum. The app never sends a fifth value,
 * because the server would answer `validation_failed` and the person would see an error for a
 * choice the screen should not have offered.
 */
data class GroupChallenge(
    val id: String,
    val groupId: String?,
    val title: String,
    val description: String?,
    val targetType: String,
    val targetValue: Int,
    val startsAt: String?,
    val endsAt: String?,
    val participants: List<ChallengeProgress> = emptyList(),
) {
    fun progressOf(userId: String): Int? = participants.firstOrNull { it.userId == userId }?.progress

    fun joined(userId: String): Boolean = participants.any { it.userId == userId }

    companion object {
        const val TARGET_QURAN_PAGES = "quran_pages"
        const val TARGET_FAJR_DAYS = "fajr_days"
        const val TARGET_DEEDS = "deeds"
        const val TARGET_ADHKAR = "adhkar"

        /** The four types the contract accepts, in the order the picker draws them. */
        val TARGET_TYPES = listOf(TARGET_QURAN_PAGES, TARGET_FAJR_DAYS, TARGET_DEEDS, TARGET_ADHKAR)

        fun read(json: JsonValue): GroupChallenge = GroupChallenge(
            id = json.requiredString("id"),
            groupId = json.string("group_id"),
            title = json.string("title") ?: "",
            description = json.string("description"),
            targetType = json.string("target_type") ?: TARGET_QURAN_PAGES,
            targetValue = json.int("target_value"),
            startsAt = json.string("starts_at"),
            endsAt = json.string("ends_at"),
            participants = json.array("participants").map { ChallengeProgress.read(it) },
        )
    }
}

/** One member's share of a group khatma, as the server split it. */
data class KhatmaAssignment(
    val userId: String,
    val displayName: String,
    val fromPage: Int,
    val toPage: Int,
    val pagesRead: Int,
) {
    val pages: Int get() = (toPage - fromPage + 1).coerceAtLeast(0)
    val done: Boolean get() = pages > 0 && pagesRead >= pages

    /** The same count as [pages], under the name the reading screens use for it. */
    val pageCount: Int get() = pages

    /** Pages still unread in this range. Never negative, whatever the server reports. */
    val remaining: Int get() = (pageCount - pagesRead).coerceAtLeast(0)

    /** The page this member reads next, or the last page of the range when the range is done. */
    val nextPage: Int get() = (fromPage + pagesRead).coerceIn(fromPage, toPage)

    companion object {
        fun read(json: JsonValue): KhatmaAssignment = KhatmaAssignment(
            userId = json.string("user_id") ?: json.requiredString("id"),
            displayName = json.string("display_name") ?: "",
            fromPage = json.int("from_page"),
            toPage = json.int("to_page"),
            pagesRead = json.int("pages_read"),
        )
    }
}

/**
 * The group's khatma: the server splits 604 pages across the members and keeps the progress.
 *
 * [pagesRead] is the server's sum over every assignment, never a number the app adds up itself.
 */
data class GroupKhatma(
    val id: String,
    val groupId: String?,
    val totalPages: Int,
    val pagesRead: Int,
    val assignments: List<KhatmaAssignment>,
    val createdAt: String?,
) {
    val remaining: Int get() = (totalPages - pagesRead).coerceAtLeast(0)
    val complete: Boolean get() = totalPages > 0 && pagesRead >= totalPages

    /** Whole percent of the plan read, so a progress bar and its label agree. */
    val percent: Int get() = if (totalPages <= 0) 0 else ((pagesRead * 100) / totalPages).coerceIn(0, 100)

    fun mine(userId: String): KhatmaAssignment? = assignments.firstOrNull { it.userId == userId }

    companion object {
        fun read(json: JsonValue): GroupKhatma = GroupKhatma(
            id = json.requiredString("id"),
            groupId = json.string("group_id"),
            totalPages = json.int("total_pages"),
            pagesRead = json.int("pages_read"),
            assignments = json.array("assignments").map { KhatmaAssignment.read(it) },
            createdAt = json.string("created_at"),
        )
    }
}

/** A reminder an owner or an admin set for the group (`POST /groups/{id}/reminders`). */
data class GroupReminder(
    val id: String,
    val text: String,
    val scheduledAt: String,
    val repeat: String,
) {
    companion object {
        const val ONCE = "none"
        const val DAILY = "daily"

        fun read(json: JsonValue): GroupReminder = GroupReminder(
            id = json.requiredString("id"),
            text = json.string("text") ?: "",
            scheduledAt = json.string("scheduled_at") ?: "",
            repeat = json.string("repeat") ?: ONCE,
        )
    }
}
