package com.ramadanplus.ui.contacts

import com.ramadanplus.data.DataError
import com.ramadanplus.data.model.ReportReason
import com.ramadanplus.ui.chat.media.MediaLanguage
import com.ramadanplus.ui.chat.media.MediaStrings

/**
 * The words the contact screens print, in both languages.
 *
 * §34 makes the app bilingual with Arabic as the default, and every screen here takes the language
 * as a parameter rather than reading a switch that does not exist yet - the rule [MediaStrings]
 * already follows, so when the app-wide switch lands its value is passed in and nothing here
 * changes. Digits follow the interface language; a phone number never does (§34b), which is why it
 * goes through [latinPhone] and not through [MediaStrings.digits].
 */
object ContactsCopy {

    private fun pick(language: MediaLanguage, arabic: String, english: String): String =
        if (language == MediaLanguage.Arabic) arabic else english

    // ---- the contact's own page (§32 P1 to P6) ---------------------------------------------

    fun title(language: MediaLanguage): String =
        pick(language, "معلومات جهة الاتصال", "Contact info")

    fun back(language: MediaLanguage): String = pick(language, "رجوع", "Back")

    fun more(language: MediaLanguage): String = pick(language, "المزيد", "More")

    fun loading(language: MediaLanguage): String = pick(language, "بنجيب المعلومات…", "Loading…")

    fun retry(language: MediaLanguage): String = pick(language, "جرّب تاني", "Try again")

    /** A conversation of two people is what this page describes; a group is not. */
    fun groupConversation(language: MediaLanguage): String = pick(
        language,
        "الصفحة دي لجهة اتصال واحدة، والمحادثة دي مجموعة. معلومات المجموعة من صفحتها.",
        "This page describes one person, and this conversation is a group. Group info lives on the group's own page.",
    )

    /**
     * P2's line under the name.
     *
     * The reference draws the phone number. The service never returns a phone number to any
     * endpoint (`docs/API_SPECIFICATION.md`: "Phone numbers are never returned"), so the line shows
     * the account's own handle when there is one, and says plainly that there is no number when
     * there is neither. Nothing here invents a number.
     */
    fun numberMissing(language: MediaLanguage): String =
        pick(language, "مفيش رقم تليفون متاح", "No phone number available")

    /** The title a page falls back to when the account carries neither a name nor a handle. */
    fun unknownName(language: MediaLanguage): String = pick(language, "جهة اتصال", "Contact")

    // ---- P3: the three shortcuts ------------------------------------------------------------

    fun message(language: MediaLanguage): String = pick(language, "رسالة", "Message")

    fun call(language: MediaLanguage): String = pick(language, "مكالمة", "Call")

    fun video(language: MediaLanguage): String = pick(language, "فيديو", "Video")

    /** The calls tab says the same thing in its own words: the service carries no calls yet. */
    fun callsUnavailable(language: MediaLanguage): String = pick(
        language,
        "المكالمات مش موصولة بالسيرفر في النسخة دي.",
        "Calls aren't connected to the server in this build.",
    )

    // ---- P4 and P5: the two settings cards --------------------------------------------------

    fun mediaRow(language: MediaLanguage): String =
        pick(language, "الوسائط والروابط والمستندات", "Media, links and docs")

    fun starredRow(language: MediaLanguage): String =
        pick(language, "الرسائل المميزة بنجمة", "Starred messages")

    fun temporaryRow(language: MediaLanguage): String =
        pick(language, "الرسائل المؤقتة", "Temporary messages")

    fun temporaryOff(language: MediaLanguage): String = pick(language, "مقفولة", "Off")

    fun temporaryUnavailable(language: MediaLanguage): String = pick(
        language,
        "مؤقت الرسائل لسه مش متاح في النسخة دي.",
        "The message timer isn't available in this build yet.",
    )

    fun notificationsRow(language: MediaLanguage): String =
        pick(language, "الإشعارات", "Notifications")

    fun notificationsOff(language: MediaLanguage): String = pick(language, "مكتومة", "Muted")

    fun notificationsOn(language: MediaLanguage): String = pick(language, "مفعّلة", "On")

    /** What a row carries when the thing behind it is not in this build. */
    fun notInBuild(language: MediaLanguage): String = pick(language, "مش في الإصدار ده", "Not in this build")

    // ---- P6: the danger card ----------------------------------------------------------------

    fun block(name: String, language: MediaLanguage): String =
        pick(language, "حظر $name", "Block $name")

    fun unblock(name: String, language: MediaLanguage): String =
        pick(language, "إلغاء حظر $name", "Unblock $name")

    fun report(language: MediaLanguage): String = pick(language, "إبلاغ", "Report")

    fun blockTitle(name: String, language: MediaLanguage): String =
        pick(language, "حظر $name؟", "Block $name?")

    fun blockBody(language: MediaLanguage): String = pick(
        language,
        "مش هتشوف رسايله ولا هيشوف رسايلك، وهيتشال من أصدقائك.",
        "You won't see their messages and they won't see yours. They're removed from your friends too.",
    )

    fun unblockTitle(name: String, language: MediaLanguage): String =
        pick(language, "إلغاء حظر $name؟", "Unblock $name?")

    fun unblockBody(language: MediaLanguage): String = pick(
        language,
        "هيقدروا يبعتولك تاني لو رجعتو أصدقاء.",
        "They can message you again once you're friends.",
    )

    fun confirmBlock(language: MediaLanguage): String = pick(language, "حظر", "Block")

    fun confirmUnblock(language: MediaLanguage): String = pick(language, "إلغاء الحظر", "Unblock")

    fun reportTitle(name: String, language: MediaLanguage): String =
        pick(language, "إبلاغ عن $name", "Report $name")

    fun reportBody(language: MediaLanguage): String = pick(language, "اختار السبب", "Pick a reason")

    /** The four reasons the report endpoint accepts, in the words a person reads. */
    fun reportReason(reason: ReportReason, language: MediaLanguage): String = when (reason) {
        ReportReason.ABUSE -> pick(language, "محتوى مسيء", "Abusive content")
        ReportReason.SPAM -> pick(language, "رسائل مزعجة", "Spam")
        ReportReason.HARASSMENT -> pick(language, "مضايقة", "Harassment")
        ReportReason.OTHER -> pick(language, "سبب آخر", "Something else")
    }

    fun cancel(language: MediaLanguage): String = pick(language, "إلغاء", "Cancel")

    fun close(language: MediaLanguage): String = pick(language, "إغلاق", "Close")

    // ---- the more menu ----------------------------------------------------------------------

    fun copyUsername(language: MediaLanguage): String =
        pick(language, "نسخ اسم المستخدم", "Copy username")

    fun copied(language: MediaLanguage): String =
        pick(language, "اتنسخ اسم المستخدم", "Username copied")

    fun removeFriend(language: MediaLanguage): String =
        pick(language, "إزالة من الأصدقاء", "Remove from friends")

    fun removeTitle(name: String, language: MediaLanguage): String =
        pick(language, "إزالة $name من الأصدقاء؟", "Remove $name from your friends?")

    fun removeBody(language: MediaLanguage): String = pick(
        language,
        "المحادثة بتفضل، بس مش هتقدر تبعت فيها غير لما ترجعو أصدقاء.",
        "The conversation stays, but you can't send in it until you're friends again.",
    )

    fun confirmRemove(language: MediaLanguage): String = pick(language, "إزالة", "Remove")

    fun noActions(language: MediaLanguage): String =
        pick(language, "مفيش إجراءات إضافية عندك", "No other actions here")

    // ---- the notices under the cards --------------------------------------------------------

    fun notice(notice: ContactNotice, language: MediaLanguage): String = when (notice) {
        ContactNotice.Muted -> pick(language, "الإشعارات اتكتمت.", "Notifications muted.")
        ContactNotice.Unmuted -> pick(language, "الإشعارات رجعت تاني.", "Notifications are on again.")
        ContactNotice.Blocked -> pick(language, "اتحظر.", "Blocked.")
        ContactNotice.Unblocked -> pick(language, "اتفك الحظر.", "Unblocked.")
        ContactNotice.Reported -> pick(language, "وصل الإبلاغ. شكرًا.", "Report sent. Thank you.")
        ContactNotice.FriendRemoved -> pick(language, "اتشال من الأصدقاء.", "Removed from friends.")
        is ContactNotice.Failed -> errorText(notice.error, language)
    }

    /** What a refusal from the service says, in the words the person reads. */
    fun errorText(error: DataError, language: MediaLanguage): String = when (error) {
        is DataError.Forbidden -> pick(language, "مش مسموح بالإجراء ده.", "That isn't allowed.")
        is DataError.NotFound -> pick(language, "الحساب مش موجود.", "That account doesn't exist.")
        is DataError.Conflict -> pick(language, "الإجراء ده اتعمل خلاص.", "That's already done.")
        is DataError.Validation -> pick(language, "الطلب مش مظبوط.", "The request wasn't valid.")
        is DataError.RateLimited -> pick(language, "جرّب تاني بعد شوية.", "Try again in a moment.")
        is DataError.Transport -> pick(language, "مفيش اتصال بالنت.", "No connection.")
        is DataError.Unauthorized, is DataError.TokenExpired ->
            pick(language, "الجلسة انتهت، سجّل الدخول تاني.", "Your session ended. Sign in again.")

        is DataError.NotConfigured -> pick(language, "الخدمة مش متاحة في النسخة دي.", "That isn't available in this build.")
        else -> pick(language, "حصلت مشكلة، جرّب تاني.", "Something went wrong. Try again.")
    }

    // ---- §36 N1 to N4: a new contact --------------------------------------------------------

    fun newContactTitle(language: MediaLanguage): String =
        pick(language, "جهة اتصال جديدة", "New contact")

    fun save(language: MediaLanguage): String = pick(language, "حفظ", "Save")

    /**
     * Why "حفظ" never lights up.
     *
     * N1 draws Save disabled until the form is usable, and in this build it is never usable: the
     * service has no contact book, no phone-number sharing and no endpoint that adds a person by
     * number (`docs/API_SPECIFICATION.md`, "No phone-number sharing, no contact-book upload"). The
     * screen draws the reference's own empty state - a blank form and a disabled Save - and says
     * this in place instead of leaving a button that can only fail.
     */
    fun saveUnavailable(language: MediaLanguage): String = pick(
        language,
        "الحفظ مش متاح في النسخة دي: التطبيق مابيضيفش جهات اتصال بأرقام تليفون، والسيرفر مابيشاركش أرقام. " +
            "تقدر تضيف صديق باسم المستخدم أو برمز الصديق.",
        "Saving isn't available in this build: the app doesn't add contacts by phone number, and the server " +
            "never shares numbers. You can add a friend by username or friend code instead.",
    )

    fun firstName(language: MediaLanguage): String = pick(language, "الاسم الأول", "First name")

    fun lastName(language: MediaLanguage): String = pick(language, "الاسم الأخير", "Last name")

    fun numberSection(language: MediaLanguage): String = pick(language, "الرقم", "Number")

    fun country(language: MediaLanguage): String = pick(language, "الدولة", "Country")

    fun phonePlaceholder(language: MediaLanguage): String = "+20 100 000 0000"

    fun addField(language: MediaLanguage): String = pick(language, "إضافة حقل", "Add field")

    fun addViaQr(language: MediaLanguage): String = pick(language, "إضافة عبر رمز QR", "Add via QR code")

    fun openFriends(language: MediaLanguage): String =
        pick(language, "أضف صديق من صفحة الأصدقاء", "Add a friend from the Friends screen")

    // ---- numbers ----------------------------------------------------------------------------

    /** §34b: a phone number stays in Latin digits in both languages. */
    fun latinPhone(number: String): String = number.filter { it in '0'..'9' || it == '+' || it == ' ' || it == '-' }
}
