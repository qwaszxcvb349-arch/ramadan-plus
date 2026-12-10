package com.ramadanplus.ui.deeds

import com.ramadanplus.core.points.RamadanDeedPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The catalogue is content, not code, but the plan sizes itself from it: 45 deeds, 30 chosen.
 * If the two ever drift apart the plan silently loses days, so the size is pinned here.
 */
class DeedCatalogueTest {

    @Test
    fun `the catalogue holds forty five deeds with unique ids`() {
        assertEquals(RamadanDeedPlan.CATALOGUE_SIZE, DeedCatalogue.all.size)
        assertEquals(DeedCatalogue.all.size, DeedCatalogue.all.map { it.id }.toSet().size)
    }

    @Test
    fun `every deed has an arabic title and a detail line`() {
        DeedCatalogue.all.forEach { deed ->
            assertTrue("title must be Arabic: ${deed.id}", deed.titleAr.any { it.code in 0x0600..0x06FF })
            assertTrue("detail must be Arabic: ${deed.id}", deed.detailAr.any { it.code in 0x0600..0x06FF })
            assertTrue("id must not be blank", deed.id.isNotBlank())
        }
    }

    @Test
    fun `byId finds a deed and rejects an unknown id`() {
        assertEquals("deed-01", DeedCatalogue.byId("deed-01")?.id)
        assertNull(DeedCatalogue.byId("deed-99"))
    }
}
