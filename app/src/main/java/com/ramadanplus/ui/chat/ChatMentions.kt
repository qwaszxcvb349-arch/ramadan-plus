package com.ramadanplus.ui.chat

import com.ramadanplus.data.model.ChatMember
import com.ramadanplus.data.model.MessageMention

/**
 * The @ list in a group, and the marking of a mention inside a bubble, as pure functions.
 *
 * Two things are kept apart here on purpose, because they are two different facts:
 *
 * - the *reference* is the member's id, which is what the message carries and what survives that
 *   member changing their name a minute later;
 * - the *name* is the text that was written into the body when the sender picked them, which is
 *   the only thing the bubble can mark, because a body is text.
 *
 * Nothing here parses names out of the text to work out who was meant. A name is only ever used to
 * find the span to mark, for a mention the message already carries by id.
 */
object ChatMentions {

    /** The character every chat app uses to start a mention. */
    const val MARKER = "@"

    /**
     * What is being typed after an @, or null when no mention is open.
     *
     * The token is open while it runs to the end of the text with no space in it, and the @ has to
     * start a word: an address-like `a@b` in the middle of a word is text, not a mention.
     */
    fun query(draft: String): String? {
        val at = openMarker(draft) ?: return null
        return draft.substring(at + 1)
    }

    /** The index of the @ that starts the mention being typed, or null. */
    private fun openMarker(draft: String): Int? {
        var index = draft.length - 1
        while (index >= 0) {
            val character = draft[index]
            // A space ends the token: once a name is picked the list closes, and it does not
            // reopen on the name it just inserted.
            if (character.isWhitespace()) return null
            if (character == MARKER.code.toChar()) {
                if (index == 0) return index
                return if (draft[index - 1].isWhitespace()) index else null
            }
            index--
        }
        return null
    }

    /**
     * The members whose name contains what is being typed, in the group's own order.
     *
     * An empty query keeps everybody, which is what typing a bare @ has to show.
     */
    fun filter(members: List<ChatMember>, query: String): List<ChatMember> {
        val needle = fold(query.trim())
        if (needle.isEmpty()) return members
        return members.filter { fold(it.name).contains(needle) }
    }

    /**
     * Folds the letters Arabic writes two ways for the same sound, and drops the vowel marks.
     *
     * Without this, typing "احمد" would not find "أحمد", and a name written with a shadda would
     * only match if the shadda was typed too.
     */
    fun fold(text: String): String = buildString(text.length) {
        for (character in text) {
            when (character) {
                '\u0623', '\u0625', '\u0622', '\u0671' -> append('\u0627') // أ إ آ ٱ -> ا
                '\u0649' -> append('\u064A') // ى -> ي
                '\u0629' -> append('\u0647') // ة -> ه
                '\u0624' -> append('\u0648') // ؤ -> و
                '\u0626' -> append('\u064A') // ئ -> ي
                in '\u064B'..'\u0652', '\u0670', '\u0640' -> Unit // marks, and the tatweel
                else -> append(character.lowercaseChar())
            }
        }
    }

    /** What the composer holds once a member is picked: the open token becomes `@name` and a space. */
    fun insert(draft: String, member: ChatMember): String {
        val at = openMarker(draft) ?: return draft
        return draft.substring(0, at) + MARKER + member.name + " "
    }

    /** The mention a picked member leaves on the message. */
    fun mentionOf(member: ChatMember): MessageMention = MessageMention(member.userId, member.name)

    /**
     * The mentions still named in the text.
     *
     * A member whose `@name` was deleted from the composer is not mentioned any more, and sending
     * the id anyway would notify somebody who is not in the message.
     */
    fun stillInBody(body: String, mentions: List<MessageMention>): List<MessageMention> =
        mentions
            .filter { it.name.isNotEmpty() && body.contains(MARKER + it.name) }
            .distinctBy { it.userId }

    /**
     * Where each mention sits in the body, and whether it names the reader.
     *
     * Longest name first, so a short name cannot claim part of a longer one. Two members with the
     * same name both point at the same word, so every occurrence of it is marked and the marking
     * says "you" when either of them is the reader.
     */
    fun spans(body: String, mentions: List<BubbleMention>): List<MentionSpan> {
        if (body.isEmpty() || mentions.isEmpty()) return emptyList()
        val taken = BooleanArray(body.length)
        val spans = mutableListOf<MentionSpan>()
        val byName = mentions.filter { it.name.isNotEmpty() }.groupBy { it.name }
        for ((name, sameName) in byName.entries.sortedByDescending { it.key.length }) {
            val namesMe = sameName.any { it.isMe }
            val token = MARKER + name
            var from = body.indexOf(token)
            while (from >= 0) {
                val end = from + token.length
                if ((from until end).none { taken[it] }) {
                    for (index in from until end) taken[index] = true
                    spans += MentionSpan(from, end, namesMe)
                }
                from = body.indexOf(token, from + 1)
            }
        }
        return spans.sortedBy { it.start }
    }
}

/** One marked mention inside a body: [start] is the @, [end] is one past the last letter. */
data class MentionSpan(val start: Int, val end: Int, val isMe: Boolean)
