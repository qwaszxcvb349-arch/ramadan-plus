package com.ramadanplus.data.fake

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.PointsSnapshot
import com.ramadanplus.data.model.RewardCertificate
import com.ramadanplus.data.model.RewardCounts
import com.ramadanplus.data.model.RewardItem
import com.ramadanplus.data.model.RewardSelection
import com.ramadanplus.data.model.RewardsView

/**
 * The rewards half of the points contract, in memory.
 *
 * It runs the same shape of rule the server runs (points thresholds, a "none" rule everybody has,
 * and the two counters a test can set: Fajr days and completed khatmas), because a fake that just
 * returned whatever a test asked for would prove nothing about the screen that reads it.
 *
 * The catalogue here is the fake's own, deliberately: the real catalogue is the server's seed, and
 * the app has no copy of it. A test that asserted on a real badge name would be testing the seed
 * file through two layers of indirection.
 */
internal class InMemoryRewards(private val backend: InMemoryBackend) {

    data class Rule(val id: String, val nameAr: String, val icon: String?, val kind: String, val value: Int)

    /** The fake's catalogue. Badges, titles and frames share one rule language, as they do on the server. */
    val badges = listOf(
        Rule("points_100", "وسام مئة نقطة", "🌱", "points", 100),
        Rule("points_500", "وسام خمسمئة نقطة", "🌿", "points", 500),
        Rule("fajr_3", "وسام فجر ٣ أيام", "🌅", "fajr_days", 3),
        Rule("khatma_complete", "وسام الختمة", "📖", "khatma_complete", 1),
    )
    val titles = listOf(
        Rule("title_beginner", "بداية الطريق", "🌱", "none", 0),
        Rule("title_reader", "رفيق الصفحة", "📖", "points", 300),
        Rule("title_dawn", "من رجال الفجر", "🌅", "fajr_days", 7),
    )
    val frames = listOf(
        Rule("frame_plain", "إطار بسيط", "⬜", "none", 0),
        Rule("frame_crescent", "إطار الهلال", "🌙", "points", 100),
        Rule("frame_khatma", "إطار الختمة", "📗", "khatma_complete", 1),
    )

    /** The counters a test drives that the ledger cannot express. */
    var fajrDays: Int = 0
    var khatmaCompleted: Int = 0

    private val earnedBadges = LinkedHashMap<String, String>()
    private val earnedTitles = LinkedHashMap<String, String>()
    private val earnedFrames = LinkedHashMap<String, String>()
    private val certificates = mutableListOf<RewardCertificate>()
    private var selectedTitleId: String? = null
    private var selectedFrameId: String? = null

    fun view(): DataResult<RewardsView> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized DataResult.Failure(
            DataError.Unauthorized("not signed in"),
        )
        grant(me)
        val balance = backend.balanceOf(me)
        DataResult.Success(
            RewardsView(
                points = PointsSnapshot(
                    balance = balance,
                    level = backend.levelFor(balance),
                    levelNameAr = null,
                    nextLevelAt = backend.nextLevelAt(balance),
                    pointsToNextLevel = (backend.nextLevelAt(balance) - balance).coerceAtLeast(0),
                    earnedToday = 0,
                    streakDays = null,
                ),
                badges = rows(badges, earnedBadges),
                titles = rows(titles, earnedTitles),
                frames = rows(frames, earnedFrames),
                certificates = certificates.toList(),
                selection = RewardSelection(selectedTitleId, selectedFrameId),
                counts = RewardCounts(
                    badgesEarned = earnedBadges.size,
                    badgesTotal = badges.size,
                    titlesEarned = earnedTitles.size,
                    titlesTotal = titles.size,
                    framesEarned = earnedFrames.size,
                    framesTotal = frames.size,
                    certificates = certificates.size,
                ),
            ),
        )
    }

    fun selectTitle(id: String?): DataResult<RewardsView> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized DataResult.Failure(
            DataError.Unauthorized("not signed in"),
        )
        grant(me)
        if (id != null && id !in earnedTitles) {
            return@synchronized DataResult.Failure(DataError.Forbidden("that title has not been earned"))
        }
        selectedTitleId = id
        view()
    }

    fun selectFrame(id: String?): DataResult<RewardsView> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized DataResult.Failure(
            DataError.Unauthorized("not signed in"),
        )
        grant(me)
        if (id != null && id !in earnedFrames) {
            return@synchronized DataResult.Failure(DataError.Forbidden("that frame has not been earned"))
        }
        selectedFrameId = id
        view()
    }

    private fun rows(catalogue: List<Rule>, earned: Map<String, String>): List<RewardItem> =
        catalogue.map { rule ->
            RewardItem(
                id = rule.id,
                nameAr = rule.nameAr,
                icon = rule.icon,
                ruleKind = rule.kind,
                ruleValue = rule.value,
                earnedAt = earned[rule.id],
            )
        }

    private fun grant(userId: String) {
        val balance = backend.balanceOf(userId)
        fun satisfied(rule: Rule): Boolean = when (rule.kind) {
            "none" -> true
            "points" -> balance >= rule.value
            "fajr_days" -> fajrDays >= rule.value
            "khatma_complete" -> khatmaCompleted >= rule.value
            else -> false
        }
        val now = backend.now()
        badges.filter(::satisfied).forEach { earnedBadges.putIfAbsent(it.id, now) }
        titles.filter(::satisfied).forEach { earnedTitles.putIfAbsent(it.id, now) }
        frames.filter(::satisfied).forEach { earnedFrames.putIfAbsent(it.id, now) }
        if (khatmaCompleted >= 1 && certificates.none { it.type == "khatma" }) {
            certificates += RewardCertificate(
                id = backend.nextId("cert"),
                type = "khatma",
                titleAr = "شهادة إتمام الختمة",
                serial = "KH-${userId.takeLast(8)}",
                issuedAt = now,
            )
        }
        if (fajrDays >= 30 && certificates.none { it.type == "fajr_30" }) {
            certificates += RewardCertificate(
                id = backend.nextId("cert"),
                type = "fajr_30",
                titleAr = "شهادة رجال الفجر ٣٠ يومًا",
                serial = "FJ30-${userId.takeLast(8)}",
                issuedAt = now,
            )
        }
    }
}
