package com.ramadanplus.data.fake

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AccountsApi
import com.ramadanplus.data.api.DevicesApi
import com.ramadanplus.data.model.AuthSession
import com.ramadanplus.data.model.Counters
import com.ramadanplus.data.model.Device
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.MeProfile
import com.ramadanplus.data.model.Page
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.data.model.User
import java.util.Locale

/** The contract's auth and profile behaviour, in memory. */
internal class InMemoryAccountsApi(private val backend: InMemoryBackend) : AccountsApi {

    override suspend fun anonymous(device: DeviceInfo): DataResult<AuthSession> =
        synchronized(backend.lock) {
            if (device.deviceId.isBlank()) return@synchronized validation("a device id is required")
            // DANGER, and the fake is faithful about it: the deployed service creates a brand new
            // account on every anonymous call, even for a device id it already knows (verified
            // 2026-12-10). Calling this on launch with a stored session abandons that account and
            // everything on it. Session startup calls it only when the token store is empty.
            val user = backend.addAccount(displayName = "ضيف")
            backend.devicesByUser[user.id] = mutableListOf(deviceRow(device))
            signIn(user)
        }

    override suspend fun google(idToken: String, device: DeviceInfo): DataResult<AuthSession> =
        synchronized(backend.lock) {
            if (idToken.isBlank()) return@synchronized validation("a Google ID token is required")
            val known = backend.googleIdentities[idToken]
            if (known != null) {
                val existing = backend.users[known] ?: return@synchronized notFound("account")
                return@synchronized signIn(existing)
            }
            val created = backend.addAccount(displayName = "حساب Google")
            backend.users[created.id] = created.copy(accountType = "google")
            backend.googleIdentities[idToken] = created.id
            backend.devicesByUser[created.id] = mutableListOf(deviceRow(device))
            signIn(backend.users.getValue(created.id))
        }

    override suspend fun registerEmail(
        email: String,
        password: String,
        displayName: String,
        device: DeviceInfo,
    ): DataResult<AuthSession> = synchronized(backend.lock) {
        if (email.isBlank()) return@synchronized validation("an email address is required")
        if (password.length < MIN_PASSWORD_LENGTH) {
            return@synchronized validation("the password must be at least $MIN_PASSWORD_LENGTH characters")
        }
        if (displayName.isBlank()) return@synchronized validation("a display name is required")
        if (backend.emails.containsKey(email.lowercase(Locale.US))) {
            return@synchronized conflict("that email already has an account")
        }
        val user = backend.addAccount(displayName = displayName.trim(), email = email, password = password)
        backend.devicesByUser[user.id] = mutableListOf(deviceRow(device))
        // Registration is the one moment the code is ever handed over, exactly like the real service.
        val code = nextRecoveryCode()
        recoveryCodes[user.id] = code
        when (val signedIn = signIn(user)) {
            is DataResult.Success -> DataResult.Success(signedIn.value.copy(recoveryCode = code))
            is DataResult.Failure -> signedIn
        }
    }

    override suspend fun loginEmail(
        email: String,
        password: String,
        device: DeviceInfo,
    ): DataResult<AuthSession> = synchronized(backend.lock) {
        val userId = backend.emails[email.lowercase(Locale.US)]
            ?: return@synchronized DataResult.Failure(DataError.Unauthorized("wrong email or password"))
        val stored = backend.passwords[userId]
        if (stored == null || stored != backend.hash(password, userId)) {
            return@synchronized DataResult.Failure(DataError.Unauthorized("wrong email or password"))
        }
        val user = backend.users[userId] ?: return@synchronized notFound("account")
        backend.devicesByUser.getOrPut(userId) { mutableListOf() } += deviceRow(device)
        signIn(user)
    }

    /** One code per account, in memory only - the fake has no hashes and no time to expire them. */
    private val recoveryCodes = mutableMapOf<String, String>()
    private var codeCounter = 0

    override suspend fun recoverWithCode(
        email: String,
        code: String,
        newPassword: String,
    ): DataResult<AuthSession> = synchronized(backend.lock) {
        val userId = backend.emails[email.trim().lowercase(Locale.US)]
            ?: return@synchronized DataResult.Failure(DataError.Unauthorized("wrong email or code"))
        val stored = recoveryCodes[userId]
        if (stored == null || stored != code.filterNot { it.isWhitespace() }) {
            return@synchronized DataResult.Failure(DataError.Unauthorized("wrong email or code"))
        }
        if (newPassword.length < 8) return@synchronized validation("the password is too short")
        backend.passwords[userId] = backend.hash(newPassword, userId)
        // A recovery ends every session and hands back a fresh code, exactly as the real service does.
        val next = nextRecoveryCode()
        recoveryCodes[userId] = next
        val user = backend.users[userId] ?: return@synchronized notFound("account")
        when (val signedIn = signIn(user)) {
            is DataResult.Success -> DataResult.Success(signedIn.value.copy(recoveryCode = next))
            is DataResult.Failure -> signedIn
        }
    }

    override suspend fun rotateRecoveryCode(): DataResult<String> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        if (backend.emails.values.none { it == me }) {
            return@synchronized DataResult.Failure(
                DataError.Conflict("this account has no password to recover"),
            )
        }
        val next = nextRecoveryCode()
        recoveryCodes[me] = next
        DataResult.Success(next)
    }

    private fun nextRecoveryCode(): String {
        codeCounter += 1
        val raw = ("R" + codeCounter.toString().padStart(11, '0')).uppercase(Locale.US)
        return raw.chunked(4).joinToString("-")
    }

    override suspend fun linkGoogle(idToken: String): DataResult<User> = synchronized(backend.lock) {
        if (idToken.isBlank()) return@synchronized validation("a Google ID token is required")
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val owner = backend.googleIdentities[idToken]
        if (owner != null && owner != me) return@synchronized conflict("that Google account belongs to another user")
        backend.googleIdentities[idToken] = me
        val user = backend.users.getValue(me)
        val upgraded = user.copy(accountType = if (user.accountType == "anonymous") "google" else user.accountType)
        backend.users[me] = upgraded
        DataResult.Success(upgraded)
    }

    override suspend fun logout(allDevices: Boolean): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull()
        if (me != null) {
            backend.refreshTokens.entries.removeAll { it.value == me }
            if (allDevices) backend.accessTokens.entries.removeAll { it.value == me }
        }
        backend.signOutOfEverything()
        DataResult.Success(Unit)
    }

    override suspend fun me(): DataResult<MeProfile> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val user = backend.userWithCounters(me)
        val friendCount = backend.friendships.count { it.startsWith("$me|") || it.endsWith("|$me") }
        DataResult.Success(MeProfile(user = user, counters = Counters(friendCount, 0, 0)))
    }

    override suspend fun setAvatar(mediaId: String?): DataResult<User> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            val user = backend.users.getValue(me)
            // The fake cannot store bytes, so it stores what a real picture would leave behind: the
            // URL the server would build. A test can still tell "set" from "removed".
            val url = mediaId?.trim()?.takeIf { it.isNotEmpty() }?.let { "https://media.invalid/$it" }
            backend.users[me] = user.copy(avatarUrl = url)
            DataResult.Success(backend.userWithCounters(me))
        }

    override suspend fun updateProfile(displayName: String?, bio: String?): DataResult<User> =
        synchronized(backend.lock) {
            val me = backend.meOrNull() ?: return@synchronized unauthorized()
            if (displayName != null && displayName.isBlank()) return@synchronized validation("a display name cannot be empty")
            val user = backend.users.getValue(me)
            val updated = user.copy(
                displayName = displayName?.trim() ?: user.displayName,
                bio = bio ?: user.bio,
            )
            backend.users[me] = updated
            DataResult.Success(backend.userWithCounters(me))
        }

    override suspend fun setUsername(username: String): DataResult<User> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val candidate = username.trim().lowercase(Locale.US)
        val problem = usernameProblem(candidate, me)
        if (problem != null) return@synchronized DataResult.Failure(problem)
        val user = backend.users.getValue(me)
        user.username?.let { backend.usernames.remove(it) }
        backend.usernames[candidate] = me
        backend.users[me] = user.copy(username = candidate)
        DataResult.Success(backend.userWithCounters(me))
    }

    override suspend fun usernameAvailable(username: String): DataResult<Boolean> =
        synchronized(backend.lock) {
            DataResult.Success(usernameProblem(username.trim().lowercase(Locale.US), viewer = null) == null)
        }

    override suspend fun user(userId: String): DataResult<PublicUser> = synchronized(backend.lock) {
        backend.publicUser(userId)?.let { DataResult.Success(it) } ?: notFound("user")
    }

    override suspend fun searchUsers(query: String): DataResult<Page<PublicUser>> =
        synchronized(backend.lock) {
            val trimmed = query.trim()
            if (trimmed.length < MIN_SEARCH_LENGTH) {
                return@synchronized validation("search needs at least $MIN_SEARCH_LENGTH characters")
            }
            val needle = trimmed.lowercase(Locale.US)
            // The live service leaves the caller out of search results.
            val viewer = backend.meOrNull()
            val matches = backend.users.values
                .filter { it.id != viewer }
                .filter { user ->
                    user.username?.lowercase(Locale.US)?.startsWith(needle) == true ||
                        user.displayName.lowercase(Locale.US).contains(needle)
                }
                .mapNotNull { backend.publicUser(it.id) }
            DataResult.Success(Page(matches, nextCursor = null))
        }

    override suspend fun deleteAccount(): DataResult<Unit> =
        synchronized(backend.lock) {
            val userId = backend.meOrNull() ?: return@synchronized unauthorized()
            // The real service has to remove the account and everything hanging off it; the fake does
            // the same so a screen cannot be built against a service that only pretends.
            backend.users.remove(userId)
            backend.devicesByUser.remove(userId)
            backend.accessTokens.entries.removeIf { it.value == userId }
            backend.refreshTokens.entries.removeIf { it.value == userId }
            backend.signOutOfEverything()
            DataResult.Success(Unit)
        }

    private fun signIn(user: User): DataResult<AuthSession> {
        backend.signInAs(user.id)
        val access = backend.newOpaqueToken("at")
        val refresh = backend.newOpaqueToken("rt")
        backend.accessTokens[access] = user.id
        backend.refreshTokens[refresh] = user.id
        val tokens = Tokens(
            accessToken = access,
            accessExpiresAt = backend.futureTime(ACCESS_TOKEN_LIFETIME_MILLIS),
            refreshToken = refresh,
            refreshExpiresAt = backend.futureTime(REFRESH_TOKEN_LIFETIME_MILLIS),
        )
        return DataResult.Success(
            AuthSession(user = backend.userWithCounters(user.id), tokens = tokens),
        )
    }

    private fun deviceRow(device: DeviceInfo): Device = Device(
        id = device.deviceId,
        platform = device.platform,
        deviceName = device.deviceName,
        locale = device.locale,
        lastSeenAt = backend.now(),
        createdAt = backend.now(),
    )

    private fun usernameProblem(candidate: String, viewer: String?): DataError? = when {
        candidate.length < MIN_USERNAME_LENGTH || candidate.length > MAX_USERNAME_LENGTH ->
            DataError.Validation("a username is 3 to 20 characters")
        !USERNAME_PATTERN.matches(candidate) ->
            DataError.Validation("a username uses a-z, 0-9 and _ only")
        candidate in RESERVED_USERNAMES -> DataError.Conflict("that username is reserved")
        backend.usernames[candidate]?.let { it != viewer } == true -> DataError.Conflict("that username is taken")
        else -> null
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 8
        const val MIN_SEARCH_LENGTH = 2
        const val MIN_USERNAME_LENGTH = 3
        const val MAX_USERNAME_LENGTH = 20
        const val ACCESS_TOKEN_LIFETIME_MILLIS = 60L * 60L * 1000L
        const val REFRESH_TOKEN_LIFETIME_MILLIS = 30L * 24L * 60L * 60L * 1000L
        val USERNAME_PATTERN = Regex("^[a-z0-9_]+$")
        val RESERVED_USERNAMES = setOf("admin", "ramadan", "support", "quran", "ramadanplus")
    }
}

/** `POST /devices`, `GET /auth/devices`, `DELETE /auth/devices/{id}`, in memory. */
internal class InMemoryDevicesApi(private val backend: InMemoryBackend) : DevicesApi {

    override suspend fun register(device: DeviceInfo): DataResult<Device> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val row = Device(
            id = device.deviceId,
            platform = device.platform,
            deviceName = device.deviceName,
            locale = device.locale,
            lastSeenAt = backend.now(),
            createdAt = backend.now(),
        )
        val list = backend.devicesByUser.getOrPut(me) { mutableListOf() }
        list.removeAll { it.id == row.id }
        list += row
        DataResult.Success(row)
    }

    override suspend fun list(cursor: String?): DataResult<Page<Device>> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        DataResult.Success(Page(backend.devicesByUser[me]?.toList() ?: emptyList(), nextCursor = null))
    }

    override suspend fun remove(deviceId: String): DataResult<Unit> = synchronized(backend.lock) {
        val me = backend.meOrNull() ?: return@synchronized unauthorized()
        val list = backend.devicesByUser[me] ?: return@synchronized notFound("device")
        if (!list.removeAll { it.id == deviceId }) return@synchronized notFound("device")
        DataResult.Success(Unit)
    }
}
