package com.ramadanplus.ui.contacts.directory

import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.chat.media.MediaLanguage

/**
 * One row of the contacts list, built from the server's own view of a person.
 *
 * Every field here is something the server sent. There is no default name, no invented "about"
 * sentence and no guessed phone number: a field the payload did not carry stays empty and the row
 * draws nothing in its place, which is the rule the rest of the WhatsApp surface already follows.
 */
data class DirectoryPerson(
    val id: String,
    /** `display_name`, trimmed. Empty when the account has none. */
    val name: String,
    /** `username` without the "@", or null when the account has none. */
    val username: String?,
    val avatarUrl: String?,
    /**
     * `bio`, trimmed, or null when the account has none.
     *
     * The reference draws WhatsApp's "Hey there! I am using WhatsApp" under a name that has no
     * about. That sentence is WhatsApp's, not this server's, so nothing here writes one.
     */
    val about: String?,
    /**
     * Whether this person is on the app, or null when the payload did not say.
     *
     * `GET /friends` only returns accounts, and every row of it carries `friends_since`, so a row
     * from that list is on the app by construction. The badge is read from the payload rather than
     * assumed: null means the server did not say, and the row draws no badge at all.
     */
    val onApp: Boolean?,
)

/** A letter of the alphabet and the people under it, in the order the list draws them. */
data class DirectorySection(val letter: String, val people: List<DirectoryPerson>)

/**
 * The alphabetical list: who is in it, how the search narrows it, and which letter each row sits
 * under.
 *
 * Kept out of the composable so it can be read without a device. The rules are the ones an Arabic
 * address book needs and a plain `sortedBy { it.name }` gets wrong: hamza forms share the alef's
 * section, tashkeel does not split a name from its own letter, and a name that starts with
 * something that is not a letter goes under "＃" at the end rather than first.
 */
object DirectoryPeople {

    /** The section for rows whose first character is neither Arabic nor Latin. */
    const val OTHER = "#"

    private const val ARABIC_ALPHABET = "ابتثجحخدذرزسشصضطظعغفقكلمنهوي"

    /** `PublicUser` as a row. Nothing is added to what the server sent. */
    fun of(user: PublicUser): DirectoryPerson {
        val name = user.displayName.trim()
        val handle = user.username?.trim()?.removePrefix("@").orEmpty()
        return DirectoryPerson(
            id = user.id,
            name = name,
            username = handle.ifEmpty { null },
            avatarUrl = user.avatarUrl?.takeIf { it.isNotBlank() },
            about = user.bio?.trim()?.takeIf { it.isNotEmpty() },
            // A friend is on the app; anything else is a fact this payload did not carry.
            onApp = if (user.isFriend) true else null,
        )
    }

    /** The name a row prints: the display name, else the handle, else the caller's own fallback. */
    fun label(person: DirectoryPerson, fallback: String): String = when {
        person.name.isNotEmpty() -> person.name
        person.username != null -> "@" + person.username
        else -> fallback
    }

    /**
     * The people whose name or username matches [query], in the order they were given.
     *
     * The search covers the name and the username because those are the two identifiers the server
     * has: there is no phone number on any endpoint, so the field does not promise to find one.
     */
    fun search(people: List<DirectoryPerson>, query: String): List<DirectoryPerson> {
        val needle = normalize(query)
        if (needle.isEmpty()) return people
        return people.filter { person ->
            normalize(person.name).contains(needle) ||
                normalize(person.username.orEmpty()).contains(needle)
        }
    }

    /**
     * The list as letter sections, alphabetised for [language].
     *
     * Arabic letters come first in the Arabic interface and Latin ones first in the English one,
     * because the interface language is also the language the list is read in. "＃" is last either
     * way: it holds the rows whose name starts with a digit or a symbol, and those belong after the
     * alphabet rather than in front of it.
     */
    fun sections(people: List<DirectoryPerson>, language: MediaLanguage): List<DirectorySection> {
        val grouped = people.groupBy { letter(it.name) }
        return grouped.keys
            .sortedWith(compareBy({ rank(it, language) }, { it }))
            .map { letter ->
                DirectorySection(
                    letter = letter,
                    people = grouped.getValue(letter).sortedWith(
                        compareBy({ normalize(it.name) }, { normalize(it.username.orEmpty()) }),
                    ),
                )
            }
    }

    /** The section letter for a name: its first letter after folding, or [OTHER]. */
    fun letter(name: String): String {
        val folded = normalize(name)
        if (folded.isEmpty()) return OTHER
        val first = folded[0]
        return when {
            first in 'a'..'z' -> first.uppercaseChar().toString()
            first in ARABIC_ALPHABET -> first.toString()
            else -> OTHER
        }
    }

    /**
     * A name folded to the letters that decide its place: no tashkeel, no tatweel, no bare hamza,
     * hamza forms on the alef, alef maqsura on the ya, ta marbuta on the ha, and Latin lower case.
     */
    fun normalize(text: String): String {
        val builder = StringBuilder()
        for (raw in text) {
            if (raw in '\u064B'..'\u0652') continue // fatha, damma, kasra, shadda, sukun, tanwin
            if (raw == '\u0670' || raw == '\u0640') continue // superscript alef, tatweel
            if (raw == '\u0621') continue // a bare hamza is not a letter to file a name under
            builder.append(fold(raw).lowercaseChar())
        }
        return builder.toString().trim()
    }

    private fun fold(character: Char): Char = when (character) {
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ى' -> 'ي'
        'ة' -> 'ه'
        'ؤ' -> 'و'
        'ئ' -> 'ي'
        else -> character
    }

    private fun rank(letter: String, language: MediaLanguage): Int {
        if (letter == OTHER) return Int.MAX_VALUE
        val arabic = ARABIC_ALPHABET.indexOf(letter)
        val latin = letter.firstOrNull()?.let { if (it in 'A'..'Z') it - 'A' else -1 } ?: -1
        return when (language) {
            MediaLanguage.Arabic -> when {
                arabic >= 0 -> arabic
                latin >= 0 -> ARABIC_ALPHABET.length + latin
                else -> Int.MAX_VALUE
            }

            MediaLanguage.English -> when {
                latin >= 0 -> latin
                arabic >= 0 -> 26 + arabic
                else -> Int.MAX_VALUE
            }
        }
    }
}
