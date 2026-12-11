package com.ramadanplus.data.guest

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.model.AuthSession
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.Tokens
import com.ramadanplus.data.model.User
import com.ramadanplus.data.net.TokenStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one rule that can cost a person their account: `POST /auth/anonymous` makes a NEW account on
 * every call, so a second call does not sign them back in, it abandons the first one's points, Fajr
 * record and friends.
 *
 * These are the four situations that rule has to survive, each one written as a case rather than
 * described in a comment: a second launch, a first launch with no connection, a call whose answer
 * never arrived, and an account whose tokens are gone.
 */
class GuestAccountTest {

    private class FakeTokens(private var tokens: Tokens? = null) : TokenStore {
        override fun read(): Tokens? = tokens
        override fun save(tokens: Tokens) {
            this.tokens = tokens
        }

        override fun clear() {
            tokens = null
        }
    }

    private class FakeFlags(var value: String? = null) : GuestFlags {
        override fun read(): String? = value
        override fun write(value: String) {
            this.value = value
        }
    }

    private val device = DeviceInfo(deviceId = "device-1", deviceName = "Pixel", platform = "android")
    private val session = AuthSession(
        user = User(
            id = "user-1",
            displayName = "ضيف",
            username = null,
            avatarUrl = null,
            bio = null,
            level = 1,
            points = 0,
            pointsToNextLevel = 100,
            badgesCount = 0,
            friendCode = null,
            accountType = "anonymous",
            createdAt = "",
        ),
        tokens = Tokens(
            accessToken = "access-1",
            accessExpiresAt = "",
            refreshToken = "refresh-1",
            refreshExpiresAt = "",
        ),
    )

    /** Counts the calls, and answers with whatever the test told it to. */
    private class FakeServer(private val answer: () -> DataResult<AuthSession>) {
        var calls = 0
            private set

        suspend fun anonymous(): DataResult<AuthSession> {
            calls++
            return answer()
        }
    }

    private fun account(
        tokens: TokenStore,
        flags: GuestFlags,
        server: FakeServer,
    ) = GuestAccount(
        tokens = tokens,
        flags = flags,
        device = { device },
        create = { server.anonymous() },
    )

    @Test
    fun `a second launch does not call the endpoint again`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags()
        val server = FakeServer { DataResult.Success(session) }
        val guest = account(tokens, flags, server)

        assertEquals(GuestOutcome.Created, guest.ensure())
        assertEquals(GuestOutcome.AlreadySignedIn, guest.ensure())

        assertEquals("the endpoint is called exactly once per install", 1, server.calls)
        assertEquals(GuestState.SignedIn, guest.state())
        assertEquals(GuestAccount.CREATED, flags.read())
    }

    @Test
    fun `a first launch with no connection makes no account and may try again`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags()
        var fail = true
        val server = FakeServer {
            if (fail) {
                DataResult.Failure(DataError.Transport("no connection"))
            } else {
                DataResult.Success(session)
            }
        }
        val guest = account(tokens, flags, server)

        val first = guest.ensure()
        assertTrue("an offline attempt is reported as offline", first is GuestOutcome.Offline)
        assertNull("nothing was saved", tokens.read())
        assertEquals("no account was made, so the next launch is allowed to try", GuestAccount.NEVER, flags.read())
        assertEquals("the app is usable with no account", GuestState.NoAccount, guest.state())

        fail = false
        assertEquals(GuestOutcome.Created, guest.ensure())
        assertEquals("the second launch did try again", 2, server.calls)
    }

    @Test
    fun `a call whose answer never arrived is not repeated on the next launch`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags()
        val server = FakeServer { DataResult.Failure(DataError.Server(502, "bad_gateway", "no answer")) }
        val guest = account(tokens, flags, server)

        assertTrue(guest.ensure() is GuestOutcome.MayExist)
        assertEquals(GuestAccount.ATTEMPTING, flags.read())

        // The next launch: the account may exist on the server, so nothing is called.
        assertEquals(GuestOutcome.Lost, guest.ensure())
        assertEquals("an unanswered call is never repeated", 1, server.calls)
        assertEquals(GuestState.Unfinished, guest.state())
    }

    @Test
    fun `an account whose tokens are gone is reported and not recreated`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags(GuestAccount.CREATED)
        val server = FakeServer { DataResult.Success(session) }
        val guest = account(tokens, flags, server)

        assertEquals(GuestOutcome.Lost, guest.ensure())
        assertEquals("nothing is created behind the person's back", 0, server.calls)
        assertEquals(GuestState.Lost, guest.state())
    }

    @Test
    fun `the explicit create is the only path that calls after a loss`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags(GuestAccount.CREATED)
        val server = FakeServer { DataResult.Success(session) }
        val guest = account(tokens, flags, server)

        assertEquals(GuestOutcome.Created, guest.createNew())
        assertEquals(1, server.calls)
        assertEquals(GuestState.SignedIn, guest.state())
    }

    @Test
    fun `the flag is on disk before the call, so a crash cannot look like never tried`() = runBlocking {
        val flags = FakeFlags()
        var flagAtCallTime: String? = "unread"
        val guest = GuestAccount(
            tokens = FakeTokens(),
            flags = flags,
            device = { device },
            create = {
                flagAtCallTime = flags.read()
                DataResult.Success(session)
            },
        )

        guest.ensure()

        assertEquals(
            "the attempt is recorded before the request leaves, or a crash mid-call would create a second account",
            GuestAccount.ATTEMPTING,
            flagAtCallTime,
        )
    }

    @Test
    fun `a missing host is treated as no attempt, not as an unfinished one`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags()
        val server = FakeServer { DataResult.Failure(DataError.NotConfigured("POST /auth/anonymous")) }
        val guest = account(tokens, flags, server)

        assertTrue(guest.ensure() is GuestOutcome.Offline)
        assertEquals(GuestAccount.NEVER, flags.read())
    }

    @Test
    fun `a full database is not an attempt, so the next launch can still make the account`() = runBlocking {
        // 503 storage_exhausted: the server refused before writing anything. Treating it as "in
        // flight" would lock the app out of ever creating an account, because the flag would say a
        // call was made and the tokens would never arrive.
        val tokens = FakeTokens()
        val flags = FakeFlags()
        var exhausted = true
        val server = FakeServer {
            if (exhausted) {
                DataResult.Failure(
                    DataError.Server(503, "storage_exhausted", "السيرفر مش قادر يسجّل دلوقتي."),
                )
            } else {
                DataResult.Success(session)
            }
        }
        val guest = account(tokens, flags, server)

        assertTrue(guest.ensure() is GuestOutcome.Offline)
        assertEquals("no account was written, so the flag must not say an attempt is in flight", GuestAccount.NEVER, flags.read())

        exhausted = false
        assertEquals(GuestOutcome.Created, guest.ensure())
        assertEquals(2, server.calls)
    }

    @Test
    fun `a full database is shown as its own state, and forgotten when the process ends`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags()
        val server = FakeServer {
            DataResult.Failure(DataError.Server(503, "storage_exhausted", "السيرفر مش قادر يسجّل دلوقتي."))
        }
        val guest = account(tokens, flags, server)

        guest.ensure()
        assertEquals("the card says the server cannot save, not that something is broken", GuestState.Capacity, guest.state())

        // A fresh instance is a fresh process: yesterday's capacity error must not colour today.
        assertEquals(GuestState.NoAccount, account(tokens, flags, server).state())
    }

    @Test
    fun `a 500 is still treated as maybe-created, because it may have written first`() = runBlocking {
        val tokens = FakeTokens()
        val flags = FakeFlags()
        val server = FakeServer { DataResult.Failure(DataError.Server(500, "internal", "boom")) }
        val guest = account(tokens, flags, server)

        assertTrue(guest.ensure() is GuestOutcome.MayExist)
        assertEquals(GuestAccount.ATTEMPTING, flags.read())
    }

    @Test
    fun `deleting the account clears the session only after the server agrees`() = runBlocking {
        val tokens = FakeTokens(session.tokens)
        val flags = FakeFlags(GuestAccount.CREATED)
        var deleted = 0
        val guest = GuestAccount(
            tokens = tokens,
            flags = flags,
            device = { device },
            create = { DataResult.Failure(DataError.NotConfigured("create")) },
            delete = {
                deleted++
                DataResult.Success(Unit)
            },
        )

        assertEquals(GuestOutcome.Deleted, guest.deleteAccount())
        assertEquals("the server was asked once", 1, deleted)
        assertNull("the session is gone", tokens.read())
        assertEquals("the flag goes back to never, so a fresh launch may make a new guest", GuestAccount.NEVER, flags.read())
    }

    @Test
    fun `a failed delete keeps the account and the session`() = runBlocking {
        val tokens = FakeTokens(session.tokens)
        val flags = FakeFlags(GuestAccount.CREATED)
        val guest = GuestAccount(
            tokens = tokens,
            flags = flags,
            device = { device },
            create = { DataResult.Failure(DataError.NotConfigured("create")) },
            delete = { DataResult.Failure(DataError.Transport("offline")) },
        )

        val outcome = guest.deleteAccount()
        assertTrue("a failure is reported as a failure", outcome is GuestOutcome.DeleteFailed)
        assertEquals("the session survives so the account stays reachable", session.tokens, tokens.read())
        assertEquals("the flag still says an account exists", GuestAccount.CREATED, flags.read())
    }

    @Test
    fun `with no session the delete never reaches the server`() = runBlocking {
        val tokens = FakeTokens(null)
        val flags = FakeFlags(GuestAccount.CREATED)
        var deleted = 0
        val guest = GuestAccount(
            tokens = tokens,
            flags = flags,
            device = { device },
            create = { DataResult.Failure(DataError.NotConfigured("create")) },
            delete = {
                deleted++
                DataResult.Success(Unit)
            },
        )

        assertEquals(GuestOutcome.Lost, guest.deleteAccount())
        assertEquals("nothing was called", 0, deleted)
    }
}
