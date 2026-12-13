package com.ramadanplus.ui.communities

import androidx.compose.runtime.Composable
import com.ramadanplus.core.design.ArabicText
import com.ramadanplus.core.design.isolated
import com.ramadanplus.data.DataError
import com.ramadanplus.data.net.ServerMessages

/**
 * Every word the community and channel screens say, in the two languages the app is being built in.
 *
 * §34 is the rule this file exists for: Arabic is the default and English is a mirror, and the two
 * differ in more than the words. Numbers follow the interface's language - Arabic-Indic digits in
 * Arabic, Latin digits in English - and a number with a separator in it is wrapped in a
 * left-to-right isolate so the Arabic paragraph around it cannot reorder it.
 *
 * The class is chosen from the phone's language once per screen. Nothing here is a string resource:
 * the app has no `values-en` yet, and a screen that waits for one would ship in Arabic only.
 */
class CommunitiesCopy(val arabic: Boolean) {

    companion object {
        /** Arabic unless the interface is English: §34 makes Arabic the default, not the fallback. */
        fun forLanguage(language: String): CommunitiesCopy =
            if (language.lowercase().startsWith("en")) CommunitiesCopy(false) else CommunitiesCopy(true)

        @Composable
        fun current(): CommunitiesCopy = forLanguage(java.util.Locale.getDefault().language)
    }

    // ---- the communities page (doc §29, 216/217) ---------------------------

    val communities: String get() = if (arabic) "المجتمعات" else "Communities"
    val tabAll: String get() = if (arabic) "الكل" else "All"
    val tabCreate: String get() = if (arabic) "إنشاء" else "Create"
    val emptyTitle: String get() = if (arabic) "خليك قريب من مجتمعك" else "Stay close to your community"
    val emptyBody: String
        get() = if (arabic) {
            "الإعلانات في قناة واحدة، والجروبات في مكان واحد، والناس اللي بتهمك معاك."
        } else {
            "Announcements in one channel, the groups in one place, and the people who matter to you."
        }
    val seeExamples: String get() = if (arabic) "شوف مجتمعات كمثال" else "See example communities"
    val newCommunity: String get() = if (arabic) "مجتمع جديد" else "New community"
    val examplesTitle: String get() = if (arabic) "مجتمعات كمثال" else "Example communities"
    val examplesBody: String
        get() = if (arabic) {
            "الأمثلة بتوصل من الخادم. لسه مفيش أمثلة حقيقية، ومش هعرض عليك مجتمعات مش موجودة."
        } else {
            "Examples come from the server. There are none yet, and nothing made up is shown instead."
        }
    val close: String get() = if (arabic) "تمام" else "OK"

    // ---- one community (doc §29, 218/219) ----------------------------------

    val community: String get() = if (arabic) "مجتمع" else "Community"
    val announcements: String get() = if (arabic) "الإعلانات" else "Announcements"
    val announcementsHint: String
        get() = if (arabic) "الإعلان بيوصل لكل جروبات المجتمع" else "An announcement reaches every group"
    val groupsSection: String get() = if (arabic) "الجروبات" else "Groups"
    val addGroup: String get() = if (arabic) "إضافة جروب" else "Add group"
    val communityInfo: String get() = if (arabic) "معلومات المجتمع" else "Community info"
    val inviteMembers: String get() = if (arabic) "دعوة أعضاء" else "Invite members"
    val communitySettings: String get() = if (arabic) "إعدادات المجتمع" else "Community settings"

    // ---- the channel guide (doc §29, 220/221) ------------------------------

    val channels: String get() = if (arabic) "القنوات" else "Channels"
    val searchChannel: String get() = if (arabic) "ابحث عن قناة" else "Search for a channel"
    val follow: String get() = if (arabic) "متابعة" else "Follow"
    val following: String get() = if (arabic) "متابع" else "Following"
    val noChannels: String get() = if (arabic) "مفيش قنوات في الدليل لسه." else "No channels in the guide yet."
    val verified: String get() = if (arabic) "موثّقة" else "Verified"

    fun filterLabel(filter: ChannelFilter): String = when (filter) {
        ChannelFilter.Explore -> if (arabic) "استكشف" else "Explore"
        ChannelFilter.MostActive -> if (arabic) "الأكثر نشاط" else "Most active"
        ChannelFilter.Popular -> if (arabic) "مشهورة" else "Popular"
        ChannelFilter.New -> if (arabic) "جديدة" else "New"
    }

    // ---- the channel itself (doc §35, 230/231) -----------------------------

    val channel: String get() = if (arabic) "قناة" else "Channel"
    val noUpdates: String get() = if (arabic) "مفيش تحديثات في القناة دي لسه." else "This channel has no updates yet."
    fun reactionLabel(kind: ChannelReactionKind): String = when (kind) {
        ChannelReactionKind.Heart -> if (arabic) "قلب" else "Heart"
        ChannelReactionKind.Like -> if (arabic) "إعجاب" else "Like"
    }

    // ---- channel info (doc §38, 248/249) -----------------------------------

    val channelInfo: String get() = if (arabic) "معلومات القناة" else "Channel info"
    val muteNotifications: String get() = if (arabic) "كتم الإشعارات" else "Mute notifications"
    val publicChannel: String get() = if (arabic) "قناة عامة" else "Public channel"
    val profilePrivacy: String get() = if (arabic) "خصوصية الملف" else "Profile privacy"
    val profileHidden: String
        get() = if (arabic) "ملفك مش ظاهر لمتابعي القناة" else "Your profile is hidden from this channel's followers"
    val profileVisible: String
        get() = if (arabic) "ملفك ظاهر لمتابعي القناة" else "Your profile is visible to this channel's followers"
    val unfollow: String get() = if (arabic) "إلغاء المتابعة" else "Unfollow"
    val reportChannel: String get() = if (arabic) "إبلاغ عن القناة" else "Report channel"
    val muteOn: String get() = if (arabic) "الإشعارات مكتومة" else "Notifications are muted"

    // ---- the first-follow sheet (doc §38, 250/251) -------------------------

    val consentTitle: String get() = if (arabic) "قبل ما تتابع" else "Before you follow"
    val consentBody: String
        get() = if (arabic) {
            "متابعتك بتظهر لإدارة القناة كأعداد مش كأسماء، وتفاعلك بيتعدّ من غير أسماء."
        } else {
            "Your follow shows to the channel's admins as a count, not a name, and your reactions are " +
                "counted without names."
        }
    val agreeAndContinue: String get() = if (arabic) "موافق وكمّل" else "Agree and continue"
    val cancel: String get() = if (arabic) "إلغاء" else "Cancel"

    // ---- creating one (doc §38, 252/253, and §36, 236/237) -----------------

    val newChannel: String get() = if (arabic) "قناة جديدة" else "New channel"
    val channelName: String get() = if (arabic) "اسم القناة" else "Channel name"
    val channelDescription: String
        get() = if (arabic) "وصف القناة (اختياري)" else "Channel description (optional)"
    val communityName: String get() = if (arabic) "اسم المجتمع" else "Community name"
    val communityDescription: String
        get() = if (arabic) "وصف المجتمع (اختياري)" else "Community description (optional)"
    val communityLimits: String
        get() = if (arabic) {
            "قناة إعلانات وجروبات، لحد ١٠٠ جروب و٢٠٠٠ عضو."
        } else {
            "An announcement channel and groups, up to 100 groups and 2,000 members."
        }
    val changeIcon: String get() = if (arabic) "تغيير الأيقونة" else "Change icon"
    val iconPickerSoon: String
        get() = if (arabic) {
            "تغيير الأيقونة هيشتغل أول ما معرض الصور يتربط بالشاشة دي."
        } else {
            "Changing the icon works once the photo picker is wired to this screen."
        }
    val create: String get() = if (arabic) "إنشاء" else "Create"

    // ---- the parts every page shares ---------------------------------------

    val back: String get() = if (arabic) "رجوع" else "Back"
    val more: String get() = if (arabic) "المزيد" else "More"
    val retry: String get() = if (arabic) "حاول تاني" else "Try again"
    val loading: String get() = if (arabic) "بيحمّل…" else "Loading…"
    val notBuilt: String
        get() = if (arabic) "الشاشة دي لسه مش مبنية." else "That screen isn't built yet."

    // ---- numbers (doc §30 and §34) -----------------------------------------

    /** §34: Arabic-Indic in Arabic, Latin in English. Phone numbers never come through here. */
    fun digits(value: Int): String = if (arabic) ArabicText.digits(value) else value.toString()

    /**
     * §30: any count of 1,000 or more is shortened to one decimal and "ألف"; smaller counts stay
     * whole. The rule exists because the reference frames showed one screen printing counts four
     * different ways, so every count on these screens comes through this one function.
     */
    fun count(value: Int): String {
        if (value < 1000) return digits(value)
        val tenths = (value + 50) / 100
        val whole = tenths / 10
        val fraction = tenths % 10
        return if (arabic) {
            if (fraction == 0) "${digits(whole)} ألف" else "${digits(whole)}.${digits(fraction)} ألف"
        } else {
            if (fraction == 0) "${whole}K" else "$whole.${fraction}K"
        }
    }

    /** §36: the character counter reads "٠/١٠٠", in the interface's digits and isolated left to right. */
    fun letterCounter(used: Int, limit: Int): String = isolated("${digits(used)}/${digits(limit)}")

    fun membersLine(members: Int): String = when {
        !arabic -> if (members == 1) "1 member" else "$members members"
        members <= 0 -> "مفيش أعضاء"
        members == 1 -> "عضو واحد"
        members == 2 -> "عضوان"
        members <= 10 -> "${digits(members)} أعضاء"
        else -> "${digits(members)} عضوًا"
    }

    fun groupsLine(groups: Int): String = when {
        !arabic -> if (groups == 1) "1 group" else "$groups groups"
        groups <= 0 -> "مفيش جروبات"
        groups == 1 -> "جروب واحد"
        groups == 2 -> "جروبين"
        groups <= 10 -> "${digits(groups)} جروبات"
        else -> "${digits(groups)} جروب"
    }

    /** §29 H2: the line under a community's name - "مجتمع · ٤ جروبات". */
    fun communitySubtitle(groups: Int): String = "$community · ${groupsLine(groups)}"

    fun followersLine(followers: Int): String = when {
        !arabic -> if (followers == 1) "1 follower" else "${count(followers)} followers"
        followers <= 0 -> "مفيش متابعين"
        followers == 1 -> "متابع واحد"
        else -> "${count(followers)} متابع"
    }

    /** §35 K2: the count beside a reaction, on its own, for the reaction bar. */
    fun reactionCount(reactions: Int): String = count(reactions)

    fun timeLabel(bucket: TimeBucket): String = when (bucket) {
        TimeBucket.JustNow -> if (arabic) "الآن" else "now"
        is TimeBucket.Minutes -> if (arabic) "${digits(bucket.value)} د" else "${bucket.value}m"
        is TimeBucket.Hours -> if (arabic) "${digits(bucket.value)} س" else "${bucket.value}h"
        TimeBucket.Yesterday -> if (arabic) "أمس" else "Yesterday"
        is TimeBucket.Older -> isolated("${digits(bucket.day)}/${digits(bucket.month)}")
    }

    fun nameProblemLabel(problem: NameProblem): String = when (problem) {
        NameProblem.Blank -> if (arabic) "اكتب الاسم الأول." else "Write the name first."
        NameProblem.TooLong -> if (arabic) {
            "الاسم أطول من ${digits(CommunitiesFormat.NAME_LIMIT)} حرف."
        } else {
            "The name is longer than ${CommunitiesFormat.NAME_LIMIT} characters."
        }
    }

    /**
     * Why a read or an action failed, in the reader's language.
     *
     * The server's own sentence wins when it wrote one for the reader, the same rule the chat
     * follows. `not_configured` is the honest state of these screens today: the app server has no
     * communities and no channels endpoints yet, so the screens say that instead of pretending the
     * list is empty.
     */
    fun errorLabel(error: DataError): String {
        if (arabic) ServerMessages.arabicFor(error)?.let { return it }
        return when (error) {
            is DataError.NotConfigured -> if (arabic) {
                "المجتمعات والقنوات لسه مش على الخادم."
            } else {
                "Communities and channels are not on the server yet."
            }
            is DataError.Transport -> if (arabic) {
                "مفيش اتصال بالإنترنت. بص على الشبكة وحاول تاني."
            } else {
                "No connection. Check the network and try again."
            }
            is DataError.Unauthorized, is DataError.TokenExpired -> if (arabic) {
                "الجلسة انتهت. سجّل الدخول من جديد."
            } else {
                "The session ended. Sign in again."
            }
            is DataError.Forbidden -> if (arabic) {
                "مالكش صلاحية تعمل كده."
            } else {
                "You are not allowed to do that."
            }
            is DataError.NotFound -> if (arabic) {
                "الحاجة دي مش موجودة خلاص."
            } else {
                "That is no longer there."
            }
            is DataError.RateLimited -> if (arabic) {
                "طلبات كتير في وقت قصير. استنى شوية وحاول تاني."
            } else {
                "Too many requests in a short time. Wait a moment and try again."
            }
            is DataError.Conflict -> if (arabic) {
                "في تعارض في الطلب. حاول تاني."
            } else {
                "The request conflicted. Try again."
            }
            is DataError.Malformed -> if (arabic) {
                "وصل رد مش مفهوم من الخادم."
            } else {
                "The server sent something this app cannot read."
            }
            is DataError.Validation -> if (arabic) {
                "الطلب مش صالح. راجع اللي كتبته."
            } else {
                "The request is not valid. Check what you wrote."
            }
            else -> if (arabic) {
                "حصل خطأ في الخادم. حاول تاني."
            } else {
                "The server had a problem. Try again."
            }
        }
    }
}
