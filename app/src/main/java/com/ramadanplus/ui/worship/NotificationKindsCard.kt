package com.ramadanplus.ui.worship

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.Space
import com.ramadanplus.notifications.AndroidNotificationPrefs
import com.ramadanplus.notifications.NotificationKind
import com.ramadanplus.notifications.NotificationSettingsStore
import com.ramadanplus.notifications.PushChannel

/**
 * One switch per kind of notification, which is what the prompt asks for.
 *
 * The kinds this app cannot deliver yet are drawn disabled with the reason under them, rather than
 * as switches that look live and change nothing. Messages, gifts and group reminders need a push
 * channel that does not exist in this app; everything above them is scheduled from data the phone
 * already has.
 */
@Composable
fun NotificationKindsCard(channel: PushChannel = PushChannel.None) {
    val context = LocalContext.current
    val store = remember { NotificationSettingsStore(AndroidNotificationPrefs(context)) }
    var state by remember { mutableStateOf(store.snapshot()) }

    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("notification_kinds")) {
        Text(
            text = "أنواع الإشعارات",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "كل نوع لوحده، زي ما تحب.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (channel == PushChannel.Polling) {
            // The ceiling, said out loud. The instant channel has no such line because it has no
            // such delay.
            Text(
                text = "الهدايا وتذكيرات المجموعات بتوصل خلال ربع ساعة تقريبًا.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        NotificationKind.entries.forEach { kind ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = kind.labelAr,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!kind.deliverable(channel)) {
                        Text(
                            text = "محتاج إشعارات فورية من السيرفر، ولسه مش متاح في التطبيق.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = state[kind] ?: kind.defaultOn,
                    enabled = kind.deliverable(channel),
                    onCheckedChange = { on ->
                        store.set(kind, on)
                        state = store.snapshot()
                    },
                    modifier = Modifier.testTag("notification_kind_" + kind.key),
                )
            }
        }
    }
}
