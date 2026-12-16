package com.ramadanplus.ui.chat

import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.DataError
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import com.ramadanplus.ui.extrasb.CardCatalogueSystem
import com.ramadanplus.ui.worship.arabicDigits
import com.ramadanplus.data.model.Message
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Every Arabic word and every number the chat screens print, in one place.
 *
 * The copy is here rather than inside the composables so a plain JVM test can read it: what the
 * screen says when sending fails, or when a conversation is empty, is a claim about the state of
 * the world, and a claim is worth testing.
 *
 * Times are shown in the phone's own zone, in Arabic-Indic digits and a 12-hour clock with ص/م.
 * The timestamp is only ever decoration: ordering comes from `seq`, never from this string.
 */
object ChatFormat {

    const val LIST_TITLE = "المحادثات"
    const val LIST_SUBTITLE = "رسائل مع أصدقائك ومجموعاتك"

    const val EMPTY_LIST_TITLE = "لا محادثات بعد"
    const val EMPTY_LIST_BODY = "المحادثات تبدأ من صفحة صديق أو من مجموعة أنت عضو فيها."

    const val EMPTY_THREAD_TITLE = "لا رسائل هنا بعد"
    const val EMPTY_THREAD_BODY = "اكتب أول رسالة في الأسفل."

    const val UNKNOWN_TITLE = "محادثة"
    const val NO_MESSAGES_YET = "لا رسائل بعد"
    const val DELETED_MESSAGE = "حُذفت هذه الرسالة"

    /**
     * What a message or a gift from an account that no longer exists says instead of a name.
     *
     * The app owns this string on purpose. The server sends `sender.deleted: true` and no name,
     * because any name it sent would be a name it made up; the label describes a state of the
     * screen, not a fact about the world, so it lives here where it can be changed or translated
     * without a server deploy. If a name ever arrives with `deleted: true` it is ignored.
     */
    const val DELETED_ACCOUNT = "حساب محذوف"
    const val GIFT_MESSAGE = "🎁 هدية"
    const val CARD_MESSAGE = "💌 بطاقة معايدة"
    const val QURAN_POSITION_MESSAGE = "📖 موضع في المصحف"

    const val DRAFT_HINT = "اكتب رسالة"

    /** The @ list: its heading, and what it says when no member's name matches. */
    const val MENTION_TITLE = "الإشارة إلى عضو"

    /** §3.1's chip: there is a message in this thread that names the reader. */
    const val MENTION_JUMP = "إشارة لك"
    const val MENTION_EMPTY = "لا يوجد عضو بهذا الاسم"
    const val SEND = "إرسال"
    const val SENDING = "جارٍ الإرسال"
    const val NOT_SENT = "لم تُرسل"
    const val RETRY = "إعادة المحاولة"
    const val LOAD_OLDER = "تحميل رسائل أقدم"
    const val YOU = "أنت"

    /** The server's only validation on a send is the body itself. */
    const val EMPTY_BODY_REJECTED = "لا يمكن إرسال رسالة فارغة"

    const val UNREAD_MANY = "٩+"

    /** The small word beside a group row, so a group named after a person is not read as one. */
    const val GROUP_LABEL = "مجموعة"

    // --- media -------------------------------------------------------------------------------

    const val IMAGE_MESSAGE = "📷 صورة"
    const val VOICE_MESSAGE = "🎤 رسالة صوتية"
    const val STICKER_MESSAGE = "ملصق"

    const val ATTACH = "إرفاق"
    const val ATTACH_IMAGE = "صورة"
    const val ATTACH_VOICE = "تسجيل صوتي"
    const val ATTACH_STICKER = "ملصقات"
    const val RECORD_START = "تسجيل"

    /** Why the composer is closed, in the group's own words. */
    const val COMPOSER_LOCKED = "المشرفين بس اللي بيبعتوا في المجموعة دي. تقدر تقرا عادي."
    const val RECORD_STOP = "إيقاف"
    const val RECORDING = "جارٍ التسجيل"
    const val VOICE_PLAY = "تشغيل"
    const val VOICE_STOP = "إيقاف"
    const val IMAGE_LOADING = "جارٍ تحميل الصورة"
    const val IMAGE_FAILED = "تعذّر تحميل الصورة"

    /** Why a file could not be sent. The reason is the server's or the local check's, in Arabic. */
    const val MEDIA_REJECTED = "هذا الملف غير مناسب: النوع أو الحجم غير مسموح"
    const val MEDIA_NOT_AVAILABLE = "لا يمكن إرسال ملفات في هذه النسخة"

    // --- read state, typing, search ----------------------------------------------------------

    const val READ = "تمت القراءة"
    const val TYPING = "جارٍ الكتابة..."
    const val SEARCH = "بحث"
    const val SEARCH_HINT = "ابحث في المحادثة"
    const val SEARCH_CLOSE = "إغلاق البحث"
    const val SEARCH_EMPTY = "لا نتائج في هذه المحادثة"

    /**
     * The line under a search that found nothing, and under one that was too short to run.
     *
     * The title alone tells a person what they already know ("no results"). The second line is the
     * one that stops them thinking the app is broken, so the two live together here and are drawn
     * as the app's own card rather than as a bare line of text.
     */
    /** The search box on the conversation list, which searches every conversation at once. */
    const val SEARCH_ALL_HINT = "ابحث في كل المحادثات"
    const val SEARCH_ALL_EMPTY = "مفيش نتائج في محادثاتك"
    const val SEARCH_ALL_EMPTY_HINT = "جرّب كلمة تانية، أو كلمة أقصر."

    const val SEARCH_EMPTY_HINT = "جرّب كلمة أقصر، أو ابحث في محادثة تانية من تاب المحادثات."
    const val SEARCH_TOO_SHORT_HINT = "البحث بيبدأ من حرفين، عشان ميجيبلكش كل رسالة في المحادثة."
    const val SEARCH_TOO_SHORT = "اكتب حرفين على الأقل"

    /** The badge text: Arabic-Indic digits, ٩+ above nine, and nothing at all for zero. */
    fun unreadLabel(count: Int): String? = when {
        count <= 0 -> null
        count > 9 -> UNREAD_MANY
        else -> ArabicText.digits(count)
    }

    /** The row's title: the group's name, or the other person's. */
    /**
     * The row's kind label: the Arabic word for group when [isGroup], and null for a direct chat.
     *
     * A group named after one of its members («أحمد») looks exactly like a conversation with Ahmed
     * in a list, and the row has no picture to tell them apart yet.
     */
    fun rowKindLabel(isGroup: Boolean): String? = if (isGroup) GROUP_LABEL else null

    fun title(conversation: Conversation): String {
        val named = if (conversation.isGroup) conversation.groupName else conversation.peer?.displayName
        return named?.takeIf { it.isNotBlank() } ?: UNKNOWN_TITLE
    }

    /**
     * One or two initials from a display name, for the chat list's circular avatar.
     *
     * The first letter of the first two words, or the first letter of a single word, or "؟" so the
     * circle is never blank. This is a stand-in for a picture, not a picture: the conversation
     * payload already carries the peer's `avatar_url`, and drawing it needs an image loader the app
     * does not have yet. Initials are what can be drawn today without inventing a dependency, and
     * they beat an empty space where a person's face should be.
     */
    fun initials(displayName: String): String {
        // One letter, as the approved frame draws it. Two initials in a 32.dp disc sat on top of
        // each other and read as a smudge - "صديق تجريبي" came out as «صت» and neither letter was
        // legible at row size.
        val letter = displayName
            .split(Regex("\\s+"))
            .firstOrNull { it.isNotEmpty() }
            ?.first()
            ?.toString()
        return letter ?: "؟"
    }

    /**
     * The one line under the title, which must never be a body the server refused to give us.
     *
     * A picture, a voice note and a sticker have no text of their own, so the list names them
     * instead of drawing an empty row. A caption a sender attached to a picture stays visible.
     */
    fun preview(message: Message?): String {
        if (message == null) return NO_MESSAGES_YET
        if (message.deletedAt != null) return DELETED_MESSAGE
        // A system line has no body, so the row would read as a group with nothing in it. It gets
        // the same sentence the thread draws, shortened: a list row has one line to say it in.
        if (message.type == "system") {
            return systemLine(message.system)?.let { shorten(it) } ?: NO_MESSAGES_YET
        }
        val flat = message.body?.trim().orEmpty().replace('\n', ' ')
        return when (message.type) {
            "gift" -> GIFT_MESSAGE
            "card" -> if (flat.isEmpty()) CARD_MESSAGE else CARD_MESSAGE + " " + flat
            "quran_position" -> if (flat.isEmpty()) QURAN_POSITION_MESSAGE else QURAN_POSITION_MESSAGE + " " + flat
            "image" -> if (flat.isEmpty()) IMAGE_MESSAGE else IMAGE_MESSAGE + " " + flat
            "voice" -> VOICE_MESSAGE
            "sticker" -> STICKER_MESSAGE
            else -> if (flat.isEmpty()) NO_MESSAGES_YET else flat
        }
    }

    /** What a bubble says when it carries media: its caption, or the name of what it is. */
    fun mediaLabel(kind: String, body: String?): String {
        val caption = body?.trim().orEmpty()
        if (caption.isNotEmpty()) return caption
        return when (kind) {
            "image" -> IMAGE_MESSAGE
            "voice" -> VOICE_MESSAGE
            "sticker" -> STICKER_MESSAGE
            "gift" -> GIFT_MESSAGE
            "card" -> CARD_MESSAGE
            "quran_position" -> QURAN_POSITION_MESSAGE
            else -> ""
        }
    }

    /**
     * The words a bubble draws, from the message's own type and body.
     *
     * One place, so a type added by a feature stream gets its label here rather than in the screen:
     * a card and a shared reading position both arrive as a message with little or no text, and an
     * empty bubble would look like a bug to the person receiving it. A body the sender wrote is
     * kept and the label sits in front of it, never replacing it.
     */
    /**
     * The line a `system` message draws, or null when this build does not know its kind.
     *
     * A name is wrapped in a directional isolate: it can be Latin while the sentence around it is
     * Arabic, and without the isolate the sentence flips around it.
     */
    /**
     * How long a disappearing message has left, or null when it stays or its instant has passed.
     *
     * It reads the message's own `expires_at` and never the group's current timer: a message sent
     * under a 24-hour timer keeps its own instant even after the group moves to 90 days. Rounding is
     * downward and by whole units, so "بعد ١ يوم" is never shown for twenty-three hours.
     */
    fun expiryLabel(expiresAt: String?, nowMillis: Long, zone: TimeZone): String? {
        val left = ChatFormat.secondsLeft(expiresAt, nowMillis) ?: return null
        if (left <= 0) return null
        val text = when {
            left >= 86_400 -> arabicDigits(left / 86_400) + " يوم"
            left >= 3_600 -> arabicDigits(left / 3_600) + " ساعة"
            left >= 60 -> arabicDigits(left / 60) + " دقيقة"
            else -> "أقل من دقيقة"
        }
        return "بتتمسح بعد " + text
    }

    /** Whole seconds between now and an ISO instant, or null when the instant cannot be read. */
    fun secondsLeft(expiresAt: String?, nowMillis: Long): Long? {
        if (expiresAt.isNullOrBlank()) return null
        val at = parseIso(expiresAt) ?: return null
        return (at - nowMillis) / 1000L
    }

    /** One line, cut at a word boundary, so a row never grows to three lines of history. */
    fun shorten(text: String, limit: Int = 80): String {
        val flat = text.replace('\n', ' ').trim()
        if (flat.length <= limit) return flat
        val cut = flat.take(limit).substringBeforeLast(' ')
        return (if (cut.isEmpty()) flat.take(limit) else cut) + "…"
    }

    fun systemLine(system: MessageSystem?): String? {
        val kind = system?.kind.orEmpty()
        if (kind != "member_joined") return null
        val who = system?.userName?.takeIf { it.isNotBlank() } ?: return null
        val by = system?.approvedByName?.takeIf { it.isNotBlank() }
        val name = "\u2066" + who + "\u2069"
        return if (by == null) {
            "$name بقى عضو في المجموعة"
        } else {
            "$name بقى عضو في المجموعة بموافقة " + "\u2066" + by + "\u2069"
        }
    }

    fun bubbleText(kind: String, body: String?): String {
        val text = body?.trim().orEmpty()
        val label = mediaLabel(kind, null)
        return when {
            label.isEmpty() -> text
            text.isEmpty() -> label
            else -> label + "\n" + text
        }
    }

    /**
     * A length as "٠:٠٧", in Arabic-Indic digits.
     *
     * A recording shorter than a second still reads ٠:٠٠ rather than disappearing, and a negative
     * or unreadable length reads ٠:٠٠ instead of a plausible wrong number.
     */
    fun duration(millis: Long): String {
        val total = if (millis > 0) millis / 1000 else 0
        return ArabicText.digits((total / 60).toInt()) + ":" + twoDigits((total % 60).toInt())
    }

    /**
     * Where [query] occurs in [text], case-insensitively, as merged character ranges.
     *
     * The screen marks these; the search itself is the server's. A query that occurs nowhere
     * yields an empty list, which is also what an empty query yields.
     */
    fun highlight(text: String, query: String): List<IntRange> {
        val needle = query.trim()
        if (needle.isEmpty() || text.isEmpty()) return emptyList()
        val ranges = mutableListOf<IntRange>()
        var from = 0
        while (from <= text.length - needle.length) {
            val at = text.indexOf(needle, from, ignoreCase = true)
            if (at < 0) break
            val range = at until at + needle.length
            val last = ranges.lastOrNull()
            if (last != null && range.first <= last.last + 1) {
                ranges[ranges.size - 1] = last.first..range.last
            } else {
                ranges += range
            }
            from = at + needle.length
        }
        return ranges
    }

    /**
     * A window of [text] around the first match, with the ranges moved into it.
     *
     * A hit inside a long message used to draw the whole message, so the person scrolled a wall of
     * text to find the word they had searched for. The window is cut at [radius] characters on each
     * side of the first match and says so with an ellipsis where it cut. A text that already fits
     * comes back unchanged, because a snippet that adds "…" to a short message is noise.
     */
    fun cutAround(
        text: String,
        ranges: List<IntRange>,
        radius: Int = 60,
    ): Pair<String, List<IntRange>> {
        val first = ranges.firstOrNull() ?: return text to ranges
        if (text.length <= radius * 2 + (first.last - first.first)) return text to ranges
        val start = (first.first - radius).coerceAtLeast(0)
        val end = (first.last + radius + 1).coerceAtMost(text.length)
        val cut = text.substring(start, end)
        val withMarks = buildString {
            if (start > 0) append('…')
            append(cut)
            if (end < text.length) append('…')
        }
        val shift = (if (start > 0) 1 else 0) - start
        val moved = ranges
            .filter { it.first >= start && it.last < end }
            .map { (it.first + shift)..(it.last + shift) }
        return withMarks to moved
    }

    /**
     * The server's own snippet, with the match in square brackets, turned back into text and ranges.
     *
     * The brackets are the server telling the client where the match is, so they are read rather
     * than searched for again: a second search here could disagree with the server about a match
     * the server already made.
     */
    fun fromServerSnippet(snippet: String): Pair<String, List<IntRange>> {
        val text = StringBuilder()
        val ranges = mutableListOf<IntRange>()
        var open = -1
        for (character in snippet) {
            when (character) {
                '[' -> open = text.length
                ']' -> {
                    if (open >= 0 && text.length > open) ranges += open..(text.length - 1)
                    open = -1
                }
                else -> text.append(character)
            }
        }
        return text.toString() to ranges
    }

    /** One search result, formatted for the list the search bar draws. */
    fun searchHit(
        message: Message,
        myUserId: String,
        query: String,
        zone: TimeZone = TimeZone.getDefault(),
        snippet: String? = null,
    ): ChatSearchHit {
        val full = mediaLabel(message.type, message.body).ifEmpty { NO_MESSAGES_YET }
        // The server's snippet when it sent one; otherwise the message itself, cut around the match.
        val (text, ranges) = if (snippet != null) {
            fromServerSnippet(snippet)
        } else {
            cutAround(full, highlight(full, query))
        }
        val mine = myUserId.isNotEmpty() && message.senderId == myUserId
        return ChatSearchHit(
            messageId = message.id,
            seq = message.seq,
            senderName = if (mine) YOU else message.senderName,
            mine = mine,
            timeLabel = timeLabel(message.createdAt, zone),
            text = text,
            ranges = ranges,
        )
    }

    fun row(conversation: Conversation, zone: TimeZone = TimeZone.getDefault()): ChatRow = ChatRow(
        conversationId = conversation.id,
        title = title(conversation),
        preview = preview(conversation.lastMessage),
        timeLabel = timeLabel(conversation.lastMessage?.createdAt, zone),
        unreadCount = conversation.unreadCount,
        unreadLabel = unreadLabel(conversation.unreadCount),
        isGroup = conversation.isGroup,
        lastMessageDeleted = conversation.lastMessage?.deletedAt != null,
        // Only a direct conversation has one person to draw. A group's picture lives on the group,
        // not on the conversation payload, so a group row keeps its initials until that is wired.
        avatarUrl = conversation.peer?.avatarUrl,
        // A group's «username» would be the group's handle, and a group row already carries a
        // «مجموعة» pill; the @name belongs to a person, so only a direct row asks for it.
        username = if (conversation.isGroup) null else conversation.peer?.username,
        muted = conversation.muted,
        archived = conversation.archived,
        pinned = conversation.pinned,
    )

    /**
     * The design's own title on a greeting card, from the metadata the extras half sends.
     *
     * `title_ar` is what the sender's picker showed, so a card reads the same on both phones even
     * after a design is renamed. The design id is the fallback: a message from a build that sent only
     * the id still names its card from the catalogue this phone ships. Null when neither is there -
     * the bubble then draws the sender's line alone rather than inventing a title.
     */
    fun cardTitle(metadata: Map<String, JsonValue>): String? {
        val fromMessage = (metadata["title_ar"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
        if (fromMessage != null) return fromMessage
        val design = (metadata["design"] as? JsonValue.Str)?.value
        return CardCatalogue.byId(design)?.titleAr
    }

    /**
     * "٩:٤١ ص". An unreadable timestamp prints nothing rather than a plausible wrong time: a
     * message shown at the wrong hour is worse than a message with no hour on it.
     */
    fun timeLabel(iso: String?, zone: TimeZone = TimeZone.getDefault()): String {
        val millis = parseIso(iso) ?: return ""
        val calendar = Calendar.getInstance(zone).apply { timeInMillis = millis }
        val hour = calendar.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = calendar.get(Calendar.MINUTE)
        val suffix = if (calendar.get(Calendar.AM_PM) == Calendar.AM) "ص" else "م"
        return twoDigits(hour) + ":" + twoDigits(minute) + " " + suffix
    }

    /** The same label for a moment this app is holding as a number, such as a message still sending. */
    fun timeLabelFromMillis(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
        timeLabel(isoFromMillis(millis), zone)

    private fun isoFromMillis(millis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return format.format(java.util.Date(millis))
    }

    /** A whole number of minutes or hours, always two Arabic-Indic digits. */
    private fun twoDigits(value: Int): String =
        ArabicText.digits(value / 10) + ArabicText.digits(value % 10)

    private val PATTERNS = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
    )

    /** The instant an ISO stamp names, or null when it is not a shape this app writes or reads. */
    fun millisOf(iso: String?): Long? = parseIso(iso)

    private fun parseIso(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        for (pattern in PATTERNS) {
            val format = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                if (!pattern.contains("XXX")) timeZone = TimeZone.getTimeZone("UTC")
            }
            try {
                format.parse(iso)?.let { return it.time }
            } catch (_: ParseException) {
                // Try the next shape; the server's format is fixed, but a stored value may be older.
            }
        }
        return null
    }

    /** Why a list or a thread could not be loaded, in Arabic, chosen by the contract's code. */
    fun loadErrorLabel(error: DataError): String {
        // The server's own sentence wins when it wrote one for the reader: "the server is full, come
        // back after two" is true, and "a server error happened" is not the same thing to a person.
        com.ramadanplus.data.net.ServerMessages.arabicFor(error)?.let { return it }
        return when (error) {
            is DataError.Transport -> "لا يوجد اتصال بالإنترنت. تحقّق من الشبكة وحاول مرة أخرى."
            is DataError.NotConfigured -> "الخادم غير متاح الآن. حاول لاحقًا."
            is DataError.Unauthorized, is DataError.TokenExpired -> "لسه مفيش حساب على الموبايل ده. اعمل حساب برقمك وهتفتح المحادثات."
            is DataError.Forbidden -> "لا يمكنك الوصول إلى هذه المحادثة."
            is DataError.NotFound -> "هذه المحادثة لم تعد موجودة."
            is DataError.RateLimited -> "طلبات كثيرة في وقت قصير. انتظر قليلًا ثم حاول."
            is DataError.Conflict -> "تعارض في الطلب. أعد المحاولة."
            is DataError.Malformed -> "وصل رد غير مفهوم من الخادم."
            is DataError.Server -> "حدث خطأ في الخادم. حاول مرة أخرى."
            is DataError.AssistantUnavailable -> "الخدمة غير متاحة الآن. حاول لاحقًا."
            is DataError.Validation -> "الطلب غير صالح. أعد المحاولة."
        }
    }

    /**
     * Why a file was refused, in Arabic.
     *
     * A validation failure on a media send is about the file itself - its type or its size - so it
     * does not reuse the empty-message sentence.
     */
    fun mediaErrorLabel(error: DataError): String = when (error) {
        is DataError.Validation -> MEDIA_REJECTED
        is DataError.Transport -> "لم يُرسل الملف: لا يوجد اتصال. اضغط إعادة المحاولة."
        is DataError.RateLimited -> "لم يُرسل الملف: أرسلت ملفات كثيرة في وقت قصير."
        is DataError.NotFound -> "لم يُرسل الملف: المحادثة لم تعد موجودة."
        is DataError.Forbidden -> "لا يمكنك إرسال ملف في هذه المحادثة."
        else -> "لم يُرسل الملف: " + sendErrorLabel(error).removePrefix("لم تصل الرسالة: ")
    }

    /**
     * Why a message was refused, in Arabic.
     *
     * A validation failure on a send means the body itself was refused, and the only body the
     * contract refuses is an empty one, so the sentence names that rather than blaming the network.
     */
    fun sendErrorLabel(error: DataError): String = when (error) {
        is DataError.Validation -> EMPTY_BODY_REJECTED
        is DataError.Transport -> "لم تصل الرسالة: لا يوجد اتصال. اضغط إعادة المحاولة."
        is DataError.NotConfigured -> "لم تصل الرسالة: الخادم غير متاح الآن."
        is DataError.Unauthorized, is DataError.TokenExpired -> "لم تصل الرسالة: انتهت الجلسة."
        is DataError.Forbidden -> "لا يمكنك إرسال رسالة في هذه المحادثة."
        is DataError.NotFound -> "لم تصل الرسالة: المحادثة لم تعد موجودة."
        is DataError.RateLimited -> "لم تصل الرسالة: أرسلت رسائل كثيرة في وقت قصير."
        is DataError.Conflict -> "لم تصل الرسالة: تعارض في الطلب."
        is DataError.Malformed -> "لم تصل الرسالة: رد غير مفهوم من الخادم."
        is DataError.Server -> "لم تصل الرسالة: خطأ في الخادم."
        is DataError.AssistantUnavailable -> "لم تصل الرسالة: الخدمة غير متاحة الآن."
    }
}
