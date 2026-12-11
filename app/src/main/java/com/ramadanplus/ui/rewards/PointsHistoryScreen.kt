package com.ramadanplus.ui.rewards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.nav.AppDeps

/**
 * سجل النقاط: the server's ledger, newest first, a page at a time.
 *
 * The rows are what the server recorded: the kind, the amount, the running balance after it and
 * the day. Nothing is grouped or totalled here, because a total the app computed would be a second
 * answer to a question the server already answered.
 */
@Composable
fun PointsHistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: PointsHistoryViewModel = viewModel(factory = PointsHistoryViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    RewardsScreenFrame(tag = "screen_points_history") {
        RewardsBackRow(onBack = onBack, tag = "history_back")
        RewardsListHeading(
            title = "سجل النقاط",
            subtitle = "كل نقطة وصلت إلى حسابك، كما سجّلها الخادم.",
        )
        when {
            state.loading -> Text(
                text = "جارٍ تحميل السجل من الخادم…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("history_loading"),
            )

            state.errorAr != null -> {
                RewardsErrorCard(messageAr = state.errorAr.orEmpty(), onRetry = viewModel::refresh, tag = "history_error")
                if (state.needsSession) {
                    Spacer(Modifier.height(Space.stack))
                    RewardsNoteLine(
                        text = "السجل محفوظ على حسابك على الخادم، ويظهر بعد الدخول.",
                        tag = "history_needs_session",
                    )
                }
            }

            state.rows.isEmpty() -> Text(
                text = state.emptyAr.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("history_empty"),
            )

            else -> {
                SectionHeading(
                    text = RewardsFormat.number(state.rows.size) + " عملية",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(Space.stack))
                state.rows.forEach { row ->
                    HistoryRow(row)
                    Spacer(Modifier.height(Space.xs))
                }
                if (state.canLoadMore) {
                    TextButton(onClick = viewModel::loadMore, modifier = Modifier.testTag("history_more")) {
                        Text(if (state.loadingMore) "جارٍ التحميل…" else "المزيد")
                    }
                }
                state.moreErrorAr?.let { error ->
                    RewardsErrorCard(messageAr = error, onRetry = viewModel::loadMore, tag = "history_more_error")
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(row: PointsHistoryRow) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("history_" + row.id)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = row.kindAr,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                row.dateAr?.let { date ->
                    Text(
                        text = date,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = row.amountAr,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "الرصيد " + row.balanceAfterAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
