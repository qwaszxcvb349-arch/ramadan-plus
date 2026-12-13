package com.ramadanplus.ui.onboarding

/**
 * The countries the phone step offers, and how a number is written for each of them.
 *
 * The list is not every country on earth: it is the Arabic-speaking ones plus the handful whose
 * dialling codes people actually type into this app, and the search field covers the rest by name
 * once a country is added here. Adding a row is the whole change - formatting and validation read
 * the row, so there is no second list to keep in step.
 *
 * [nationalDigits] is the length the local number has without the country code, because that is
 * what the field shows and what the person types. The server is sent E.164 and nothing else.
 */
data class PhoneCountry(
    val iso: String,
    val nameAr: String,
    val nameEn: String,
    val dialCode: String,
    val nationalDigits: Int,
    /** Where the spaces go in the national number, as digit counts: 3-4 means 3 then 4. */
    val groups: List<Int>,
)

object PhoneCountries {

    val all: List<PhoneCountry> = listOf(
        PhoneCountry("EG", "مصر", "Egypt", "20", 10, listOf(3, 3, 4)),
        PhoneCountry("SA", "السعودية", "Saudi Arabia", "966", 9, listOf(2, 3, 4)),
        PhoneCountry("AE", "الإمارات", "United Arab Emirates", "971", 9, listOf(2, 3, 4)),
        PhoneCountry("KW", "الكويت", "Kuwait", "965", 8, listOf(4, 4)),
        PhoneCountry("QA", "قطر", "Qatar", "974", 8, listOf(4, 4)),
        PhoneCountry("BH", "البحرين", "Bahrain", "973", 8, listOf(4, 4)),
        PhoneCountry("OM", "عمان", "Oman", "968", 8, listOf(4, 4)),
        PhoneCountry("JO", "الأردن", "Jordan", "962", 9, listOf(2, 3, 4)),
        PhoneCountry("LB", "لبنان", "Lebanon", "961", 8, listOf(2, 3, 3)),
        PhoneCountry("PS", "فلسطين", "Palestine", "970", 9, listOf(2, 3, 4)),
        PhoneCountry("IQ", "العراق", "Iraq", "964", 10, listOf(3, 3, 4)),
        PhoneCountry("SY", "سوريا", "Syria", "963", 9, listOf(3, 3, 3)),
        PhoneCountry("YE", "اليمن", "Yemen", "967", 9, listOf(3, 3, 3)),
        PhoneCountry("SD", "السودان", "Sudan", "249", 9, listOf(2, 3, 4)),
        PhoneCountry("LY", "ليبيا", "Libya", "218", 9, listOf(2, 3, 4)),
        PhoneCountry("TN", "تونس", "Tunisia", "216", 8, listOf(2, 3, 3)),
        PhoneCountry("DZ", "الجزائر", "Algeria", "213", 9, listOf(2, 3, 4)),
        PhoneCountry("MA", "المغرب", "Morocco", "212", 9, listOf(2, 3, 4)),
        PhoneCountry("MR", "موريتانيا", "Mauritania", "222", 8, listOf(4, 4)),
        PhoneCountry("SO", "الصومال", "Somalia", "252", 8, listOf(3, 3, 2)),
        PhoneCountry("TR", "تركيا", "Türkiye", "90", 10, listOf(3, 3, 4)),
        PhoneCountry("GB", "بريطانيا", "United Kingdom", "44", 10, listOf(4, 6)),
        PhoneCountry("US", "أمريكا", "United States", "1", 10, listOf(3, 3, 4)),
        PhoneCountry("DE", "ألمانيا", "Germany", "49", 10, listOf(3, 3, 4)),
        PhoneCountry("FR", "فرنسا", "France", "33", 9, listOf(1, 2, 2, 2, 2)),
    )

    /** The country the app opens on when the phone's own region is not one of ours. */
    val fallback: PhoneCountry = all.first { it.iso == "EG" }

    fun byIso(iso: String): PhoneCountry? = all.firstOrNull { it.iso.equals(iso, ignoreCase = true) }

    /** Search by Arabic name, English name or dialling code. Digits match the code with or without +. */
    fun search(query: String): List<PhoneCountry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        val digits = q.removePrefix("+")
        return all.filter { country ->
            country.nameAr.contains(q) ||
                country.nameEn.lowercase().contains(q) ||
                country.iso.lowercase() == q ||
                country.dialCode.startsWith(digits) && digits.all { it.isDigit() }
        }
    }
}

/** How a national number is shown in the field, and what gets sent to the server. */
object PhoneFormat {

    /** Digits only, capped at the country's length. Pasting "+20 104 168 8525" leaves 1041688525. */
    fun nationalDigits(country: PhoneCountry, input: String): String {
        val digits = input.filter { it.isDigit() }
        val withoutCode =
            if (digits.length > country.nationalDigits && digits.startsWith(country.dialCode)) {
                digits.removePrefix(country.dialCode)
            } else {
                digits
            }
        return withoutCode.take(country.nationalDigits)
    }

    /** The field's own text: the national digits grouped the way this country writes them. */
    fun display(country: PhoneCountry, input: String): String {
        val digits = nationalDigits(country, input)
        val out = StringBuilder()
        var index = 0
        for (group in country.groups) {
            if (index >= digits.length) break
            val end = minOf(index + group, digits.length)
            if (out.isNotEmpty()) out.append(' ')
            out.append(digits, index, end)
            index = end
        }
        if (index < digits.length) {
            if (out.isNotEmpty()) out.append(' ')
            out.append(digits, index, digits.length)
        }
        return out.toString()
    }

    /** True when the number is the full length for its country. Nothing else is decided here. */
    fun isComplete(country: PhoneCountry, input: String): Boolean =
        nationalDigits(country, input).length == country.nationalDigits

    /** E.164, which is the only shape the server is given. */
    fun e164(country: PhoneCountry, input: String): String =
        "+" + country.dialCode + nationalDigits(country, input)

    /** The chip above the code screen: "+20 104 168 8525". */
    fun pretty(country: PhoneCountry, input: String): String =
        "+" + country.dialCode + " " + display(country, input)
}
