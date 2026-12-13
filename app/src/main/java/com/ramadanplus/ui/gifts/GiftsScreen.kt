package com.ramadanplus.ui.gifts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.ui.nav.AppDeps

/**
 * الهدايا: the gifts received and the gifts sent.
 *
 * The screen shows what the server sent and nothing it did not: no price, no balance, no cost,
 * because a gift in this app is symbolic. Each row shows the gift, the line that came with it and
 * the day; who it is with is shown when the payload carries a name, and left out rather than
 * invented when it does not.
 *
 * The one way out of this screen is [onSendTo], which the shell turns into the send route.
 */
@Composable
fun GiftsScreen(onSendTo: (userId: String) -> Unit, onOpenFriends: () -> Unit,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: GiftsViewModel = viewModel(factory = GiftsViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    GiftsContent(
        state = state,
        onSelectTab = viewModel::selectTab,
        onThank = viewModel::thank,
        onSendTo = onSendTo,
        onOpenFriends = onOpenFriends,
        onRetry = viewModel::refresh,
        onBack = onBack,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun GiftsContent(
    state: GiftsState,
    onSelectTab: (GiftsTab) -> Unit,
    onThank: (giftId: String) -> Unit,
    onSendTo: (userId: String) -> Unit,
    onOpenFriends: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Space.screen)
            .testTag("screen_gifts"),
    ) {
        Spacer(Modifier.height(Space.section))
        // A screen reached from a list must not depend on the system back button: a device
        // with the gesture bar hidden leaves it with no way out.
        TextButton(
            onClick = onBack,
            modifier = Modifier.testTag("gifts_back"),
        ) { Text("رجوع") }

        ScreenHeading(
            title = "الهدايا",
            subtitle = "هدايا رمزية بين الأصدقاء، بلا مقابل.",
        )
        Spacer(Modifier.height(Space.section))

        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
            GiftsTab.entries.forEach { tab ->
                FilterChip(
                    selected = state.tab == tab,
                    onClick = { onSelectTab(tab) },
                    label = { Text(tab.labelAr) },
                    modifier = Modifier.testTag("gifts_tab_" + tab.name.lowercase()),
                )
            }
        }
        Spacer(Modifier.height(Space.stack))

        // Read once into locals: `errorAr` and `emptyAr` are computed properties, and a computed
        // property cannot be smart-cast at the call site.
        val errorAr = state.errorAr
        val emptyAr = state.emptyAr

        // The count line only says something when there is something to count. With no rows it read
        // «لا هدايا» directly above a card reading «لم تصلك هدايا بعد.» - the same sentence twice,
        // and the first one was the smaller of the two.
        if (state.rows.isNotEmpty()) {
            Text(
                text = state.countAr,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("gifts_count"),
            )
            Spacer(Modifier.height(Space.xs))
        }
        when {
            state.loading -> GiftLoadingLine()
            errorAr != null -> GiftErrorCard(errorAr, onRetry)
            state.rows.isEmpty() -> GiftEmptyCard(emptyAr.orEmpty(), onOpenFriends)
            else -> LazyColumn(
                modifier = Modifier.weight(1f).testTag("gifts_list"),
                verticalArrangement = Arrangement.spacedBy(Space.stack),
            ) {
                items(state.rows, key = { it.id }) { row ->
                    GiftCard(
                        row = row,
                        tab = state.tab,
                        onThank = onThank,
                        onSendTo = onSendTo,
                    )
                }
            }
        }

        state.actionErrorAr?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = Space.xs).testTag("gifts_action_error"),
            )
        }
        state.noticeAr?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = Space.xs).testTag("gifts_notice"),
            )
        }
        Spacer(Modifier.height(Space.section))
    }
}

@Composable
private fun GiftCard(
    row: GiftRow,
    tab: GiftsTab,
    onThank: (giftId: String) -> Unit,
    onSendTo: (userId: String) -> Unit,
) {
    RamadanCard(modifier = Modifier.fillMaxWidth().testTag("gift_" + row.id)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = row.emoji.ifEmpty { "🎁" },
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(end = Space.s),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.nameAr,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                row.counterpartAr?.let { name ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                row.lineAr?.let { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = Space.xxs),
                    )
                }
                row.dateAr?.let { date ->
                    Text(
                        text = date,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xxs),
                    )
                }
            }
        }

        val canThank = tab == GiftsTab.Received && row.canThank
        if (canThank || row.canGiftBack) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.chip),
                modifier = Modifier.padding(top = Space.s),
            ) {
                if (canThank) {
                    TextButton(
                        onClick = { onThank(row.id) },
                        modifier = Modifier.testTag("gift_thank_" + row.id),
                    ) {
                        Text("شكر")
                    }
                }
                if (row.canGiftBack) {
                    TextButton(
                        onClick = { onSendTo(row.counterpartId) },
                        modifier = Modifier.testTag("gift_back_" + row.id),
                    ) {
                        Text("أهدِه هدية")
                    }
                }
            }
        }
    }
}
