package com.ramadanplus.data

import com.ramadanplus.data.fake.InMemoryBackend
import com.ramadanplus.data.model.DeviceInfo
import com.ramadanplus.data.model.PointsEventKind
import com.ramadanplus.data.net.BackendConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Both wirings of the facade: the in-memory one the tests and previews use, and the HTTP one,
 * which before the host is announced fails honestly instead of pretending.
 */
class RamadanPlusDataTest {

    @Test
    fun `the in-memory wiring runs the whole flow without a network`() = runBlocking {
        val backend = InMemoryBackend(clock = { 1_800_000_000_000L })
        val data = RamadanPlusData.inMemory(backend)

        val session = data.accounts.anonymous(DeviceInfo("dev-1", "OPPO A78")).value()
        assertEquals(session.user.id, data.accounts.me().value().user.id)

        val award = data.points.report(PointsEventKind.QuranPage, "page:1").value()
        assertEquals(5, award.balance)

        val conversation = data.chat.conversations().value()
        assertEquals(0, conversation.items.size)
        assertNotNull(data.groups.mine().value())
        assertNotNull(data.gifts.catalogue().value())
        assertNotNull(data.friends.friends().value())
        assertNotNull(data.assistant.ask("سؤال").value())
        assertNotNull(data.devices.list().value())
    }

    @Test
    fun `the http wiring with no host fails every area as not configured`() = runBlocking {
        val data = RamadanPlusData.http(BackendConfig.NotConfigured)

        assertEquals("not_configured", data.accounts.me().errorCode())
        assertEquals("not_configured", data.devices.list().errorCode())
        assertEquals("not_configured", data.friends.friends().errorCode())
        assertEquals("not_configured", data.groups.mine().errorCode())
        assertEquals("not_configured", data.chat.conversations().errorCode())
        assertEquals("not_configured", data.gifts.catalogue().errorCode())
        assertEquals("not_configured", data.points.snapshot().errorCode())
        assertEquals("not_configured", data.assistant.ask("سؤال").errorCode())
    }
}
