package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.AuthSession
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.MeProfile
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.User

/**
 * Accounts: the three ways in (guest, Google, email), the profile, usernames and user search.
 * Contract: sections 2 and 4 of `API_SPECIFICATION.md`.
 *
 * A guest account can be upgraded to Google or email without losing data, so the app never has
 * to force a sign-in before the first screen works.
 */
interface AccountsApi {

    /**
     * `POST /auth/anonymous`: a guest account.
     *
     * This is NOT idempotent per device. The deployed service creates a brand new account on
     * every call, even for a device id it has seen before (verified 2026-12-10). Calling it on
     * launch when a session already exists silently abandons the old account and every friend,
     * message and point on it. Call it only when the token store is empty, and store the tokens
     * the moment they arrive.
     */
    suspend fun anonymous(device: DeviceInfo): DataResult<AuthSession>

    /**
     * `DELETE /accounts/me`: destroys the account on the server.
     *
     * The app cannot do this locally: the account, its friends, groups, messages, gifts, points and
     * Fajr record live on the server, and clearing the phone's token would only hide them. This is
     * the proposed path, sent to the backend stream with the request; until it answers, the call
     * fails and the screen says the service is not available yet rather than pretending.
     */
    suspend fun deleteAccount(): DataResult<Unit>

    /** `POST /auth/google`: the ID token from Google Sign-In. */
    suspend fun google(idToken: String, device: DeviceInfo): DataResult<AuthSession>

    suspend fun registerEmail(
        email: String,
        password: String,
        displayName: String,
        device: DeviceInfo,
    ): DataResult<AuthSession>

    suspend fun loginEmail(email: String, password: String, device: DeviceInfo): DataResult<AuthSession>

    /** `POST /auth/link/google`: attaches a Google identity to the current account. */
    suspend fun linkGoogle(idToken: String): DataResult<User>

    /** `POST /auth/logout`. The client drops its tokens whether or not the server answers. */
    suspend fun logout(allDevices: Boolean = false): DataResult<Unit>

    /**
     * `POST /auth/email/recover` with the email, the recovery code and a new password.
     *
     * The server ends every session and answers a fresh code, so a recovered account is a clean
     * one: whoever had the old password is out, on every device.
     */
    suspend fun recoverWithCode(email: String, code: String, newPassword: String): DataResult<AuthSession>

    /**
     * `POST /auth/email/recovery-code`: a new code for the signed-in account.
     *
     * Answers 409 for an account that signs in with Google, which has no password to recover.
     */
    suspend fun rotateRecoveryCode(): DataResult<String>

    /** `GET /me`: the user plus friend, Fajr and khatma counters. */
    suspend fun me(): DataResult<MeProfile>

    /** `PATCH /me`. Null fields are left untouched. */
    suspend fun updateProfile(displayName: String? = null, bio: String? = null): DataResult<User>

    /**
     * `PATCH /me` with `avatar_media_id`, or null to remove the picture.
     *
     * Separate from [updateProfile] because the two nulls mean opposite things: there a null field
     * is "leave this alone", here a null is "remove the picture", and one method cannot say both.
     */
    suspend fun setAvatar(mediaId: String?): DataResult<User>

    /** `PUT /me/username`. Rules are the server's: 3-20 chars, `[a-z0-9_]`, not reserved. */
    suspend fun setUsername(username: String): DataResult<User>

    /** `GET /usernames/check`. */
    suspend fun usernameAvailable(username: String): DataResult<Boolean>

    /** `GET /users/{id}`: the public view, never email, phone or settings. */
    suspend fun user(userId: String): DataResult<PublicUser>

    /** `GET /users/search?q=`: username prefix or display name, at least two characters. */
    suspend fun searchUsers(query: String): DataResult<Page<PublicUser>>
}
