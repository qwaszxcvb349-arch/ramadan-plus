package com.ramadanplus.ui.rewards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.RewardsView
import com.ramadanplus.ui.nav.AppDeps

/**
 * المكافآت: the points, the level and the four reward kinds the prompt asks for.
 *
 * Every number is the server's (`GET /me/rewards`): the balance, the level, the counts, the
 * catalogues and the chosen title and frame. When the call fails the screen says what failed and
 * draws no numbers at all, because a stale balance shown as if it were current is the app lying
 * about the one thing this screen exists to report.
 */
@Composable
fun RewardsScreen(
    onOpenBadges: () -> Unit,
    onOpenCertificates: () -> Unit,
    onOpenTitles: () -> Unit,
    onOpenFrames: () -> Unit,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel: RewardsViewModel = viewModel(factory = RewardsViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    RewardsContent(
        state = state,
        onRetry = viewModel::refresh,
        onOpenBadges = onOpenBadges,
        onOpenCertificates = onOpenCertificates,
        onOpenTitles = onOpenTitles,
        onOpenFrames = onOpenFrames,
        onOpenHistory = onOpenHistory,
        onBack = onBack,
    )
}

/** The hub without the view model, so it can be drawn from a fixed state. */
@Composable
fun RewardsContent(
    state: RewardsUiState,
    onRetry: () -> Unit,
    onOpenBadges: () -> Unit,
    onOpenCertificates: () -> Unit,
    onOpenTitles: () -> Unit,
    onOpenFrames: () -> Unit,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit,
) {
    RewardsScreenFrame(tag = "screen_rewards") {
        RewardsBackRow(onBack = onBack, tag = "rewards_hub_back")
        Spacer(Modifier.height(Space.section))
        ScreenHeading(
            title = "المكافآت",
            subtitle = "النقاط والمستوى والأوسمة والشهادات والألقاب والإطارات، كلها من الخادم.",
        )
        Spacer(Modifier.height(Space.section))

        when (state) {
            is RewardsUiState.Loading -> Text(
                text = "جارٍ تحميل مكافآتك من الخادم…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("rewards_loading"),
            )

            is RewardsUiState.Unavailable -> {
                RewardsErrorCard(messageAr = state.messageAr, onRetry = onRetry)
                if (state.needsSession) {
                    Spacer(Modifier.height(Space.stack))
                    RewardsNoteLine(
                        text = "المكافآت محفوظة على حسابك على الخادم، وتظهر بعد الدخول.",
                        tag = "rewards_needs_session",
                    )
                }
            }

            is RewardsUiState.Loaded -> {
                PointsSummaryCard(state.view)
                Spacer(Modifier.height(Space.stack))
                SelectedRewardsLine(state.view)
                state.noticeAr?.let { notice ->
                    Spacer(Modifier.height(Space.xs))
                    RewardsNoteLine(text = notice, tag = "rewards_notice")
                }
                state.actionErrorAr?.let { error ->
                    Spacer(Modifier.height(Space.stack))
                    RewardsErrorCard(messageAr = error, onRetry = null, tag = "rewards_action_error")
                }
                Spacer(Modifier.height(Space.section))
                SectionHeading(text = "الأقسام")
                Spacer(Modifier.height(Space.stack))
                RewardsSectionRow(
                    tag = "rewards_row_badges",
                    label = "الأوسمة",
                    detail = RewardsFormat.countAr(state.view.counts.badgesEarned, state.view.counts.badgesTotal),
                    onClick = onOpenBadges,
                )
                RewardsSectionRow(
                    tag = "rewards_row_certificates",
                    label = "الشهادات",
                    detail = RewardsFormat.number(state.view.counts.certificates) + " شهادة",
                    onClick = onOpenCertificates,
                )
                RewardsSectionRow(
                    tag = "rewards_row_titles",
                    label = "الألقاب",
                    detail = RewardsFormat.countAr(state.view.counts.titlesEarned, state.view.counts.titlesTotal),
                    onClick = onOpenTitles,
                )
                RewardsSectionRow(
                    tag = "rewards_row_frames",
                    label = "الإطارات الشخصية",
                    detail = RewardsFormat.countAr(state.view.counts.framesEarned, state.view.counts.framesTotal),
                    onClick = onOpenFrames,
                )
                RewardsSectionRow(
                    tag = "rewards_row_history",
                    label = "سجل النقاط",
                    detail = "كل نقطة وصلت، بترتيب الخادم",
                    onClick = onOpenHistory,
                )
                Spacer(Modifier.height(Space.section))
                RewardsNoteLine(
                    text = "النقاط وسيلة تحفيز في التطبيق، وليست تقييمًا دينيًا. " +
                        "الخادم هو من يقرر النقاط والمكافآت، والتطبيق يعرضها فقط.",
                    tag = "rewards_honesty_note",
                )
            }
        }
    }
}

/** The server's summary: the balance, the level and what is left to the next one. */
@Composable
private fun PointsSummaryCard(view: RewardsView) {
    val points = view.points
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("rewards_points_card")) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Text(
                text = RewardsFormat.number(points.balance),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("rewards_points_balance"),
            )
            Text(
                text = "نقطة",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.xs))
        Text(
            text = "المستوى " + RewardsFormat.number(points.level) +
                (points.levelNameAr?.let { " · " + it } ?: ""),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("rewards_level"),
        )
        Text(
            text = if (points.pointsToNextLevel <= 0) {
                "أنت في أعلى مستوى"
            } else {
                "باقي " + RewardsFormat.number(points.pointsToNextLevel) + " نقطة للمستوى التالي"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("rewards_to_next_level"),
        )
        Text(
            text = "نقاط اليوم: " + RewardsFormat.number(points.earnedToday),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("rewards_earned_today"),
        )
    }
}

/** One way into the four reward kinds and the history. */
@Composable
private fun RewardsSectionRow(tag: String, label: String, detail: String, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag(tag)) {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = Space.xxs)) {
                Text(text = label, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
