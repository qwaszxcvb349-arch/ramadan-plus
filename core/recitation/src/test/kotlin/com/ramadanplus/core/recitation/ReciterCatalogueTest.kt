package com.ramadanplus.core.recitation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the reciter catalogue: every entry was verified by hand against real audio files,
 * so these tests check the shape and the URL building rather than re-fetching the network.
 */
class ReciterCatalogueTest {

    @Test fun catalogueHasAtLeastTwentyFiveReciters() {
        assertTrue("expected at least 25 reciters, got ${ReciterCatalogue.all.size}", ReciterCatalogue.all.size >= 25)
    }

    @Test fun idsAreUnique() {
        val ids = ReciterCatalogue.all.map { it.id }
        assertEquals("duplicate reciter ids", ids.size, ids.distinct().size)
    }

    @Test fun everyEntryIsFilledIn() {
        ReciterCatalogue.all.forEach {
            assertTrue("blank name for ${it.id}", it.nameArabic.isNotBlank())
            assertTrue("blank country for ${it.id}", it.countryArabic.isNotBlank())
            assertTrue("blank folder for ${it.id}", it.folder.isNotBlank())
            assertTrue("blank verified ayah for ${it.id}", it.verifiedAyah.isNotBlank())
            assertTrue("bad bitrate for ${it.id}", it.bitrateKbps in 16..320)
        }
    }

    @Test fun cdnEntriesBuildTheUrlThatWasTested() {
        val alafasy = ReciterCatalogue.byId("alafasy")
        assertNotNull(alafasy)
        assertEquals(
            "https://cdn.islamic.network/quran/audio/128/ar.alafasy/262.mp3",
            alafasy!!.audioUrl(262),
        )
        assertTrue(ReciterCatalogue.usable.all { it.source == AudioSource.CDN })
        ReciterCatalogue.usable.forEach {
            assertTrue(it.audioUrl(262).startsWith("https://cdn.islamic.network/quran/audio/${it.bitrateKbps}/${it.folder}/"))
        }
    }

    @Test fun everyayahEntriesUseZeroPaddedPaths() {
        val dosari = ReciterCatalogue.byId("dosari")
        assertNotNull(dosari)
        assertEquals(
            "https://everyayah.com/data/Yasser_Ad-Dussary_128kbps/002255.mp3",
            dosari!!.audioUrl(262),
        )
        assertEquals("https://everyayah.com/data/Yasser_Ad-Dussary_128kbps/001001.mp3", dosari.audioUrl(1))
    }

    @Test fun ayahNumbersConvertToSurahAndAyah() {
        assertEquals("001001", ayahPath(1))
        assertEquals("002255", ayahPath(262))
        assertEquals("114006", ayahPath(6236))
        assertEquals("002001", ayahPath(8))
        assertEquals(114, SURAH_START_AYAH.size)
        assertEquals(1, SURAH_START_AYAH[0])
        assertEquals(6231, SURAH_START_AYAH[113])
    }

    @Test fun noEntryIsUsableWithoutReadTerms() {
        assertTrue(ReciterCatalogue.usable.none { it.source == AudioSource.EVERYAYAH })
        assertTrue("expected some everyayah entries to still be catalogued", ReciterCatalogue.all.any { it.source == AudioSource.EVERYAYAH })
    }
}
