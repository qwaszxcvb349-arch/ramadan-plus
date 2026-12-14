package com.ramadanplus.ui.contacts.directory

import com.ramadanplus.data.DataError
import com.ramadanplus.ui.chat.media.MediaLanguage

/**
 * Every word the contacts list, the row sheet and the media search print, in both languages.
 *
 * §34 makes the app bilingual with Arabic as the default, and each screen takes the language as a
 * parameter rather than reading a switch that does not exist yet - the rule `ContactsCopy` and
 * `MediaStrings` already follow, so when the app-wide switch lands its value is passed in and
 * nothing here changes.
 */
object DirectoryCopy {

    private fun pick(language: MediaLanguage, arabic: String, english: String): String =
        if (language == MediaLanguage.Arabic) arabic else english

    // ---- the contacts list -------------------------------------------------------------------

    fun title(language: MediaLanguage): String = pick(language, "جهات الاتصال", "Contacts")

    fun back(language: MediaLanguage): String = pick(language, "رجوع", "Back")

    fun close(language: MediaLanguage): String = pick(language, "إغلاق", "Close")

    /**
     * The search field's placeholder.
     *
     * The reference writes "ابحث عن اسم أو رقم". There is no phone number on any endpoint
     * (`API_SPECIFICATION.md`), so the field promises only what it can do: the name and the handle.
     */
    fun searchPlaceholder(language: MediaLanguage): String =
        pick(language, "ابحث بالاسم أو اسم المستخدم", "Search by name or username")

    fun loading(language: MediaLanguage): String =
        pick(language, "بنجيب جهات الاتصال…", "Loading contacts…")

    fun retry(language: MediaLanguage): String = pick(language, "جرّب تاني", "Try again")

    fun errorTitle(language: MediaLanguage): String =
        pick(language, "مش قادرين نجيب جهات الاتصال", "Couldn't load contacts")

    fun emptyTitle(language: MediaLanguage): String =
        pick(language, "مفيش جهات اتصال لسه", "No contacts yet")

    fun emptyBody(language: MediaLanguage): String = pick(
        language,
        "اللي بتضيفهم كأصدقاء بيظهروا هنا. الإضافة باسم المستخدم أو بكود الصداقة من شاشة الأصدقاء.",
        "People you add as friends appear here. Add someone by username or friend code from the friends screen.",
    )

    fun emptyAction(language: MediaLanguage): String = pick(language, "افتح الأصدقاء", "Open friends")

    fun noMatchTitle(language: MediaLanguage): String = pick(language, "مفيش نتايج", "No matches")

    fun noMatchBody(language: MediaLanguage): String = pick(
        language,
        "مفيش حد في جهات اتصالك بالاسم ده. البحث بيشتغل على الاسم واسم المستخدم.",
        "Nobody in your contacts matches that. The search covers names and usernames.",
    )

    /** The badge on a row the server says is on the app. */
    fun onApp(language: MediaLanguage): String = pick(language, "على التطبيق", "On the app")

    fun loadMore(language: MediaLanguage): String = pick(language, "حمّل الباقي", "Load the rest")

    fun loadingMore(language: MediaLanguage): String =
        pick(language, "بنجيب الباقي…", "Loading the rest…")

    fun unknownName(language: MediaLanguage): String = pick(language, "جهة اتصال", "Contact")

    // ---- the row sheet -----------------------------------------------------------------------

    fun actionsTitle(language: MediaLanguage): String =
        pick(language, "إجراءات جهة الاتصال", "Contact actions")

    fun message(language: MediaLanguage): String = pick(language, "رسالة", "Message")

    fun voiceCall(language: MediaLanguage): String = pick(language, "مكالمة صوتية", "Voice call")

    fun videoCall(language: MediaLanguage): String = pick(language, "مكالمة فيديو", "Video call")

    fun viewInfo(language: MediaLanguage): String =
        pick(language, "معلومات جهة الاتصال", "Contact info")

    /**
     * Why the two call rows are states and not buttons in this build.
     *
     * A call rings a conversation, and the ringing reaches the other phone through a socket no
     * adapter in this app owns yet (`docs/CALLS_ADAPTER_PLAN.md`), so a tap here could not make a
     * phone ring. The row says that instead of starting a call that goes nowhere.
     */
    fun callUnavailable(language: MediaLanguage): String = pick(
        language,
        "المكالمات لسه مش موصولة للطرف التاني، فمش هيرن عنده.",
        "Calls are not connected to the other side yet, so it would not ring there.",
    )

    // ---- the media and link search -----------------------------------------------------------

    fun mediaTitle(language: MediaLanguage): String = pick(
        language,
        "الوسائط والروابط والمستندات",
        "Media, links and documents",
    )

    fun filterName(filter: MediaFilter, language: MediaLanguage): String = when (filter) {
        MediaFilter.Images -> pick(language, "صور", "Images")
        MediaFilter.Videos -> pick(language, "فيديوهات", "Videos")
        MediaFilter.Documents -> pick(language, "مستندات", "Documents")
        MediaFilter.Links -> pick(language, "روابط", "Links")
        MediaFilter.Audio -> pick(language, "صوت", "Audio")
    }

    fun mediaLoading(language: MediaLanguage): String = pick(language, "بندوّر…", "Looking…")

    fun mediaRetry(language: MediaLanguage): String = retry(language)

    /**
     * Where the list comes from.
     *
     * The server has no shared-media route, so the list is built by reading the conversation's own
     * messages. Saying that in place is the difference between "there are no photos" and "there are
     * no photos in what has been read so far".
     */
    fun mediaSourceNote(language: MediaLanguage): String = pick(
        language,
        "السيرفر مفيهوش لستة وسائط مشتركة، فالقايمة دي بتتقري من رسايل المحادثة نفسها.",
        "The server has no shared-media list, so this list is read from the conversation's own messages.",
    )

    fun mediaScanned(messages: Int, language: MediaLanguage): String {
        val number = DirectoryFormat.number(messages, language)
        return if (language == MediaLanguage.Arabic) {
            "اتقريت $number رسالة"
        } else {
            "$number messages read"
        }
    }

    fun mediaLoadOlder(language: MediaLanguage): String =
        pick(language, "اقرا رسايل أقدم", "Read older messages")

    fun voiceNote(language: MediaLanguage): String =
        pick(language, "رسالة صوتية", "Voice message")

    fun mediaErrorTitle(language: MediaLanguage): String =
        pick(language, "مش قادرين نقرا المحادثة", "Couldn't read the conversation")

    fun mediaEmpty(filter: MediaFilter, language: MediaLanguage): String = when (filter) {
        MediaFilter.Images -> pick(
            language,
            "مفيش صور في الرسايل اللي اتقريت.",
            "No photos in the messages read so far.",
        )

        MediaFilter.Videos -> pick(
            language,
            "مفيش فيديوهات في الرسايل اللي اتقريت.",
            "No videos in the messages read so far.",
        )

        MediaFilter.Audio -> pick(
            language,
            "مفيش رسايل صوتية في الرسايل اللي اتقريت.",
            "No voice messages in the messages read so far.",
        )

        MediaFilter.Links -> pick(
            language,
            "مفيش روابط في الرسايل اللي اتقريت.",
            "No links in the messages read so far.",
        )

        /**
         * A document is not a thing this server can carry: §6 of the contract lists `text`,
         * `image`, `voice`, `sticker`, `video`, `image_once`, `video_once`, `gift`, `card`,
         * `achievement`, `quran_position` and `khatma_share`, and no document among them. So the
         * filter is honest about being permanently empty rather than pretending to search.
         */
        MediaFilter.Documents -> pick(
            language,
            "التطبيق مابيبعتش مستندات ومابيستقبلها. السيرفر مفيهوش نوع رسالة للمستند، فمفيش حاجة تتعرض هنا.",
            "The app neither sends nor receives documents: the server has no document message type, so there is nothing to list here.",
        )
    }

    /** The one-line reason a media row carries when the bytes could not be read. */
    fun mediaUnreadable(language: MediaLanguage): String =
        pick(language, "مش قادرين نقرا الملف", "Couldn't read the file")

    fun viewOnceHidden(language: MediaLanguage): String = pick(
        language,
        "الصور والفيديوهات اللي بتتفتح مرة واحدة مش بتظهر في الليستة دي.",
        "Photos and videos that open once are not listed here.",
    )

    // ---- failures ----------------------------------------------------------------------------

    /**
     * Why a call failed, in the reader's language.
     *
     * Chosen by the contract's own code, like `ChatFormat.loadErrorLabel`, because "we could not
     * reach the server" and "you have no friends" are different sentences and only one of them is
     * good news.
     */
    fun errorLine(error: DataError, language: MediaLanguage): String = when (language) {
        MediaLanguage.Arabic -> when (error) {
            is DataError.Transport -> "مفيش اتصال بالإنترنت. اتأكد من الشبكة وجرّب تاني."
            is DataError.NotConfigured -> "الخادم مش متاح دلوقتي. جرّب بعد شوية."
            is DataError.Unauthorized, is DataError.TokenExpired -> "لسه مفيش حساب على الموبايل ده. اعمل حساب برقمك وهتفتح المحادثات."
            is DataError.Forbidden -> "مالكش وصول للمحادثة دي."
            is DataError.NotFound -> "المحادثة دي مش موجودة خلاص."
            is DataError.RateLimited -> "طلبات كتير في وقت قصير. استنى شوية وجرّب."
            is DataError.Conflict -> "حصل تعارض في الطلب. جرّب تاني."
            is DataError.Malformed -> "وصل رد مش مفهوم من الخادم."
            is DataError.Server -> "حصل خطأ في الخادم. جرّب تاني."
            is DataError.AssistantUnavailable -> "الخدمة مش متاحة دلوقتي. جرّب بعد شوية."
            is DataError.Validation -> "الطلب مش صالح. جرّب تاني."
        }

        MediaLanguage.English -> when (error) {
            is DataError.Transport -> "No internet connection. Check the network and try again."
            is DataError.NotConfigured -> "The server is not available right now. Try again later."
            is DataError.Unauthorized, is DataError.TokenExpired -> "No account on this phone yet. Sign up with your number to open your chats."
            is DataError.Forbidden -> "You do not have access to this conversation."
            is DataError.NotFound -> "This conversation no longer exists."
            is DataError.RateLimited -> "Too many requests in a short time. Wait a moment and try again."
            is DataError.Conflict -> "The request conflicted with something else. Try again."
            is DataError.Malformed -> "The server sent a reply this app could not read."
            is DataError.Server -> "The server failed. Try again."
            is DataError.AssistantUnavailable -> "The service is unavailable right now. Try again later."
            is DataError.Validation -> "The request was not valid. Try again."
        }
    }
}
