package com.ramadanplus.ui.rewards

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.RewardItem
import com.ramadanplus.data.model.RewardsView

/**
 * The pieces the five rewards screens share: the back row, the error card, and one reward row.
 *
 * The row draws the state the server sent. It never guesses: a reward with no `earned_at` is
 * drawn as not held, and the rule line says what would earn it rather than leaving the person to
 * wonder.
 */

/** Back sits above the content, because these lists can be longer than the screen. */
@Composable
internal fun RewardsBackRow(onBack: () -> Unit, tag: String = "rewards_back") {
    Row(modifier = Modifier.fillMaxWidth().padding(top = Space.xs), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack, modifier = Modifier.testTag(tag)) { Text("رجوع") }
    }
}

/** A failure, with the retry that is the only useful action on it. */
@Composable
internal fun RewardsErrorCard(messageAr: String, onRetry: (() -> Unit)?, tag: String = "rewards_error") {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Text(
            text = messageAr,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(Space.s))
            Button(onClick = onRetry, modifier = Modifier.testTag("rewards_retry")) { Text("أعد المحاولة") }
        }
    }
}

/** One line that is not an error and not a number: a saved choice, a hint, a rule. */
@Composable
internal fun RewardsNoteLine(text: String, tag: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(tag),
    )
}

/**
 * One reward: its icon and name, what it is, and whether it is held.
 *
 * [onSelect] is null for a reward that cannot be chosen (a badge, or a title that was not earned),
 * so a locked row is not a button that quietly does nothing.
 */
@Composable
internal fun RewardRow(
    item: RewardItem,
    selected: Boolean,
    onSelect: (() -> Unit)?,
    tag: String,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            Text(text = item.icon.orEmpty(), style = MaterialTheme.typography.titleLarge)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.nameAr.ifBlank { item.id },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = RewardsFormat.ruleAr(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = when {
                    selected -> "المختار"
                    item.earned -> "حصلت عليه"
                    else -> "مقفل"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (item.earned) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag(tag + "_state"),
            )
        }
        if (onSelect != null) {
            Spacer(Modifier.height(Space.xs))
            TextButton(onClick = onSelect, modifier = Modifier.testTag(tag + "_select")) {
                Text(if (selected) "إلغاء الاختيار" else "اختر هذا")
            }
        }
    }
}

/** The scroll frame every rewards screen uses, so the back row is always in the same place. */
@Composable
internal fun RewardsScreenFrame(tag: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag(tag),
    ) {
        content()
        Spacer(Modifier.height(Space.section))
    }
}

/** The heading of a rewards list screen: the title, and the count the server reported. */
@Composable
internal fun RewardsListHeading(title: String, subtitle: String?) {
    ScreenHeading(title = title, subtitle = subtitle)
    Spacer(Modifier.height(Space.stack))
}

/** The line under a list heading: how many of the catalogue the account holds. */
@Composable
internal fun RewardsCountLine(earned: Int, total: Int, tag: String) {
    // The count is the whole line: a sentence under it saying the same thing twice read as a bug
    // to the stream that built the deeds screen, and it reads as one here too.
    SectionHeading(text = RewardsFormat.countAr(earned, total), style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag(tag))
    Spacer(Modifier.height(Space.stack))
}

/** The selected title and frame, as one line on the hub. */
@Composable
internal fun SelectedRewardsLine(view: RewardsView) {
    val title = view.selectedTitle
    val frame = view.selectedFrame
    val line = when {
        title != null && frame != null -> "اللقب: " + title.nameAr + " · الإطار: " + frame.nameAr
        title != null -> "اللقب: " + title.nameAr
        frame != null -> "الإطار: " + frame.nameAr
        else -> "لم تختر لقبًا أو إطارًا بعد."
    }
    RewardsNoteLine(text = line, tag = "rewards_selected")
}
