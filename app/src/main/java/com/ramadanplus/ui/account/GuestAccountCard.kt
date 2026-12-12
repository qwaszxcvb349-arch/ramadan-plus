package com.ramadanplus.ui.account

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.Space
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.data.guest.GuestAccount
import com.ramadanplus.data.guest.GuestOutcome
import com.ramadanplus.data.guest.GuestState
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The account card on the account tab: what account this phone has, in one sentence, and the one
 * action that is ever safe to offer.
 *
 * It never creates an account on its own. The first launch does that once, in the background, and
 * this card only reports what happened; the button appears in the two states where the person has to
 * decide - an attempt that never finished, and an account that is gone - because creating a second
 * one on the server abandons the first one's points, Fajr record and friends.
 */
class GuestAccountViewModel(private val guest: GuestAccount) : ViewModel() {

    private val _state = MutableStateFlow(guest.state())
    val state: StateFlow<GuestState> = _state.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messageAr = MutableStateFlow<String?>(null)
    val messageAr: StateFlow<String?> = _messageAr.asStateFlow()

    /** Re-reads the state, for when the background creation finished while this screen was open. */
    fun refresh() {
        _state.value = guest.state()
    }

    fun createNewAccount() {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            _messageAr.value = when (val outcome = guest.createNew()) {
                is GuestOutcome.Created -> "اتعمل حساب جديد على الموبايل ده."
                is GuestOutcome.AlreadySignedIn -> null
                is GuestOutcome.Offline -> "مفيش اتصال بالإنترنت. جرّب تاني لما الشبكة ترجع."
                is GuestOutcome.MayExist -> "السيرفر مردّش. جرّب تاني بعد شوية."
                is GuestOutcome.Lost -> "الحساب القديم مش موجود."
                is GuestOutcome.Deleted -> null
                is GuestOutcome.DeleteFailed -> "مقدرناش نحذف الحساب. جرّب تاني."
            }
            _state.value = guest.state()
            _busy.value = false
        }
    }

    /**
     * Destroys the account on the server. The screen asks first, and says what goes; this only runs
     * after the person has read that and pressed the destructive button themselves.
     */
    fun deleteAccount() {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            _messageAr.value = when (val outcome = guest.deleteAccount()) {
                is GuestOutcome.Deleted -> "اتحذف الحساب وكل اللي عليه. مفيش حاجة على السيرفر باسمك."
                is GuestOutcome.DeleteFailed -> when (val error = outcome.error) {
                    is com.ramadanplus.data.DataError.Server ->
                        "السيرفر مش قادر يحذف دلوقتي. جرّب تاني بعد شوية."
                    is com.ramadanplus.data.DataError.Transport ->
                        "مفيش اتصال بالإنترنت. جرّب تاني لما الشبكة ترجع."
                    is com.ramadanplus.data.DataError.NotFound ->
                        "الحساب ده مش موجود على السيرفر أصلًا."
                    else -> "مقدرناش نحذف الحساب. جرّب تاني."
                }
                else -> null
            }
            _state.value = guest.state()
            _busy.value = false
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GuestAccountViewModel(AppDeps.guestAccount(context)) as T
    }
}

@Composable
fun GuestAccountCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val model: GuestAccountViewModel = viewModel(factory = GuestAccountViewModel.Factory(context))
    val state by model.state.collectAsStateWithLifecycle()
    val busy by model.busy.collectAsStateWithLifecycle()
    val message by model.messageAr.collectAsStateWithLifecycle()
    var confirmingDelete by remember { mutableStateOf(false) }

    GuestAccountCardContent(
        state = state,
        busy = busy,
        messageAr = message,
        onCreate = model::createNewAccount,
        onDelete = { confirmingDelete = true },
        modifier = modifier,
    )

    if (confirmingDelete) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text("تحذف حسابك؟") },
            text = {
                Text(
                    "ده بيمسح حسابك من السيرفر ومعاه أصدقاؤك ومجموعاتك ورسائلك وهداياك ونقاطك " +
                        "وسجل الفجر بتاعك. مفيش رجوع بعدها.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingDelete = false
                        model.deleteAccount()
                    },
                    modifier = Modifier.testTag("account_delete_confirm"),
                ) {
                    Text(text = "احذف حسابي", color = MaterialTheme.colorScheme.error)
                }
            },
            // The safe answer is the filled one, so the reflex tap keeps the account.
            dismissButton = {
                TextButton(
                    onClick = { confirmingDelete = false },
                    modifier = Modifier.testTag("account_delete_cancel"),
                ) { Text("إلغاء") }
            },
        )
    }
}

/** The card without the view model, so the four states can be drawn from a fixed one. */
@Composable
fun GuestAccountCardContent(
    state: GuestState,
    busy: Boolean,
    messageAr: String?,
    onCreate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth().testTag("account_guest_card"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(Space.card),
            verticalArrangement = Arrangement.spacedBy(Space.sm),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = guestTitleAr(state),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = guestBodyAr(state),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state == GuestState.Lost || state == GuestState.Unfinished) {
                TextButton(
                    onClick = onCreate,
                    enabled = !busy,
                    modifier = Modifier.testTag("account_create_guest"),
                ) {
                    Text(text = "أنشئ حسابًا جديدًا", style = MaterialTheme.typography.titleMedium)
                }
            }
            if (state == GuestState.SignedIn) {
                TextButton(
                    onClick = onDelete,
                    enabled = !busy,
                    modifier = Modifier.testTag("account_delete_row"),
                ) {
                    Text(
                        text = "احذف حسابي",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            messageAr?.let { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("account_guest_message"),
                )
            }
            // Said plainly, in one line, because a guest account that dies with the app's data is a
            // trap for anyone who uses this for a month and then reinstalls. The row exists now and
            // the endpoint that fills it is the next piece of work; it is not drawn as a button that
            // does nothing.
            Text(
                text = "الحساب ده على الموبايل ده بس. ربطه بإيميل لسه مش متاح.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("account_link_hint"),
            )
        }
    }
}

internal fun guestTitleAr(state: GuestState): String = when (state) {
    GuestState.SignedIn -> "حسابك"
    GuestState.NoAccount -> "مفيش حساب لسه"
    GuestState.Capacity -> "السيرفر مش قادر يسجّل دلوقتي"
    GuestState.Unfinished -> "إنشاء الحساب ما كملش"
    GuestState.Lost -> "الحساب ضاع"
}

internal fun guestBodyAr(state: GuestState): String = when (state) {
    GuestState.SignedIn -> "متصل بحساب على الموبايل ده."
    GuestState.NoAccount ->
        "الأذكار والمواقيت والأذان والأعمال شغالة من غير حساب. الأصدقاء والجروبات والمحادثات " +
            "والهدايا محتاجة إنترنت."
    // No time, no countdown: the write allowance comes back by itself and the backend measured that
    // it trickles back rather than resetting at an hour we could name.
    GuestState.Capacity ->
        "المشكلة مؤقتة وبترجع لوحدها، ومفيش حاجة محتاجة تعملها. المواقيت والأذان والأذكار والأعمال " +
            "شغالة من غير حساب، والأصدقاء والجروبات والهدايا هتشتغل أول ما السيرفر يرجع."
    GuestState.Unfinished ->
        "جرّبنا نعمل حساب وما وصلناش لآخر الخطوة. لو الحساب اتكوّن فعلًا، مش هينفع نرجّعه من غير " +
            "بياناته، وعشان كده مش بنعمل حساب تاني لوحده."
    GuestState.Lost ->
        "الحساب اللي كان على الموبايل ده مش موجود. النقاط وسجل الفجر والأصدقاء بتوعه مش هيظهروا " +
            "تاني لو عملت حساب جديد."
}
