package com.ramadanplus.ui.gifts

import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.model.GiftOffer
import com.ramadanplus.data.model.UserGift
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * How a gift is written down on the gifts screen.
 *
 * Everything here is a pure function of the server's data and a time zone, so the wording is
 * decided in one place and can be asserted without a device. Two rules come from the product:
 *
 * - numbers are Arabic-Indic, like the rest of the app ([ArabicText.digits]);
 * - a gift is never described with a price, a cost, a balance or a currency. Gifts in this app are
 *   symbolic and cost nothing (`GiftsApi` says so, and so does the navigation contract), so there
 *   is nothing of that kind to write. `GiftsNoMoneyTest` fails if a string ever grows one.
 *
 * java.time is not used: minSdk is 24 with core library desugaring off, so `SimpleDateFormat` and
 * `GregorianCalendar` are what every supported device has.
 */
object GiftsFormat {

    private val MONTHS_AR = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )

    private val ISO_PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
    )

    /** A count of gifts in words, the way Arabic counts them. */
    fun giftCount(count: Int): String = when {
        count <= 0 -> "لا هدايا"
        count == 1 -> "هدية واحدة"
        count == 2 -> "هديتان"
        count in 3..10 -> ArabicText.digits(count) + " هدايا"
        else -> ArabicText.digits(count) + " هدية"
    }

    /** The gift's own name, with a neutral fallback if the server sent none. */
    fun giftNameOf(gift: UserGift): String {
        val name = gift.giftNameAr?.trim().orEmpty()
        return name.ifEmpty { "هدية" }
    }

    /**
     * The person a gift is with, when the payload carries a name.
     *
     * The server embeds the sender and the recipient as full user objects, but the client model
     * keeps only their ids, so today this is almost always null and the row shows the gift without
     * naming anyone rather than inventing a name. When `data/model/Models.kt` starts keeping
     * `from`/`to` display names - a change for the stream that owns `data/` - this picks them up
     * with no change here.
     */
    fun counterpartNameAr(knownName: String?): String? {
        val name = knownName?.trim().orEmpty()
        return name.ifEmpty { null }
    }

    /** The line under the gift's name: what was written with it, else what the gift itself is. */
    fun lineFor(gift: UserGift, offer: GiftOffer?): String? {
        val message = gift.message?.trim().orEmpty()
        if (message.isNotEmpty()) return message
        val description = offer?.descriptionAr?.trim().orEmpty()
        return description.ifEmpty { null }
    }

    /**
     * The instant a server timestamp names, in milliseconds. Null when the timestamp is missing or
     * is not the shape the contract promises, so a bad value costs the date line, not the row.
     */
    fun parseIso(iso: String?): Long? {
        val text = iso?.trim().orEmpty()
        if (text.isEmpty()) return null
        for (pattern in ISO_PATTERNS) {
            val format = SimpleDateFormat(pattern, Locale.US)
            format.isLenient = false
            format.timeZone = TimeZone.getTimeZone("UTC")
            try {
                return format.parse(text)?.time
            } catch (_: ParseException) {
                // try the next shape
            }
        }
        return null
    }

    /**
     * The day the gift was sent, in the device's zone and in Arabic-Indic digits, e.g.
     * "١٠ ديسمبر ٢٠٢٦". Null when the timestamp could not be read.
     */
    fun dateAr(iso: String?, zone: TimeZone = TimeZone.getDefault()): String? {
        val millis = parseIso(iso) ?: return null
        val calendar = GregorianCalendar(zone, Locale.US)
        calendar.timeInMillis = millis
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val month = MONTHS_AR[calendar.get(Calendar.MONTH)]
        val year = calendar.get(Calendar.YEAR)
        return ArabicText.digits(day) + " " + month + " " + ArabicText.digits(year)
    }
}
