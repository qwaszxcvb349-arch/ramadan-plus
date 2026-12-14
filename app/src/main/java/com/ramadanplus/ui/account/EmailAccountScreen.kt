package com.ramadanplus.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.AnnotatedString
import com.ramadanplus.core.design.Space
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.RamadanPlusData
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.ui.nav.AppDeps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the email screen is showing, and what happened to the last attempt. */
data class EmailAccountState(
    val busy: Boolean = false,
    val problem: String? = null,
    val done: Boolean = false,
    val failed: String? = null,
    /** What came back from the account on this phone, in one Arabic sentence, or null. */
    val restored: String? = null,
    /**
     * The recovery code, at the one moment it exists: straight after registration. The server keeps
     * only a hash, so if it is not shown now it is gone for good.
     */
    val recoveryCode: String? = null,
)

/**
 * The email account: a screen the prompt asks for and the client could already talk to.
 *
 * Both halves of the prompt's row live here - creating an account with an email, and signing back
 * into one - because they ask for the same three fields and differ only in which call they make.
 *
 * The server is the authority. When it cannot create the account - and on 2026-12-11 it cannot, it
 * is over its write budget - this screen shows its own refusal in words instead of pretending the
 * account exists.
 */
class EmailAccountViewModel(
    private val data: RamadanPlusData,
    private val device: () -> DeviceInfo,
    /**
     * What a sign-in brings back from the account. Default does nothing, so a test that is only
     * about the form needs no server; the screen passes the real restore.
     */
    private val restore: suspend () -> RestoreSummary = { RestoreSummary() },
) : ViewModel() {

    private val _state = MutableStateFlow(EmailAccountState())
    val state: StateFlow<EmailAccountState> = _state.asStateFlow()

    fun submit(register: Boolean, email: String, password: String, displayName: String) {
        val problem = EmailAccountRules.emailProblem(email)
            ?: EmailAccountRules.passwordProblem(password)
            ?: if (register) EmailAccountRules.displayNameProblem(displayName) else null
        if (problem != null) {
            _state.value = _state.value.copy(problem = problem, failed = null, done = false)
            return
        }
        viewModelScope.launch {
            _state.value = EmailAccountState(busy = true)
            val address = EmailAccountRules.normalise(email)
            val answer = if (register) {
                data.accounts.registerEmail(address, password, displayName.trim(), device())
            } else {
                data.accounts.loginEmail(address, password, device())
            }
            _state.value = when (answer) {
                is DataResult.Success -> EmailAccountState(
                    done = true,
                    restored = restore().sentenceAr(),
                    recoveryCode = answer.value.recoveryCode,
                )
                is DataResult.Failure -> EmailAccountState(failed = refusal(answer.error))
            }
        }
    }

    /**
     * The half of Google sign-in the screen cannot do itself: the token is already in hand, and this
     * is the one call that turns it into a session. The server verifies the token's audience against
     * the same web client ID, so a token minted for another app is refused there, not here.
     */
    fun onGoogleToken(idToken: String) {
        viewModelScope.launch {
            _state.value = EmailAccountState(busy = true)
            _state.value = when (val answer = data.accounts.google(idToken, device())) {
                is DataResult.Success -> EmailAccountState(done = true, restored = restore().sentenceAr())
                is DataResult.Failure -> EmailAccountState(failed = refusal(answer.error))
            }
        }
    }

    /**
     * «نسيت كلمة السر»: the recovery code, a new password, and the server does the rest.
     *
     * A recovery ends every session on the account and hands back a fresh code, so the new code is
     * shown here too - the old one is dead the moment this succeeds.
     */
    fun recover(email: String, code: String, newPassword: String) {
        val problem = EmailAccountRules.emailProblem(email)
            ?: EmailAccountRules.passwordProblem(newPassword)
        if (problem != null) {
            _state.value = EmailAccountState(problem = problem)
            return
        }
        if (code.filterNot { it.isWhitespace() }.length < 8) {
            _state.value = EmailAccountState(problem = "اكتب كود الاستعادة كامل")
            return
        }
        viewModelScope.launch {
            _state.value = EmailAccountState(busy = true)
            val answer = data.accounts.recoverWithCode(
                email = EmailAccountRules.normalise(email),
                code = code,
                newPassword = newPassword,
            )
            _state.value = when (answer) {
                is DataResult.Success -> EmailAccountState(
                    done = true,
                    restored = restore().sentenceAr(),
                    recoveryCode = answer.value.recoveryCode,
                )
                is DataResult.Failure -> EmailAccountState(failed = refusal(answer.error))
            }
        }
    }

    /** The other half: the prompt did not produce a token, and the screen says why. */
    fun onGoogleFailure(failure: GoogleFailure) {
        _state.value = _state.value.copy(busy = false, failed = googleFailureText(failure))
    }

    /** The server's own words when it has them, and a plain sentence when it does not. */
    private fun refusal(error: DataError): String = when (error) {
        is DataError.Validation -> "السيرفر رفض البيانات: ${error.reason}"
        is DataError.Conflict -> "فيه حساب بالبريد ده بالفعل. جرّب تسجيل الدخول."
        is DataError.Unauthorized -> "البريد أو كلمة السر مش صح."
        else -> com.ramadanplus.data.net.ServerMessages.arabicFor(error)
            ?: "مش قادر أكمل دلوقتي. جرّب تاني بعد شوية."
    }

    companion object {
        fun factory(
            data: RamadanPlusData,
            device: () -> DeviceInfo,
            restore: suspend () -> RestoreSummary = { RestoreSummary() },
        ) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                EmailAccountViewModel(data, device, restore) as T
        }
    }
}

/** The screen: one form, two buttons, and the server's answer in words. */
@Composable
fun EmailAccountScreen(onBack: () -> Unit, onCreateAccount: (() -> Unit)? = null) {
    val context = LocalContext.current
    val viewModel: EmailAccountViewModel = viewModel(
        factory = EmailAccountViewModel.factory(
            AppDeps.data(context),
            { AppDeps.deviceInfo(context) },
            restore = {
                SecondPhoneRestore(
                    sync = { AppDeps.syncApi(context).sync() },
                    pullQuran = { AppDeps.quranSync(context).pull() },
                ).restore()
            },
        ),
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    // The two states of this screen: signing in, or recovering a forgotten password.
    var recovering by remember { mutableStateOf(false) }
    var recoveryCodeInput by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Space.xxl)
            .testTag("screen_email_account"),
        verticalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Text(
            text = "حساب بالبريد",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "التطبيق يعمل من غير حساب. الحساب بالبريد ينفع لو عايز تلاقي حسابك على جهاز تاني، " +
                "أو تحتفظ ببياناتك لو غيّرت الموبايل.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("البريد الإلكتروني") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("email_field"),
        )
        if (!recovering) {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("كلمة السر") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().testTag("password_field"),
            )
        } else {
            Text(
                text = "نسيت كلمة السر؟ اكتب كود الاستعادة اللي وصلك وقت التسجيل، وكلمة سر جديدة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = recoveryCodeInput,
                onValueChange = { recoveryCodeInput = it.take(20) },
                label = { Text("كود الاستعادة") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("recovery_code_field"),
            )
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it },
                label = { Text("كلمة سر جديدة") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().testTag("recovery_new_password_field"),
            )
            Button(
                onClick = { viewModel.recover(email, recoveryCodeInput, newPassword) },
                // Empty fields used to be allowed through: the button looked ready and the tap
                // went to the server with nothing in it. The rule is the same one the form shows.
                enabled = !state.busy && recoveryReady(email, recoveryCodeInput, newPassword),
                modifier = Modifier.fillMaxWidth().testTag("recovery_submit"),
            ) { Text(if (state.busy) "جارٍ الاستعادة" else "استعيد الحساب") }
        }
        TextButton(
            onClick = { recovering = !recovering },
            modifier = Modifier.fillMaxWidth().testTag("recovery_toggle"),
        ) { Text(if (recovering) "رجوع لتسجيل الدخول" else "نسيت كلمة السر") }
        // The name is part of creating an account, and nothing to do with getting a forgotten
        // password back. It sat in the middle of the recovery form, asking for something the
        // recovery path does not use.
        if (!recovering) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("الاسم اللي يظهر للناس") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("display_name_field"),
            )
        }
        state.problem?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        state.failed?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("email_failure"))
        }
        if (state.done) {
            Text(
                text = "تم. حسابك جاهز على الجهاز ده.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("email_done"),
            )
            // What came back with the account. A second phone that says nothing reads as a phone
            // that lost everything, so the restore is stated rather than assumed.
            state.recoveryCode?.let { code ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
                ) {
                    Column(
                        modifier = Modifier.padding(Space.card),
                        verticalArrangement = Arrangement.spacedBy(Space.sm),
                    ) {
                        Text("كود الاستعادة", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = code,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.testTag("recovery_code_value"),
                        )
                        Text(
                            text = "احفظ الكود ده دلوقتي. مش هيتعرض تاني، وبيه بس تقدر ترجّع حسابك لو " +
                                "نسيت كلمة السر.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("recovery_code_warning"),
                        )
                        val clipboard = LocalClipboardManager.current
                        TextButton(
                            onClick = { clipboard.setText(AnnotatedString(code)) },
                            modifier = Modifier.testTag("recovery_code_copy"),
                        ) { Text("انسخ الكود") }
                    }
                }
            }
            state.restored?.let { restored ->
                Text(
                    text = restored,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("email_restored"),
                )
            }
        }
        // Signing in and creating an account are the other state of this screen. While the person
        // is recovering a password there is no password field on it, so these two would have sent an
        // empty one - the buttons stay out of the way until they go back to signing in.
        if (!recovering) {
            // One account for both sides, his word «اتصال ذاتي»: the button no longer creates a
            // second identity here. It opens the one signup flow (number, then email, then code), and
            // the religious side reads the same session the moment that flow finishes.
            Button(
                onClick = { if (onCreateAccount != null) onCreateAccount() else viewModel.submit(register = true, email, password, displayName) },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().testTag("email_register"),
            ) { Text("سجّل حساب جديد برقمك") }
            if (onCreateAccount != null) {
                Text(
                    text = "حساب واحد للتطبيق كله: نفس الحساب بيفتح جانب رمضان وجانب الرسائل.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp).testTag("email_one_account_note"),
                )
            }
            TextButton(
                onClick = { viewModel.submit(register = false, email, password, displayName) },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().testTag("email_login"),
            ) { Text("عندي حساب بالفعل") }
        }

        HorizontalDivider()
        // Google, beside the email form rather than instead of it. Today the consent screen is in
        // Testing with one test user, so this works for him and is refused for everybody else; the
        // screen says that before the tap, and says it again in words if the refusal comes back.
        val scope = rememberCoroutineScope()
        Button(
            onClick = {
                scope.launch {
                    requestGoogleIdToken(context)
                        .onSuccess { viewModel.onGoogleToken(it) }
                        .onFailure { viewModel.onGoogleFailure(classifyGoogleFailure(it)) }
                }
            },
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth().testTag("google_sign_in"),
        ) { Text("الدخول بحساب جوجل") }
        Text(
            text = "الدخول بجوجل لسه في مرحلة الاختبار عند جوجل: ينفع للحساب المسجّل في الاختبار، " +
                "ولأي حساب تاني استخدم البريد الإلكتروني فوق — وهو شغال للجميع.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("google_testing_note"),
        )
        TextButton(onClick = onBack, modifier = Modifier.testTag("email_back")) { Text("رجوع") }
    }
}

/**
 * Whether the recovery form has enough to send.
 *
 * It is a plain function rather than an expression inside the button so the rule can be tested
 * without a device: the email, the code that came at registration, and a new password, each with
 * something in it that is not whitespace.
 */
fun recoveryReady(email: String, code: String, newPassword: String): Boolean =
    email.isNotBlank() && code.isNotBlank() && newPassword.isNotBlank()
