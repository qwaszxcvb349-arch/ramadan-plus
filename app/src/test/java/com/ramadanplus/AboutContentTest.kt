package com.ramadanplus

import com.ramadanplus.ui.about.Section
import com.ramadanplus.ui.about.creditSections
import com.ramadanplus.ui.about.privacySections
import com.ramadanplus.ui.about.termsSections
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The credit lines are a licence condition, not decoration: if one disappears the app is out of
 * compliance. These checks fail loudly if a source stops being named.
 */
class AboutContentTest {

    private fun text(sections: List<Section>): String =
        sections.joinToString(" ") { it.heading + " " + it.lines.joinToString(" ") }

    @Test
    fun `credits name every source the app uses`() {
        val credits = text(creditSections)
        listOf(
            "Tanzil", "CC BY 3.0", "tanzil.net",
            "cdn.islamic.network", "everyayah.com",
            "Quran Foundation", "audio.qurancdn.com", "quranicaudio.com",
            "Amiri Quran", "SIL Open Font License", "Adhan", "MIT",
        ).forEach { expected ->
            assertTrue("credits no longer mention $expected", credits.contains(expected))
        }
    }

    @Test
    fun `privacy names the hosts the app contacts and the promises it makes`() {
        val privacy = text(privacySections)
        listOf(
            "cdn.islamic.network", "everyayah.com", "audio.qurancdn.com",
            "quranicaudio.com", "api.quran.com",
            // The app talks to our own server now, and the policy has to name it rather than list only
            // the audio hosts it used to contact.
            "workers.dev",
            "لا إعلانات",
            // The app does have an account now - a guest one, made once per install, with no email and
            // no password - so the policy says that instead of claiming there is none.
            "حساب ضيف", "من غير إيميل",
        ).forEach { expected ->
            assertTrue("privacy policy no longer mentions $expected", privacy.contains(expected))
        }
    }

    @Test
    fun `terms say the app is free and comes without a warranty`() {
        val terms = text(termsSections)
        assertTrue(terms.contains("مجاني"))
        assertTrue(terms.contains("دون ضمان"))
        assertTrue(terms.contains("لا يجوز استخراجها"))
    }
}
