package com.ramadanplus.ui.gifts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.ui.nav.AppDeps

/**
 * أهدِ هدية: pick a gift from the server's catalogue, add a line if you want one, send it.
 *
 * The recipient comes from the route, so this screen never asks who: the friends feature owns
 * that, and the person tapping here already chose somebody. Nothing on this screen has a price, a
 * balance or a cost, and the subtitle says so plainly, because a gift is symbolic.
 *
 * [onSent] is called once the server has accepted the gift, and never before.
 */
@Composable
fun GiftSendScreen(userId: String, onSent: () -> Unit,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: GiftSendViewModel = viewModel(factory = GiftSendViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.sent) {
        if (state.sent) onSent()
    }

    GiftSendContent(
        state = state,
        onSelect = viewModel::select,
        onMessage = viewModel::setMessage,
        onSend = { viewModel.send(userId) },
        onRetry = viewModel::load,
        onBack = onBack,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun GiftSendContent(
    state: GiftSendState,
    onSelect: (giftId: String) -> Unit,
    onMessage: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Space.screen)
            .testTag("screen_gift_send"),
    ) {
        Spacer(Modifier.height(Space.section))
        // A screen reached from a list must not depend on the system back button: a device
        // with the gesture bar hidden leaves it with no way out.
        TextButton(
            onClick = onBack,
            modifier = Modifier.testTag("gift_send_back"),
        ) { Text("رجوع") }

        ScreenHeading(
            title = "أهدِ هدية",
            subtitle = "هدية رمزية، بلا مقابل.",
        )
        Spacer(Modifier.height(Space.section))

        when {
            state.loading -> GiftLoadingLine()
            state.catalogueErrorAr != null -> GiftErrorCard(state.catalogueErrorAr, onRetry)
            state.catalogue.isEmpty() -> GiftEmptyCard("لا هدايا في القائمة الآن.")
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).testTag("gift_catalogue"),
                horizontalArrangement = Arrangement.spacedBy(Space.chip),
                verticalArrangement = Arrangement.spacedBy(Space.chip),
            ) {
                items(state.catalogue, key = { it.id }) { offer ->
                    GiftChoice(
                        offer = offer,
                        selected = offer.id == state.selectedGiftId,
                        onClick = { onSelect(offer.id) },
                    )
                }
            }
        }

        Spacer(Modifier.height(Space.stack))
        Text(
            text = state.catalogue.firstOrNull { it.id == state.selectedGiftId }
                ?.let { "الهدية: " + it.nameAr }
                ?: "اختر هدية من القائمة",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("gift_selected"),
        )
        Spacer(Modifier.height(Space.stack))

        OutlinedTextField(
            value = state.message,
            onValueChange = onMessage,
            label = { Text("رسالة مع الهدية (اختياري)") },
            singleLine = false,
            modifier = Modifier.fillMaxWidth().testTag("gift_message"),
        )

        state.sendErrorAr?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = Space.xs).testTag("gift_send_error"),
            )
        }

        Button(
            onClick = onSend,
            enabled = state.canSend,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Space.stack)
                .testTag("gift_send_button"),
        ) {
            Text(if (state.sending) "جارٍ الإرسال…" else "أرسل")
        }
    }
}

@Composable
private fun GiftChoice(offer: GiftOffer, selected: Boolean, onClick: () -> Unit) {
    RamadanCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("gift_choice_" + offer.id),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = offer.emoji.ifEmpty { "🎁" },
                style = MaterialTheme.typography.headlineSmall,
            )
            if (selected) {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = Space.xs),
                )
            }
        }
        Text(
            text = offer.nameAr,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.Start,
            modifier = Modifier.padding(top = Space.xxs),
        )
    }
}
