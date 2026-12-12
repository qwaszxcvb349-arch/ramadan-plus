package com.ramadanplus.core.recitation

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReciterCatalogueTest {

    @Test fun catalogueHasAtLeastTwentyFiveReciters() {
        assertTrue("expected at least 25 reciters, got ${ReciterCatalogue.all.size}", ReciterCatalogue.all.size >= 25)
    }

    @Test fun everyVerifiedReciterIsOfferedEvenWithoutAGroundedCountry() {
        // The picker needs the name, not the nationality: a reciter whose country no source
        // grounds is offered with no country label rather than left out or given a guess.
        assertEquals(44, ReciterCatalogue.all.size)
        val ungrounded = ReciterCatalogue.all.filter { it.countryArabic == null }
        assertEquals("the nine reciters with no grounded country", 9, ungrounded.size)
        assertTrue(ungrounded.all { it.nameArabic.isNotBlank() })
    }

    @Test fun searchFindsRecitersByArabicNameWithoutDiacriticsOrHamza() {
        assertTrue(ReciterSearch.matches(ReciterCatalogue.byId("husary")!!, "الحصري"))
        assertTrue(ReciterSearch.matches(ReciterCatalogue.byId("husary")!!, "محمود خليل"))
        assertTrue(ReciterSearch.matches(ReciterCatalogue.byId("abdulbasit_murattal")!!, "عبد الباسط"))
        assertTrue(ReciterSearch.matches(ReciterCatalogue.byId("dosari")!!, "الدوسري"))
        assertTrue("alef without hamza must match", ReciterSearch.matches(ReciterCatalogue.byId("sowaid")!!, "ايمن سويد"))
        assertTrue(ReciterSearch.matches(ReciterCatalogue.byId("shaatree")!!, "الشاطري"))
        assertTrue("no false positive", !ReciterSearch.matches(ReciterCatalogue.byId("husary")!!, "المنشاوي"))
    }

    @Test fun idsAreUnique() {
        val ids = ReciterCatalogue.all.map { it.id }
        assertEquals("duplicate reciter ids", ids.size, ids.distinct().size)
    }

    @Test fun everyEntryIsFilledIn() {
        ReciterCatalogue.all.forEach {
            assertTrue("blank name for ${it.id}", it.nameArabic.isNotBlank())
            // Country is optional on purpose: null means no source grounds it, blank would be a bug.
            assertTrue("blank country for ${it.id}", it.countryArabic == null || it.countryArabic.isNotBlank())
            assertTrue("blank folder for ${it.id}", it.folder.isNotBlank())
            assertTrue("blank verified ayah for ${it.id}", it.verifiedAyah.isNotBlank())
            assertTrue("bad bitrate for ${it.id}", it.bitrateKbps in 16..320)
        }
    }

    @Test fun cdnEntriesBuildTheUrlThatWasTested() {
        val alafasy = ReciterCatalogue.byId("alafasy")
        assertNotNull(alafasy)
        assertEquals("https://cdn.islamic.network/quran/audio/128/ar.alafasy/262.mp3", alafasy!!.audioUrl(262))
        assertTrue(ReciterCatalogue.termsRead.all { it.source == AudioSource.CDN })
    }

    @Test fun everyayahEntriesUseZeroPaddedPaths() {
        val dosari = ReciterCatalogue.byId("dosari")
        assertEquals("https://everyayah.com/data/Yasser_Ad-Dussary_128kbps/002255.mp3", dosari!!.audioUrl(262))
        assertEquals("https://everyayah.com/data/Yasser_Ad-Dussary_128kbps/001001.mp3", dosari.audioUrl(1))
    }

    @Test fun ayahNumbersConvertToSurahAndAyah() {
        assertEquals("001001", ayahPath(1))
        assertEquals("002255", ayahPath(262))
        assertEquals("114006", ayahPath(6236))
        assertEquals(114, SURAH_START_AYAH.size)
        assertEquals(6231, SURAH_START_AYAH[113])
        assertEquals(262, globalAyahNumber(2, 255))
        assertEquals(1, globalAyahNumber(1, 1))
    }

    @Test fun wordTimingsOnlyForRecitationsThatPublishThem() {
        val withTimings = ReciterCatalogue.all.filter { it.hasWordTimings }
        assertEquals("the twelve recitations verified to return segments", 12, withTimings.size)
        assertTrue(withTimings.all { it.quranComRecitationId != null })
        assertTrue(ReciterCatalogue.byId("dosari")!!.hasWordTimings.not())
    }

    @Test fun theAudioLocationIsBundledForEveryTimingRecitation() {
        for (id in 1..12) {
            assertNotNull("recitation $id has no bundled audio base", timingAudioUrl(id, 2, 255))
        }
        assertEquals("https://audio.qurancdn.com/Alafasy/mp3/002255.mp3", timingAudioUrl(7, 2, 255))
        assertEquals("https://audio.qurancdn.com/AbdulBaset/Mujawwad/mp3/001001.mp3", timingAudioUrl(1, 1, 1))
        assertEquals(
            "https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/114006.mp3",
            timingAudioUrl(6, 114, 6),
        )
        assertNull("an unknown recitation has no bundled location", timingAudioUrl(99, 1, 1))
        for (reciter in ReciterCatalogue.all.filter { it.hasWordTimings }) {
            val url = reciter.ayahAudioUrl(2, 255)
            assertFalse("${reciter.id} still resolves its audio through the API", url.contains("api.quran.com"))
            assertEquals(url, reciter.ayahAudioUrl(2, 255))
        }
    }

    @Test fun aReciterWithoutTimingsPlaysFromItsOwnSource() {
        val reciter = ReciterCatalogue.byId("dosari")!!
        assertEquals("https://everyayah.com/data/Yasser_Ad-Dussary_128kbps/002255.mp3", reciter.ayahAudioUrl(2, 255))
        val cdn = ReciterCatalogue.byId("basfar")!!
        assertEquals("https://cdn.islamic.network/quran/audio/64/ar.abdullahbasfar/262.mp3", cdn.ayahAudioUrl(2, 255))
    }

    @Test fun offlineStillPlaysTheRecordingTheTimingsBelongTo() = runBlocking {
        val source = NetworkRecitationSource(httpGet = { throw java.io.IOException("offline") })
        val reciter = ReciterCatalogue.byId("alafasy")!!
        val audio = source.load(reciter, 2, 255)
        assertEquals("https://audio.qurancdn.com/Alafasy/mp3/002255.mp3", audio.url)
        assertTrue("timings must degrade to empty, not throw", audio.wordTimings.isEmpty())
    }

    /**
     * The timings for a verse cannot change, so they are fetched once and kept. Every ayah boundary
     * used to make the request again - and the app waited for that answer before it started the
     * sound, which is the silence between verses that sounds like playback cutting out.
     */
    @Test fun wordTimingsAreFetchedOncePerAyah() = runBlocking {
        var calls = 0
        val body = """{"verse":{"audio":{"url":"Alafasy/mp3/002255.mp3","segments":[[0,1,40,980]]}}}"""
        val source = NetworkRecitationSource(httpGet = { calls += 1; body })
        val reciter = ReciterCatalogue.byId("alafasy")!!
        val first = source.wordTimings(reciter, 2, 255)
        val second = source.wordTimings(reciter, 2, 255)
        assertEquals(listOf(WordTiming(0, 40, 980)), first)
        assertEquals(first, second)
        assertEquals("the second lookup must not touch the network", 1, calls)
    }

    /** A reciter with no timings must not ask the network at all: the sound is all it has. */
    @Test fun aReciterWithoutTimingsAsksForNothing() = runBlocking {
        var calls = 0
        val source = NetworkRecitationSource(httpGet = { calls += 1; "{}" })
        val reciter = ReciterCatalogue.byId("dosari")!!
        assertEquals(emptyList<WordTiming>(), source.wordTimings(reciter, 2, 255))
        assertEquals(0, calls)
    }

    @Test fun sourceParsesSegmentsAndPairsThemWithTheirOwnRecording() = runBlocking {
        val body = """{"verse":{"audio":{"url":"Alafasy/mp3/002255.mp3","segments":[[0,1,40,980],[1,2,990,1040]]}}}"""
        val source = NetworkRecitationSource(httpGet = { body })
        val audio = source.load(ReciterCatalogue.byId("alafasy")!!, 2, 255)
        assertEquals("https://audio.qurancdn.com/Alafasy/mp3/002255.mp3", audio.url)
        assertEquals(listOf(WordTiming(0, 40, 980), WordTiming(1, 990, 1040)), audio.wordTimings)
    }
}
