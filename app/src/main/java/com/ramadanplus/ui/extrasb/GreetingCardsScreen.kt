package com.ramadanplus.ui.extrasb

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.core.design.HairlineRule
import com.ramadanplus.core.design.RamadanCard
import com.ramadanplus.core.design.ScreenHeading
import com.ramadanplus.core.design.SectionHeading
import com.ramadanplus.core.design.Space
import com.ramadanplus.data.RamadanPlusData
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * بطاقات التهنئة: pick a friend, pick a card, write the line, send it.
 *
 * One screen, three choices, one button. The card is sent as a message in the thread with that
 * friend, so it arrives where every other message arrives; the screen says which friend it went to
 * and never claims the card was delivered, only that it was sent.
 */
class CardsViewModel(private val controller: CardsController) : ViewModel() {

    private val _state = MutableStateFlow(CardsState())
    val state: StateFlow<CardsState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = controller.load(_state.value)
        }
    }

    fun selectFriend(userId: String) {
        _state.value = _state.value.copy(selectedUserId = userId, sentToAr = null, errorAr = null)
    }

    fun selectOccasion(occasion: CardOccasion) {
        _state.value = _state.value.copy(occasion = occasion, designId = null, errorAr = null)
    }

    fun selectDesign(designId: String) {
        _state.value = _state.value.copy(designId = designId, errorAr = null)
    }

    fun setLine(line: String) {
        _state.value = _state.value.copy(line = line, errorAr = null, sentToAr = null)
    }

    fun send() {
        val current = _state.value
        if (!current.canSend) return
        _state.value = current.copy(sending = true, errorAr = null, sentToAr = null)
        viewModelScope.launch {
            when (val outcome = controller.send(current.selectedUserId.orEmpty(), current.designId, current.line)) {
                CardSendOutcome.Sent -> _state.value = _state.value.copy(
                    sending = false,
                    sentToAr = current.selectedFriend?.nameAr,
                    line = "",
                )
                is CardSendOutcome.Failed -> _state.value = _state.value.copy(
                    sending = false,
                    errorAr = outcome.messageAr,
                )
            }
        }
    }

    class Factory(private val data: RamadanPlusData) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CardsViewModel(CardsController(data.friends, data.chat)) as T
    }
}

@Composable
fun GreetingCardsScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    val viewModel: CardsViewModel = viewModel(factory = CardsViewModel.Factory(AppDeps.data(context)))
    val state by viewModel.state.collectAsStateWithLifecycle()
    GreetingCardsContent(
        state = state,
        onSelectFriend = viewModel::selectFriend,
        onSelectOccasion = viewModel::selectOccasion,
        onSelectDesign = viewModel::selectDesign,
        onLine = viewModel::setLine,
        onSend = viewModel::send,
        onRetry = viewModel::refresh,
        onBack = onBack,
    )
}

/** The same screen without the view model, so it can be drawn from a fixed state. */
@Composable
fun GreetingCardsContent(
    state: CardsState,
    onSelectFriend: (userId: String) -> Unit,
    onSelectOccasion: (CardOccasion) -> Unit,
    onSelectDesign: (designId: String) -> Unit,
    onLine: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.screen)
            .testTag("screen_greeting_cards"),
    ) {
        Spacer(Modifier.height(Space.section))
        ScreenHeading(
            title = "بطاقات التهنئة",
            subtitle = "اختر بطاقة، واكتب كلمتك، وأرسلها لصديق.",
        )
        Spacer(Modifier.height(Space.section))

        if (state.friendsErrorAr != null) {
            RamadanCard {
                Text(state.friendsErrorAr, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onRetry) { Text("أعد المحاولة") }
            }
            Spacer(Modifier.height(Space.section))
        }

        SectionHeading("إلى من؟")
        Spacer(Modifier.height(Space.xs))
        val emptyAr = state.emptyAr
        if (emptyAr != null) {
            Text(emptyAr, style = MaterialTheme.typography.bodyMedium)
        }
        state.friends.forEach { friend ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Space.xxs),
                horizontalArrangement = Arrangement.Start,
            ) {
                FilterChip(
                    selected = state.selectedUserId == friend.userId,
                    onClick = { onSelectFriend(friend.userId) },
                    label = { Text(friend.nameAr) },
                    modifier = Modifier.testTag("card_friend_${friend.userId}"),
                )
            }
        }
        Spacer(Modifier.height(Space.section))
        HairlineRule()
        Spacer(Modifier.height(Space.section))

        SectionHeading("المناسبة")
        Spacer(Modifier.height(Space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.chip)) {
            CardOccasion.entries.forEach { occasion ->
                FilterChip(
                    selected = state.occasion == occasion,
                    onClick = { onSelectOccasion(occasion) },
                    label = { Text(occasion.labelAr) },
                )
            }
        }
        Spacer(Modifier.height(Space.stack))

        SectionHeading("البطاقة")
        Spacer(Modifier.height(Space.xs))
        state.designs.forEach { design ->
            Column(modifier = Modifier.padding(vertical = Space.xxs)) {
                FilterChip(
                    selected = state.designId == design.id,
                    onClick = { onSelectDesign(design.id) },
                    label = { Text(design.titleAr) },
                    modifier = Modifier.testTag("card_design_${design.id}"),
                )
                Text(
                    text = design.lineAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Space.s, top = Space.xxs),
                )
            }
        }
        Spacer(Modifier.height(Space.section))

        OutlinedTextField(
            value = state.line,
            onValueChange = onLine,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_line"),
            label = { Text("كلمتك (اختياري)") },
            supportingText = {
                Text(
                    ExtrasBNumbers.digits(state.line.length) + " / " +
                        ExtrasBNumbers.digits(CardComposer.MAX_LINE),
                )
            },
            isError = state.line.length > CardComposer.MAX_LINE,
            maxLines = 4,
        )
        Spacer(Modifier.height(Space.stack))

        Button(
            onClick = onSend,
            enabled = state.canSend,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_send"),
        ) {
            Text(if (state.sending) "جارٍ الإرسال…" else "أرسل البطاقة")
        }

        if (state.sentToAr != null) {
            Spacer(Modifier.height(Space.xs))
            Text(
                "أُرسلت البطاقة إلى " + state.sentToAr + ".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (state.errorAr != null) {
            Spacer(Modifier.height(Space.xs))
            Text(
                state.errorAr,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (onBack != null) {
            TextButton(onClick = onBack) { Text("رجوع") }
        }
        Spacer(Modifier.height(Space.section))
    }
}
