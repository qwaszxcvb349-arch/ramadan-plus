package com.ramadanplus.ui.gifts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.Space

/**
 * The three states both gift screens need: waiting, a real failure with a way to try again, and
 * nothing to show yet.
 *
 * Every failure draws the server's actual reason in Arabic and offers a retry. There is no spinner
 * that never ends and no button that does nothing: if the backend is not configured, the card says
 * so, because that is the truth on this build.
 */

@Composable
internal fun GiftLoadingLine() {
    Text(
        text = "جارٍ التحميل…",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("gifts_loading"),
    )
}

@Composable
internal fun GiftErrorCard(messageAr: String, onRetry: (() -> Unit)?) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("gifts_error")) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                text = messageAr,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry, modifier = Modifier.testTag("gifts_retry")) {
                    Text("أعد المحاولة")
                }
            }
        }
    }
}

@Composable
internal fun GiftEmptyCard(messageAr: String) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("gifts_empty")) {
        Text(
            text = messageAr,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = Space.xs),
        )
    }
}
