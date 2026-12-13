package com.ramadanplus.ui.chat.list

import com.ramadanplus.data.model.Conversation
import com.ramadanplus.data.model.Message
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The chat list's vocabulary: the five filters, the row the list draws, the swipe actions, and the
 * text formats.
 *
 * The one rule that shapes this file: the list may only offer what the server can do. A filter whose
 * data does not exist in the contract, and a swipe action with no endpoint, are still drawn - the
 * user asked for them - but they carry [reasonAr] and the screen says why they are inert instead of
 * pretending they worked.
 */

/**
 * The five filters across the top of the list.
 *
 * [serverBacked] is false where the contract has nowhere to keep the state: conversations carry no
 * favourite or archive flag, so those two filters can only ever be empty until the backend grows one.
 */
enum class ChatFilter(
    val labelAr: String,
    val tag: String,
    val serverBacked: Boolean,
    val reasonAr: String?,
) {
    All("الكل", "chat_filter_all", true, null),
    Unread("غير المقروء", "chat_filter_unread", true, null),
    Groups("المجموعات", "chat_filter_groups", true, null),
    Favorites(
        "المفضلة",
        "chat_filter_favorites",
        false,
        "الخادم مش حافظ مفضلة للمحادثات: المحادثة في العقد مفيهاش علامة مفضلة، فالفلاتر دي هتفضل فاضية لحد ما يتضاف إندبوينت.",
    ),
    Archived(
        "المؤرشفة",
        "chat_filter_archived",
        false,
        "الأرشفة محتاجة علامة على المحادثة في الخادم، ومفيش في العقد أرشفة ولا إندبوينت ليها.",
    ),
    ;

    companion object {
        fun fromStored(name: String?): ChatFilter =
            entries.firstOrNull { it.name == name } ?: All
    }
}

/** How many conversations sit behind each filter. Counted once per load, not per tab tap. */
data class ChatListCounts(
    val all: Int = 0,
    val unread: Int = 0,
    val groups: Int = 0,
    val favorites: Int = 0,
    val archived: Int = 0,
) {
    fun forFilter(filter: ChatFilter): Int = when (filter) {
        ChatFilter.All -> all
        ChatFilter.Unread -> unread
        ChatFilter.Groups -> groups
        ChatFilter.Favorites -> favorites
        ChatFilter.Archived -> archived
    }
}

/**
 * One line of the list, already formatted. The screen draws this and nothing else, so a preview
 * never has to reach back into a [Conversation] and re-derive a name or a time.
 */
data class ChatRow(
    val id: String,
    val title: String,
    val preview: String,
    val timeAr: String,
    val unread: Int,
    val isGroup: Boolean,
    val lastSeq: Long,
    val initials: String,
)

/**
 * What a swipe can do to a row.
 *
 * [endpoint] is the call that already exists, written the way the contract writes it. When it is
 * null the action has nowhere to go yet and [unavailableReasonAr] says so; the controller refuses it
 * and the screen shows the reason, so no swipe ever looks like it saved something it did not.
 */
enum class ChatAction(
    val labelAr: String,
    val tag: String,
    val endpoint: String?,
    val unavailableReasonAr: String?,
) {
    MarkRead("مقروء", "chat_swipe_read", "POST /conversations/{id}/read", null),
    MarkUnread(
        "غير مقروء",
        "chat_swipe_unread",
        null,
        "العقد فيه قراءة بس: POST /conversations/{id}/read بيرفع آخر تسلسل مقروء، ومفيش نداء بيرجّعه لتحت.",
    ),
    Pin("تثبيت", "chat_swipe_pin", null, "مفيش إندبوينت تثبيت، والمحادثة في العقد مفيهاش حالة تثبيت."),
    Mute("كتم", "chat_swipe_mute", null, "مفيش إندبوينت كتم لكل محادثة، وإعدادات الإشعارات مش في العقد."),
    Archive("أرشفة", "chat_swipe_archive", null, "مفيش إندبوينت أرشفة."),
    Favorite("مفضلة", "chat_swipe_favorite", null, "مفيش إندبوينت مفضلة للمحادثات."),
    Delete(
        "حذف",
        "chat_swipe_delete",
        null,
        "الحذف في العقد للرسائل بس (DELETE /messages/{id})، ومفيش حذف محادثة.",
    ),
    ;

    val wired: Boolean get() = endpoint != null
}

/** The text the list prints. Pure, so the formats are pinned by unit tests and not by eye. */
object ChatListFormat {

    private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    fun digits(text: String): String = buildString(text.length) {
        text.forEach { character ->
            val index = character - '0'
            if (index in 0..9) append(ARABIC_DIGITS[index]) else append(character)
        }
    }

    /**
     * "٩:٤١ م" for today, "أمس" for yesterday, "١٢/١٢" before that. An unreadable timestamp prints
     * nothing rather than a wrong time: a device clock is not an ordering key and not a fact either.
     */
    fun timeLabel(iso: String?, nowMillis: Long, zone: TimeZone): String {
        val instant = parseIso(iso) ?: return ""
        val today = dayStart(nowMillis, zone)
        val day = dayStart(instant, zone)
        val days = ((today - day) / DAY_MILLIS).toInt()
        return when {
            days <= 0 -> clock(instant, zone)
            days == 1 -> "أمس"
            else -> {
                val calendar = Calendar.getInstance(zone).apply { timeInMillis = instant }
                digits("%d/%d".format(calendar.get(Calendar.DAY_OF_MONTH), calendar.get(Calendar.MONTH) + 1))
            }
        }
    }

    fun clock(epochMillis: Long, zone: TimeZone): String {
        val calendar = Calendar.getInstance(zone).apply { timeInMillis = epochMillis }
        val hour = calendar.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = calendar.get(Calendar.MINUTE)
        val suffix = if (calendar.get(Calendar.AM_PM) == Calendar.AM) "ص" else "م"
        return digits("%d:%02d".format(hour, minute)) + " " + suffix
    }

    /** The second line of a row: the last message, or the honest word for a conversation with none. */
    fun preview(last: Message?): String {
        if (last == null) return "لسه مفيش رسائل"
        if (last.deletedAt != null) return "رسالة اتحذفت"
        val body = last.body?.trim().orEmpty()
        if (body.isNotEmpty()) return clip(body)
        return when (last.type) {
            "image" -> "صورة"
            "audio", "voice" -> "رسالة صوتية"
            "video" -> "فيديو"
            "file" -> "ملف"
            "sticker" -> "ملصق"
            else -> "رسالة"
        }
    }

    fun title(conversation: Conversation): String =
        conversation.groupName?.takeIf { it.isNotBlank() }
            ?: conversation.peer?.displayName?.takeIf { it.isNotBlank() }
            ?: "محادثة"

    fun initials(title: String): String {
        val first = title.trim().firstOrNull() ?: '?'
        return first.toString()
    }

    private fun clip(text: String): String {
        val flat = text.replace('\n', ' ')
        return if (flat.length <= PREVIEW_LIMIT) flat else flat.take(PREVIEW_LIMIT - 1) + "…"
    }

    private fun parseIso(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val normalised = iso.trim().removeSuffix("Z")
        val patterns = arrayOf("yyyy-MM-dd'T'HH:mm:ss.SSS", "yyyy-MM-dd'T'HH:mm:ss")
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                format.isLenient = false
                return format.parse(normalised)?.time
            } catch (_: java.text.ParseException) {
                // try the next shape
            }
        }
        return null
    }

    private fun dayStart(millis: Long, zone: TimeZone): Long =
        Calendar.getInstance(zone).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private const val PREVIEW_LIMIT = 80
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
}

/** Turns the server's conversations into rows, keeping the server's order. */
object ChatRowMapper {

    fun rows(
        conversations: List<Conversation>,
        nowMillis: Long,
        zone: TimeZone,
    ): List<ChatRow> = conversations.map { conversation ->
        val title = ChatListFormat.title(conversation)
        ChatRow(
            id = conversation.id,
            title = title,
            preview = ChatListFormat.preview(conversation.lastMessage),
            timeAr = ChatListFormat.timeLabel(conversation.lastMessage?.createdAt, nowMillis, zone),
            unread = conversation.unreadCount.coerceAtLeast(0),
            isGroup = conversation.isGroup,
            lastSeq = conversation.lastMessage?.seq ?: conversation.myLastReadSeq,
            initials = ChatListFormat.initials(title),
        )
    }
}

/**
 * The new-chat sheet: a search field, then the six ways to start a conversation.
 *
 * Three of them have a call behind them in the contract today (the friends list, a friend request by
 * username or friend code, and a new group). The rest are drawn, greyed and labelled with the reason
 * they cannot work yet - a button that does nothing is worse than a button that says why.
 */
enum class NewChatEntry(
    val labelAr: String,
    val tag: String,
    val supported: Boolean,
    val reasonAr: String?,
) {
    Contacts("جهات الاتصال", "new_chat_contacts", true, null),
    NewContact("جهة اتصال جديدة", "new_chat_new_contact", true, null),
    NewGroup("مجموعة جديدة", "new_chat_new_group", true, null),
    NewCommunity(
        "مجتمع جديد",
        "new_chat_new_community",
        false,
        "مفيش مجتمعات في العقد: مفيش موديل ولا إندبوينت، فالمجتمع مش متاح دلوقتي.",
    ),
    NewBroadcast(
        "بث جديد",
        "new_chat_new_broadcast",
        false,
        "مفيش بث جماعي في العقد: الرسالة بتتبعت لمحادثة واحدة، ومفيش قايمة مستلمين.",
    ),
    StartByNumberOrUsername(
        "ابدأ برقم أو اسم مستخدم",
        "new_chat_start_by",
        true,
        "بالاسم أو كود الصديق: POST /friends/requests بياخد username أو friend code. البحث برقم تليفون مش في العقد.",
    ),
}

/** Which rows a filter shows. Pure, so the counts and the tabs cannot drift apart. */
object ChatListRules {

    fun matches(row: ChatRow, filter: ChatFilter): Boolean = when (filter) {
        ChatFilter.All -> true
        ChatFilter.Unread -> row.unread > 0
        ChatFilter.Groups -> row.isGroup
        ChatFilter.Favorites -> false
        ChatFilter.Archived -> false
    }

    fun counts(rows: List<ChatRow>): ChatListCounts = ChatListCounts(
        all = rows.size,
        unread = rows.count { it.unread > 0 },
        groups = rows.count { it.isGroup },
        favorites = 0,
        archived = 0,
    )

    fun filter(rows: List<ChatRow>, filter: ChatFilter): List<ChatRow> = rows.filter { matches(it, filter) }

    /** Why a filter is showing nothing, in the words the screen prints. */
    fun emptyReason(filter: ChatFilter): String = filter.reasonAr
        ?: if (filter == ChatFilter.All) {
            "مفيش محادثات لسه. أول محادثة بتبدأ من زرار المحادثة الجديدة."
        } else {
            "مفيش محادثات في «${filter.labelAr}» دلوقتي."
        }
}
