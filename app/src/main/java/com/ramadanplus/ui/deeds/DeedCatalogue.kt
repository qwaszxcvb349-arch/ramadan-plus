package com.ramadanplus.ui.deeds

/**
 * One deed a person can do on one day.
 *
 * [titleAr] is the line on the card, [detailAr] is what the detail row says. Nothing here claims
 * a reward or quotes a hadith: the specification forbids attributing a hadith without a source,
 * so the wording stays with the deed itself and the points come from the app's own table.
 */
data class Deed(
    val id: String,
    val titleAr: String,
    val detailAr: String,
)

/**
 * The catalogue of 45 deeds the specification asks for (Phase 7: 45 deeds, 30 chosen for Ramadan).
 *
 * This list is content, not code: it is a first draft written to the size the plan needs, and the
 * owner has to read and approve the wording before it ships. `DeedCatalogueTest` holds it at
 * [com.ramadanplus.core.points.RamadanDeedPlan.CATALOGUE_SIZE] so the plan and the catalogue
 * cannot drift apart.
 */
object DeedCatalogue {

    val all: List<Deed> = listOf(
        deed(1, "قراءة صفحة من القرآن", "اقرأ صفحة كاملة بترتيل، ولو على مهل."),
        deed(2, "الاستغفار مئة مرة", "عدّها على السبحة أو بأصابعك في أي وقت من اليوم."),
        deed(3, "الصلاة على النبي ﷺ مئة مرة", "اجعلها بين الظهر والعصر أو في طريقك."),
        deed(4, "الدعاء للوالدين", "ادعُ لهما بما تحب أن يُدعى لك به."),
        deed(5, "مكالمة قريب", "اتصل بقريب لم تسأل عنه منذ أسبوع أو أكثر."),
        deed(6, "صدقة اليوم", "أي مبلغ، ولو كان صغيرًا، أخرجه اليوم."),
        deed(7, "إفطار صائم", "أرسل إفطارًا أو ساهم فيه."),
        deed(8, "سقاية ماء", "اسقِ من حولك ماءً باردًا."),
        deed(9, "إماطة الأذى", "أزل شيئًا يؤذي المارة عن طريقك."),
        deed(10, "مساعدة محتاج", "اسأل جارًا أو زميلًا هل يحتاج شيئًا اليوم."),
        deed(11, "زيارة مريض", "زُر مريضًا تعرفه، أو اسأل عنه."),
        deed(12, "صلاة الضحى", "ركعتان بعد شروق الشمس."),
        deed(13, "قيام الليل", "ركعتان قبل الفجر."),
        deed(14, "قراءة حزب من القرآن", "ورد ثابت لا تتركه اليوم."),
        deed(15, "حفظ آية جديدة", "احفظ آية وردّدها في صلاتك."),
        deed(16, "تعليم طفل آية", "علّم طفلًا آية واحدة بمعناها."),
        deed(17, "صلاة الوتر", "لا تتركها الليلة."),
        deed(18, "السنن الرواتب", "صلِّ السنن قبل الفرائض وبعدها."),
        deed(19, "أذكار الصباح", "اقرأها كاملة بعد الفجر."),
        deed(20, "أذكار المساء", "اقرأها كاملة بعد العصر."),
        deed(21, "الصمت عن الغيبة", "لا تذكر أحدًا اليوم بما يكره."),
        deed(22, "كف اللسان", "لا تجادل ولا ترفع صوتك اليوم."),
        deed(23, "إصلاح بين متخاصمين", "قرّب بين اثنين بينهما شيء."),
        deed(24, "إفشاء السلام", "ابدأ بالسلام على من لقيت."),
        deed(25, "السؤال عن جار", "اطرق باب جارك واسأل عنه."),
        deed(26, "إهداء طعام", "أهدِ طبقًا لجار أو زميل."),
        deed(27, "تحضير الإفطار لأهل بيتك", "حضّر إفطار أهلك بنفسك."),
        deed(28, "خدمة في البيت", "تولَّ عملًا في البيت بلا أن يُطلب منك."),
        deed(29, "بر الوالدين", "خدمة أو زيارة أو كلمة طيبة لهما."),
        deed(30, "الدعاء للمسلمين", "ادعُ لمن لا تعرفه من المسلمين."),
        deed(31, "تدبر آية", "اقرأ تفسير آية واحدة وافهم معناها."),
        deed(32, "التفكر في خلق الله", "تأمل صفحة من السماء دقيقة بقلب حاضر."),
        deed(33, "ترك معصية تعرفها", "ابتعد اليوم عن ذنب تعرفه في نفسك."),
        deed(34, "ساعة بلا هاتف", "اترك هاتفك ساعة كاملة واقضها فيما ينفع."),
        deed(35, "المشي إلى المسجد", "امشِ إلى صلاة واحدة على الأقل."),
        deed(36, "صلاة في جماعة", "صلِّ فرضًا في المسجد إن أمكن."),
        deed(37, "جلسة استغفار", "دقيقتان بينك وبين نفسك، تستغفر وتتوب."),
        deed(38, "شكر نعمة", "اكتب ثلاث نعم أنعم الله بها عليك."),
        deed(39, "دعاء عند الإفطار", "لا تدع إفطارك يمر بلا دعاء."),
        deed(40, "إطعام جائع", "ابحث اليوم عن محتاج حقيقي وأطعمه."),
        deed(41, "دعم يتيم", "تبرع أو ساهم في كفالة يتيم."),
        deed(42, "نصرة مظلوم", "كلمة حق أو مساعدة عملية لمن يُظلم."),
        deed(43, "السؤال عن صديق غائب", "اسأل عن صديق لم تره منذ مدة."),
        deed(44, "إكرام ضيف", "ادعُ أحدًا إلى إفطارك."),
        deed(45, "الدعاء عند السحر", "قم قبل الفجر بدقائق وادعُ بما تريد."),
    )

    fun byId(id: String): Deed? = all.firstOrNull { it.id == id }

    private fun deed(number: Int, title: String, detail: String): Deed = Deed(
        id = "deed-" + number.toString().padStart(2, '0'),
        titleAr = title,
        detailAr = detail,
    )
}
