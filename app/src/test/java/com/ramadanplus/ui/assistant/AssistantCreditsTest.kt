package com.ramadanplus.ui.assistant

import com.ramadanplus.data.json.Json
import com.ramadanplus.data.model.AssistantAnswer
import com.ramadanplus.data.model.AssistantCredit
import com.ramadanplus.data.model.AssistantSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The credit renderer's rules, on the JVM.
 *
 * The server owns the sources and their credits; the app owns exactly three decisions here, and
 * each one is a case below rather than a comment: a decline is an answer and not an error, a
 * source that arrives without a credit is drawn with an honest fallback instead of being dropped,
 * and a tap only ever opens an http(s) address.
 */
class AssistantCreditsTest {

    private val creditJson = """
        {"required":true,"label":"مشروع تنزيل","url":"https://tanzil.net","notice":"النص بلا تعديل"}
    """.trimIndent()

    private val answerJson = """
        {
          "status":"grounded",
          "answer":"قال الله تعالى: ...",
          "sources":[
            {"id":"src1","type":"quran","reference_ar":"سورة البقرة ٢:١٨٥","text":"...",
             "surah":2,"ayah":185,"surah_name":"البقرة",
             "credit":$creditJson},
            {"id":"src2","type":"hadith","reference_ar":"البخاري ١٩٣٣","text":"...",
             "collection":"صحيح البخاري","number":"1933","grade":"صحيح","attribution":"أبو هريرة",
             "credit":{"required":true,"label":"حديث إنك","url":"https://hadeethenc.com","notice":""}}
          ],
          "credits":[
            {"required":true,"label":"مشروع تنزيل","url":"https://tanzil.net","notice":""},
            {"required":true,"label":"حديث إنك","url":"https://hadeethenc.com","notice":""}
          ],
          "confidence":"high",
          "disclaimer_ar":null,
          "request_id":"req1",
          "decline_reason":null
        }
    """.trimIndent()

    @Test
    fun `an answer parses its status, its sources and the distinct credits`() {
        val answer = AssistantAnswer.read(Json.parse(answerJson))

        assertFalse(answer.declined)
        assertEquals("grounded", answer.status)
        assertEquals(2, answer.sources.size)

        val quran = answer.sources.first()
        assertEquals("quran", quran.type)
        assertEquals("سورة البقرة ٢:١٨٥", quran.referenceAr)
        assertEquals(185, quran.ayah)
        assertEquals("مشروع تنزيل", quran.credit?.label)
        assertTrue("the credit is a condition of using the text", quran.credit?.required == true)

        val hadith = answer.sources.last()
        assertEquals("hadith", hadith.type)
        assertEquals("صحيح البخاري", hadith.collection)
        assertEquals("1933", hadith.number)
        assertNull("a quran field on a hadith source is absent, not blank", hadith.surahName)

        assertEquals(2, answer.credits.size)
    }

    @Test
    fun `a declined answer is an answer, not an error`() {
        val declined = AssistantAnswer.read(
            Json.parse(
                """{"status":"declined","answer":"لا أستطيع الجزم في هذه المسألة.","sources":[],""" +
                    """"credits":[],"confidence":"low","disclaimer_ar":null,"request_id":"req2",""" +
                    """"decline_reason":"no_source"}""",
            ),
        )

        assertTrue(declined.declined)
        assertEquals("لا أستطيع الجزم في هذه المسألة.", declined.answer)
        assertTrue("a decline carries no sources", declined.sources.isEmpty())
        assertEquals("no_source", declined.declineReason)
    }

    @Test
    fun `a source with no credit is named honestly instead of being dropped`() {
        val bare = AssistantSource(
            id = "src3",
            type = "quran",
            referenceAr = "سورة الإخلاص ١١٢:١",
            text = "قل هو الله أحد",
            credit = null,
            surah = 112,
            ayah = 1,
            surahName = "الإخلاص",
            collection = null,
            number = null,
            grade = null,
            attribution = null,
            explanation = null,
        )

        assertEquals("المصدر غير معروف", creditLabelAr(bare))
        assertEquals("سورة الإخلاص ١١٢:١", sourceReferenceAr(bare))
        assertNull("nothing to open when there is no credit", sourceLinkOrNull(bare.credit))
    }

    @Test
    fun `a source with neither a reference nor text draws nothing rather than a blank row`() {
        val empty = AssistantSource(
            id = "src4",
            type = "quran",
            referenceAr = "   ",
            text = "",
            credit = null,
            surah = null,
            ayah = null,
            surahName = null,
            collection = null,
            number = null,
            grade = null,
            attribution = null,
            explanation = null,
        )
        assertNull(sourceReferenceAr(empty))
    }

    @Test
    fun `the footer names each credit once, in the order the server sent them`() {
        val answer = AssistantAnswer.read(Json.parse(answerJson))
        assertEquals("المصادر: مشروع تنزيل، حديث إنك", creditsFooterAr(answer.credits))

        val repeated = listOf(
            AssistantCredit(required = true, label = "مشروع تنزيل", url = "", notice = ""),
            AssistantCredit(required = true, label = "مشروع تنزيل", url = "", notice = ""),
            AssistantCredit(required = true, label = " ", url = "", notice = ""),
        )
        assertEquals("المصادر: مشروع تنزيل", creditsFooterAr(repeated))
        assertNull("no labelled credit draws no footer at all", creditsFooterAr(emptyList()))
    }

    @Test
    fun `only an http address is ever opened`() {
        fun link(url: String): String? =
            sourceLinkOrNull(AssistantCredit(required = true, label = "x", url = url, notice = ""))

        assertEquals("https://tanzil.net", link("https://tanzil.net"))
        assertEquals("http://example.org/a", link("  http://example.org/a  "))
        assertNull(link("javascript:alert(1)"))
        assertNull(link("file:///etc/passwd"))
        assertNull(link("tanzil.net"))
        assertNull(link(""))
    }
}
