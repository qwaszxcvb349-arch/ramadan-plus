package com.ramadanplus.ui.invite

import androidx.compose.runtime.Composable
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.isolated
import com.ramadanplus.data.DataError
import com.ramadanplus.ui.communities.CommunitiesCopy
import java.util.Locale

/**
 * Every word the four §37 screens say, in the two languages the app is built in.
 *
 * §34 is the rule behind this file: Arabic is the default and English is a mirror, numbers follow
 * the interface's language, and anything with a separator in it is wrapped in a left-to-right
 * isolate so the Arabic paragraph around it cannot reorder it. The class is chosen from the phone's
 * language once per screen; the app has no `values-en` yet, so a screen that waited for a string
 * resource would ship in Arabic only.
 */
class InviteCopy(val arabic: Boolean) {

    companion object {
        /** Arabic unless the interface is English: §34 makes Arabic the default, not a fallback. */
        fun forLanguage(language: String): InviteCopy =
            if (language.lowercase().startsWith("en")) InviteCopy(false) else InviteCopy(true)

        @Composable
        fun current(): InviteCopy = forLanguage(Locale.getDefault().language)
    }

    // ---- the scanner (doc §37, 238/239) ------------------------------------

    val scanQr: String get() = if (arabic) "مسح رمز QR" else "Scan QR code"
    val scanGuide: String
        get() = if (arabic) {
            "حط رمز QR جوّه الإطار."
        } else {
            "Put the QR code inside the frame."
        }

    /**
     * The honest state of the camera area in this build.
     *
     * §37 Q2 draws a live camera with a frame and a scan line. This build declares no camera
     * permission and carries no scanner, so the frame is drawn and the sentence under it says what
     * is missing instead of pretending the picture behind it is a camera.
     */
    val cameraOff: String
        get() = if (arabic) {
            "الكاميرا مش مربوطة بالنسخة دي، فالمسح بالكاميرا لسه مش شغال."
        } else {
            "The camera isn't wired in this build, so scanning with it doesn't work yet."
        }

    val gallery: String get() = if (arabic) "المعرض" else "Gallery"

    val galleryOff: String
        get() = if (arabic) {
            "قراءة رمز من صورة محتاجة قارئ QR، ومفيش قارئ في النسخة دي."
        } else {
            "Reading a code from a picture needs a QR reader, and this build has none."
        }

    val myCode: String get() = if (arabic) "الرمز بتاعي" else "My code"
    val typeInstead: String get() = if (arabic) "اكتب الكود بدل ما تمسحه" else "Type the code instead"
    val close: String get() = if (arabic) "إغلاق" else "Close"

    // ---- my own code (doc §37, Q3) -----------------------------------------

    val myCodeTitle: String get() = if (arabic) "الرمز بتاعي" else "My code"
    val myCodePurpose: String
        get() = if (arabic) {
            "اللي بيضيفك بكود الصديق ده بيلاقي حسابك على طول."
        } else {
            "Anyone who adds you with this friend code finds your account straight away."
        }
    val noFriendCode: String
        get() = if (arabic) {
            "الحساب ده لسه مفيش له كود صديق. الكود بيتعمل مع الحساب، فجرّب تحديث الصفحة."
        } else {
            "This account has no friend code yet. The code is made with the account, so try again."
        }
    val copyCode: String get() = if (arabic) "نسخ الكود" else "Copy the code"
    val copyLink: String get() = if (arabic) "نسخ الرابط" else "Copy the link"
    val copied: String get() = if (arabic) "تم النسخ" else "Copied"
    val shareCode: String get() = if (arabic) "مشاركة الكود" else "Share the code"
    val shareFriendTitle: String get() = if (arabic) "مشاركة كود الصديق" else "Share the friend code"
    val codeNotDrawable: String
        get() = if (arabic) {
            "الكود أطول من إنه يترسم رمز QR، فالرمز النصي هو اللي تحت."
        } else {
            "The code is longer than a QR here can hold, so the text below is the code."
        }

    // ---- inviting members (doc §37, 240/241) -------------------------------

    val inviteMembers: String get() = if (arabic) "دعوة أعضاء" else "Invite members"
    val inviteLink: String get() = if (arabic) "رابط الدعوة" else "Invite link"
    val shareLink: String get() = if (arabic) "مشاركة الرابط" else "Share the link"
    val shareLinkTitle: String get() = if (arabic) "مشاركة رابط الدعوة" else "Share the invite link"

    /**
     * What the link row says under it, where the reference writes "the link expires in 3 days".
     *
     * The service's join code has no expiry: `POST /groups/{id}/invites/reset` is the only thing
     * that retires one, and the three days in the reference belong to WhatsApp's SMS invitation.
     * Claiming three days here would be a promise the server does not keep.
     */
    val linkLifetime: String
        get() = if (arabic) {
            "الكود مش بينتهي لوحده. بيقف لما مالك المجموعة أو مشرف يغيّره."
        } else {
            "The code doesn't expire by itself. It stops working when the owner or an admin changes it."
        }

    val linkNotOpenable: String
        get() = if (arabic) {
            "التطبيق بيقبل الكود اللي في آخر اللينك. اللينك نفسه لسه مش بيفتح صفحة."
        } else {
            "The app accepts the code at the end of the link. The link itself doesn't open a page yet."
        }

    val inviteCodeUnavailable: String
        get() = if (arabic) {
            "مالكش صلاحية تشوف كود الانضمام في المجموعة دي."
        } else {
            "You can't see this group's join code."
        }

    val friendsSection: String get() = if (arabic) "أصدقاؤك" else "Your friends"
    val invite: String get() = if (arabic) "دعوة" else "Invite"
    val invited: String get() = if (arabic) "اتبعتت" else "Sent"
    val inGroup: String get() = if (arabic) "في المجموعة" else "In the group"

    /**
     * What a row says when the service answered `201` with no invite in it.
     *
     * It drops an invite to somebody it does not count as a friend without raising an error, so the
     * row must not say "sent" over an invitation that was never written.
     */
    val inviteDropped: String
        get() = if (arabic) {
            "الخدمة مبعتتش الدعوة. ابعتله رابط الدعوة بدل كده."
        } else {
            "The service sent no invite. Send them the invite link instead."
        }

    /**
     * The reference's third row is "people with an account here, and anyone else gets an SMS".
     *
     * The service has no SMS route: nothing in `API_SPECIFICATION.md` sends a text message. What
     * does work is the share sheet, which can hand the link to the phone's own Messages app - so the
     * line says that, and says the app does not send the SMS itself.
     */
    val smsNotFromApp: String
        get() = if (arabic) {
            "اللي مش على التطبيق مش بيوصله SMS من هنا. استخدم مشاركة الرابط، وتقدر تبعت اللينك برسالة من موبايلك."
        } else {
            "People who aren't on the app don't get an SMS from here. Use the share link, then send it by " +
                "message from your phone."
        }

    val noFriends: String
        get() = if (arabic) "مفيش أصدقاء لسه. الكود اللي فوق هو الطريق التاني." else "No friends yet. The code above is the other way in."

    // ---- adding existing groups (doc §37, 242/243) --------------------------

    val addGroups: String get() = if (arabic) "إضافة جروبات" else "Add groups"
    val add: String get() = if (arabic) "إضافة" else "Add"
    val groupsYouManage: String get() = if (arabic) "الجروبات اللي بتديرها" else "Groups you manage"
    val searchGroups: String get() = if (arabic) "ابحث عن جروب" else "Search for a group"
    val noManagedGroups: String
        get() = if (arabic) {
            "مفيش جروبات أنت مالكها أو مشرف عليها."
        } else {
            "You don't own or admin any groups."
        }

    /**
     * G1's "إضافة" writes a group into a community, and the app server has no communities at all -
     * `CommunitiesSource.Unavailable` is the whole surface today. The picker is real (it reads the
     * groups you manage from `GET /groups`), the commit is not, and the screen says so instead of
     * offering a button that quietly does nothing.
     */
    val communityNotOnServer: String
        get() = if (arabic) {
            "المجتمعات لسه مش على الخادم، فالإضافة مش هتوصل لحاجة. الاختيار شغال عشان تشوف جروباتك."
        } else {
            "Communities aren't on the server yet, so adding won't reach anything. The picking works, so " +
                "you can see your groups."
        }

    val groupsLimit: String
        get() = if (arabic) "أقصى عدد جروبات في المجتمع ١٠٠." else "A community holds up to 100 groups."

    // ---- the channel carousel (doc §37, 244/245) ---------------------------

    val channels: String get() = if (arabic) "القنوات" else "Channels"
    val exploreMore: String get() = if (arabic) "استكشف المزيد" else "Explore more"
    val noChannels: String
        get() = if (arabic) "مفيش قنوات لسه. الدليل هو اللي بيعرضها أول ما تبقى على الخادم." else "No channels yet. The guide shows them once the server has them."

    // ---- the parts every page shares ---------------------------------------

    val back: String get() = if (arabic) "رجوع" else "Back"
    val retry: String get() = if (arabic) "حاول تاني" else "Try again"
    val loading: String get() = if (arabic) "بيحمّل…" else "Loading…"
    val ok: String get() = if (arabic) "تمام" else "OK"

    // ---- numbers (doc §30 and §34) -----------------------------------------

    fun digits(value: Int): String = if (arabic) ArabicText.digits(value) else value.toString()

    /** §37 G2: the counter beside the section title reads "١/١٠٠", isolated left to right. */
    fun counter(selected: Int, limit: Int): String =
        isolated(digits(selected) + "/" + digits(limit))

    /** §30: counts of 1,000 and up are shortened; the rule and its words live in one place. */
    fun count(value: Int): String = CommunitiesCopy(arabic).count(value)

    /** §30: "٨.٢ ألف متابع" and its English mirror. */
    fun followersLine(followers: Int): String = CommunitiesCopy(arabic).followersLine(followers)

    /** One Arabic (or English) line for a failed call; the server's own sentence wins when it has one. */
    fun errorLabel(error: DataError): String = CommunitiesCopy(arabic).errorLabel(error)
}
