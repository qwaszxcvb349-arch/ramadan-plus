package com.ramadanplus.ui.quran

import android.content.Context
import android.content.Intent
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.data.DataError

/**
 * The words of a shared verse or position, and the one intent that hands them to any other app.
 *
 * The text is the verse, then where it is from, then the app's name. It never claims to be a
 * verified mushaf page in a font that does not travel with the message: what leaves the phone is
 * plain text anyone can read, and the reference is spelled out so the reader can check it.
 */
object QuranShareText {

    const val TITLE = "مشاركة موضع القراءة"
    const val SUBTITLE = "أرسل الآية إلى صديق أو مجموعة، أو شاركها كلمة."

    fun message(surahName: String, ayah: Int, text: String, page: Int?): String {
        val place = buildString {
            append("سورة ")
            append(surahName)
            append(" · آية ")
            append(ArabicText.digits(ayah))
            if (page != null && page > 0) {
                append(" · صفحة ")
                append(ArabicText.digits(page))
            }
        }
        return text.trim() + "\n\n" + place + "\nمن تطبيق رمضان بلس"
    }

    fun sentToFriend(name: String): String = "أُرسلت إلى $name."
    fun sentToGroup(name: String): String = "أُرسلت إلى مجموعة $name."
    const val NO_FRIENDS = "لا أصدقاء بعد. أضف صديقًا من تبويب حسابي ثم شارك."
    const val NO_GROUPS = "لا مجموعات لك بعد."
    const val SHARE_ANYWHERE = "مشاركة كلمة"

    /** Why a share did not go, in Arabic, chosen by the contract's code. */
    fun errorLabel(error: DataError): String = when (error) {
        is DataError.Forbidden -> "المشاركة للأصدقاء فقط."
        is DataError.Transport -> "لم تُرسل: لا يوجد اتصال بالإنترنت."
        is DataError.NotConfigured -> "لم تُرسل: الخادم غير متاح الآن."
        is DataError.Unauthorized, is DataError.TokenExpired -> "لم تُرسل: انتهت الجلسة."
        is DataError.NotFound -> "لم تُرسل: المحادثة لم تعد موجودة."
        is DataError.RateLimited -> "لم تُرسل: طلبات كثيرة في وقت قصير."
        is DataError.Validation -> "لم تُرسل: الطلب غير صالح."
        is DataError.Conflict, is DataError.Malformed, is DataError.Server,
        is DataError.AssistantUnavailable -> "لم تُرسل. حاول مرة أخرى."
    }
}

/** The system share sheet, which needs no account and works with no network. */
fun sharePlainText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, QuranShareText.TITLE))
}
