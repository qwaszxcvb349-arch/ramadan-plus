package com.ramadanplus.ui.extras.status

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space

/**
 * حالات الأصدقاء: the line the person sets, and the lines their friends set.
 *
 * The status is written into the profile's own `bio` (`PATCH /me`) and read from `GET /friends`,
 * so a friend really sees it and there is one place the sentence lives. The screen says that
 * plainly instead of implying a separate, private store.
 */
@Composable
fun FriendStatusesScreen() {
    val context = LocalContext.current
    val model: FriendStatusesViewModel = viewModel(factory = FriendStatusesViewModel.Factory(context))
    val state by model.state.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().testTag("statuses_screen")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Space.screen, end = Space.screen, top = Space.stack),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            ScreenHeading(
                title = "حالات الأصدقاء",
                subtitle = "حالة قصيرة تكتبها، ويراها من هم في قائمة أصدقائك",
            )
            Text(
                text = "الحالة تُكتب في نبذة ملفك الشخصي، وهي السطر الذي يقرأه صديقك.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.messageAr != null) {
                Text(
                    text = state.messageAr.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.messageIsError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.testTag("statuses_message"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = Space.screen,
                end = Space.screen,
                top = Space.stack,
                bottom = Space.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.stack),
        ) {
            item(key = "mine") {
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("statuses_mine")) {
                    SectionHeading(text = "حالتي")
                    Text(
                        text = state.myStatus ?: "لا حالة لك الآن.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = Space.xs).testTag("statuses_current"),
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
                        horizontalArrangement = Arrangement.spacedBy(Space.chip),
                    ) {
                        items(FriendStatus.presets, key = { it.id }) { preset ->
                            FilterChip(
                                selected = state.myStatus == preset.textAr,
                                onClick = { model.save(preset.textAr) },
                                label = { Text(preset.textAr) },
                                modifier = Modifier.testTag("statuses_preset_${preset.id}"),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("حالة من عندك") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = Space.sm).testTag("statuses_field"),
                    )
                    Row(
                        modifier = Modifier.padding(top = Space.sm),
                        horizontalArrangement = Arrangement.spacedBy(Space.chip),
                    ) {
                        Button(
                            onClick = {
                                model.save(draft)
                                draft = ""
                            },
                            enabled = !state.busy,
                            modifier = Modifier.testTag("statuses_save"),
                        ) {
                            Text("حفظ")
                        }
                        TextButton(
                            onClick = { model.save("") },
                            enabled = !state.busy,
                            modifier = Modifier.testTag("statuses_clear"),
                        ) {
                            Text("مسح الحالة")
                        }
                        TextButton(
                            onClick = { model.refresh() },
                            enabled = !state.busy,
                            modifier = Modifier.testTag("statuses_refresh"),
                        ) {
                            Text("تحديث")
                        }
                    }
                }
            }

            item(key = "friends_header") {
                Text(
                    text = if (state.loading) {
                        "جارٍ تحميل حالات أصدقائك…"
                    } else {
                        "أصدقاؤك (" + ArabicText.digits(FriendStatus.withStatus(state.rows)) + " بحالة)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("statuses_friends_header"),
                )
            }

            if (!state.loading && state.rows.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = "لا أصدقاء بعد. أضف صديقًا من شاشة الأصدقاء، وسترى حالته هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("statuses_empty"),
                    )
                }
            }

            items(state.rows, key = { it.userId }) { row ->
                RamadanCard(modifier = Modifier.fillMaxWidth().testTag("statuses_friend_${row.userId}")) {
                    SectionHeading(text = row.displayName)
                    if (row.username != null) {
                        Text(
                            text = "@" + row.username,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HairlineRule(modifier = Modifier.padding(vertical = Space.xs))
                    Text(
                        text = row.status ?: "لا حالة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (row.status == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}
