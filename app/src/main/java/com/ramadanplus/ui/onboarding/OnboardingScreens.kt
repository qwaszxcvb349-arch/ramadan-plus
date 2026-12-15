package com.ramadanplus.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ramadanplus.core.design.Space

/**
 * The onboarding screens, drawn to the design package in `/downloads/onboarding` (frames 260-301).
 *
 * The package's accent is blue; these use the app's own theme tokens instead, which is the one
 * deliberate difference and was asked for. Everything else follows the frames: the layout, the
 * order, the copy, and the two error sentences word for word.
 *
 * Every screen here is reachable and leavable: welcome is the root of the flow, and each step has a
 * back control that returns to the previous one.
 */

/** The one shape every onboarding screen uses for its primary action. */
@Composable
private fun OnboardingPrimary(label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (enabled) accent else accent.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** The quiet second action under the primary one. */
@Composable
private fun OnboardingSecondary(label: String, tag: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/**
 * Frame 260/261: the welcome screen.
 *
 * The mark, the name, one line about what the app is, the language switch, then the two doors. The
 * legal line sits under both, small, because it is a statement and not an action.
 */
@Composable
fun WelcomeScreen(
    onCreateAccount: () -> Unit,
    onSignIn: () -> Unit,
    onLanguage: (Boolean) -> Unit = {},
    english: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Space.screen)
            .padding(top = Space.xxxl, bottom = Space.l),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(34.dp))
                    .background(colors.surfaceVariant),
            ) {
                Text("☾", style = TextStyle(fontSize = 56.sp), color = colors.primary)
            }
            Spacer(Modifier.height(Space.xl))
            Text(
                text = OnboardingCopy.APP_NAME,
                style = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold),
                color = colors.onBackground,
            )
            Spacer(Modifier.height(Space.s))
            Text(
                text = OnboardingCopy.APP_TAGLINE,
                style = TextStyle(fontSize = 16.sp),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Space.l))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = OnboardingCopy.LANGUAGE_ENGLISH,
                    style = TextStyle(fontSize = 16.sp),
                    color = if (english) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onLanguage(true) }
                        .padding(horizontal = Space.m, vertical = Space.xs)
                        .testTag("onboarding_language_en"),
                )
                Text(
                    text = OnboardingCopy.LANGUAGE_ARABIC,
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = if (!english) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onLanguage(false) }
                        .padding(horizontal = Space.m, vertical = Space.xs)
                        .testTag("onboarding_language_ar"),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OnboardingPrimary(OnboardingCopy.CREATE_ACCOUNT, true, "onboarding_create") {
                onCreateAccount()
            }
            Spacer(Modifier.height(Space.s))
            OnboardingSecondary(OnboardingCopy.SIGN_IN, "onboarding_sign_in") { onSignIn() }
            Spacer(Modifier.height(Space.m))
            Text(
                text = OnboardingCopy.LEGAL_LINE,
                style = TextStyle(fontSize = 13.sp),
                color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Frames 262-267: the country picker, with its search and its no-result state.
 *
 * The search field is the first thing on the screen because the list is long and a person looking
 * for one country should not scroll 25 rows to find it.
 */
@Composable
fun CountryPickerScreen(
    onPick: (PhoneCountry) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    val matches = remember(query) { PhoneCountries.search(query) }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                style = TextStyle(fontSize = 28.sp),
                color = colors.onBackground,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.s)
                    .testTag("onboarding_back"),
            )
            Text(
                text = OnboardingCopy.COUNTRY_TITLE,
                style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = colors.onBackground,
                modifier = Modifier.padding(start = Space.s),
            )
        }
        Spacer(Modifier.height(Space.m))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = colors.onBackground),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.m).testTag("country_search"),
                decorationBox = { field ->
                    Box {
                        if (query.isEmpty()) {
                            Text(
                                text = OnboardingCopy.COUNTRY_SEARCH_HINT,
                                style = TextStyle(fontSize = 16.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }
                        field()
                    }
                },
            )
        }
        Spacer(Modifier.height(Space.m))
        if (matches.isEmpty()) {
            Text(
                text = OnboardingCopy.COUNTRY_NO_RESULT,
                style = TextStyle(fontSize = 15.sp),
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.l).testTag("country_no_result"),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().testTag("country_list")) {
                items(matches, key = { it.iso }) { country ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(country) }
                            .padding(vertical = Space.m)
                            .testTag("country_" + country.iso),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = country.nameAr,
                            style = TextStyle(fontSize = 16.sp),
                            color = colors.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "+" + country.dialCode,
                            style = TextStyle(fontSize = 16.sp),
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Frames 268-271: the phone number, with the country's own grouping and its invalid state.
 *
 * The field shows the national number grouped the way that country writes it; what leaves the
 * screen is E.164. The error line only appears once the number is long enough to be judged, so a
 * person typing the third digit is not told their number is wrong.
 */
@Composable
fun PhoneEntryScreen(
    country: PhoneCountry,
    onCountryClick: () -> Unit,
    onContinue: (String) -> Unit,
    onBack: () -> Unit,
    initial: String = "",
    /**
     * Recovery asks for the same number on the same kind of screen, so it reuses this one instead of
     * growing a second copy that drifts: the title, the button and the tags are what change.
     */
    title: String = OnboardingCopy.PHONE_TITLE,
    cta: String = OnboardingCopy.CONTINUE,
    tagPrefix: String = "",
    /** The door out of a locked account, drawn only where it can lead somewhere. */
    onRecovery: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tag: (String) -> String = { base -> if (tagPrefix.isEmpty()) base else "${tagPrefix}_$base" }
    val colors = MaterialTheme.colorScheme
    var raw by remember { mutableStateOf(initial) }
    var touched by remember { mutableStateOf(false) }
    val shown = PhoneFormat.display(country, raw)
    val complete = PhoneFormat.isComplete(country, raw)
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                style = TextStyle(fontSize = 28.sp),
                color = colors.onBackground,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.s)
                    .testTag("onboarding_back"),
            )
            Text(
                text = title,
                style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = colors.onBackground,
                modifier = Modifier.padding(start = Space.s),
            )
        }
        Spacer(Modifier.height(Space.s))
        // The one thing this screen has to say and did not: the number is the account, for both
        // halves of the app (main, 14 December). It sits directly under the title, above the field,
        // so the field, the line and the button read as one column instead of a field alone in space.
        Text(
            text = "رقمك بيفتح جانب رمضان وجانب الرسائل — حساب واحد، ومش بيتشاف لحد.",
            style = TextStyle(fontSize = 14.sp),
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = Space.xs).testTag("phone_one_account"),
        )
        Spacer(Modifier.height(Space.l))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onCountryClick)
                    .padding(horizontal = Space.m, vertical = Space.m)
                    .testTag(tag("phone_country")),
            ) {
                Text(
                    text = country.iso,
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onBackground,
                )
                Spacer(Modifier.width(Space.xs))
                Text("+" + country.dialCode, style = TextStyle(fontSize = 16.sp), color = colors.onSurfaceVariant)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = shown,
                    onValueChange = {
                        touched = true
                        raw = PhoneFormat.nationalDigits(country, it)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    textStyle = TextStyle(fontSize = 18.sp, color = colors.onBackground),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.m).testTag(tag("phone_field")),
                    decorationBox = { field ->
                        Box {
                            if (shown.isEmpty()) {
                                Text(
                                    text = OnboardingCopy.PHONE_HINT,
                                    style = TextStyle(fontSize = 18.sp),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            field()
                        }
                    },
                )
            }
        }
        if (touched && !complete && raw.isNotEmpty()) {
            Spacer(Modifier.height(Space.s))
            Text(
                text = OnboardingCopy.PHONE_INVALID,
                style = TextStyle(fontSize = 14.sp),
                color = colors.error,
                modifier = Modifier.testTag("phone_error"),
            )
        }
        // No weight here: a spacer that ate the screen put «متابعة» at the bottom edge and left a
        // screenful of nothing between it and the field, which reads as an unfinished screen.
        Spacer(Modifier.height(Space.xl))
        if (onRecovery != null) {
            Text(
                text = OnboardingCopy.RECOVERY_OPEN,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = colors.primary,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onRecovery)
                    .padding(horizontal = Space.m, vertical = Space.s)
                    .testTag("phone_recovery_open"),
            )
            Spacer(Modifier.height(Space.xs))
        }
        OnboardingPrimary(cta, complete, tag("phone_continue")) {
            onContinue(PhoneFormat.e164(country, raw))
        }
        Spacer(Modifier.height(Space.l))
    }
}

/**
 * His design at 09:18: number first, then the address the code is sent to, then the code.
 *
 * The email is part of the same account rather than a second signup, and it can be changed later,
 * so the screen says what it is for instead of asking for a password or a username.
 */
@Composable
fun EmailEntryScreen(
    email: String,
    onEmailChange: (String) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val complete = email.contains('@') && email.substringAfter('@').contains('.') && !email.contains(' ')
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                style = TextStyle(fontSize = 28.sp),
                color = colors.onBackground,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.s)
                    .testTag("email_back"),
            )
            Text(
                text = OnboardingCopy.EMAIL_TITLE,
                style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = colors.onBackground,
                modifier = Modifier.padding(start = Space.s),
            )
        }
        Spacer(Modifier.height(Space.l))
        Text(
            text = OnboardingCopy.EMAIL_BODY,
            style = TextStyle(fontSize = 15.sp),
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.m))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = email,
                onValueChange = onEmailChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                textStyle = TextStyle(fontSize = 17.sp, color = colors.onBackground),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.m).testTag("email_field"),
                decorationBox = { field ->
                    Box {
                        if (email.isEmpty()) {
                            Text(
                                text = OnboardingCopy.EMAIL_HINT,
                                style = TextStyle(fontSize = 17.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }
                        field()
                    }
                },
            )
        }
        Spacer(Modifier.weight(1f))
        OnboardingPrimary(OnboardingCopy.EMAIL_CTA, complete, "email_continue") { onContinue() }
        Spacer(Modifier.height(Space.l))
    }
}

/**
 * A screen that says one thing and offers one way on.
 *
 * Used by recovery's "the code is on its way" (frame 294), and written as its own composable rather
 * than a bare Text so the next notice - the photo step's, the contacts step's - is one call and not a
 * third layout that looks almost like the other two.
 */
@Composable
fun OnboardingNoticeScreen(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Space.screen)
            .testTag("screen_$tag"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Space.m))
        Text(
            text = body,
            style = TextStyle(fontSize = 15.sp),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Space.xl))
        OnboardingPrimary(actionLabel, enabled = true, tag = "${tag}_action") { onAction() }
    }
}

/**
 * Frames 272-279: the six-box code, its countdown, its resend, and its two refusals.
 *
 * The boxes are one field split into six cells rather than six fields: a code arrives as one string
 * from a paste or a keyboard suggestion, and six fields would take the first digit and drop the rest.
 */
@Composable
fun OtpScreen(
    phonePretty: String,
    state: OtpState,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onResend: () -> Unit,
    onConfirm: () -> Unit,
    onBack: () -> Unit,
    stepLabel: String? = null,
    /** Shown only when the service returned a code instead of sending one. */
    testCode: String? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    // The boxes are a drawing of the field, and the field itself is one invisible text field below
    // them. Until this, tapping a box did nothing at all: the gold ring on the next box is the state
    // of the code, not a cursor, so a person tapping where the digits go got no keyboard and the
    // 23:01 and 02:14 device runs typed into a screen that never had focus. The row now asks the
    // field for focus, and the field asks for it as soon as the screen is shown.
    val fieldFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        runCatching { fieldFocus.requestFocus() }
    }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                style = TextStyle(fontSize = 28.sp),
                color = colors.onBackground,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.s)
                    .testTag("onboarding_back"),
            )
            if (stepLabel != null) {
                Text(
                    text = stepLabel,
                    style = TextStyle(fontSize = 14.sp),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End,
                )
            }
        }
        Spacer(Modifier.height(Space.l))
        Text(
            text = OnboardingCopy.OTP_TITLE,
            style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold),
            color = colors.onBackground,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            text = OnboardingCopy.OTP_SUBTITLE,
            style = TextStyle(fontSize = 15.sp),
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.s))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceVariant)
                .padding(horizontal = Space.m, vertical = Space.xs),
        ) {
            Text(
                text = phonePretty,
                style = TextStyle(fontSize = 16.sp),
                color = colors.onSurface,
                modifier = Modifier.testTag("otp_phone"),
            )
        }
        Spacer(Modifier.height(Space.l))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Space.s),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { runCatching { fieldFocus.requestFocus() } }
                .testTag("otp_boxes"),
        ) {
            repeat(OtpState.CODE_LENGTH) { index ->
                val digit = state.digits.getOrNull(index)
                val active = index == state.digits.length
                val borderColor = when {
                    state.error != null -> colors.error
                    active -> colors.primary
                    else -> colors.outline.copy(alpha = 0.4f)
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
                        .testTag("otp_box_$index"),
                ) {
                    Text(
                        text = digit?.toString().orEmpty(),
                        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onBackground,
                    )
                }
            }
        }
        // The field itself is invisible: it takes the keystrokes the boxes draw.
        BasicTextField(
            value = state.digits,
            onValueChange = { text ->
                if (text.isEmpty()) onBackspace() else text.lastOrNull()?.let(onDigit)
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
            modifier = Modifier
                .height(1.dp)
                .fillMaxWidth()
                .focusRequester(fieldFocus)
                .testTag("otp_field"),
        )
        val error = state.errorText
        if (error != null) {
            Spacer(Modifier.height(Space.s))
            Text(
                text = error,
                style = TextStyle(fontSize = 14.sp),
                color = colors.error,
                modifier = Modifier.testTag("otp_error"),
            )
        }
        Spacer(Modifier.height(Space.s))
        Text(
            text = if (state.canResend) {
                OnboardingCopy.RESEND
            } else {
                OnboardingCopy.OTP_RESEND_IN + " " + state.secondsLeft + "ث"
            },
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = if (state.canResend) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = state.canResend, onClick = onResend)
                .padding(vertical = Space.xs)
                .testTag("otp_resend"),
        )
        if (testCode != null) {
            Spacer(Modifier.height(Space.m))
            // His words: the code is shown on screen and labelled as a test code, because the
            // service has no WhatsApp number to send it from yet. It is the server's own code, and
            // it disappears the moment a sender exists.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceVariant)
                    .padding(Space.m)
                    .testTag("otp_test_code"),
            ) {
                Text(
                    text = "كود تجريبي — الخدمة لسه مش بتبعت رسائل",
                    style = TextStyle(fontSize = 13.sp),
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = testCode,
                    style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                    color = colors.onBackground,
                    modifier = Modifier.padding(top = Space.xs),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        OnboardingPrimary(OnboardingCopy.CONFIRM, state.canConfirm, "otp_confirm") { onConfirm() }
        Spacer(Modifier.height(Space.l))
    }
}

/**
 * Frame 280/281: the name, and frame 282/283: the About line.
 *
 * One screen for both because they are the same shape - a field, a hint, a rule - and because the
 * profile step is where a person stops reading screens and starts typing.
 */
@Composable
fun NameScreen(
    name: String,
    onNameChange: (String) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val valid = name.trim().length >= 2
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                style = TextStyle(fontSize = 28.sp),
                color = colors.onBackground,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.s)
                    .testTag("onboarding_back"),
            )
        }
        Spacer(Modifier.height(Space.l))
        Text(
            text = OnboardingCopy.NAME_TITLE,
            style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold),
            color = colors.onBackground,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            text = OnboardingCopy.NAME_SUBTITLE,
            style = TextStyle(fontSize = 15.sp),
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.l))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = name,
                onValueChange = onNameChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = colors.onBackground),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.m).testTag("name_field"),
                decorationBox = { field ->
                    Box {
                        if (name.isEmpty()) {
                            Text(
                                text = OnboardingCopy.NAME_HINT,
                                style = TextStyle(fontSize = 18.sp),
                                color = colors.onSurfaceVariant,
                            )
                        }
                        field()
                    }
                },
            )
        }
        if (name.isNotEmpty() && !valid) {
            Spacer(Modifier.height(Space.s))
            Text(
                text = OnboardingCopy.NAME_INVALID,
                style = TextStyle(fontSize = 14.sp),
                color = colors.error,
                modifier = Modifier.testTag("name_error"),
            )
        }
        Spacer(Modifier.weight(1f))
        OnboardingPrimary(OnboardingCopy.CONTINUE, valid, "name_continue") { onContinue() }
        Spacer(Modifier.height(Space.l))
    }
}

/**
 * Frames 284-287: the username, with the live availability line the package draws.
 *
 * The check is the server's (`GET /usernames/check`), and the line under the field says what it
 * said: available, taken, still asking, or the rule the name breaks. The rules are applied before
 * the request, so a name that could never be accepted never costs a call.
 */
@Composable
fun UsernameScreen(
    value: String,
    status: UsernameStatus,
    onValueChange: (String) -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val line = when (status) {
        UsernameStatus.Empty -> OnboardingCopy.USERNAME_RULES
        UsernameStatus.Invalid -> OnboardingCopy.USERNAME_RULES
        UsernameStatus.Checking -> OnboardingCopy.USERNAME_CHECKING
        UsernameStatus.Available -> OnboardingCopy.USERNAME_AVAILABLE
        UsernameStatus.Taken -> OnboardingCopy.USERNAME_TAKEN
    }
    val lineColor = when (status) {
        UsernameStatus.Available -> colors.primary
        UsernameStatus.Taken, UsernameStatus.Invalid -> colors.error
        else -> colors.onSurfaceVariant
    }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = Space.screen)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Space.l),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                style = TextStyle(fontSize = 28.sp),
                color = colors.onBackground,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .padding(horizontal = Space.s)
                    .testTag("onboarding_back"),
            )
        }
        Spacer(Modifier.height(Space.l))
        Text(
            text = OnboardingCopy.USERNAME_TITLE,
            style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold),
            color = colors.onBackground,
        )
        Spacer(Modifier.height(Space.xs))
        Text(
            text = OnboardingCopy.USERNAME_SUBTITLE,
            style = TextStyle(fontSize = 15.sp),
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(Space.l))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 18.sp, color = colors.onBackground),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Space.m).testTag("username_field"),
                decorationBox = { field ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("@", style = TextStyle(fontSize = 18.sp), color = colors.onSurfaceVariant)
                        Spacer(Modifier.width(Space.xxs))
                        Box(Modifier.weight(1f)) {
                            if (value.isEmpty()) {
                                Text(
                                    text = OnboardingCopy.USERNAME_HINT,
                                    style = TextStyle(fontSize = 18.sp),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            field()
                        }
                    }
                },
            )
        }
        Spacer(Modifier.height(Space.s))
        Text(
            text = line,
            style = TextStyle(fontSize = 14.sp),
            color = lineColor,
            modifier = Modifier.testTag("username_line"),
        )
        Spacer(Modifier.weight(1f))
        OnboardingPrimary(
            label = OnboardingCopy.CONTINUE,
            enabled = status == UsernameStatus.Available,
            tag = "username_continue",
        ) { onContinue() }
        Spacer(Modifier.height(Space.l))
    }
}
