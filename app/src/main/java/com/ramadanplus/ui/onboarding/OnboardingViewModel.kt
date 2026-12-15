package com.ramadanplus.ui.onboarding

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.PhoneAuthApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The accounts flow: welcome, country, phone, the code, then the profile.
 *
 * One view model holds the whole flow because the steps share three things a per-screen model would
 * have to hand around anyway - the country, the number in E.164, and whether a code is out. The
 * screens draw [OnboardingUiState] and call the one function their step needs; nothing else decides
 * which step is showing.
 *
 * The rule that shapes every transition: a step only advances when the server said yes. A code that
 * was not verified does not open the profile screen, and a start that came back 503 stays on the
 * phone step with the reason on it.
 */
data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.Welcome,
    val country: PhoneCountry = PhoneCountries.fallback,
    val nationalNumber: String = "",
    val e164: String = "",
    /** His design: the code arrives at this address, so it is asked for before the code screen. */
    val email: String = "",
    val otp: OtpState = OtpState(),
    val busy: Boolean = false,
    /** The last failure, in the words the screen shows. Null when there is nothing wrong. */
    val notice: String? = null,
    val signedIn: Boolean = false,
    /** The code the service returned because it has no sender yet. Null when it was sent. */
    val testCode: String? = null,
    /** The profile step's own fields: what was typed, and what the server said about the name. */
    val displayName: String = "",
    val username: String = "",
    val usernameStatus: UsernameStatus = UsernameStatus.Empty,
    val profileSaved: Boolean = false,
)

enum class OnboardingStep { Welcome, Country, Phone, Email, Code, Name, Username, Recovery, RecoverySent, Done }

class OnboardingViewModel(
    private val phone: PhoneAuthApi,
    private val accounts: AccountsApi,
    private val deviceId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    private var ticker: kotlinx.coroutines.Job? = null

    fun start() = _state.update { it.copy(step = OnboardingStep.Country, notice = null) }

    fun signInInstead() = _state.update { it.copy(step = OnboardingStep.Country, notice = null) }

    /**
     * Frames 292-295: recovery. The same number field as signing in, because it is the same number;
     * what changes is which route is called and what the screen says afterwards.
     */
    fun openRecovery() = _state.update { it.copy(step = OnboardingStep.Recovery, notice = null) }

    fun sendRecovery() {
        val current = _state.value
        if (!PhoneFormat.isComplete(current.country, current.nationalNumber)) return
        val e164 = PhoneFormat.e164(current.country, current.nationalNumber)
        _state.update { it.copy(busy = true, notice = null, e164 = e164) }
        viewModelScope.launch {
            when (val answer = phone.startRecovery(e164, deviceId)) {
                is DataResult.Success -> _state.update {
                    it.copy(busy = false, step = OnboardingStep.RecoverySent, notice = null)
                }
                is DataResult.Failure -> _state.update {
                    it.copy(busy = false, notice = failureText(answer.error))
                }
            }
        }
    }

    /** Leaving the sent screen goes back to signing in: the code arrives there, not here. */
    fun leaveRecovery() = _state.update {
        it.copy(step = OnboardingStep.Phone, notice = null)
    }

    /**
     * Opens the flow on the number field instead of the welcome screen.
     *
     * Only from the welcome step: a flow already in progress is never pushed backwards by this.
     */
    fun startAtPhone() = _state.update {
        if (it.step == OnboardingStep.Welcome) it.copy(step = OnboardingStep.Phone, notice = null) else it
    }

    fun pickCountry(country: PhoneCountry) = _state.update {
        it.copy(country = country, nationalNumber = "", step = OnboardingStep.Phone, notice = null)
    }

    fun typeNumber(input: String) = _state.update {
        it.copy(nationalNumber = PhoneFormat.nationalDigits(it.country, input), notice = null)
    }

    fun back() = _state.update {
        when (it.step) {
            OnboardingStep.Welcome -> it
            OnboardingStep.Country -> it.copy(step = OnboardingStep.Welcome, notice = null)
            OnboardingStep.Phone -> it.copy(step = OnboardingStep.Country, notice = null)
            OnboardingStep.Email -> it.copy(step = OnboardingStep.Phone, notice = null)
            OnboardingStep.Code -> it.copy(step = OnboardingStep.Phone, notice = null)
            OnboardingStep.Recovery -> it.copy(step = OnboardingStep.Phone, notice = null)
            OnboardingStep.RecoverySent -> it.copy(step = OnboardingStep.Recovery, notice = null)
            OnboardingStep.Name -> it.copy(step = OnboardingStep.Code, notice = null)
            OnboardingStep.Username -> it.copy(step = OnboardingStep.Name, notice = null)
            OnboardingStep.Done -> it
        }
    }

    /**
     * Asks for a code. A refusal keeps the person on the phone step with the reason: a 503 from a
     * service that cannot send codes yet is not something a spinner can be left in front of.
     */
    /** From the number to the email: the number is the account, the email is where the code goes. */
    fun toEmail() {
        val current = _state.value
        if (!PhoneFormat.isComplete(current.country, current.nationalNumber)) return
        _state.update {
            it.copy(
                e164 = PhoneFormat.e164(it.country, it.nationalNumber),
                step = OnboardingStep.Email,
                notice = null,
            )
        }
    }

    fun typeEmail(value: String) = _state.update { it.copy(email = value.trim(), notice = null) }

    fun sendCode() {
        val current = _state.value
        if (!PhoneFormat.isComplete(current.country, current.nationalNumber)) return
        val e164 = PhoneFormat.e164(current.country, current.nationalNumber)
        _state.update { it.copy(busy = true, notice = null, e164 = e164) }
        viewModelScope.launch {
            when (val answer = phone.start(e164, deviceId, current.email.ifBlank { null })) {
                is DataResult.Success -> {
                    _state.update {
                        it.copy(
                            busy = false,
                            step = OnboardingStep.Code,
                            testCode = answer.value.testCode,
                            otp = OtpState(secondsLeft = answer.value.resendAfterSeconds, sending = false),
                        )
                    }
                    startTicker()
                }
                is DataResult.Failure -> _state.update {
                    it.copy(busy = false, notice = failureText(answer.error))
                }
            }
        }
    }

    fun typeDigit(digit: Char) = _state.update { it.copy(otp = it.otp.withTyped(digit)) }

    fun backspace() = _state.update { it.copy(otp = it.otp.withBackspace()) }

    fun resend() {
        val current = _state.value
        if (!current.otp.canResend) return
        _state.update { it.copy(otp = it.otp.resent()) }
        viewModelScope.launch {
            when (val answer = phone.resend(current.e164, deviceId)) {
                is DataResult.Success -> _state.update {
                    it.copy(otp = it.otp.sent().copy(secondsLeft = answer.value.resendAfterSeconds))
                }
                is DataResult.Failure -> _state.update {
                    it.copy(otp = it.otp.refused(answer.error.code), notice = failureText(answer.error))
                }
            }
        }
    }

    /** Checks the code. A success is a session: the client saved it, and the flow is over. */
    fun confirmCode() {
        val current = _state.value
        if (!current.otp.canConfirm) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (val answer = phone.verify(current.e164, current.otp.digits, deviceId)) {
                // A verified code is a session, but the account has no name yet: the flow moves to
                // the profile step rather than ending, which is the order the package draws.
                is DataResult.Success -> _state.update {
                    it.copy(busy = false, step = OnboardingStep.Name, notice = null)
                }
                is DataResult.Failure -> _state.update {
                    it.copy(busy = false, otp = it.otp.refused(answer.error.code))
                }
            }
        }
    }

    /** One second of the countdown, while the code screen is open. */
    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(1000)
                if (_state.value.step != OnboardingStep.Code) return@launch
                _state.update { it.copy(otp = it.otp.ticked()) }
            }
        }
    }

    override fun onCleared() {
        ticker?.cancel()
        super.onCleared()
    }

    fun typeName(value: String) = _state.update { it.copy(displayName = value, notice = null) }

    /** Saves the name, then asks about the username the person types next. */
    fun saveName() {
        val current = _state.value
        if (current.displayName.trim().length < 2) return
        _state.update { it.copy(busy = true, notice = null) }
        viewModelScope.launch {
            when (val answer = accounts.updateProfile(displayName = current.displayName.trim())) {
                is DataResult.Success -> _state.update {
                    // His instruction: the username step is off the path for now («شيله حاليا
                    // هنخليه بعدين»). The name is the last thing the flow asks for, and the
                    // username screen stays in the tree for when it comes back.
                    //
                    // signedIn is set here for the same reason saveUsername sets it: the flow ends
                    // when the account is signed in, and the host closes the flow on that flag.
                    // Without it the name was saved, the step became Done, and Done draws nothing -
                    // a blank screen where the app should have opened the messaging UI. That is
                    // exactly what the 17:45 device walk photographed.
                    it.copy(
                        busy = false,
                        step = OnboardingStep.Done,
                        profileSaved = true,
                        signedIn = true,
                        notice = null,
                    )
                }
                is DataResult.Failure -> _state.update {
                    it.copy(busy = false, notice = failureText(answer.error))
                }
            }
        }
    }

    /**
     * Asks the server whether a name is free, once the local rules allow it.
     *
     * The request is made on every keystroke that leaves a well-formed name, because the answer is
     * what the line under the field says; a name that breaks the rules never costs a request.
     */
    fun typeUsername(value: String) {
        val normalised = UsernameRules.normalise(value)
        val wellFormed = UsernameRules.isWellFormed(normalised)
        _state.update {
            it.copy(
                username = normalised,
                usernameStatus = usernameStatus(normalised, checking = wellFormed, available = null),
            )
        }
        if (!wellFormed) return
        viewModelScope.launch {
            when (val answer = accounts.usernameAvailable(normalised)) {
                is DataResult.Success -> _state.update {
                    // A stale answer for a name the person has already changed is ignored.
                    if (it.username != normalised) it
                    else it.copy(
                        usernameStatus = usernameStatus(normalised, checking = false, available = answer.value),
                    )
                }
                is DataResult.Failure -> _state.update {
                    it.copy(usernameStatus = UsernameStatus.Empty, notice = failureText(answer.error))
                }
            }
        }
    }

    /** Claims the name. The server's conflict is what says "taken", not the local check. */
    fun saveUsername() {
        val current = _state.value
        if (current.usernameStatus != UsernameStatus.Available) return
        _state.update { it.copy(busy = true, notice = null) }
        viewModelScope.launch {
            when (val answer = accounts.setUsername(current.username)) {
                is DataResult.Success -> _state.update {
                    it.copy(busy = false, profileSaved = true, signedIn = true, step = OnboardingStep.Done)
                }
                is DataResult.Failure -> _state.update {
                    it.copy(
                        busy = false,
                        usernameStatus = if (answer.error.code == "conflict") UsernameStatus.Taken
                        else it.usernameStatus,
                        notice = failureText(answer.error),
                    )
                }
            }
        }
    }

    /**
     * What a failure says to a person.
     *
     * `not_configured` is the honest state of a service that cannot send codes yet, and it says so in
     * its own words rather than as "something went wrong" - the difference is whether the person
     * should try again or use the email door.
     */
    private fun failureText(error: DataError): String = when (error.code) {
        "not_configured", "assistant_unavailable", "service_unavailable" -> OnboardingCopy.OTP_NOT_CONFIGURED
        "validation_failed" -> OnboardingCopy.PHONE_INVALID
        "rate_limited" -> "استنى شوية وجرّب تاني."
        else -> "مش عارفين نوصل للسيرفر دلوقتي. جرّب تاني."
    }

    class Factory(
        private val phone: PhoneAuthApi,
        private val accounts: AccountsApi,
        private val deviceId: String,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return OnboardingViewModel(phone, accounts, deviceId) as T
        }
    }

    companion object {
        /** The wiring a screen uses: the real routes, and this phone's own device id. */
        fun factory(context: Context): Factory = Factory(
            phone = com.ramadanplus.ui.nav.AppDeps.phoneAuth(context),
            accounts = com.ramadanplus.ui.nav.AppDeps.data(context).accounts,
            deviceId = com.ramadanplus.ui.nav.AppDeps.deviceId(context),
        )
    }
}

/** Small helper so each transition reads as one line. */
private fun MutableStateFlow<OnboardingUiState>.update(block: (OnboardingUiState) -> OnboardingUiState) {
    value = block(value)
}
