package com.ramadanplus.data.model

import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.array
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.nested
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string

/**
 * Badges, titles (ألقاب), frames (إطارات) and certificates (شهادات), as `GET /me/rewards` answers.
 *
 * Every value here is the server's. [RewardItem.earnedAt] is the server's timestamp for a reward
 * the account holds and null for one it does not, so "earned" is never something the client
 * decides: a reward with no `earned_at` is locked, whatever the rule text says.
 */
data class RewardItem(
    val id: String,
    val nameAr: String,
    val icon: String?,
    val ruleKind: String,
    val ruleValue: Int,
    val earnedAt: String?,
) {
    val earned: Boolean get() = earnedAt != null

    companion object {
        fun read(json: JsonValue): RewardItem = RewardItem(
            id = json.requiredString("id"),
            nameAr = json.string("name_ar") ?: "",
            icon = json.string("icon")?.ifBlank { null },
            ruleKind = json.string("rule_kind") ?: "none",
            ruleValue = json.int("rule_value"),
            earnedAt = json.string("earned_at"),
        )
    }
}

/** One issued certificate. [serial] is the server's, and the screen shows it instead of inventing one. */
data class RewardCertificate(
    val id: String,
    val type: String,
    val titleAr: String,
    val serial: String,
    val issuedAt: String?,
) {
    companion object {
        fun read(json: JsonValue): RewardCertificate = RewardCertificate(
            id = json.requiredString("id"),
            type = json.string("type") ?: "",
            titleAr = json.string("title_ar") ?: "",
            serial = json.string("serial") ?: "",
            issuedAt = json.string("issued_at"),
        )
    }
}

/** The title and the frame the account chose to show. Null means none chosen, not none earned. */
data class RewardSelection(val titleId: String?, val frameId: String?) {
    companion object {
        fun read(json: JsonValue?): RewardSelection {
            val obj = json?.objectOrNull("selected") ?: json
            return RewardSelection(
                titleId = obj?.string("title_id"),
                frameId = obj?.string("frame_id"),
            )
        }
    }
}

/** How many of each kind the account has, out of the catalogue the server published. */
data class RewardCounts(
    val badgesEarned: Int,
    val badgesTotal: Int,
    val titlesEarned: Int,
    val titlesTotal: Int,
    val framesEarned: Int,
    val framesTotal: Int,
    val certificates: Int,
) {
    companion object {
        fun read(json: JsonValue): RewardCounts = RewardCounts(
            badgesEarned = json.int("badges_earned"),
            badgesTotal = json.int("badges_total"),
            titlesEarned = json.int("titles_earned"),
            titlesTotal = json.int("titles_total"),
            framesEarned = json.int("frames_earned"),
            framesTotal = json.int("frames_total"),
            certificates = json.int("certificates"),
        )
    }
}

/**
 * Everything the rewards screens draw, in the one answer the server gives.
 *
 * The catalogues are complete - locked rows included - because the prompt asks for the badges and
 * the certificates to be seen, not only the ones already held, and a locked row that says how it
 * is earned is the honest way to show a reward that has not been reached yet.
 */
data class RewardsView(
    val points: PointsSnapshot,
    val badges: List<RewardItem>,
    val titles: List<RewardItem>,
    val frames: List<RewardItem>,
    val certificates: List<RewardCertificate>,
    val selection: RewardSelection,
    val counts: RewardCounts,
) {
    /** The title the person chose, when the server says they have it. */
    val selectedTitle: RewardItem?
        get() = selection.titleId?.let { id -> titles.firstOrNull { it.id == id && it.earned } }

    /** The frame the person chose, when the server says they have it. */
    val selectedFrame: RewardItem?
        get() = selection.frameId?.let { id -> frames.firstOrNull { it.id == id && it.earned } }

    fun badge(id: String): RewardItem? = badges.firstOrNull { it.id == id }

    companion object {
        fun read(json: JsonValue): RewardsView = RewardsView(
            points = json.nested("points")?.let { PointsSnapshot.read(it) }
                ?: throw com.ramadanplus.data.json.JsonException("missing points in the rewards answer"),
            badges = json.array("badges").map { RewardItem.read(it) },
            titles = json.array("titles").map { RewardItem.read(it) },
            frames = json.array("frames").map { RewardItem.read(it) },
            certificates = json.array("certificates").map { RewardCertificate.read(it) },
            selection = RewardSelection.read(json),
            counts = json.nested("counts")?.let { RewardCounts.read(it) } ?: RewardCounts(0, 0, 0, 0, 0, 0, 0),
        )
    }
}

/** The body of a choice: one field, sent with an explicit null to clear it. */
internal fun rewardChoiceBody(field: String, id: String?): JsonValue =
    JsonValue.Obj(mapOf(field to jsonString(id)))
