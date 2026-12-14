package com.ramadanplus.ui.onboarding

/**
 * The words of the onboarding flow, in one place.
 *
 * Two of these sentences are not mine to write: the wrong-code and expired-code lines were given
 * verbatim in the design package, and they are reproduced here character for character. A screen
 * that paraphrases them has stopped being the thing that was approved.
 */
object OnboardingCopy {

    const val APP_NAME = "رمضان بلس"
    const val APP_TAGLINE = "قرآن، مواقيت، أذكار، وأعمال يومك في مكان واحد."

    const val CREATE_ACCOUNT = "إنشاء حساب"
    const val SIGN_IN = "تسجيل الدخول"
    const val CONTINUE = "متابعة"
    const val CONFIRM = "تأكيد"
    const val NEXT = "التالي"
    const val RESEND = "ابعت الكود تاني"
    const val CHANGE_NUMBER = "غيّر الرقم"
    const val BACK = "رجوع"

    const val LEGAL_LINE = "بالمتابعة انت موافق على الشروط وسياسة الخصوصية."

    const val LANGUAGE_ARABIC = "العربية"
    const val LANGUAGE_ENGLISH = "English"

    // ---- country and phone ---------------------------------------------------

    const val COUNTRY_TITLE = "اختار بلدك"
    const val COUNTRY_SEARCH_HINT = "دوّر على البلد"
    const val COUNTRY_NO_RESULT = "مفيش بلد بالاسم ده. جرّب تكتبه بالإنجليزي أو بالعربي."
    const val PHONE_TITLE = "رقم الموبايل"
    const val PHONE_HINT = "رقم الموبايل"
    const val PHONE_INVALID = "الرقم ده مش كامل. اكتب الرقم كله من غير كود البلد."

    // ---- the code ------------------------------------------------------------

    const val OTP_TITLE = "اكتب الكود"
    const val OTP_SUBTITLE = "بعتناالك كود من ٦ أرقام على"

    /**
     * Verbatim from the design package. Wrong code, then expired code. Do not reword either: the
     * first is what a person reads when they mistype, the second when the code timed out, and both
     * were written to be read in that moment.
     */
    const val OTP_WRONG =
        "الكود اللي كتبته غلط. راجع الأرقام وجرّب تاني، أو اطلب كود جديد."
    const val OTP_EXPIRED =
        "الكود ده انتهت صلاحيته. اطلب كود جديد وهنبعتلك واحد على نفس الرقم."

    /** Before the first send has finished, or while a resend is in flight. */
    const val OTP_SENDING = "بنبعت الكود…"
    const val OTP_RESEND_IN = "تقدر تطلب كود جديد بعد"
    const val OTP_NOT_CONFIGURED =
        "إرسال الأكواد مش متظبط على السيرفر لسه. جرّب تاني بعد شوية، أو ادخل بالبريد."

    // ---- name, username, photo ----------------------------------------------

    const val NAME_TITLE = "اسمك"
    const val NAME_SUBTITLE = "ده اللي أصحابك هيشوفوه."
    const val NAME_HINT = "الاسم"
    const val NAME_INVALID = "اكتب اسم من حرفين على الأقل."

    const val USERNAME_TITLE = "اسم المستخدم"
    const val USERNAME_SUBTITLE = "بيستخدمه أصحابك عشان يلاقوك."
    const val USERNAME_HINT = "اسم المستخدم"
    const val USERNAME_AVAILABLE = "الاسم متاح."
    const val USERNAME_TAKEN = "الاسم ده محجوز. جرّب واحد تاني."
    const val USERNAME_CHECKING = "بنتأكد من الاسم…"
    const val USERNAME_RULES = "من ٣ لـ ٢٠ حرف: حروف إنجليزي صغيرة وأرقام و _ بس."

    const val PHOTO_TITLE = "صورتك"
    const val PHOTO_SUBTITLE = "تقدر تضيفها بعدين من حسابك."
    const val PHOTO_SKIP = "من غير صورة"

    // ---- contacts permission -------------------------------------------------

    const val CONTACTS_TITLE = "جهات الاتصال"
    const val CONTACTS_SUBTITLE = "عشان تلاقي أصحابك اللي على رمضان بلس."
    const val CONTACTS_ALLOW = "اسمح بالوصول"
    const val CONTACTS_NOT_NOW = "مش دلوقتي"
    const val CONTACTS_REFUSED = "مفيش مشكلة، تقدر تسمح بيها بعدين من إعدادات التليفون."

    // ---- account management --------------------------------------------------

    const val SIGN_OUT_THIS_DEVICE = "تسجيل الخروج من الجهاز ده"
    const val SIGN_OUT_ALL = "تسجيل الخروج من كل الأجهزة"

    // Frames 292-295: recovery. The question is the same number, the answer is a code.
    const val EMAIL_TITLE = "إيميلك"
    const val EMAIL_BODY = "كود التحقق هيوصلك على الإيميل ده. تقدر تغيّره بعدين من حسابك."
    const val EMAIL_HINT = "name@example.com"
    const val EMAIL_CTA = "ابعت الكود"
    const val RECOVERY_OPEN = "مش قادر تدخل؟"
    const val RECOVERY_TITLE = "استعادة الحساب"
    const val RECOVERY_BODY = "اكتب الرقم اللي على حسابك، وهنبعتله كود يرجّعك."
    const val RECOVERY_CTA = "ابعت كود الاستعادة"
    const val RECOVERY_SENT_TITLE = "الكود في السكة"
    const val RECOVERY_SENT_BODY = "لو الرقم ده على حساب، هيوصله كود. ارجع لشاشة الدخول واكتبه هناك."
    const val RECOVERY_SENT_BACK = "رجوع للدخول"
    const val CHANGE_NUMBER_ROW = "تغيير الرقم"
    const val RECOVERY = "استرجاع الحساب"
}
