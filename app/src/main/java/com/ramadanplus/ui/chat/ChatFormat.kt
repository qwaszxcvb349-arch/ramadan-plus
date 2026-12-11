package com.ramadanplus.ui.chat

import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.Conversation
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

    const val DRAFT_HINT = "اكتب رسالة"
    const val SEND = "إرسال"
    const val SENDING = "جارٍ الإرسال"
    const val NOT_SENT = "لم تُرسل"
    const val RETRY = "إعادة المحاولة"
    const val LOAD_OLDER = "تحميل رسائل أقدم"
    const val YOU = "أنت"

    /** The server's only validation on a send is the body itself. */
    const val EMPTY_BODY_REJECTED = "لا يمكن إرسال رسالة فارغة"

    const val UNREAD_MANY = "٩+"

    /** The badge text: Arabic-Indic digits, ٩+ above nine, and nothing at all for zero. */
    fun unreadLabel(count: Int): String? = when {
        count <= 0 -> null
        count > 9 -> UNREAD_MANY
        else -> ArabicText.digits(count)
    }

    /** The row's title: the group's name, or the other person's. */
    fun title(conversation: Conversation): String {
        val named = if (conversation.isGroup) conversation.groupName else conversation.peer?.displayName
        return named?.takeIf { it.isNotBlank() } ?: UNKNOWN_TITLE
    }

    /** The one line under the title, which must never be a body the server refused to give us. */
    fun preview(message: Message?): String {
        if (message == null) return NO_MESSAGES_YET
        if (message.deletedAt != null) return DELETED_MESSAGE
        if (message.type == "gift") return GIFT_MESSAGE
        val body = message.body?.trim().orEmpty()
        return if (body.isEmpty()) NO_MESSAGES_YET else body.replace('\n', ' ')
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
    )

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
    fun loadErrorLabel(error: DataError): String = when (error) {
        is DataError.Transport -> "لا يوجد اتصال بالإنترنت. تحقّق من الشبكة وحاول مرة أخرى."
        is DataError.NotConfigured -> "الخادم غير متاح الآن. حاول لاحقًا."
        is DataError.Unauthorized, is DataError.TokenExpired -> "انتهت الجلسة. سجّل الدخول من جديد."
        is DataError.Forbidden -> "لا يمكنك الوصول إلى هذه المحادثة."
        is DataError.NotFound -> "هذه المحادثة لم تعد موجودة."
        is DataError.RateLimited -> "طلبات كثيرة في وقت قصير. انتظر قليلًا ثم حاول."
        is DataError.Conflict -> "تعارض في الطلب. أعد المحاولة."
        is DataError.Malformed -> "وصل رد غير مفهوم من الخادم."
        is DataError.Server -> "حدث خطأ في الخادم. حاول مرة أخرى."
        is DataError.AssistantUnavailable -> "الخدمة غير متاحة الآن. حاول لاحقًا."
        is DataError.Validation -> "الطلب غير صالح. أعد المحاولة."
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
