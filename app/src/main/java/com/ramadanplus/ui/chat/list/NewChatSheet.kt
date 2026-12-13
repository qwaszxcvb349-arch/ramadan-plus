package com.ramadanplus.ui.chat.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.ramadanplus.core.design.Space


/**
 * The sheet itself. [onOpen] receives the entry the user picked, and only ever for a supported one;
 * an unsupported entry opens nothing and shows its reason in place instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatSheet(
    onDismiss: () -> Unit,
    onOpen: (NewChatEntry) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var openReason by remember { mutableStateOf<NewChatEntry?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Space.screen)
                .padding(bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            Text(
                text = "محادثة جديدة",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_chat_search"),
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("ابحث عن اسم أو اسم مستخدم") },
            )
            NewChatEntry.entries.forEach { entry ->
                NewChatEntryRow(
                    entry = entry,
                    reasonOpen = openReason == entry,
                    onClick = {
                        if (entry.supported) {
                            onOpen(entry)
                        } else {
                            openReason = if (openReason == entry) null else entry
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun NewChatEntryRow(
    entry: NewChatEntry,
    reasonOpen: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(entry.tag)
            .clickable(onClick = onClick)
            .padding(vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.xxs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = entry.labelAr,
                style = MaterialTheme.typography.bodyLarge,
                color = if (entry.supported) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (!entry.supported) {
                Text(
                    text = "غير متاح",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val note = entry.reasonAr
        if (note != null && (!entry.supported || reasonOpen)) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
