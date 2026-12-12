package com.ramadanplus.ui.account

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException

/**
 * The two client IDs Google issued for this app, and the reasons a sign-in can fail.
 *
 * A client ID is public by design: it names the app, it does not authorise anything on its own, and
 * the server decides whether to accept the token it produces. The client **secret** is the opposite
 * and is deliberately not here - it belongs in the backend's secret store, never in an APK.
 *
 * [WEB_CLIENT_ID] is the audience the ID token is minted for (`setServerClientId`), so the backend can
 * verify one value it already knows instead of trusting whatever the phone says about itself. The
 * Android client ID is what ties the prompt to this package and to the certificate that signs it; the
 * two are issued together and changing either - a new package name, a new signing key - means asking
 * Google for a new pair.
 */
object GoogleSignInConfig {
    const val ANDROID_CLIENT_ID =
        "260720518830-ae36h0010v9mlgrf14rqfs3ucvgoein8.apps.googleusercontent.com"

    const val WEB_CLIENT_ID =
        "260720518830-tahackki3golha66hva85idkenjhck56.apps.googleusercontent.com"
}

/** Why a Google sign-in did not finish, in the terms the screen has to explain. */
enum class GoogleFailure {
    /** The person closed the account picker or pressed back. Not an error, and not a failure. */
    CANCELLED,

    /** No Google account on this phone, or none the system will offer. */
    NO_ACCOUNT,

    /**
     * Google refused because the OAuth consent screen is still in Testing and this address is not one
     * of its test users. This is the state the app is in today, and the screen says so plainly instead
     * of blaming the person's account.
     */
    TESTING_ONLY,

    /** The phone or the network could not reach Google. */
    NETWORK,

    /** Anything else: said as "could not", with the email path offered beside it. */
    UNKNOWN,
}

/** What the screen says for each failure. Pure, so the wording is pinned by a test. */
internal fun googleFailureText(failure: GoogleFailure): String = when (failure) {
    GoogleFailure.CANCELLED -> "ألغيت الدخول بجوجل."
    GoogleFailure.NO_ACCOUNT ->
        "مفيش حساب جوجل على الجهاز ده. ضيف حساب من إعدادات الأندرويد، أو ادخل بالبريد."
    GoogleFailure.TESTING_ONLY ->
        "جوجل رفضت الدخول لأن التطبيق لسه في مرحلة الاختبار عند جوجل، والاختبار مسموح لحساب " +
            "واحد بس دلوقتي. ادخل بالبريد الإلكتروني تحت، وهو شغال لأي حد."
    GoogleFailure.NETWORK -> "مش قادر أوصل لجوجل. اتأكد من الاتصال وجرّب تاني."
    GoogleFailure.UNKNOWN -> "الدخول بجوجل ما كملش. جرّب تاني، أو ادخل بالبريد تحت."
}

/** Classifies a Credential Manager exception. Kept apart from the wording above so each is testable. */
internal fun classifyGoogleFailure(error: Throwable): GoogleFailure {
    if (error is CancellationException && error !is GetCredentialCancellationException) {
        return GoogleFailure.CANCELLED
    }
    val message = (error.message ?: "").lowercase()
    return when {
        error is GetCredentialCancellationException -> GoogleFailure.CANCELLED
        error is NoCredentialException -> GoogleFailure.NO_ACCOUNT
        "access_blocked" in message || "testing" in message || "invalid_grant" in message ->
            GoogleFailure.TESTING_ONLY
        "network" in message || "timeout" in message || "unavailable" in message ->
            GoogleFailure.NETWORK
        else -> GoogleFailure.UNKNOWN
    }
}

/**
 * Asks the system for a Google ID token for [GoogleSignInConfig.WEB_CLIENT_ID].
 *
 * The prompt itself is the phone's: Credential Manager draws the account picker, so the app never
 * sees a password, and what comes back is a token the backend verifies against the same audience.
 * Nothing here decides who the person is - the server does, with `POST /auth/google`.
 */
suspend fun requestGoogleIdToken(context: Context): Result<String> = try {
    val option = GetGoogleIdOption.Builder()
        .setServerClientId(GoogleSignInConfig.WEB_CLIENT_ID)
        // Not filtered to accounts that already signed in to this app: on a fresh install that list
        // is empty, and filtering by it is the difference between "no accounts" and a working prompt.
        .setFilterByAuthorizedAccounts(false)
        .setAutoSelectEnabled(false)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val response = CredentialManager.create(context).getCredential(context = context, request = request)
    val credential = response.credential
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        Result.success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
    } else {
        Result.failure(IllegalStateException("the system returned ${credential.type}, not a Google ID token"))
    }
} catch (error: Throwable) {
    if (error is CancellationException && error !is GetCredentialCancellationException) throw error
    Result.failure(error)
}
