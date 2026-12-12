package com.ramadanplus.core.recitation

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * The timing lookup is the one network call left in the playback path, so it has to be cheap and it
 * has to be impossible for it to hold up the sound.
 *
 * Before this, every ayah asked quran.com for its segments again, forever, including every repeat
 * and every re-listen; and the answer had to arrive before the player was even created.
 */
class TimingLookupTest {

    @Test fun theAudioLocationNeverTouchesTheNetwork() = runBlocking {
        val calls = AtomicInteger()
        val source = NetworkRecitationSource(httpGet = { calls.incrementAndGet(); "{}" })
        val reciter = ReciterCatalogue.byId("alafasy")!!

        val url = source.audioUrl(reciter, 2, 255)

        assertEquals("https://audio.qurancdn.com/Alafasy/mp3/002255.mp3", url)
        assertEquals("asking for a URL made a network call", 0, calls.get())
    }

    @Test fun theSameAyahIsAskedForOnceAndThenRemembered() = runBlocking {
        val calls = AtomicInteger()
        val body = """{"verse":{"audio":{"segments":[[0,1,40,980]]}}}"""
        val source = NetworkRecitationSource(httpGet = { calls.incrementAndGet(); body })
        val reciter = ReciterCatalogue.byId("alafasy")!!

        val first = source.wordTimings(reciter, 2, 255)
        val second = source.wordTimings(reciter, 2, 255)
        source.wordTimings(reciter, 2, 256)

        assertEquals(listOf(WordTiming(0, 40, 980)), first)
        assertEquals(first, second)
        assertEquals("two ayahs, two lookups, and the remembered one not repeated", 2, calls.get())
    }

    @Test fun aFailedLookupIsNotRememberedSoTheNextAttemptCanWork() = runBlocking {
        val calls = AtomicInteger()
        val source = NetworkRecitationSource(
            httpGet = {
                if (calls.incrementAndGet() == 1) throw IOException("offline")
                """{"verse":{"audio":{"segments":[[0,1,10,20]]}}}"""
            },
        )
        val reciter = ReciterCatalogue.byId("alafasy")!!

        assertTrue("a failure must degrade to no timings", source.wordTimings(reciter, 1, 1).isEmpty())
        assertEquals(listOf(WordTiming(0, 10, 20)), source.wordTimings(reciter, 1, 1))
    }

    @Test fun aReciterWithoutTimingsNeverCallsTheNetwork() = runBlocking {
        val calls = AtomicInteger()
        val source = NetworkRecitationSource(httpGet = { calls.incrementAndGet(); "{}" })
        val reciter = ReciterCatalogue.byId("dosari")!!

        assertTrue(source.wordTimings(reciter, 2, 255).isEmpty())
        assertEquals(0, calls.get())
        assertTrue("a reciter with no timings must not claim any", !reciter.hasWordTimings)
    }
}
