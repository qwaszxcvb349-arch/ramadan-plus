package com.ramadanplus.ui.assistant

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.AssistantApi
import com.ramadanplus.data.model.AssistantAnswer
import com.ramadanplus.data.model.AssistantHistoryItem
import com.ramadanplus.data.model.Page
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The assistant's states, driven through the real controller with a scripted server: what the
 * screen shows when the question is blank, when the call is in flight, when the server answers,
 * and for every way it can fail.
 */
class AssistantControllerTest {

    private class StubAssistant(
        private val reply: suspend (String) -> DataResult<AssistantAnswer>,
    ) : AssistantApi {
        val questions = mutableListOf<String>()
        val screens = mutableListOf<String?>()

        override suspend fun ask(question: String, screen: String?, locale: String): DataResult<AssistantAnswer> {
            questions += question
            screens += screen
            return reply(question)
        }

        override suspend fun history(cursor: String?): DataResult<Page<AssistantHistoryItem>> =
            DataResult.Success(Page(emptyList(), nextCursor = null))
    }

    private fun answer(
        text: String = "إذا نسي الصائم فأكل أو شرب فلا شيء عليه.",
        confidence: String = "limited",
        disclaimer: String? = "هذه إجابة إرشادية وليست فتوى. المسائل الشخصية تحتاج سؤال عالم متخصص.",
    ) = AssistantAnswer(
        answer = text,
        sources = emptyList(),
        confidence = confidence,
        disclaimerAr = disclaimer,
        requestId = "01M9HZP26B8346AB9W8TK1NTP6",
    )

    private fun controller(api: AssistantApi) =
        AssistantController(api, CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun `it starts idle with an empty box`() {
        val controller = controller(StubAssistant { DataResult.Success(answer()) })

        assertEquals(AssistantUiState.Idle, controller.state.value)
        assertEquals("", controller.draft.value)
        assertTrue(controller.lastAskedQuestion.isEmpty())
    }

    @Test
    fun `the ask button asks what is in the box`() {
        val api = StubAssistant { DataResult.Success(answer()) }
        val controller = controller(api)

        controller.editDraft("ما أفضل وقت للدعاء؟")
        controller.ask()

        assertEquals(listOf("ما أفضل وقت للدعاء؟"), api.questions)
        assertTrue(controller.state.value is AssistantUiState.Answered)
    }

    @Test
    fun `a blank box is refused with a sentence and the server is not called`() {
        val api = StubAssistant { DataResult.Success(answer()) }
        val controller = controller(api)

        controller.editDraft("   ")
        controller.ask()

        val state = controller.state.value as AssistantUiState.Failed
        assertEquals(AssistantController.EMPTY_QUESTION, state.message)
        assertFalse("a blank question cannot be fixed by asking it again", state.canRetry)
        assertTrue("the server must not be called for an empty question", api.questions.isEmpty())
    }

    @Test
    fun `a question shows asking while it is in flight, then the answer as the server sent it`() {
        val gate = CompletableDeferred<DataResult<AssistantAnswer>>()
        val api = StubAssistant { gate.await() }
        val controller = controller(api)

        controller.editDraft("  ما حكم من نسي صيام يوم؟  ")
        controller.ask()

        assertEquals(AssistantUiState.Asking, controller.state.value)
        assertEquals(
            "the question is trimmed once, and it is the trimmed text that was sent",
            "ما حكم من نسي صيام يوم؟",
            api.questions.single(),
        )

        gate.complete(DataResult.Success(answer()))

        val state = controller.state.value as AssistantUiState.Answered
        assertEquals("إذا نسي الصائم فأكل أو شرب فلا شيء عليه.", state.answer.answer)
        assertEquals("limited", state.answer.confidence)
        assertEquals(
            "هذه إجابة إرشادية وليست فتوى. المسائل الشخصية تحتاج سؤال عالم متخصص.",
            state.answer.disclaimerAr,
        )
    }

    @Test
    fun `no screen hint is sent by default`() {
        val api = StubAssistant { DataResult.Success(answer()) }
        val controller = controller(api)

        controller.ask("سؤال")

        assertNull("the assistant screen has no screen hint to send", api.screens.single())
    }

    @Test
    fun `the server's Arabic message for an unavailable assistant is shown word for word`() {
        val serverText = "المساعد غير متاح مؤقتاً. جرّب بعد قليل."
        val controller = controller(
            StubAssistant { DataResult.Failure(DataError.AssistantUnavailable(serverText)) },
        )

        controller.ask("سؤال")

        val state = controller.state.value as AssistantUiState.Failed
        assertEquals(serverText, state.message)
        assertTrue("an unavailable assistant is worth one retry", state.canRetry)
    }

    @Test
    fun `an English diagnostic is not shown, the app's own Arabic copy is`() {
        val controller = controller(
            StubAssistant { DataResult.Failure(DataError.AssistantUnavailable("Assistant is not configured.")) },
        )

        controller.ask("سؤال")

        val state = controller.state.value as AssistantUiState.Failed
        assertEquals(AssistantController.UNAVAILABLE, state.message)
        assertTrue(state.canRetry)
    }

    @Test
    fun `the daily cap shows the server's Arabic message when it sends one`() {
        val serverText = "بلغت الحد اليومي المسموح من الأسئلة."
        val controller = controller(
            StubAssistant { DataResult.Failure(DataError.RateLimited(retryAfterSeconds = 3600, reason = serverText)) },
        )

        controller.ask("سؤال")

        assertEquals(serverText, (controller.state.value as AssistantUiState.Failed).message)
    }

    @Test
    fun `the daily cap without a message says how long to wait`() {
        val controller = controller(
            StubAssistant {
                DataResult.Failure(DataError.RateLimited(retryAfterSeconds = 90, reason = "Too many requests"))
            },
        )

        controller.ask("سؤال")

        val state = controller.state.value as AssistantUiState.Failed
        assertTrue("expected a wait in minutes, got ${state.message}", state.message.contains("دقيقة"))
        assertTrue(state.canRetry)
    }

    @Test
    fun `a dead connection is retryable and the retry asks the same question again`() {
        var attempt = 0
        val api = StubAssistant {
            attempt++
            if (attempt == 1) {
                DataResult.Failure(DataError.Transport("POST /assistant/ask did not complete", "timeout"))
            } else {
                DataResult.Success(answer())
            }
        }
        val controller = controller(api)

        controller.editDraft("ما أفضل وقت للدعاء؟")
        controller.ask()
        val failed = controller.state.value as AssistantUiState.Failed
        assertEquals(AssistantController.NO_CONNECTION, failed.message)
        assertTrue(failed.canRetry)

        // The box may have been edited since; a retry repeats what was asked, not the new draft.
        controller.editDraft("سؤال آخر لم يُرسل")
        controller.retry()

        assertTrue(controller.state.value is AssistantUiState.Answered)
        assertEquals(listOf("ما أفضل وقت للدعاء؟", "ما أفضل وقت للدعاء؟"), api.questions)
    }

    @Test
    fun `a signed-out session is not retryable and says to sign in again`() {
        val controller = controller(
            StubAssistant { DataResult.Failure(DataError.Unauthorized("token expired")) },
        )

        controller.ask("سؤال")

        val state = controller.state.value as AssistantUiState.Failed
        assertEquals(AssistantController.SIGNED_OUT, state.message)
        assertFalse("signing in is not something a retry button can do", state.canRetry)
    }

    @Test
    fun `an unconfigured server is a legible sentence with a reason, not a blank panel`() {
        val controller = controller(
            StubAssistant { DataResult.Failure(DataError.NotConfigured("POST /assistant/ask")) },
        )

        controller.ask("سؤال")

        val state = controller.state.value as AssistantUiState.Failed
        assertEquals(AssistantController.NO_SERVER, state.message)
        assertTrue("the message must name the reason", state.message.contains("عنوان الخادم"))
        assertFalse("retrying cannot fix a missing address", state.canRetry)
    }

    @Test
    fun `retry does nothing when nothing was asked`() {
        val api = StubAssistant { DataResult.Success(answer()) }
        val controller = controller(api)

        controller.retry()

        assertTrue(api.questions.isEmpty())
        assertEquals(AssistantUiState.Idle, controller.state.value)
    }

    @Test
    fun `paragraphs split on blank lines and keep every word`() {
        val text = "إذا نسي الصائم فأكل أو شرب فلا شيء عليه.\n\n" +
            "أما إذا كان النسيان في عدد الأيام فعليه القضاء.\n\n" +
            "**ملاحظة مهمة:** هذه المسائل تُسأل عالماً."

        val paragraphs = assistantParagraphs(text)

        assertEquals(3, paragraphs.size)
        assertEquals("إذا نسي الصائم فأكل أو شرب فلا شيء عليه.", paragraphs[0])
        assertEquals("أما إذا كان النسيان في عدد الأيام فعليه القضاء.", paragraphs[1])
        assertEquals("ملاحظة مهمة: هذه المسائل تُسأل عالماً.", paragraphs[2])
        assertTrue("no emphasis markers may reach the screen", paragraphs.none { it.contains("**") })
    }

    @Test
    fun `a single paragraph stays one paragraph and a lone asterisk is kept`() {
        assertEquals(listOf("سطر واحد بلا فقرات"), assistantParagraphs("سطر واحد بلا فقرات"))
        assertEquals(listOf("نجمة * وحدها"), assistantParagraphs("نجمة * وحدها"))
        assertTrue(assistantParagraphs("   \n\n  ").isEmpty())
    }

    @Test
    fun `the confidence is labelled in Arabic, and an unknown value is not labelled at all`() {
        assertEquals("ثقة عالية", confidenceLabelAr("high"))
        assertEquals("ثقة محدودة", confidenceLabelAr("limited"))
        assertEquals("ثقة ضعيفة", confidenceLabelAr("low"))
        assertNull("an unknown confidence must not be given a made-up label", confidenceLabelAr("experimental"))
        assertNull(confidenceLabelAr(null))
        assertNull(confidenceLabelAr("  "))
    }

    @Test
    fun `only Arabic server messages are shown as they are`() {
        assertEquals("المساعد غير متاح", serverArabicOrNull("المساعد غير متاح"))
        assertNull(serverArabicOrNull("Assistant is not configured."))
        assertNull(serverArabicOrNull("   "))
        assertNull(serverArabicOrNull("HTTP 503"))
    }
}
