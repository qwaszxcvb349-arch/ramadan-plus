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

    private const val MARKER_CHAR = '@'

    /**
     * §3.1's second trigger: the fullwidth ＠ an Arabic keyboard produces.
     *
     * It looks like an @ and a person means it as one, so a keyboard that emits U+FF20 has to open the
     * same list. Leaving it out made the mention silently not work on those keyboards, which reads as
     * the feature being broken rather than the character being wrong.
     */
    private const val FULLWIDTH_MARKER_CHAR = '\uFF20'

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
            if (character == MARKER_CHAR || character == FULLWIDTH_MARKER_CHAR) {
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
     * Where each mention sits in the body, what to draw there, and whether it names the reader.
     *
     * The body holds the name the sender typed; the mention holds the name the server has for that
     * member today. So the label is the server's name and the span is only the place in the text:
     * a member who renames themselves is drawn with their new name in a message sent before the
     * change, which is the whole point of the message carrying an id rather than a name.
     *
     * A token is matched to a mention by name first, folded so Arabic's two spellings of the same
     * letter agree. When nothing matches - a rename, or a body written by another client - the
     * tokens and the mentions are paired in order, and only when there are exactly as many of each:
     * otherwise a stray `@word` in a message would be marked as somebody it never named.
     */
    fun spans(body: String, mentions: List<BubbleMention>): List<MentionSpan> {
        if (body.isEmpty() || mentions.isEmpty()) return emptyList()
        val tokens = tokens(body)
        if (tokens.isEmpty()) return emptyList()
        val used = BooleanArray(tokens.size)
        val byOrder = tokens.size == mentions.size
        val spans = mutableListOf<MentionSpan>()
        for ((position, mention) in mentions.withIndex()) {
            var index = tokens.indices.indexOfFirst { candidate ->
                !used[candidate] && fold(tokenName(body, tokens[candidate])) == fold(mention.name)
            }
            if (index < 0 && byOrder && !used[position]) index = position
            if (index < 0) continue
            used[index] = true
            val range = tokens[index]
            spans += MentionSpan(
                start = range.first,
                end = range.last + 1,
                isMe = mention.isMe,
                label = MARKER + mention.name,
            )
        }
        return spans.sortedBy { it.start }
    }

    /** Every `@word` in the body, as the range of the @ through the last letter of the word. */
    private fun tokens(body: String): List<IntRange> {
        val found = mutableListOf<IntRange>()
        var index = 0
        while (index < body.length) {
            val atWordStart = body[index] == MARKER_CHAR && (index == 0 || body[index - 1].isWhitespace())
            if (!atWordStart) {
                index++
                continue
            }
            var end = index + 1
            while (end < body.length && !body[end].isWhitespace()) end++
            found += index until end
            index = end
        }
        return found
    }

    /** The name written after the @ of one token. */
    private fun tokenName(body: String, range: IntRange): String =
        body.substring(range.first + 1, range.last + 1)
}

/**
 * One marked mention inside a body: [start] is the @, [end] is one past the last letter of the
 * name as it was typed, and [label] is what to draw there - the member's name today.
 */
data class MentionSpan(val start: Int, val end: Int, val isMe: Boolean, val label: String)
