package com.ramadanplus.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * The accounts flow as one destination: it draws whichever step the view model is on.
 *
 * One destination rather than five because the steps share the country, the number and the code,
 * and a back stack of five routes would let a person reach the profile screen with no code verified
 * by pressing back twice. The system back button here leaves the flow, which is the one thing a
 * half-finished sign-up should be able to do.
 */
@Composable
fun OnboardingFlowScreen(
    onClose: () -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opened from the messaging tab: start on the number, with no welcome screen in front of it. */
    startAtPhone: Boolean = false,
) {
    val context = LocalContext.current
    val model: OnboardingViewModel = viewModel(
        factory = remember(context) { OnboardingViewModel.factory(context) },
    )
    val state by model.state.collectAsStateWithLifecycle()

    LaunchedEffect(startAtPhone) {
        if (startAtPhone) model.startAtPhone()
    }

    // A verified code is a session, so the flow ends itself: nothing here shows a "done" screen that
    // a person has to dismiss.
    LaunchedEffect(state.signedIn) {
        if (state.signedIn) onSignedIn()
    }

    when (state.step) {
        OnboardingStep.Welcome -> WelcomeScreen(
            onCreateAccount = { model.start() },
            onSignIn = { model.signInInstead() },
            modifier = modifier,
        )
        OnboardingStep.Country -> CountryPickerScreen(
            onPick = { model.pickCountry(it) },
            onBack = { model.back() },
            modifier = modifier,
        )
        OnboardingStep.Phone -> PhoneEntryScreen(
            country = state.country,
            onCountryClick = { model.back() },
            onContinue = {
                model.typeNumber(it)
                // His first-run flow, 09:21: the number, then the code, straight into the app.
                // The email is asked for later and attaches to this same account.
                model.sendCode()
            },
            onBack = { model.back() },
            initial = state.nationalNumber,
            onRecovery = { model.openRecovery() },
            modifier = modifier,
        )
        OnboardingStep.Email -> EmailEntryScreen(
            email = state.email,
            onEmailChange = { model.typeEmail(it) },
            onContinue = { model.sendCode() },
            onBack = { model.back() },
            modifier = modifier,
        )
        OnboardingStep.Code -> OtpScreen(
            phonePretty = PhoneFormat.pretty(state.country, state.nationalNumber),
            state = state.otp,
            testCode = state.testCode,
            onDigit = { model.typeDigit(it) },
            onBackspace = { model.backspace() },
            onResend = { model.resend() },
            onConfirm = { model.confirmCode() },
            onBack = { model.back() },
            modifier = modifier,
        )
        OnboardingStep.Name -> NameScreen(
            name = state.displayName,
            onNameChange = { model.typeName(it) },
            onContinue = { model.saveName() },
            onBack = { model.back() },
            modifier = modifier,
        )
        OnboardingStep.Username -> UsernameScreen(
            value = state.username,
            status = state.usernameStatus,
            onValueChange = { model.typeUsername(it) },
            onContinue = { model.saveUsername() },
            onBack = { model.back() },
            modifier = modifier,
        )
        // The door out of a locked account, on the screen where a person discovers they are locked.
        OnboardingStep.Recovery -> PhoneEntryScreen(
            country = state.country,
            onCountryClick = { model.back() },
            onContinue = {
                model.typeNumber(it)
                model.sendRecovery()
            },
            onBack = { model.back() },
            initial = state.nationalNumber,
            title = OnboardingCopy.RECOVERY_TITLE,
            cta = OnboardingCopy.RECOVERY_CTA,
            tagPrefix = "recovery",
            modifier = modifier,
        )
        OnboardingStep.RecoverySent -> OnboardingNoticeScreen(
            title = OnboardingCopy.RECOVERY_SENT_TITLE,
            body = OnboardingCopy.RECOVERY_SENT_BODY,
            actionLabel = OnboardingCopy.RECOVERY_SENT_BACK,
            onAction = { model.leaveRecovery() },
            tag = "recovery_sent",
            modifier = modifier,
        )
        OnboardingStep.Done -> Unit
    }
}
