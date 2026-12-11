package com.ramadanplus.ui.quran

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.GroupsApi
import com.ramadanplus.data.api.QuranApi
import com.ramadanplus.data.model.Group
import com.ramadanplus.data.model.GroupKhatma
import kotlinx.coroutines.launch

/**
 * A group's khatma: the 604 pages split across the members, and each member's own range.
 *
 * The split is the server's, not the app's: it walks the members in join order and hands each one
 * a whole range, and it caps a reported count at the range, so this screen reports a count and
 * shows what came back rather than adding up pages itself.
 *
 * Starting a plan is owner-or-admin work, and the screen says which refusal it got instead of
 * hiding the button behind a guess about the caller's role.
 */
@Composable
fun GroupKhatmaScreen(
    quran: QuranApi,
    groups: GroupsApi,
    userId: String?,
    onOpenPage: (page: Int) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var groupList by remember { mutableStateOf<List<Group>>(emptyList()) }
    var selected by remember { mutableStateOf<Group?>(null) }
    var khatma by remember { mutableStateOf<GroupKhatma?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        when (val mine = groups.mine()) {
            is DataResult.Success -> groupList = mine.value.items
            is DataResult.Failure -> notice = GroupKhatmaText.errorLabel(mine.error)
        }
    }

    fun load(group: Group) {
        selected = group
        khatma = null
        notice = null
        scope.launch {
            when (val result = quran.groupKhatma(group.id)) {
                is DataResult.Success -> khatma = result.value
                // No plan yet is not an error: it is the state that shows the start button.
                is DataResult.Failure -> if (result.error is DataError.NotFound) {
                    notice = GroupKhatmaText.NO_PLAN
                } else {
                    notice = GroupKhatmaText.errorLabel(result.error)
                }
            }
        }
    }

    fun start(group: Group) {
        if (busy) return
        busy = true
        scope.launch {
            when (val result = quran.startGroupKhatma(group.id)) {
                is DataResult.Success -> { khatma = result.value; notice = null }
                is DataResult.Failure -> notice = GroupKhatmaText.errorLabel(result.error)
            }
            busy = false
        }
    }

    fun report(group: Group, current: GroupKhatma, pages: Int) {
        if (busy) return
        busy = true
        scope.launch {
            when (val result = quran.reportGroupProgress(group.id, pages)) {
                is DataResult.Success -> khatma = result.value
                is DataResult.Failure -> notice = GroupKhatmaText.errorLabel(result.error)
            }
            busy = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())
            .testTag("screen_group_khatma"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("khatma_back")) { Text("رجوع") }
            Text(
                text = GroupKhatmaText.TITLE,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        notice?.let { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp).testTag("khatma_notice"),
            )
        }

        if (groupList.isEmpty()) {
            Text(
                text = GroupKhatmaText.NO_GROUPS,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        groupList.forEach { group ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { load(group) }
                    .padding(vertical = 12.dp)
                    .testTag("khatma_group_${group.id}"),
            ) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        val group = selected
        val plan = khatma
        if (group != null && plan == null) {
            Button(
                onClick = { start(group) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("khatma_start"),
            ) { Text(GroupKhatmaText.START) }
        }
        if (group != null && plan != null) {
            Text(
                text = GroupKhatmaText.total(plan),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 12.dp).testTag("khatma_total"),
            )
            LinearProgressIndicator(
                progress = { plan.percent / 100f },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("khatma_bar"),
            )
            val mine = userId?.let { plan.mine(it) }
            if (mine != null) {
                Text(
                    text = GroupKhatmaText.myRange(mine),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("khatma_my_range"),
                )
                Text(
                    text = GroupKhatmaText.myProgress(mine),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("khatma_my_progress"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onOpenPage(mine.nextPage) },
                        modifier = Modifier.testTag("khatma_open_next"),
                    ) { Text(GroupKhatmaText.OPEN_NEXT) }
                    TextButton(
                        onClick = { report(group, plan, (mine.pagesRead + 1).coerceAtMost(mine.pageCount)) },
                        modifier = Modifier.testTag("khatma_report_one"),
                    ) { Text(GroupKhatmaText.READ_ONE) }
                }
            }
            plan.assignments.forEach { assignment ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        .testTag("khatma_member_${assignment.userId}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = assignment.displayName.ifBlank { "عضو" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = GroupKhatmaText.memberLine(assignment),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

/** The words of the group khatma screen, so a JVM test can read them without a device. */
object GroupKhatmaText {

    const val TITLE = "الختمة الجماعية"
    const val NO_GROUPS = "لا مجموعات لك بعد. أنشئ مجموعة من تبويب العضويات ثم ابدأ ختمة."
    const val NO_PLAN = "لا ختمة في هذه المجموعة بعد."
    const val START = "ابدأ ختمة لهذه المجموعة"
    const val OPEN_NEXT = "افتح صفحتي التالية"
    const val READ_ONE = "قرأت صفحة"

    fun total(plan: GroupKhatma): String =
        "قُرئ ${ArabicText.digits(plan.pagesRead)} من ${ArabicText.digits(plan.totalPages)} صفحة"

    fun myRange(assignment: com.ramadanplus.data.model.GroupKhatmaAssignment): String =
        "صفحاتي: من ${ArabicText.digits(assignment.fromPage)} إلى ${ArabicText.digits(assignment.toPage)}"

    fun myProgress(assignment: com.ramadanplus.data.model.GroupKhatmaAssignment): String =
        "قرأت ${ArabicText.digits(assignment.pagesRead)} من ${ArabicText.digits(assignment.pageCount)}"

    fun memberLine(assignment: com.ramadanplus.data.model.GroupKhatmaAssignment): String =
        "${ArabicText.digits(assignment.pagesRead)}/${ArabicText.digits(assignment.pageCount)}"

    fun errorLabel(error: DataError): String = when (error) {
        is DataError.Forbidden -> "بدء الختمة لمالك المجموعة أو مشرفها."
        is DataError.Transport -> "لا يوجد اتصال بالإنترنت."
        is DataError.NotConfigured -> "الخادم غير متاح الآن."
        is DataError.Unauthorized, is DataError.TokenExpired -> "انتهت الجلسة. سجّل الدخول من جديد."
        is DataError.NotFound -> "هذه المجموعة لم تعد موجودة."
        is DataError.RateLimited -> "طلبات كثيرة في وقت قصير. انتظر قليلاً."
        is DataError.Validation -> "لا أعضاء في المجموعة بعد."
        is DataError.Conflict, is DataError.Malformed, is DataError.Server,
        is DataError.AssistantUnavailable -> "حدث خطأ. حاول مرة أخرى."
    }
}
