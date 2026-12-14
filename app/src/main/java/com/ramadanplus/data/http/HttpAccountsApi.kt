package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.boolean
import com.ramadanplus.data.json.jsonBool
import com.ramadanplus.data.json.jsonObject
import com.ramadanplus.data.json.jsonString
import com.ramadanplus.data.json.objectOrNull
import com.ramadanplus.data.json.string
import com.ramadanplus.data.model.ACCOUNT_KIND_EMAIL
import com.ramadanplus.data.model.ACCOUNT_KIND_GUEST
import com.ramadanplus.data.model.ACCOUNT_KIND_PHONE
import com.ramadanplus.data.model.AuthSession
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.MeProfile
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.User
import com.ramadanplus.data.net.ApiClient
import com.ramadanplus.data.net.TokenStore

/**
 * The contract's auth and profile endpoints. Paths and field names are the ones frozen in
 * `API_SPECIFICATION.md` v1; nothing here invents a path.
 *
 * Every call that returns a session saves its tokens in [tokens] before returning, so the very
 * next call is authenticated. Tokens are never logged.
 */
class HttpAccountsApi(
    private val client: ApiClient,
    private val tokens: TokenStore,
) : AccountsApi {

    // DANGER: POST /auth/anonymous is not idempotent per device. The deployed service answers 201
    // with a NEW account every time, even for a device id it already knows. Calling this while a
    // session is stored orphans that account: its friends, messages and points are unreachable
    // from the new one. Session startup must call this only when the token store is empty.
    override suspend fun anonymous(device: DeviceInfo): DataResult<AuthSession> =
        session("/auth/anonymous", deviceBody(device))

    override suspend fun deleteAccount(): DataResult<Unit> = client.delete("/accounts/me")

    override suspend fun google(idToken: String, device: DeviceInfo): DataResult<AuthSession> {
        if (idToken.isBlank()) return DataResult.Failure(DataError.Validation("a Google ID token is required"))
        return session(
            "/auth/google",
            jsonObject(
                "id_token" to jsonString(idToken),
                "device_id" to jsonString(device.deviceId),
                "device_name" to jsonString(device.deviceName),
            ),
        )
    }

    override suspend fun registerEmail(
        email: String,
        password: String,
        displayName: String,
        device: DeviceInfo,
    ): DataResult<AuthSession> {
        if (email.isBlank()) return DataResult.Failure(DataError.Validation("an email address is required"))
        if (password.length < MIN_PASSWORD_LENGTH) {
            return DataResult.Failure(
                DataError.Validation("the password must be at least $MIN_PASSWORD_LENGTH characters"),
            )
        }
        if (displayName.isBlank()) return DataResult.Failure(DataError.Validation("a display name is required"))
        return session(
            "/auth/email/register",
            jsonObject(
                "email" to jsonString(email),
                "password" to jsonString(password),
                "display_name" to jsonString(displayName),
                "device_id" to jsonString(device.deviceId),
            ),
        )
    }

    override suspend fun loginEmail(
        email: String,
        password: String,
        device: DeviceInfo,
    ): DataResult<AuthSession> {
        if (email.isBlank() || password.isEmpty()) {
            return DataResult.Failure(DataError.Validation("email and password are required"))
        }
        return session(
            "/auth/email/login",
            jsonObject(
                "email" to jsonString(email),
                "password" to jsonString(password),
                "device_id" to jsonString(device.deviceId),
            ),
        )
    }

    override suspend fun recoverWithCode(
        email: String,
        code: String,
        newPassword: String,
    ): DataResult<AuthSession> {
        if (email.isBlank() || code.isBlank()) {
            return DataResult.Failure(DataError.Validation("the email and the recovery code are required"))
        }
        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            return DataResult.Failure(
                DataError.Validation("the password must be at least $MIN_PASSWORD_LENGTH characters"),
            )
        }
        return session(
            "/auth/email/recover",
            jsonObject(
                "email" to jsonString(email.trim()),
                // The code is shown in groups of four; the spaces are for a person to read, not for
                // the server, so they come off here rather than being typed again.
                "code" to jsonString(code.filterNot { it.isWhitespace() }),
                "new_password" to jsonString(newPassword),
            ),
        )
    }

    override suspend fun rotateRecoveryCode(): DataResult<String> = client.post(
        "/auth/email/recovery-code",
        jsonObject(),
    ) { json ->
        json.string("recovery_code") ?: json.objectOrNull("recovery")?.string("code")
            ?: throw com.ramadanplus.data.json.JsonException("no recovery code in the answer")
    }

    override suspend fun linkGoogle(idToken: String): DataResult<User> {
        if (idToken.isBlank()) return DataResult.Failure(DataError.Validation("a Google ID token is required"))
        return client.post("/auth/link/google", jsonObject("id_token" to jsonString(idToken))) { json ->
            User.read(json.objectOrNull("user") ?: json)
        }
    }

    override suspend fun logout(allDevices: Boolean): DataResult<Unit> {
        val refreshToken = tokens.read()?.refreshToken
        val result = if (refreshToken == null) {
            DataResult.Success(Unit)
        } else {
            client.post(
                "/auth/logout",
                jsonObject(
                    "refresh_token" to jsonString(refreshToken),
                    "all_devices" to jsonBool(allDevices),
                ),
            ) { Unit }
        }
        // Signing out is local first: whatever the server answered, this device holds no session.
        tokens.clear()
        return when (result) {
            is DataResult.Success -> result
            is DataResult.Failure -> when (result.error) {
                // The token was already dead, which is the state the caller wanted.
                is DataError.Unauthorized, is DataError.TokenExpired -> DataResult.Success(Unit)
                else -> result
            }
        }
    }

    override suspend fun me(): DataResult<MeProfile> = client.get("/me") { json -> MeProfile.read(json) }

    override suspend fun updateProfile(displayName: String?, bio: String?): DataResult<User> {
        if (displayName != null && displayName.isBlank()) {
            return DataResult.Failure(DataError.Validation("a display name cannot be empty"))
        }
        return client.patch(
            "/me",
            jsonObject("display_name" to jsonString(displayName), "bio" to jsonString(bio)),
        ) { json -> User.read(json) }
    }

    override suspend fun setAvatar(mediaId: String?): DataResult<User> {
        val id = mediaId?.trim()
        if (mediaId != null && id.isNullOrEmpty()) {
            return DataResult.Failure(DataError.Validation("a media id is required"))
        }
        // Built as an object rather than through jsonObject(), which drops null fields: here a null
        // is the instruction "remove the picture", and an omitted field would mean "leave it".
        val body = JsonValue.Obj(
            mapOf("avatar_media_id" to (id?.let { JsonValue.Str(it) } ?: JsonValue.Null)),
        )
        return client.patch("/me", body) { json -> User.read(json) }
    }

    override suspend fun setUsername(username: String): DataResult<User> {
        if (username.isBlank()) return DataResult.Failure(DataError.Validation("a username is required"))
        return client.put("/me/username", jsonObject("username" to jsonString(username))) { json ->
            User.read(json)
        }
    }

    override suspend fun usernameAvailable(username: String): DataResult<Boolean> {
        if (username.isBlank()) return DataResult.Failure(DataError.Validation("a username is required"))
        return client.get("/usernames/check", mapOf("username" to username)) { json ->
            json.boolean("available")
        }
    }

    override suspend fun user(userId: String): DataResult<PublicUser> {
        badPathId(userId, "user id")?.let { return DataResult.Failure(it) }
        return client.get("/users/$userId") { json -> PublicUser.read(json) }
    }

    override suspend fun searchUsers(query: String): DataResult<Page<PublicUser>> {
        if (query.trim().length < MIN_SEARCH_LENGTH) {
            return DataResult.Failure(
                DataError.Validation("search needs at least $MIN_SEARCH_LENGTH characters"),
            )
        }
        return client.get("/users/search", mapOf("q" to query.trim())) { json ->
            Page.read(json) { PublicUser.read(it) }
        }
    }

    private suspend fun session(path: String, body: JsonValue): DataResult<AuthSession> =
        when (val result = client.post(path, body, auth = false, deviceHeader = true) { json ->
            AuthSession.read(json)
        }) {
            is DataResult.Success -> {
                tokens.save(result.value.tokens.copy(accountKind = ACCOUNT_KIND_EMAIL))
                result
            }
            is DataResult.Failure -> result
        }

    private fun deviceBody(device: DeviceInfo): JsonValue = jsonObject(
        "device_id" to jsonString(device.deviceId),
        "device_name" to jsonString(device.deviceName),
        "platform" to jsonString(device.platform),
    )

    private companion object {
        const val MIN_PASSWORD_LENGTH = 8
        const val MIN_SEARCH_LENGTH = 2
    }
}
