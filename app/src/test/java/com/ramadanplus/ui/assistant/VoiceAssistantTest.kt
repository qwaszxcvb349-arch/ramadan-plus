package com.ramadanplus.ui.assistant

import com.ramadanplus.data.model.AssistantAnswer
import com.ramadanplus.data.model.AssistantSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The voice assistant's rules, driven through the real [VoiceAssistant] with a scripted microphone
 * and a scripted voice.
 *
 * What is faked here is the phone's speech engine, which cannot exist on a JVM. What is tested is
 * the part this app owns: when the microphone may open, what a failure says in Arabic, which
 * answers are read back, and exactly what text is handed to the voice.
 */
class VoiceAssistantTest {

    private class FakeInput(private val available: Boolean = true) : SpeechInput {
        var started = 0
        var stopped = 0
        var cancelled = 0
        var listener: SpeechInput.Listener? = null

        override fun isAvailable() = available
        override fun start(listener: SpeechInput.Listener) {
            started++
            this.listener = listener
        }

        override fun stop() {
            stopped++
        }

        override fun cancel() {
            cancelled++
        }
    }

    private class FakeOutput(private val arabic: Boolean = true) : SpeechOutput {
        val spoken = mutableListOf<String>()
        var stopped = 0

        override fun isArabicAvailable() = arabic
        override fun speak(text: String) {
            spoken += text
        }

        override fun stop() {
            stopped++
        }
    }

    private fun answer(
        text: String = "إذا نسي الصائم فأكل أو شرب فلا شيء عليه.",
        disclaimer: String? = "هذه إجابة إرشادية وليست فتوى.",
        sources: List<AssistantSource> = emptyList(),
    ) = AssistantAnswer(
        answer = text,
        sources = sources,
        confidence = "limited",
        disclaimerAr = disclaimer,
        requestId = "01M9HZP26B8346AB9W8TK1NTP6",
    )

    private fun assistant(
        input: SpeechInput = FakeInput(),
        output: SpeechOutput = FakeOutput(),
    ) = VoiceAssistant(input, output)

    @Test
    fun `a phone without a recogniser says so instead of opening the microphone`() {
        val input = FakeInput(available = false)
        val voice = assistant(input = input)
        var asked: String? = null

        voice.start { asked = it }

        assertEquals(VoiceAssistant.NO_RECOGNISER, voice.error.value)
        assertFalse(voice.listening.value)
        assertEquals("the recogniser must not be started", 0, input.started)
        assertNull(asked)
    }

    @Test
    fun `the recognised words become the question and listening ends`() {
        val input = FakeInput()
        val voice = assistant(input = input)
        var asked: String? = null

        voice.start { asked = it }
        assertTrue(voice.listening.value)
        input.listener!!.onReady()
        input.listener!!.onResult("  ما حكم صيام المريض؟  ")

        assertEquals("ما حكم صيام المريض؟", asked)
        assertFalse(voice.listening.value)
        assertNull(voice.error.value)
    }

    @Test
    fun `an empty result is a sentence, not a silent no-op`() {
        val input = FakeInput()
        val voice = assistant(input = input)
        var asked: String? = null

        voice.start { asked = it }
        input.listener!!.onResult("   ")

        assertNull(asked)
        assertEquals(VoiceAssistant.HEARD_NOTHING, voice.error.value)
        assertFalse(voice.listening.value)
    }

    @Test
    fun `every recogniser failure is an Arabic sentence and stops listening`() {
        val input = FakeInput()
        val voice = assistant(input = input)

        voice.start { }
        input.listener!!.onError(9)

        assertEquals(VoiceAssistant.NEEDS_PERMISSION, voice.error.value)
        assertFalse(voice.listening.value)

        voice.start { }
        input.listener!!.onError(2)
        assertEquals(VoiceAssistant.NEEDS_NETWORK, voice.error.value)

        voice.start { }
        input.listener!!.onError(6)
        assertEquals(VoiceAssistant.HEARD_NOTHING, voice.error.value)

        voice.start { }
        input.listener!!.onError(7)
        assertEquals(VoiceAssistant.DID_NOT_UNDERSTAND, voice.error.value)

        voice.start { }
        input.listener!!.onError(3)
        assertEquals(VoiceAssistant.AUDIO_BUSY, voice.error.value)
    }

    @Test
    fun `the answer to a spoken question is read back, with the disclaimer`() {
        val input = FakeInput()
        val output = FakeOutput()
        val voice = assistant(input, output)

        voice.start { }
        input.listener!!.onResult("ما حكم من نسي صيام يوم؟")
        val spoke = voice.onAnswer(answer())

        assertTrue(spoke)
        assertEquals(1, output.spoken.size)
        val read = output.spoken.single()
        assertTrue(read.contains("إذا نسي الصائم فأكل أو شرب"))
        assertTrue("the disclaimer is the one sentence that must not be lost", read.contains("ليست فتوى"))
        assertTrue(voice.speaking.value)
    }

    @Test
    fun `the answer to a typed question is not read aloud`() {
        val output = FakeOutput()
        val voice = assistant(output = output)

        val spoke = voice.onAnswer(answer(), wasSpoken = false)

        assertFalse(spoke)
        assertTrue(output.spoken.isEmpty())
        assertFalse(voice.speaking.value)
    }

    @Test
    fun `the same answer is read once, not on every recomposition`() {
        val input = FakeInput()
        val output = FakeOutput()
        val voice = assistant(input, output)

        voice.start { }
        input.listener!!.onResult("دعاء الإفطار")
        voice.onAnswer(answer())
        voice.onAnswer(answer())

        assertEquals(1, output.spoken.size)
    }

    @Test
    fun `no Arabic voice on the phone is said plainly, and nothing is spoken`() {
        val output = FakeOutput(arabic = false)
        val voice = assistant(output = output)

        val spoke = voice.speak(answer())

        assertFalse(spoke)
        assertTrue(output.spoken.isEmpty())
        assertEquals(VoiceAssistant.NO_ARABIC_VOICE, voice.error.value)
    }

    @Test
    fun `an answer with no words is not read`() {
        val output = FakeOutput()
        val voice = assistant(output = output)

        val spoke = voice.speak(answer(text = "", disclaimer = null))

        assertFalse(spoke)
        assertEquals(VoiceAssistant.NOTHING_TO_READ, voice.error.value)
    }

    @Test
    fun `what is read is the paragraphs and the disclaimer, never the sources`() {
        val spoken = VoiceAssistant.spokenText(
            answer(
                text = "**الجواب** في أول الشهر.\n\nوآخره أرجى لليلة القدر.",
                disclaimer = "المسألة تحتاج سؤال عالم.",
                sources = listOf(
                    AssistantSource(
                        id = "quran:2:185",
                        type = "quran",
                        referenceAr = "البقرة ١٨٥",
                        text = "شَهْرُ رَمَضَانَ",
                        credit = null,
                        surah = 2,
                        ayah = 185,
                        surahName = "البقرة",
                        collection = null,
                        number = null,
                        grade = null,
                        attribution = null,
                        explanation = null,
                    ),
                ),
            ),
        )

        assertEquals(
            "الجواب في أول الشهر.\nوآخره أرجى لليلة القدر.\nالمسألة تحتاج سؤال عالم.",
            spoken,
        )
        assertFalse("a list of collection names is for the eye", spoken.contains("Tanzil"))
        assertFalse(spoken.contains("شَهْرُ رَمَضَانَ"))
    }

    @Test
    fun `leaving the screen releases the microphone and the voice`() {
        val input = FakeInput()
        val output = FakeOutput()
        val voice = assistant(input, output)

        voice.start { }
        voice.release()

        assertEquals(1, input.cancelled)
        assertFalse(voice.listening.value)
        assertFalse(voice.speaking.value)
    }
}
