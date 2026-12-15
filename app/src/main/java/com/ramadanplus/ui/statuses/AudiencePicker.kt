package com.ramadanplus.ui.statuses

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.FriendsApi
import com.ramadanplus.data.model.PublicUser

/**
 * The people list behind «أصدقائك ما عدا…» and «ناس معيّنين فقط».
 *
 * The server keeps one list per account, replaced whole on every save, so this is a plain
 * choose-and-save: it opens on the ids the server last confirmed, ticks and unticks them, and hands
 * the whole list back in one call. Nothing is written per tick, because a half-typed audience is not
 * an audience, and a failure halfway through a list would leave the account in a state the person
 * never chose.
 *
 * The people are the account's friends, read from `GET /friends`: the only people the server can put
 * in these lists are people who are already connected, so offering anybody else would be a control
 * that cannot work.
 */
@Composable
fun AudiencePickerDialog(
    mode: String,
    chosen: List<String>,
    friends: FriendsApi,
    busy: Boolean,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = if (mode == "only") "حالتك لناس معيّنين بس" else "حالتك لأصدقائك ما عدا"
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf<String?>(null) }
    var people by remember { mutableStateOf<List<PublicUser>>(emptyList()) }
    var ticked by remember { mutableStateOf(chosen.toSet()) }

    LaunchedEffect(mode) {
        when (val answer = friends.friends()) {
            is DataResult.Success -> {
                people = answer.value.items
                loading = false
            }
            is DataResult.Failure -> {
                failed = "مش قادر أجيب أصدقاءك دلوقتي. جرّب تاني."
                loading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("audience_picker"),
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    loading -> Text(
                        text = "بجيب أصدقاءك…",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.testTag("audience_picker_loading"),
                    )
                    failed != null -> Text(
                        text = failed.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("audience_picker_failed"),
                    )
                    people.isEmpty() -> Text(
                        text = "مفيش أصدقاء في حسابك لسه، فمفيش حد تختاره.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("audience_picker_empty"),
                    )
                    else -> LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(people, key = { it.id }) { person ->
                            val isTicked = person.id in ticked
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        ticked = if (isTicked) ticked - person.id else ticked + person.id
                                    }
                                    .padding(vertical = Space.xs)
                                    .testTag("audience_picker_row_${person.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = person.displayName.ifBlank { person.username ?: "مستخدم" },
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Checkbox(
                                    checked = isTicked,
                                    onCheckedChange = { on ->
                                        ticked = if (on) ticked + person.id else ticked - person.id
                                    },
                                    modifier = Modifier.testTag("audience_picker_tick_${person.id}"),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(ticked.toList()) },
                enabled = !busy && !loading && failed == null,
                modifier = Modifier.testTag("audience_picker_save"),
            ) { Text("احفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("audience_picker_cancel")) {
                Text("إلغاء")
            }
        },
    )
}
