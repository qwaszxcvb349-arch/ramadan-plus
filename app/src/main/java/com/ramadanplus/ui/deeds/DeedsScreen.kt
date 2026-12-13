package com.ramadanplus.ui.deeds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.ramadanplus.ui.worship.arabicDigits
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.points.AwardKind
import com.ramadanplus.core.points.FajrBadge

/**
 * The daily worship loop: the deed of the day with its check-off, and the Fajr record with the
 * streak, the badges and the points that come from both.
 *
 * The wording follows the specification. The Fajr record is the person's own word and the screen
 * says so; a missed day costs nothing; and the points line says they are motivation rather than a
 * religious score.
 */
@Composable
fun DeedsScreen() {
    val context = LocalContext.current
    val viewModel: DeedsViewModel = viewModel(factory = DeedsViewModel.Factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    DeedsScreenContent(
        state = state,
        onToggleDeed = viewModel::toggleDeed,
        onAnotherDeed = viewModel::requestAnotherDeed,
        onFajrChange = viewModel::setFajr,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun DeedsScreenContent(
    state: WorshipState,
    onToggleDeed: () -> Unit,
    onAnotherDeed: () -> Unit,
    onFajrChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.xl)
            .testTag("screen_deeds"),
        verticalArrangement = Arrangement.spacedBy(Space.section),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                // The heading says what the tab that opens it says. He read the tab in the reference
                // app as التحديثات, and a person who taps one word and lands on another has to work
                // out whether they are in the right place. The card inside keeps عمل اليوم, which is
                // the name of the thing it holds.
                text = "التحديثات",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = state.weekdayAr + " · " + arabicDigits(state.day.iso()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!state.canEdit) FrozenBanner()

        PointsCard(state)
        DeedCard(state = state, onToggleDeed = onToggleDeed, onAnotherDeed = onAnotherDeed)
        FajrCard(state = state, onFajrChange = onFajrChange)

        Text(
            text = "النقاط وسيلة تحفيز في التطبيق، وليست تقييمًا دينيًا.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FrozenBanner() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
        modifier = Modifier.fillMaxWidth().testTag("frozen_banner"),
    ) {
        Text(
            text = "هذا يوم سابق. لا يمكن تعديل ما سُجل فيه بعد أن بدأ يوم جديد.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(Space.card),
        )
    }
}

@Composable
private fun PointsCard(state: WorshipState) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Space.card),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "نقاطك",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Text(
                    text = arabicDigits(state.totalPoints),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("points_total"),
                )
                Text(
                    text = "نقطة",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "المستوى " + arabicDigits(state.level),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("level_value"),
            )
            Text(
                text = if (state.topLevel) {
                    "أنت في أعلى مستوى"
                } else {
                    "باقي " + arabicDigits(state.pointsToNextLevel) + " نقطة للمستوى التالي"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeedCard(
    state: WorshipState,
    onToggleDeed: () -> Unit,
    onAnotherDeed: () -> Unit,
) {
    var showDetails by remember(state.day.ordinal, state.deed.index) { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Space.card),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Text(
                text = "عمل اليوم",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = state.deed.deed.titleAr,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("deed_title"),
            )
            if (state.deed.swapped) {
                Text(
                    text = "اخترت هذا العمل بنفسك",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = state.deedChecked,
                    onCheckedChange = { onToggleDeed() },
                    enabled = state.canEdit,
                    modifier = Modifier.testTag("deed_check"),
                )
                Text(
                    text = if (state.deedChecked) "أنجزته اليوم" else "لم أنجزه بعد",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "+" + arabicDigits(AwardKind.DailyDeed.points) + " نقطة عند الإنجاز",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                TextButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.testTag("deed_details"),
                ) {
                    Text(if (showDetails) "إخفاء التفاصيل" else "التفاصيل")
                }
                TextButton(
                    onClick = onAnotherDeed,
                    enabled = state.canEdit && state.canSwap,
                    modifier = Modifier.testTag("deed_swap"),
                ) {
                    Text("طلب عمل آخر")
                }
            }
            if (showDetails) {
                Text(
                    text = state.deed.deed.detailAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("deed_detail_text"),
                )
            }
        }
    }
}

@Composable
private fun FajrCard(
    state: WorshipState,
    onFajrChange: (Boolean) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Space.card),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            Text(
                text = "رجال الفجر",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("fajr_section"),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Checkbox(
                    checked = state.fajr.recordedToday,
                    onCheckedChange = { onFajrChange(!state.fajr.recordedToday) },
                    enabled = state.canEdit,
                    modifier = Modifier.testTag("fajr_record"),
                )
                Text(
                    text = if (state.fajr.recordedToday) "سجلت صلاة الفجر اليوم" else "سجّل صلاة الفجر اليوم",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "+" + arabicDigits(AwardKind.Fajr.points) + " نقطة لكل تسجيل يومي",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
            Text(
                text = "أيام متتابعة: " + arabicDigits(state.fajr.streak),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("fajr_streak"),
            )
            Text(
                text = "أيام المشاركة: " + arabicDigits(state.fajr.totalDays),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("fajr_total_days"),
            )
            Text(
                text = "الأوسمة",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            FajrBadge.entries.forEach { badge ->
                BadgeLine(badge = badge, fajr = state.fajr)
            }
            state.fajr.badgeEarnedToday?.let { badge ->
                Text(
                    text = "حصلت اليوم على " + badge.titleAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("fajr_badge_earned"),
                )
            }
            // No summary line here about the next badge: every chip above already says how many
            // days it has left, so a line under the shelf saying the same thing twice read as a
            // bug. The state keeps nextBadge for whatever needs it; this screen does not repeat it.
            Text(
                text = "التسجيل بأمانتك، والتطبيق لا يتحقق من أداء الصلاة، ولا عقوبة على تفويت يوم.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BadgeLine(badge: FajrBadge, fajr: FajrState) {
    val earned = fajr.earnedBadges.contains(badge)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (earned) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = if (earned) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        ) {
            Text(
                text = badge.titleAr,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Text(
            text = if (earned) "تم" else "باقي " + arabicDigits(maxOf(0, badge.days - fajr.longestRun)) + " يوم",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
