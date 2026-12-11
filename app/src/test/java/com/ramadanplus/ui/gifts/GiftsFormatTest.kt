package com.ramadanplus.ui.gifts

import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.UserGift
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The words and the numbers on the gift screens.
 *
 * The date cases are the ones a person would notice: a gift sent at 23:30 Cairo time is dated by
 * the device's day, not the server's UTC day, and a timestamp the client cannot read costs the
 * date line rather than the whole row.
 */
class GiftsFormatTest {

    private val cairo = TimeZone.getTimeZone("Africa/Cairo")

    private fun gift(
        message: String? = null,
        createdAt: String? = null,
        fromName: String? = null,
        senderDeleted: Boolean = false,
    ) = UserGift(
        id = "g1",
        giftId = "gift_lantern",
        giftNameAr = "فانوس رمضان",
        giftEmoji = "🏮",
        fromUserId = "a",
        fromName = fromName,
        toUserId = "b",
        message = message,
        conversationId = null,
        createdAt = createdAt,
        senderDeleted = senderDeleted,
    )

    @Test
    fun `counts read the way Arabic counts`() {
        assertEquals("لا هدايا", GiftsFormat.giftCount(0))
        assertEquals("هدية واحدة", GiftsFormat.giftCount(1))
        assertEquals("هديتان", GiftsFormat.giftCount(2))
        assertEquals("٣ هدايا", GiftsFormat.giftCount(3))
        assertEquals("١٠ هدايا", GiftsFormat.giftCount(10))
        assertEquals("١١ هدية", GiftsFormat.giftCount(11))
        assertEquals("١٢٠ هدية", GiftsFormat.giftCount(120))
    }

    @Test
    fun `counts use Arabic-Indic digits only`() {
        val text = GiftsFormat.giftCount(7)
        assertTrue("no Latin digits: $text", text.none { it in '0'..'9' })
        assertTrue(text.any { it in '\u0660'..'\u0669' })
    }

    @Test
    fun `a date is the device's day in Arabic-Indic digits`() {
        // 21:49 UTC on 10 December is 23:49 in Cairo, the same day.
        assertEquals("١٠ ديسمبر ٢٠٢٦", GiftsFormat.dateAr("2026-12-10T21:49:45.598Z", cairo))
    }

    @Test
    fun `a late night gift is dated by the local day, not the UTC day`() {
        // 23:30 UTC on 10 December is 01:30 on 11 December in Cairo.
        assertEquals("١١ ديسمبر ٢٠٢٦", GiftsFormat.dateAr("2026-12-10T23:30:00.000Z", cairo))
        // The same instant in UTC is still the tenth, which is why the zone is passed in.
        assertEquals("١٠ ديسمبر ٢٠٢٦", GiftsFormat.dateAr("2026-12-10T23:30:00.000Z", TimeZone.getTimeZone("UTC")))
    }

    @Test
    fun `a timestamp without milliseconds is still read`() {
        assertEquals("١٠ ديسمبر ٢٠٢٦", GiftsFormat.dateAr("2026-12-10T21:49:45Z", cairo))
    }

    @Test
    fun `an offset timestamp is read`() {
        assertEquals("١٠ ديسمبر ٢٠٢٦", GiftsFormat.dateAr("2026-12-11T00:49:45+03:00", cairo))
    }

    @Test
    fun `a timestamp the client cannot read costs the date and nothing else`() {
        assertNull(GiftsFormat.parseIso("yesterday"))
        assertNull(GiftsFormat.parseIso(""))
        assertNull(GiftsFormat.parseIso(null))
        assertNull(GiftsFormat.dateAr("2026-13-45T99:99:99Z", cairo))
    }

    @Test
    fun `the message wins over the gift's description, and blank is not a message`() {
        val offer = GiftOffer("gift_lantern", "فانوس رمضان", "🏮", "فانوس يضيء المحادثة.", "classic")
        assertEquals("رمضان كريم", GiftsFormat.lineFor(gift(message = "رمضان كريم"), offer))
        assertEquals("فانوس يضيء المحادثة.", GiftsFormat.lineFor(gift(message = "   "), offer))
        assertNull(GiftsFormat.lineFor(gift(message = null), null))
    }

    @Test
    fun `a gift with no name still has one on screen`() {
        assertEquals("هدية", GiftsFormat.giftNameOf(gift().copy(giftNameAr = null)))
        assertEquals("هدية", GiftsFormat.giftNameOf(gift().copy(giftNameAr = "  ")))
        assertEquals("فانوس رمضان", GiftsFormat.giftNameOf(gift()))
    }

    @Test
    fun `a name is shown only when the payload carries one`() {
        assertEquals("سارة", GiftsFormat.counterpartNameAr(gift(fromName = "سارة")))
        assertNull("no name in the payload draws no line", GiftsFormat.counterpartNameAr(gift(fromName = null)))
        assertNull(GiftsFormat.counterpartNameAr(gift(fromName = "   ")))
        assertEquals(
            "a deleted sender is named by the app's label, never by a name the server should not send",
            "حساب محذوف",
            GiftsFormat.counterpartNameAr(gift(fromName = "اسم ما", senderDeleted = true)),
        )
    }
}
