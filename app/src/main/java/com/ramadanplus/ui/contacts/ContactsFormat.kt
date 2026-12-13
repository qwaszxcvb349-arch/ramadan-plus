package com.ramadanplus.ui.contacts

import com.ramadanplus.core.design.isolated
import com.ramadanplus.data.model.PublicUser
import com.ramadanplus.ui.chat.media.MediaLanguage

/**
 * The small pieces of text the contact screens build, kept out of the composables so they can be
 * read (and argued with) without a device.
 */
object ContactsFormat {

    /** The longest a phone field is allowed to grow, in characters, once the spaces are counted. */
    const val PHONE_MAX = 20

    /**
     * What a phone field keeps: Latin digits, the leading "+", spaces and dashes.
     *
     * §34b: phone numbers stay in Latin digits in both languages, because Arabic-Indic digits flip
     * their own groups. So Arabic-Indic digits typed into the field are mapped to their Latin
     * counterparts instead of being rejected, and anything that is not part of a number is dropped.
     */
    fun normalizePhone(input: String): String {
        val builder = StringBuilder()
        for (character in input) {
            when {
                character in '0'..'9' -> builder.append(character)
                character in '\u0660'..'\u0669' -> builder.append('0' + (character - '\u0660'))
                // A "+" is only a dialling prefix, so it is kept only where it can mean that.
                character == '+' && builder.isEmpty() -> builder.append(character)
                character == ' ' || character == '-' -> builder.append(character)
            }
            if (builder.length >= PHONE_MAX) break
        }
        // Not trimmed: a space the person is typing between groups must survive the keystroke.
        return builder.toString()
    }

    /** The name a page prints for a person, falling back to the handle they are known by. */
    fun displayName(peer: PublicUser?): String {
        val name = peer?.displayName?.trim().orEmpty()
        if (name.isNotEmpty()) return name
        val username = peer?.username?.trim().orEmpty()
        return if (username.isNotEmpty()) "@$username" else ""
    }

    /**
     * §32 P2's line under the name: the number, or the account's handle, or the empty state.
     *
     * The number is drawn in Latin digits inside an LTR isolate, because inside an Arabic paragraph
     * the bidi algorithm is free to reorder a run like "+20 100 123 4567" into something that reads
     * as a different number.
     */
    fun numberLine(phone: String?, username: String?, language: MediaLanguage): String {
        val number = phone?.let { ContactsCopy.latinPhone(it) }.orEmpty()
        if (number.isNotEmpty()) return isolated(number)
        val handle = username?.trim().orEmpty()
        if (handle.isNotEmpty()) return "@$handle"
        return ContactsCopy.numberMissing(language)
    }

    /** The handle with its "@", for the copy action, or null when the account has none. */
    fun handle(username: String?): String? {
        val trimmed = username?.trim().orEmpty()
        return if (trimmed.isEmpty()) null else "@$trimmed"
    }
}
