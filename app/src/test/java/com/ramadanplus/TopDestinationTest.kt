package com.ramadanplus

import com.ramadanplus.core.model.TopDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopDestinationTest {

    @Test
    fun `five top level destinations exist`() {
        assertEquals(5, TopDestination.entries.size)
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
