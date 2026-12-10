package com.ramadanplus.data

import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.DeviceInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryAccountsTest {

    private val backend = InMemoryBackend(clock = { 1_800_000_000_000L })
    private val accounts = backend.accounts
    private val devices = backend.devices
    private val device = DeviceInfo(deviceId = "dev-1", deviceName = "OPPO A78")

    @Test
    fun `a guest account gets a session, a friend code and no friends`() = runBlocking {
        val session = accounts.anonymous(device).value()

        assertEquals("anonymous", session.user.accountType)
        assertTrue(session.tokens.accessToken.isNotBlank())
        assertNotEquals(session.tokens.accessToken, session.tokens.refreshToken)
        assertNotNull(session.user.friendCode)
        assertNull(session.user.username)
        assertEquals(0, accounts.me().value().counters.friends)
    }

    @Test
    fun `a guest account can become an email account without losing the session`() = runBlocking {
        accounts.anonymous(device).value()
        val registered = accounts.registerEmail("ahmed@example.com", "longpassword", "أحمد", device).value()
        assertEquals("email", registered.user.accountType)
        assertEquals("أحمد", registered.user.displayName)
        assertEquals(registered.user.id, accounts.me().value().user.id)
    }

    @Test
    fun `a short password is refused before it reaches the server`() = runBlocking {
        assertEquals(
            "validation_failed",
            accounts.registerEmail("a@b.com", "short", "أحمد", device).errorCode(),
        )
    }

    @Test
    fun `a second account cannot use the same email`() = runBlocking {
        accounts.registerEmail("a@b.com", "longpassword", "أحمد", device).value()
        accounts.logout().value()
        assertEquals(
            "conflict",
            accounts.registerEmail("a@b.com", "longpassword", "آخر", device).errorCode(),
        )
    }

    @Test
    fun `login needs the right password and returns a session`() = runBlocking {
        accounts.registerEmail("a@b.com", "longpassword", "أحمد", device).value()
        accounts.logout().value()

        assertEquals("unauthorized", accounts.loginEmail("a@b.com", "wrongpassword", device).errorCode())

        val session = accounts.loginEmail("a@b.com", "longpassword", device).value()
        assertEquals("أحمد", session.user.displayName)
        assertTrue(session.tokens.accessToken.isNotBlank())
    }

    @Test
    fun `logging out drops the local session`() = runBlocking {
        accounts.anonymous(device).value()
        accounts.logout().value()
        assertEquals("unauthorized", accounts.me().errorCode())
    }

    @Test
    fun `a username is lowercased, validated and unique`() = runBlocking {
        accounts.anonymous(device).value()

        val updated = accounts.setUsername("Ahmed_92").value()
        assertEquals("ahmed_92", updated.username)

        assertEquals("validation_failed", accounts.setUsername("ab").errorCode())
        assertEquals("validation_failed", accounts.setUsername("has space").errorCode())
        assertEquals("conflict", accounts.setUsername("admin").errorCode())

        val other = backend.addAccount("سارة")
        backend.signInAs(other.id)
        assertEquals("conflict", accounts.setUsername("ahmed_92").errorCode())
        assertFalse(accounts.usernameAvailable("ahmed_92").value())
        assertTrue(accounts.usernameAvailable("sara_1").value())
    }

    @Test
    fun `search needs two characters and matches a username prefix`() = runBlocking {
        val ahmed = backend.addAccount("أحمد محمد", username = "ahmed_92")
        backend.addAccount("سارة", username = "sara_1")
        backend.signInAs(ahmed.id)

        assertEquals("validation_failed", accounts.searchUsers("a").errorCode())
        val results = accounts.searchUsers("sar").value()
        assertEquals(1, results.items.size)
        assertEquals("sara_1", results.items.single().username)
        assertTrue(results.isLast)
        // The live service leaves the caller out of their own search results (checked against
        // production on 2026-12-10), so a search for your own handle finds nobody.
        assertEquals(0, accounts.searchUsers("ahm").value().items.size)
    }

    @Test
    fun `updating the profile leaves the fields it was not given alone`() = runBlocking {
        accounts.anonymous(device).value()
        accounts.updateProfile(displayName = "أحمد", bio = "أحب القرآن").value()
        val updated = accounts.updateProfile(displayName = "أحمد محمد").value()
        assertEquals("أحمد محمد", updated.displayName)
        assertEquals("أحب القرآن", updated.bio)
        assertEquals("validation_failed", accounts.updateProfile(displayName = "  ").errorCode())
    }

    @Test
    fun `devices register, list and unregister`() = runBlocking {
        accounts.anonymous(device).value()

        val registered = devices.register(device.copy(fcmToken = "fcm-token")).value()
        assertEquals("dev-1", registered.id)
        assertEquals("OPPO A78", registered.deviceName)

        assertEquals(1, devices.list().value().items.size)
        devices.remove("dev-1").value()
        assertEquals(0, devices.list().value().items.size)
        assertEquals("not_found", devices.remove("dev-1").errorCode())
    }

    @Test
    fun `a call with no session says so instead of returning empty data`() = runBlocking {
        assertEquals("unauthorized", accounts.me().errorCode())
        assertEquals("unauthorized", devices.list().errorCode())
    }
}
