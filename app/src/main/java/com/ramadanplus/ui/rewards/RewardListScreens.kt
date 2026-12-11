package com.ramadanplus.ui.rewards

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.RewardCertificate
import com.ramadanplus.data.model.RewardItem
import com.ramadanplus.ui.nav.AppDeps

/**
 * The four reward lists: badges, certificates, titles and frames.
 *
 * They share one shape - a heading, the server's count, then either the rows or the reason there
 * are none - so a person who has seen one has seen the pattern. The catalogues are complete: a
 * reward that is not held is drawn with the rule that would earn it, because the prompt asks for
 * the badges and certificates to be seen, not only the ones already collected.
 */

/** Badges (الأوسمة): what the account holds, and what is still to be earned. */
@Composable
fun BadgesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: RewardsViewModel = viewModel(factory = RewardsViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    RewardsScreenFrame(tag = "screen_badges") {
        RewardsBackRow(onBack = onBack, tag = "badges_back")
        RewardsListHeading(
            title = "الأوسمة",
            subtitle = "الأوسمة يمنحها الخادم عند تحقّق شرطها، ولا تُسحب بعد منحها.",
        )
        when (state) {
            is RewardsUiState.Loading -> LoadingLine("badges_loading")
            is RewardsUiState.Unavailable -> RewardsErrorCard(
                messageAr = (state as RewardsUiState.Unavailable).messageAr,
                onRetry = viewModel::refresh,
                tag = "badges_error",
            )
            is RewardsUiState.Loaded -> {
                val view = (state as RewardsUiState.Loaded).view
                RewardsCountLine(view.counts.badgesEarned, view.counts.badgesTotal, tag = "badges_count")
                if (view.badges.isEmpty()) {
                    EmptyLine("لا أوسمة في قائمة الخادم بعد.", tag = "badges_empty")
                }
                view.badges.forEach { item ->
                    RewardRow(item = item, selected = false, onSelect = null, tag = "badge_" + item.id)
                    Spacer(Modifier.height(Space.stack))
                }
            }
        }
    }
}

/** Certificates (الشهادات): the ones issued to this account, with the server's serial. */
@Composable
fun CertificatesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: RewardsViewModel = viewModel(factory = RewardsViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    RewardsScreenFrame(tag = "screen_certificates") {
        RewardsBackRow(onBack = onBack, tag = "certificates_back")
        RewardsListHeading(
            title = "الشهادات",
            subtitle = "شهادة تُصدر مرة واحدة عند استحقاقها، ولكل واحدة رقم من الخادم.",
        )
        when (state) {
            is RewardsUiState.Loading -> LoadingLine("certificates_loading")
            is RewardsUiState.Unavailable -> RewardsErrorCard(
                messageAr = (state as RewardsUiState.Unavailable).messageAr,
                onRetry = viewModel::refresh,
                tag = "certificates_error",
            )
            is RewardsUiState.Loaded -> {
                val view = (state as RewardsUiState.Loaded).view
                SectionHeading(
                    text = RewardsFormat.number(view.certificates.size) + " شهادة",
                    style = MaterialTheme.typography.labelLarge,
                )
                Spacer(Modifier.height(Space.stack))
                if (view.certificates.isEmpty()) {
                    EmptyLine("لم تُصدر لك شهادة بعد.", tag = "certificates_empty")
                    Spacer(Modifier.height(Space.stack))
                    RewardsNoteLine(
                        text = "تُمنح شهادة إتمام الختمة عند إتمام ختمة كاملة، وشهادة رجال الفجر بعد ٣٠ يومًا، " +
                            "وشهادة إتمام رمضان بعد أعمال ٣٠ يومًا.",
                        tag = "certificates_how",
                    )
                }
                view.certificates.forEach { certificate ->
                    CertificateCard(certificate)
                    Spacer(Modifier.height(Space.stack))
                }
            }
        }
    }
}

/** Titles (الألقاب): the ones held can be chosen; the rest say what would earn them. */
@Composable
fun TitlesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: RewardsViewModel = viewModel(factory = RewardsViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    RewardChoiceScreen(
        tag = "screen_titles",
        backTag = "titles_back",
        title = "الألقاب",
        subtitle = "اللقب يظهر مع اسمك. اختر واحدًا من الألقاب التي حصلت عليها.",
        items = (state as? RewardsUiState.Loaded)?.view?.titles.orEmpty(),
        selectedId = (state as? RewardsUiState.Loaded)?.view?.selection?.titleId,
        rowTagPrefix = "title_",
        state = state,
        onRetry = viewModel::refresh,
        onSelect = { id ->
            val current = (state as? RewardsUiState.Loaded)?.view?.selection?.titleId
            viewModel.chooseTitle(if (id == current) null else id)
        },
        onBack = onBack,
        actionErrorAr = (state as? RewardsUiState.Loaded)?.actionErrorAr,
        noticeAr = (state as? RewardsUiState.Loaded)?.noticeAr,
    )
}

/** Frames (إطارات شخصية): the same choice as titles, for the frame around the avatar. */
@Composable
fun FramesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: RewardsViewModel = viewModel(factory = RewardsViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    RewardChoiceScreen(
        tag = "screen_frames",
        backTag = "frames_back",
        title = "الإطارات الشخصية",
        subtitle = "الإطار يحيط بصورتك. اختر واحدًا من الإطارات التي حصلت عليها.",
        items = (state as? RewardsUiState.Loaded)?.view?.frames.orEmpty(),
        selectedId = (state as? RewardsUiState.Loaded)?.view?.selection?.frameId,
        rowTagPrefix = "frame_",
        state = state,
        onRetry = viewModel::refresh,
        onSelect = { id ->
            val current = (state as? RewardsUiState.Loaded)?.view?.selection?.frameId
            viewModel.chooseFrame(if (id == current) null else id)
        },
        onBack = onBack,
        actionErrorAr = (state as? RewardsUiState.Loaded)?.actionErrorAr,
        noticeAr = (state as? RewardsUiState.Loaded)?.noticeAr,
    )
}

/**
 * The shared body of the two choice screens.
 *
 * A row is selectable only when the server said the reward is earned, so a locked title is drawn
 * as a locked title and not as a button that will fail.
 */
@Composable
private fun RewardChoiceScreen(
    tag: String,
    backTag: String,
    title: String,
    subtitle: String,
    items: List<RewardItem>,
    selectedId: String?,
    rowTagPrefix: String,
    state: RewardsUiState,
    onRetry: () -> Unit,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    actionErrorAr: String?,
    noticeAr: String?,
) {
    RewardsScreenFrame(tag = tag) {
        RewardsBackRow(onBack = onBack, tag = backTag)
        RewardsListHeading(title = title, subtitle = subtitle)
        when (state) {
            is RewardsUiState.Loading -> LoadingLine(tag + "_loading")
            is RewardsUiState.Unavailable -> RewardsErrorCard(
                messageAr = state.messageAr,
                onRetry = onRetry,
                tag = tag + "_error",
            )
            is RewardsUiState.Loaded -> {
                noticeAr?.let { notice ->
                    RewardsNoteLine(text = notice, tag = tag + "_notice")
                    Spacer(Modifier.height(Space.xs))
                }
                actionErrorAr?.let { error ->
                    RewardsErrorCard(messageAr = error, onRetry = null, tag = tag + "_action_error")
                    Spacer(Modifier.height(Space.stack))
                }
                if (items.isEmpty()) {
                    EmptyLine("لا شيء في قائمة الخادم بعد.", tag = tag + "_empty")
                }
                items.forEach { item ->
                    RewardRow(
                        item = item,
                        selected = item.id == selectedId,
                        onSelect = if (item.earned) ({ onSelect(item.id) }) else null,
                        tag = rowTagPrefix + item.id,
                    )
                    Spacer(Modifier.height(Space.stack))
                }
                Spacer(Modifier.height(Space.xs))
                RewardsNoteLine(
                    text = "الألقاب والإطارات لا تُشترى: تُمنح عند تحقّق شرطها فقط.",
                    tag = tag + "_rule_note",
                )
            }
        }
    }
}

@Composable
private fun CertificateCard(certificate: RewardCertificate) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("certificate_" + certificate.id)) {
        Text(
            text = certificate.titleAr.ifBlank { "شهادة" },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = RewardsFormat.certificateLineAr(certificate),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LoadingLine(tag: String) {
    Text(
        text = "جارٍ التحميل من الخادم…",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(tag),
    )
}

@Composable
private fun EmptyLine(text: String, tag: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(tag),
    )
}
