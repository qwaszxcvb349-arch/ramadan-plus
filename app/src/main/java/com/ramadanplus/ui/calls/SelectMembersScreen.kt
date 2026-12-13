package com.ramadanplus.ui.calls

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.media.AvatarCircle
import com.ramadanplus.ui.nav.AppDeps

/**
 * اختيار أعضاء الجروب, drawn to §٣٥ S1–S4.
 *
 * S1 the bar: close, «مجموعة جديدة», and «التالي» at the far end, which only colours once somebody is
 * picked; S2 a search field with the picked people as chips, each with an X; S3 «٣ مختارين من ٨»;
 * S4 rows with a selection circle at the far end, filled green when picked and an outline when not.
 *
 * The screen is honest about its last step: the server refuses group calls with
 * `422 calls_not_supported_in_groups`, so «التالي» does not pretend to connect anyone. It hands the
 * selection to the caller, which rings the conversation and shows the server's own refusal.
 */
@Composable
fun SelectMembersScreen(
    onClose: () -> Unit,
    onNext: (selectedIds: List<String>) -> Unit,
) {
    val context = LocalContext.current
    val media = remember(context) { AppDeps.media(context) }
    val data = remember(context) { AppDeps.data(context) }

    var contacts by remember { mutableStateOf<List<PublicUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(Unit) {
        when (val answer = data.friends.friends()) {
            is DataResult.Success -> {
                contacts = answer.value.items
                loading = false
            }
            is DataResult.Failure -> {
                loading = false
                failed = "مش قادر أجيب جهات الاتصال دلوقتي."
            }
        }
    }

    val shown = remember(contacts, query) {
        val needle = query.trim()
        val filtered = if (needle.isEmpty()) {
            contacts
        } else {
            contacts.filter { user ->
                user.displayName.contains(needle, ignoreCase = true) ||
                    (user.username ?: "").contains(needle, ignoreCase = true)
            }
        }
        filtered.sortedBy { CallsFormat.sectionLetter(it.displayName) + it.displayName }
    }
    val picked = remember(contacts, selected) { contacts.filter { it.id in selected } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.screen)
            .testTag("screen_select_members"),
        verticalArrangement = Arrangement.spacedBy(Space.stack),
    ) {
        // §٣٥ S1: close, title, next.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onClose, modifier = Modifier.testTag("members_close")) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "إغلاق",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(CallsSkin.infoGlyph),
                )
            }
            Text(
                text = "مجموعة جديدة",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.testTag("members_title"),
            )
            TextButton(
                onClick = { onNext(selected.toList()) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.testTag("members_next"),
            ) {
                Text(
                    text = "التالي",
                    fontWeight = if (selected.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected.isNotEmpty()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        // §٣٥ S2: the search field, then the chips of the picked.
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            label = { Text("ابحث عن اسم") },
            modifier = Modifier.fillMaxWidth().testTag("members_search"),
        )
        if (picked.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                picked.forEach { user ->
                    Row(
                        modifier = Modifier
                            .height(CallsSkin.chipHeight)
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                RoundedCornerShape(CallsSkin.chipRadius),
                            )
                            .padding(horizontal = 10.dp)
                            .testTag("members_chip_${user.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = user.displayName,
                            fontSize = CallsSkin.chipText,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Box(
                            modifier = Modifier
                                .size(CallsSkin.selectionCircle)
                                .clickable { selected = selected - user.id }
                                .testTag("members_chip_remove_${user.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "شيل",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        // §٣٥ S3: the counter.
        Text(
            text = CallsFormat.selectionCounter(selected.size, contacts.size),
            fontSize = CallsSkin.sectionTitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("members_counter"),
        )

        if (loading) {
            Text(
                text = "بنجيب جهات الاتصال…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("members_loading"),
            )
        }
        failed?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("members_failed"),
            )
        }

        // §٣٥ S4: the rows with their selection circle.
        shown.forEach { user ->
            val isPicked = user.id in selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CallsSkin.rowHeight)
                    .clickable {
                        selected = if (isPicked) selected - user.id else selected + user.id
                    }
                    .testTag("members_row_${user.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                AvatarCircle(
                    url = user.avatarUrl,
                    media = media,
                    size = CallsSkin.rowAvatar,
                    fallbackText = user.displayName,
                    tag = "members_row_avatar_${user.id}",
                )
                Text(
                    text = user.displayName,
                    fontSize = CallsSkin.rowName,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(CallsSkin.selectionCircle)
                        .background(
                            if (isPicked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            CircleShape,
                        )
                        .then(
                            if (isPicked) {
                                Modifier
                            } else {
                                Modifier.border(
                                    CallsSkin.selectionBorder,
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                    CircleShape,
                                )
                            },
                        )
                        .testTag("members_circle_${user.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isPicked) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        if (!loading && failed == null && shown.isEmpty()) {
            Text(
                text = "مفيش حد مطابق.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("members_empty"),
            )
        }
    }
}
