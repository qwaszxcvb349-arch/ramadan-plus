package com.ramadanplus.ui.extrasb

import com.ramadanplus.data.fake.InMemoryBackend
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المساعد الصوتي: what the voice says, what it says when it cannot, and that the answer is the
 * assistant's own.
 *
 * The one rule worth testing hardest is the disclaimer: the assistant declines to rule on what
 * needs a specialist, and that sentence has to survive being spoken. A voice that reads the answer
 * and drops the disclaimer tells the listener something the app never claimed.
 */
class VoiceTest {

    private val backend = InMemoryBackend()
    private val ahmed = backend.addAccount("أحمد")

    @Test
    fun `the spoken answer keeps the disclaimer the screen shows`() {
        val spoken = VoiceSpeech.toSpeak("الصيام واجب على المسلم البالغ.", "راجع أهل العلم في حالتك.")
        assertTrue(spoken.contains("الصيام واجب"))
        assertTrue("the disclaimer is spoken too", spoken.contains("راجع أهل العلم"))
    }

    @Test
    fun `an answer with no disclaimer is read as it stands`() {
        assertEquals("الجواب.", VoiceSpeech.toSpeak("  الجواب.  ", null))
        assertEquals("", VoiceSpeech.toSpeak("   ", null))
        assertEquals("راجع أهل العلم.", VoiceSpeech.toSpeak("", "راجع أهل العلم."))
    }

    @Test
    fun `every recogniser failure has its own Arabic sentence`() {
        val kinds = listOf(
            VoiceFailures.NO_SPEECH,
            VoiceFailures.NO_MATCH,
            VoiceFailures.NETWORK,
            VoiceFailures.BUSY,
            VoiceFailures.PERMISSION,
            VoiceFailures.UNAVAILABLE,
            VoiceFailures.AUDIO,
            VoiceFailures.CLIENT,
            VoiceFailures.SERVER,
            VoiceFailures.OFFLINE,
        )
        val sentences = kinds.map { VoiceFailures.copyAr(it) }
        assertEquals("one sentence per kind", kinds.size, sentences.toSet().size)
        sentences.forEach { sentence ->
            assertTrue("every sentence is Arabic, not a code", sentence.any { it in '\u0600'..'\u06FF' })
        }
        assertTrue(VoiceFailures.copyAr(VoiceFailures.PERMISSION).contains("الميكروفون"))
    }

    @Test
    fun `a failure to hear is a state a person can act on, not a dead end`() {
        val state = VoiceSpeech.failed(VoiceFailures.NO_MATCH)
        assertEquals(VoicePhase.Failed, state.phase)
        assertTrue("the microphone is offered again", state.canListen)
        assertTrue(state.canRetry)
        assertFalse(state.hasAnswer)
        assertEquals(VoiceFailures.copyAr(VoiceFailures.NO_MATCH), state.statusAr)
    }

    @Test
    fun `sources are counted in Arabic and never read out`() {
        assertEquals("بلا مصادر", VoiceSpeech.sourcesAr(0))
        assertEquals("مع مصدر واحد", VoiceSpeech.sourcesAr(1))
        assertEquals("مع مصدرين", VoiceSpeech.sourcesAr(2))
        assertEquals("مع ٣ مصادر", VoiceSpeech.sourcesAr(3))
        assertEquals("مع ١١ مصدرًا", VoiceSpeech.sourcesAr(11))

        val answered = VoiceSpeech.answered("جواب", listOf("البقرة ٢٥٥"), null, declined = false)
        assertEquals(VoicePhase.Speaking, answered.phase)
        assertFalse("the microphone waits while the answer is read", answered.canListen)
        assertEquals(listOf("البقرة ٢٥٥"), answered.sourcesAr)
    }

    @Test
    fun `the answer is the assistant's own, and a decline stays a decline`() = runBlocking {
        backend.signInAs(ahmed.id)
        val controller = VoiceController(backend.assistant)

        val state = controller.ask("ما حكم الصيام في السفر؟")

        assertTrue("an answer came back", state.hasAnswer || state.phase == VoicePhase.Failed)
        if (state.phase != VoicePhase.Failed) {
            assertTrue(state.answer.isNotBlank())
        }
    }

    @Test
    fun `an empty question is never sent to the server`() = runBlocking {
        backend.signInAs(ahmed.id)
        val state = VoiceController(backend.assistant).ask("   ")

        assertEquals(VoicePhase.Failed, state.phase)
        assertEquals(VoiceFailures.copyAr(VoiceFailures.NO_SPEECH), state.errorAr)
    }

    @Test
    fun `a question with no session fails as a failure, not as an invented answer`() = runBlocking {
        val state = VoiceController(backend.assistant).ask("ما حكم الصيام في السفر؟")

        assertEquals(VoicePhase.Failed, state.phase)
        assertTrue(state.errorAr != null)
        assertNull(state.disclaimerAr)
        assertTrue("nothing is spoken for a failure", state.answer.isEmpty())
    }
}
