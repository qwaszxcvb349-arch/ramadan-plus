package com.ramadanplus.ui.extrasb

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.Medallion
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.RamadanPlusData
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * العائلة: the group the family made, seen three ways - the shared board, the challenge and the
 * khatma companion.
 *
 * One screen rather than three, because all three are the same question ("which group?") and a
 * person should not have to answer it again on each screen. The group is chosen once at the top
 * and the tabs read it from there.
 */
class FamilyHubViewModel(private val controller: FamilyHubController) : ViewModel() {

    private val _state = MutableStateFlow(FamilyHubState())
    val state: StateFlow<FamilyHubState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val loaded = controller.load(_state.value)
            _state.value = loaded
            val groupId = loaded.selectedGroupId
            if (groupId != null) {
                _state.value = controller.loadBoard(_state.value, groupId)
                _state.value = when (loaded.tab) {
                    FamilyTab.Board -> _state.value
                    FamilyTab.Challenge -> controller.loadChallenge(_state.value, groupId)
                    FamilyTab.Khatma -> controller.loadKhatma(_state.value, groupId)
                }
            }
        }
    }

    fun selectGroup(groupId: String) {
        _state.value = _state.value.copy(
            selectedGroupId = groupId,
            boardRows = emptyList(),
            challenge = null,
            khatma = null,
            challengeNoteAr = null,
            khatmaNoteAr = null,
            challengeErrorAr = null,
            khatmaErrorAr = null,
        )
        loadCurrentTab()
    }

    fun selectTab(tab: FamilyTab) {
        _state.value = _state.value.copy(tab = tab)
        loadCurrentTab()
    }

    private fun loadCurrentTab() {
        val current = _state.value
        val groupId = current.selectedGroupId ?: return
        viewModelScope.launch {
            _state.value = when (current.tab) {
                FamilyTab.Board -> controller.loadBoard(_state.value, groupId)
                FamilyTab.Challenge -> controller.loadChallenge(_state.value, groupId)
                FamilyTab.Khatma -> controller.loadKhatma(_state.value, groupId)
            }
        }
    }

    fun setTitle(title: String) {
        _state.value = _state.value.copy(draft = _state.value.draft.copy(title = title), challengeErrorAr = null)
    }

    fun setDescription(description: String) {
        _state.value = _state.value.copy(
            draft = _state.value.draft.copy(description = description),
            challengeErrorAr = null,
        )
    }

    fun selectTarget(target: ChallengeTarget) {
        _state.value = _state.value.copy(draft = _state.value.draft.copy(target = target))
    }

    fun setTargetValue(value: Int) {
        _state.value = _state.value.copy(
            draft = _state.value.draft.copy(targetValue = value.coerceAtLeast(1)),
            challengeErrorAr = null,
        )
    }

    fun setDurationDays(days: Int) {
        val start = _state.value.todayIso
        _state.value = _state.value.copy(
            draft = _state.value.draft.copy(
                startsAt = start,
                endsAt = IsoDates.plusDays(start, days),
            ),
            challengeErrorAr = null,
        )
    }

    fun create() {
        val current = _state.value
        val groupId = current.selectedGroupId ?: return
        if (!current.canCreate) return
        viewModelScope.launch {
            _state.value = controller.createChallenge(_state.value, groupId)
        }
    }

    fun join() {
        val groupId = _state.value.selectedGroupId ?: return
        viewModelScope.launch {
            _state.value = controller.joinChallenge(_state.value, groupId)
        }
    }

    fun startKhatma() {
        val groupId = _state.value.selectedGroupId ?: return
        viewModelScope.launch {
            _state.value = controller.startKhatma(_state.value, groupId)
        }
    }

    fun reportPages(step: Int) {
        val groupId = _state.value.selectedGroupId ?: return
        viewModelScope.launch {
            _state.value = controller.reportPages(_state.value, groupId, step)
        }
    }

    class Factory(private val data: RamadanPlusData) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            FamilyHubViewModel(
                FamilyHubController(
                    groups = data.groups,
                    accounts = data.accounts,
                ),
            ) as T
    }
}

@Composable
fun FamilyHubScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val viewModel: FamilyHubViewModel = viewModel(factory = FamilyHubViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    FamilyHubContent(
        state = state,
        onSelectGroup = viewModel::selectGroup,
        onSelectTab = viewModel::selectTab,
        onTitle = viewModel::setTitle,
        onDescription = viewModel::setDescription,
        onTarget = viewModel::selectTarget,
        onTargetValue = viewModel::setTargetValue,
        onDuration = viewModel::setDurationDays,
        onCreate = viewModel::create,
        onJoin = viewModel::join,
        onStartKhatma = viewModel::startKhatma,
        onReportPages = viewModel::reportPages,
        onRetry = viewModel::refresh,
        onBack = onBack,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun FamilyHubContent(
    state: FamilyHubState,
    onSelectGroup: (groupId: String) -> Unit,
    onSelectTab: (FamilyTab) -> Unit,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onTarget: (ChallengeTarget) -> Unit,
    onTargetValue: (Int) -> Unit,
    onDuration: (Int) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onStartKhatma: () -> Unit,
    onReportPages: (Int) -> Unit,
    onRetry: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag("screen_family_hub"),
    ) {
        Spacer(Modifier.height(Space.section))
        ScreenHeading(
            title = "العائلة",
            subtitle = "لوحة الإنجازات، وتحدي العائلة، ورفيق الختمة - كلها في مجموعة واحدة.",
        )
        Spacer(Modifier.height(Space.section))

        if (state.groupsErrorAr != null) {
            RamadanCard {
                Text(state.groupsErrorAr, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRetry) { Text("أعد المحاولة") }
            }
            Spacer(Modifier.height(Space.section))
        }
        val noGroupsAr = state.noGroupsAr
        if (noGroupsAr != null) {
            Text(noGroupsAr, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(Space.section))
        }

        SectionHeading("المجموعة")
        Spacer(Modifier.height(Space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
            state.groups.forEach { group ->
                FilterChip(
                    selected = state.selectedGroupId == group.id,
                    onClick = { onSelectGroup(group.id) },
                    label = { Text(group.nameAr) },
                    modifier = Modifier.testTag("family_group_${group.id}"),
                )
            }
        }
        Spacer(Modifier.height(Space.stack))

        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
            FamilyTab.entries.forEach { tab ->
                FilterChip(
                    selected = state.tab == tab,
                    onClick = { onSelectTab(tab) },
                    label = { Text(tab.labelAr) },
                    modifier = Modifier.testTag("family_tab_${tab.name}"),
                )
            }
        }
        Spacer(Modifier.height(Space.section))

        when (state.tab) {
            FamilyTab.Board -> BoardTab(state, onRetry)
            FamilyTab.Challenge -> ChallengeTab(
                state = state,
                onTitle = onTitle,
                onDescription = onDescription,
                onTarget = onTarget,
                onTargetValue = onTargetValue,
                onDuration = onDuration,
                onCreate = onCreate,
                onJoin = onJoin,
            )
            FamilyTab.Khatma -> KhatmaTab(
                state = state,
                onStartKhatma = onStartKhatma,
                onReportPages = onReportPages,
            )
        }

        if (onBack != null) {
            TextButton(onClick = onBack) { Text("رجوع") }
        }
        Spacer(Modifier.height(Space.section))
    }
}

@Composable
private fun BoardTab(state: FamilyHubState, onRetry: () -> Unit) {
    if (state.boardErrorAr != null) {
        Text(state.boardErrorAr, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onRetry) { Text("أعد المحاولة") }
        return
    }
    if (state.boardRows.isEmpty()) {
        Text("لا نقاط على هذه اللوحة بعد.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    Text(
        "مجموع نقاط المجموعة: " + ExtrasBNumbers.digits(BoardRanking.total(state.boardRows)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(Space.stack))
    state.boardRows.forEach { row ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Space.xs)
                .testTag("board_row_${row.userId}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Medallion(text = ExtrasBNumbers.digits(row.rank))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(row.nameAr, style = MaterialTheme.typography.bodyLarge)
                Text(
                    ExtrasBNumbers.digits(row.points) + " نقطة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HairlineRule()
    }
}

@Composable
private fun ChallengeTab(
    state: FamilyHubState,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onTarget: (ChallengeTarget) -> Unit,
    onTargetValue: (Int) -> Unit,
    onDuration: (Int) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
) {
    val challenge = state.challenge
    if (challenge != null) {
        RamadanCard {
            SectionHeading(challenge.title)
            if (!challenge.description.isNullOrBlank()) {
                Text(challenge.description, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(Space.xs))
            Text(
                ChallengeMath.windowAr(state.daysLeft),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Space.stack))
            challenge.participants.forEach { participant ->
                val percent = ChallengeMath.percent(participant.progress, challenge.targetValue)
                Column(modifier = Modifier.padding(vertical = Space.xs)) {
                    Text(participant.displayName, style = MaterialTheme.typography.bodyLarge)
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        ChallengeMath.progressAr(participant.progress, challenge.targetValue, challenge.targetType),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (challenge.participants.none { it.userId == state.myUserId }) {
                Spacer(Modifier.height(Space.xs))
                Button(onClick = onJoin, modifier = Modifier.testTag("challenge_join")) {
                    Text("انضم إلى التحدي")
                }
            }
        }
        if (state.challengeNoteAr != null) {
            Spacer(Modifier.height(Space.xs))
            Text(state.challengeNoteAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (state.challengeErrorAr != null) {
            Spacer(Modifier.height(Space.xs))
            Text(state.challengeErrorAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        return
    }

    if (state.challengeNoteAr != null) {
        Text(state.challengeNoteAr, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(Space.stack))
    }

    OutlinedTextField(
        value = state.draft.title,
        onValueChange = onTitle,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("challenge_title"),
        label = { Text("اسم التحدي") },
        singleLine = true,
    )
    Spacer(Modifier.height(Space.xs))
    OutlinedTextField(
        value = state.draft.description,
        onValueChange = onDescription,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("وصف مختصر (اختياري)") },
        maxLines = 3,
    )
    Spacer(Modifier.height(Space.stack))

    SectionHeading("نوع الهدف")
    Spacer(Modifier.height(Space.xs))
    Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
        ChallengeTarget.entries.forEach { target ->
            FilterChip(
                selected = state.draft.target == target,
                onClick = { onTarget(target) },
                label = { Text(target.labelAr) },
            )
        }
    }
    Spacer(Modifier.height(Space.stack))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Text(
            "الهدف: " + ExtrasBNumbers.digits(state.draft.targetValue) + " " + state.draft.target.unitAr,
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedButton(onClick = { onTargetValue(state.draft.targetValue - 1) }) { Text("−") }
        OutlinedButton(onClick = { onTargetValue(state.draft.targetValue + 1) }) { Text("+") }
    }
    Spacer(Modifier.height(Space.stack))

    SectionHeading("المدة")
    Spacer(Modifier.height(Space.xs))
    Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
        listOf(7, 15, 30).forEach { days ->
            FilterChip(
                selected = state.draft.endsAt == IsoDates.plusDays(state.todayIso, days),
                onClick = { onDuration(days) },
                label = { Text(ExtrasBNumbers.digits(days) + " يومًا") },
            )
        }
    }
    Spacer(Modifier.height(Space.stack))

    val verdict = state.draftVerdict
    if (verdict is ChallengeRules.Verdict.Problem) {
        Text(verdict.messageAr, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(Space.xs))
    }
    Button(
        onClick = onCreate,
        enabled = state.canCreate,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("challenge_create"),
    ) {
        Text("أنشئ التحدي")
    }
    if (state.challengeErrorAr != null) {
        Spacer(Modifier.height(Space.xs))
        Text(state.challengeErrorAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun KhatmaTab(
    state: FamilyHubState,
    onStartKhatma: () -> Unit,
    onReportPages: (Int) -> Unit,
) {
    val khatma = state.khatma
    if (khatma == null) {
        if (state.khatmaNoteAr != null) {
            Text(state.khatmaNoteAr, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(Space.stack))
        }
        Button(
            onClick = onStartKhatma,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("khatma_start"),
        ) {
            Text("ابدأ ختمة جماعية")
        }
        if (state.khatmaErrorAr != null) {
            Spacer(Modifier.height(Space.xs))
            Text(state.khatmaErrorAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        return
    }

    RamadanCard {
        SectionHeading("ختمة المجموعة")
        Spacer(Modifier.height(Space.xs))
        LinearProgressIndicator(
            progress = { khatma.percent / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(Space.xs))
        Text(khatma.progressAr, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(Space.xs))
        Text(khatma.mineAr, style = MaterialTheme.typography.bodyLarge)
        if (khatma.myNextPage != null) {
            Text(
                "تابع من الصفحة " + ExtrasBNumbers.digits(khatma.myNextPage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(Space.stack))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
            Button(
                onClick = { onReportPages(1) },
                enabled = khatma.myPagesLeft > 0,
                modifier = Modifier.testTag("khatma_read_one"),
            ) {
                Text("قرأت صفحة")
            }
            Button(
                onClick = { onReportPages(5) },
                enabled = khatma.myPagesLeft > 0,
            ) {
                Text("قرأت ٥")
            }
        }
    }
    Spacer(Modifier.height(Space.section))
    SectionHeading("الأعضاء")
    Spacer(Modifier.height(Space.xs))
    khatma.members.forEach { member ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Medallion(text = ExtrasBNumbers.digits(member.pagesRead))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(member.displayName, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "الصفحات " + ExtrasBNumbers.digits(member.fromPage) + " إلى " +
                        ExtrasBNumbers.digits(member.toPage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HairlineRule()
    }
    if (state.khatmaNoteAr != null) {
        Spacer(Modifier.height(Space.xs))
        Text(state.khatmaNoteAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
    if (state.khatmaErrorAr != null) {
        Spacer(Modifier.height(Space.xs))
        Text(state.khatmaErrorAr, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}
