package com.ramadanplus

import com.ramadanplus.core.model.TopDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopDestinationTest {

    /**
     * Seven, because he asked for all seven on the bar himself: الرئيسية، القرآن، العبادات، التحديات،
     * حسابي, and the two that were only reachable from the account tab before, الأصدقاء and البوت.
     */
    @Test
    fun `seven top level destinations exist`() {
        assertEquals(7, TopDestination.entries.size)
        assertEquals(
            listOf("home", "quran", "worship", "challenges", "account", "friends", "assistant"),
            TopDestination.entries.map { it.route },
        )
    }

    @Test
    fun `routes are unique and non blank`() {
        val routes = TopDestination.entries.map { it.route }
        assertEquals(routes.size, routes.toSet().size)
        assertTrue(routes.all { it.isNotBlank() })
    }

    @Test
    fun `every destination has an arabic label`() {
        TopDestination.entries.forEach { destination ->
            assertTrue(destination.labelAr.isNotBlank())
            assertTrue(
                "label must be Arabic: ${destination.labelAr}",
                destination.labelAr.any { it.code in 0x0600..0x06FF },
            )
        }
    }

    @Test
    fun `fromRoute resolves known routes and rejects unknown ones`() {
        assertEquals(TopDestination.Quran, TopDestination.fromRoute("quran"))
        assertNull(TopDestination.fromRoute("nope"))
        assertNull(TopDestination.fromRoute(null))
    }
}
