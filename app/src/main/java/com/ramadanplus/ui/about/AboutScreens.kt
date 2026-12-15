package com.ramadanplus.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import com.ramadanplus.core.design.Space
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.ramadanplus.core.design.CreamLine
import com.ramadanplus.ui.account.GuestAccountCard
import androidx.compose.ui.unit.dp

/** The pages under the account tab that are about the app itself. */
enum class AboutPage(val title: String, val tag: String) {
    Credits("الاعتمادات والمصادر", "screen_credits"),
    Privacy("سياسة الخصوصية", "screen_privacy"),
    Terms("شروط الاستخدام", "screen_terms"),
}

/**
 * Credits, privacy and terms.
 *
 * Written to describe what this build actually does, not what a Quran app usually does: there is no
 * account, no server of ours, no analytics, no advertising, and nothing stored off the device. The
 * text names the services the app really contacts, because the recitation audio and the word
 * timings are theirs and their terms require credit.
 */
@Composable
fun AboutScreen(page: AboutPage, onBack: () -> Unit) {
    val sections = when (page) {
        AboutPage.Credits -> creditSections
        AboutPage.Privacy -> privacySections
        AboutPage.Terms -> termsSections
    }
    Column(modifier = Modifier.fillMaxSize().testTag(page.tag)) {
        // Back sits above the text, not under it: these pages are long enough that a button at the
        // end would mean scrolling through the whole terms to leave.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("about_back")) {
                Text("رجوع")
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            sections.forEach { section ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = section.heading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        section.lines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            HorizontalDivider()
        }
    }
}

internal data class Section(val heading: String, val lines: List<String>)

internal val creditSections = listOf(
    Section(
        "النص القرآني",
        listOf(
            "نص عثماني وتقسيم الصفحات والأجزاء من مشروع تنزيل (Tanzil)، الإصدار 1.1، بموجب رخصة المشاع الإبداعي CC BY 3.0.",
            "النص مضمَّن داخل التطبيق كما هو، دون تعديل، ويعمل دون اتصال بالإنترنت.",
            "tanzil.net",
        ),
    ),
    Section(
        "التلاوات الصوتية",
        listOf(
            "تُبَثّ التلاوات من ثلاث جهات: AlQuran Cloud عبر cdn.islamic.network، وeveryayah.com، وتسجيلات Quran Foundation عبر audio.qurancdn.com وquranicaudio.com.",
            "حقوق التلاوات لأصحابها من القرّاء. لا يجوز استخراجها من التطبيق ولا إعادة نشرها.",
        ),
    ),
    Section(
        "الأذان",
        listOf(
            "أذان المغرب من المسجد الحرام، ٢٥ فبراير ٢٠١٢، تصوير 3omar Faruq، بموجب رخصة المشاع الإبداعي CC BY 3.0.",
            "commons.wikimedia.org/wiki/File:Maghrib_Adhan_at_the_Masjid_al_Haram,_Mecca_-_25_Feb,_2012.webm",
            "«أذان جميل» بقلم Adam-synagda، ملكية عامة CC0 1.0، ولا شروط نَسب عليه، والنَسب مذكور هنا اعترافًا به.",
            "commons.wikimedia.org/wiki/File:Beautiful_adhan.ogg",
            "أذان من المسجد الحرام، ٢١ يناير ٢٠١٣، تصوير Seyfula Islam، بموجب رخصة المشاع الإبداعي CC BY 3.0.",
            "commons.wikimedia.org/wiki/File:Adhan,_Great_Mosque_of_Mecca_-_Jan_21,_2013.webm",
            "نصوص الرخصتين: creativecommons.org/licenses/by/3.0 و creativecommons.org/publicdomain/zero/1.0",
            "التسجيلات مضمَّنة في التطبيق بصيغة Opus بعد قصّها عند نهاية الأذان، ولم يُعدَّل صوتها.",
        ),
    ),
    Section(
        "صفحة المصحف المطبوعة",
        listOf(
            "تقسيم أسطر الصفحة يُجلب من واجهة Quran Foundation (api.quran.com) لصفحة واحدة عند فتحها، ويُحفظ على الجهاز مدة لا تزيد على أسبوع.",
            "المحتوى مقدَّم من Quran Foundation (quran.foundation) ولا يُعاد نشره خارج التطبيق. عند تعذّر الجلب يظهر النص العثماني من تنزيل.",
        ),
    ),
    Section(
        "توقيتات الكلمات",
        listOf(
            "توقيتات الكلمات تأتي من واجهة Quran Foundation العامة، وتُستخدم لتظليل الكلمة أثناء التلاوة عند توفرها.",
            "عند تعذّر جلبها يُظلَّل الآية كاملة، ويبقى الصوت يعمل.",
        ),
    ),
    Section(
        "الخط",
        listOf(
            "صفحة المصحف المطبوعة تُعرض بخط KFGQPC HAFS Uthmanic Script (الإصدار 0.18) من مجمع الملك فهد لطباعة المصحف الشريف، مضمَّن كما هو دون تعديل بموجب رخصته (استخدام ونسخ وتوزيع مجاني، دون بيع أو تعديل)، ونص الرخصة مرفق مع التطبيق.",
            "خط أميري قرآن (Amiri Quran) بموجب رخصة الخطوط الحرة SIL Open Font License 1.1، ونص الرخصة مرفق مع التطبيق.",
        ),
    ),
    Section(
        "مواقيت الصلاة",
        listOf(
            "تُحسب على الجهاز بمكتبة Adhan (رخصة MIT)، بزوايا الهيئة المصرية العامة للمساحة (19.5 و17.5 درجة).",
        ),
    ),
    Section(
        "ما لا تنشره جهاته",
        listOf(
            "everyayah.com لا ينشر شروط استخدام. أُدرجت تلاواته بقرار من صاحب التطبيق، ويُراجع القرار إذا أصبح التطبيق تجاريًا.",
        ),
    ),
)

internal val privacySections = listOf(
    Section(
        "حساب ضيف، ومفيش إيميل",
        listOf(
            "التطبيق بيعمل حساب ضيف مرة واحدة على الموبايل ده، من غير إيميل ومن غير كلمة سر، عشان " +
                "الأصدقاء والجروبات والهدايا والمساعد يشتغلوا.",
            "المواقيت والأذان والأذكار والأعمال كلها على الموبايل، وشغالة من غير حساب ومن غير إنترنت.",
            "الأذان اللي بتضيفه من موبايلك بيفضل على الموبايل، ومش بيتبعت لأي مكان.",
        ),
    ),
    Section(
        "ما يُحفظ على جهازك",
        listOf(
            "اختياراتك: القارئ المختار، ووضع التعلم، وعدد التكرار، وصوت الأذان اللي اخترته، " +
                "ومواقيت الصلاة المحسوبة على الجهاز.",
            "جلسة الحساب: رمز الدخول بتاع حساب الضيف، محفوظ في مخزن التطبيق الخاص. مش مشفّر تشفيرًا " +
                "إضافيًا، ومفيش تطبيق تاني يقدر يقراه.",
            "ملف الأذان اللي تضيفه بيتنسخ جوّه التطبيق، ومش بيتبعت لأي مكان.",
            "الاختيارات دي مش بتتبعت للسيرفر.",
        ),
    ),
    Section(
        "ما يُطلب من الإنترنت",
        listOf(
            "ملفات التلاوة وتوقيتات الكلمات، وعند الاستماع فقط، من cdn.islamic.network أو " +
                "everyayah.com أو audio.qurancdn.com أو quranicaudio.com أو api.quran.com.",
            "سيرفر رمضان بلس (على workers.dev) لما تستخدم الأصدقاء أو الجروبات أو المحادثات أو " +
                "الهدايا أو المساعد. المواقيت والأذان والأذكار والأعمال مش محتاجة السيرفر خالص.",
            "كل جهة من دول بتشوف عنوان IP الخاص بك كما في أي طلب ويب عادي.",
        ),
    ),
    Section(
        "لا إعلانات ولا تتبع",
        listOf(
            "لا إعلانات، ولا أدوات تحليل، ولا تتبع، ولا بيع بيانات، ولا مشاركة مع أي طرف آخر.",
        ),
    ),
    Section(
        "الحذف",
        listOf(
            "حذف التطبيق يحذف كل ما حفظه على جهازك، بما فيه ملف الأذان اللي أضفته.",
            "حساب الضيف نفسه موجود على السيرفر، فحذف التطبيق مش بيحذفه. طلب حذف الحساب لسه مش " +
                "متاح من جوّه التطبيق، وده مكتوب هنا بدل ما يُسكت عنه.",
        ),
    ),
    Section(
        "التغييرات",
        listOf(
            "الصفحة دي بتتحدّث مع كل نسخة بتحتاج حساب أو مزامنة. آخر تحديث: ١١ ديسمبر ٢٠٢٦، لما اتضاف " +
                "حساب الضيف والأصدقاء والجروبات والهدايا والمساعد.",
        ),
    ),
)

internal val termsSections = listOf(
    Section(
        "الاستخدام",
        listOf(
            "التطبيق مجاني للاستخدام الشخصي.",
        ),
    ),
    Section(
        "النص القرآني",
        listOf(
            "لا يُعدَّل نص القرآن ولا يُعرض بطريقة تُحرّف معناه.",
        ),
    ),
    Section(
        "التلاوات",
        listOf(
            "التلاوات ملك لأصحابها. لا يجوز استخراجها من التطبيق ولا إعادة نشرها.",
            "قد تتوقف تلاوة أو يُزال قارئ إذا طلب صاحب الحق ذلك.",
        ),
    ),
    Section(
        "الخدمات الخارجية",
        listOf(
            "الصوت والتوقيتات تعتمد على خدمات خارجية قد تنقطع، والأصدقاء والجروبات والهدايا والمساعد " +
                "يعتمدوا على سيرفر رمضان بلس وقد يكون مش قادر يسجّل مؤقتًا.",
            "النص القرآني والمواقيت والأذان والأذكار والأعمال يعملوا دون اتصال.",
        ),
    ),
    Section(
        "دون ضمان",
        listOf(
            "يُقدَّم التطبيق كما هو، دون ضمان لعمل الخدمات الخارجية أو لخلوّه من الأخطاء.",
        ),
    ),
)

/** The account tab: what is built so far, plus the three pages about the app itself. */
@Composable
fun AccountScreenContent(
    onOpenPage: (AboutPage) -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenGifts: () -> Unit,
    onOpenExtras: () -> Unit,
    onOpenIdentity: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenCards: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenWird: () -> Unit,
    onOpenRewards: () -> Unit,
    onOpenEmailAccount: () -> Unit,
    onOpenBackup: () -> Unit,
    /** The accounts flow: welcome, country, phone, code. Defaulted so nothing that builds this
     *  screen has to know about it; the app's own shell passes the real navigation. */
    onOpenOnboarding: () -> Unit = {},
    /** The look: the palette and the accent, which is a sheet rather than a page. */
    onOpenTheme: () -> Unit = {},
    signedInAsEmail: Boolean = false,
    onSignOut: (allDevices: Boolean) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .testTag("screen_account"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "حسابي",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Text(
                text = "من هنا تفتح المساعد والأصدقاء والمجموعات والمحادثات والهدايا والحاجات الصغيرة " +
                    "(إذاعة القرآن، ملاحظاتك، منظم رمضان، مفاجأة اليوم، البحث الصوتي)، وتعرف حالة حسابك.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        // The state of the account, before the things that live in it: a person should not read five
        // links and only then find out whether they are signed in.
        GuestAccountCard()
        // The assistant is the one feature on this tab that is a real screen already. It is not
        // listed with the pages below because it is not a page about the app: it talks to the
        // server and needs a session, and the screen says so itself when there is none.
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(
                onClick = onOpenAssistant,
                modifier = Modifier.fillMaxWidth().testTag("account_row_assistant"),
            ) {
                Text(
                    text = "المساعد",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        // Grouped, because eleven identical cards in one column is a list a person has to read
        // rather than scan: nothing said which row belonged with which. The headings are the four
        // things a person comes here for, and the rows inside each one are the same screens as
        // before, with the same tags.
        // Not «حسابك»: the account card above already carries that heading, and two of them read as
        // two different things when they are the same thing.
        AccountSection(titleAr = "هويتك ومكافآتك") {
            // First, because without it nobody can find you: your username and the code you hand out.
            AccountRow(tag = "account_row_identity", label = "اسم المستخدم وكود الصديق", onClick = onOpenIdentity, first = true)
            // The prompt asks for an account by email beside the guest account. The guest account is
            // the default and this is the door to the other one.
            AccountRow(tag = "account_row_email", label = "حساب بالبريد الإلكتروني", onClick = onOpenEmailAccount)
            // The phone door, and the one the prompt asks for first: a welcome screen, a country, a
            // number and a code. It sits above the email door in the list because it is the way most
            // people will come in.
            AccountRow(tag = "account_row_phone", label = "حساب برقم الموبايل", onClick = onOpenOnboarding)
            // The one thing that makes a wipe survivable: the app's own state, out to a file and back.
            AccountRow(tag = "account_row_backup", label = "نسخة احتياطية", onClick = onOpenBackup)
            // The two account switches the server keeps: the number shown to friends, and the read
            // receipts. They are account settings, so they follow the person to another phone.
            AccountRow(tag = "account_row_privacy", label = "الخصوصية", onClick = onOpenPrivacy)
            // The points, the badges, the certificates, the titles and the frames.
            AccountRow(tag = "account_row_rewards", label = "المكافآت والنقاط", onClick = onOpenRewards)
            // Only for an account that has a password to forget. A guest has nothing to come back
            // to, so a sign-out row there would end the only session the phone has and read as a bug.
            if (signedInAsEmail) SignOutRow(onSignOut = onSignOut)
        }
        // The four social screens, in the contract's own row names. Each one is a real screen
        // talking to the deployed service; none of them is a placeholder.
        AccountSection(titleAr = "الأصدقاء والمحادثات") {
            AccountRow(tag = "account_row_friends", label = "الأصدقاء", onClick = onOpenFriends, first = true)
            AccountRow(tag = "account_row_groups", label = "المجموعات", onClick = onOpenGroups)
            AccountRow(tag = "account_row_chat", label = "المحادثات", onClick = onOpenChat)
            AccountRow(tag = "account_row_gifts", label = "الهدايا", onClick = onOpenGifts)
        }
        // The Phase 13 extras, on one screen behind one row. They are not separate rows here: the tab
        // would then be a list of everything, and the hub is where they are named and explained.
        AccountSection(titleAr = "رمضانيات") {
            AccountRow(tag = "account_row_cards", label = "بطاقات المعايدة", onClick = onOpenCards, first = true)
            AccountRow(tag = "account_row_family", label = "تحدي العيلة", onClick = onOpenFamily)
            AccountRow(tag = "account_row_wird", label = "الورد القرآني", onClick = onOpenWird)
            AccountRow(tag = "account_row_extras", label = "المزيد", onClick = onOpenExtras)
        }
        // The look, in its own section: it is the one row here that changes the app rather than
        // opening a page about it, and burying it under «عن التطبيق» would read as documentation.
        AccountSection(titleAr = "شكل التطبيق") {
            AccountRow(tag = "account_row_theme", label = "المظهر", onClick = onOpenTheme, first = true)
        }
        AccountSection(titleAr = "عن التطبيق") {
            // The same rows as the groups above: these three pages are doors like the rest, and a
            // separate card each made the last group read as a different kind of thing.
            AboutPage.entries.forEachIndexed { index, page ->
                AccountRow(
                    tag = "about_row_${page.name.lowercase()}",
                    label = page.title,
                    onClick = { onOpenPage(page) },
                    first = index == 0,
                )
            }
        }
        Text(
            text = "النص القرآني داخل التطبيق ويعمل دون اتصال. الصوت يحتاج إنترنت.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.Start),
        )
    }
}

/**
 * One group of rows on the account tab, under the heading that says what they have in common.
 *
 * The heading is deliberately small and quiet: it is a signpost, not a title competing with «حسابي»
 * at the top of the screen.
 */
@Composable
private fun AccountSection(titleAr: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("account_section_$titleAr"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Quiet grey, not gold: the approved frame sets these as signposts above the sheet, and gold
        // on every heading competed with «حسابي» at the top of the screen.
        Text(
            text = titleAr,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // One sheet per group with a rule between the rows. A card per row made the tab a stack of
        // boxes: eleven objects of the same weight, so nothing said where a group started.
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) { content() }
        }
    }
}

/**
 * Signing out, with the one question worth asking first.
 *
 * The dialog says what stays and what goes before anything happens: the progress on this phone stays,
 * the session ends, and the person can sign back in from the same screen. Nothing on the server is
 * deleted - that is a separate screen with its own confirmation.
 */
@Composable
private fun SignOutRow(onSignOut: (allDevices: Boolean) -> Unit) {
    var asking by remember { mutableStateOf(false) }
    AccountRow(tag = "account_row_sign_out", label = "تسجيل الخروج", onClick = { asking = true })
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("تسجيل الخروج؟") },
            text = {
                // Two doors, because they answer different questions. "This phone" is the everyday
                // one and keeps the account signed in elsewhere; "every device" is what a person
                // needs when the phone is gone or the number changed. Signing out never deletes
                // anything: the khatma, the adhkar counters and the points stay with the account.
                Column {
                    Text("تقدمك في الختمة والأذكار والنقاط يبقى مع حسابك، وتقدر تدخل تاني من نفس الشاشة.")
                    Text(
                        "لو خرجت من كل الأجهزة، هتحتاج تدخل بكود جديد على كل واحد منهم.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.xs),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { asking = false; onSignOut(false) },
                    modifier = Modifier.testTag("account_sign_out_confirm"),
                ) { Text("الجهاز ده") }
            },
            dismissButton = {
                Column {
                    TextButton(
                        onClick = { asking = false; onSignOut(true) },
                        modifier = Modifier.testTag("account_sign_out_all"),
                    ) { Text("كل الأجهزة") }
                    TextButton(onClick = { asking = false }) { Text("إلغاء") }
                }
            },
        )
    }
}

/** One full-width row on the account tab: a card with a label and nothing else to guess at. */
@Composable
private fun AccountRow(tag: String, label: String, onClick: () -> Unit, first: Boolean = false) {
    // The rule sits above the row it separates, and the first row in a sheet has none: a line at the
    // top of the card would read as a border on the card itself.
    if (!first) {
        HorizontalDivider(thickness = 1.dp, color = CreamLine, modifier = Modifier.padding(horizontal = 16.dp))
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        // A chevron and a tighter row. The 0.6 screenshot showed nine full-width cards each holding
        // one line of text and nothing else: a column that reads as labels rather than as doors, and
        // long enough that the extras never appeared above the fold. The chevron is the smallest
        // honest signal that a row opens something, and the tighter padding puts two more rows on
        // the first screen.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag(tag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "‹",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
