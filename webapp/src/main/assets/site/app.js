
const CONFIG = {
  appName: "رمضان بلس",          // اسم التطبيق
  userName: "",                  // فاضي لحد ما المستخدم يكتبه — مفيش اسم افتراضي يتقدّم كأنه بتاعه
  colors: {                      // ألوان الوضع الليلي
    bg: "#080d1c",               // لون الخلفية
    glow: "#18234c",             // التوهج أعلى الشاشة
    gold: "#e8c268",             // الذهبي الأساسي
    goldSoft: "#f7e3ab",         // ذهبي فاتح للنصوص المهمة
    text: "#eef2fa",             // لون النص
    muted: "#9aa8c4"             // لون النص الثانوي
  },
  points: {                      // قيم النقاط (من المواصفات)
    quranPage: 5,                // صفحة قرآن
    morningAdhkar: 10,           // أذكار الصباح
    eveningAdhkar: 10,           // أذكار المساء
    dailyDeed: 15,               // إكمال أعمال اليوم
    wrd: 20,                     // إكمال الورد
    fajr: 25,                    // سجل الفجر
    khatma: 200,                 // إكمال الختمة
    afterPrayer: 5,              // أذكار بعد الصلاة
    tasbihRound: 2,              // دورة سبحة كاملة
    dua: 2                       // دعاء
  },
  wrdGoal: 20,                   // هدف الورد اليومي (صفحات)
  khatmaPages: 604,              // صفحات الختمة الكاملة
  defaultCity: "auto",           // "auto" لموقعك أو اسم مدينة من DATA.cities
  calculationMethod: 5,          // 5 = الهيئة المصرية
  school: 0,                     // 0 شافعي · 1 حنفي (العصر)
  suhoorMinutesBeforeFajr: 30,   // تنبيه السحور قبل الفجر بكام دقيقة
  iftarMinutesBeforeMaghrib: 5,  // تنبيه الإفطار قبل المغرب بكام دقيقة
  features: {                    // مفتاح تشغيل/إيقاف لكل ميزة
    quranOnline: true,           // القرآن من الإنترنت
    adhanSound: true,            // صوت الأذان
    reminders: true,             // تنبيهات السحور والإفطار
    zakatCalculator: true,       // حاسبة زكاة الفطر
    darkModeToggle: true,        // زرار الوضع النهاري
    prayerCrossCheck: true,      // تحقق خارجي اختياري (مايغيّرش المواقيت)
    social: false                // العائلة والجروبات والشات — مقفول بقرار أحمد، الكود زي ما هو
  },
  city: {
    levels: [
      { name:"بداية الرحلة",  desc:"بوابة المدينة — من هنا تبدأ الحكاية.", need:{} },
      { name:"شارع الفوانيس", desc:"أول ما تقرأ، الفوانيس بتولّع واحدة واحدة.", need:{ pages:10 } },
      { name:"حي الخير",      desc:"حي الأعمال الصالحة — كل عمل بيكبّر الحي.", need:{ deeds:15 } },
      { name:"ساحة المسجد",   desc:"ساحة الأذكار — صباح ومساء.", need:{ morning:3, evening:3 } },
      { name:"حديقة رمضان",   desc:"جنينة الورد والفجر.", need:{ wird:5, fajr:3 } },
      { name:"مدينة النور",   desc:"آخر مرحلة — نور على نور.", need:{ pages:100, deeds:60, challenges:5 } }
    ]
  },
  api: {
    prayer: "https://api.aladhan.com/v1",   // مصدر المواقيت
    quran: "https://api.alquran.cloud/v1",  // مصدر القرآن
    quranEdition: "quran-simple"            // نسخة النص القرآني
  }
};

const TXT = {
  tabs: { home:"الرئيسية", city:"المدينة", quran:"القرآن", worship:"العبادات", challenges:"التحديات",
          more:"المزيد", account:"حسابي", assistant:"المساعد", dhikr:"رفيق الذكر" },
  common: { loading:"جارٍ التحميل...", back:"رجوع", retry:"حاول تاني", points:"نقطة", minute:"دقيقة" },
  home: {
    morningGreeting:"صباح الخير", eveningGreeting:"مساء الخير", hello:"أهلاً",
    nextPrayer:"الصلاة القادمة", tomorrow:"بكرة", remaining:"باقي حتى الأذان",
    myLocation:"موقعي", fetchingTimes:"جارٍ جلب المواقيت...",
    noTimes:"تعذّر جلب المواقيت — اختار مدينتك من حسابي",
    yourPoints:"نقاطك", level:"المستوى", toNext:"باقي {n} نقطة للمستوى التالي", topLevel:"أعلى مستوى",
    wrdToday:"ورد اليوم", pages:"صفحة", addPage:"+ صفحة", openWrd:"افتح الورد",
    prayersToday:"صلوات اليوم", adhkar:"الأذكار والسبحة", deeds:"أعمال اليوم",
    fajrCard:"سجل الفجر", recordFajr:"سجّل فجر النهاردة",
    iftarIn:"الإفطار بعد", suhoorIn:"السحور بعد", streak:"أيام متتابعة"
  },
  quran: {
    title:"القرآن والورد", wrd:"ورد اليوم", wrdDone:"تم ورد اليوم — جزاك الله خيرًا",
    wrdHint:"كمّل {n} صفحة وخد {p} نقطة", khatma:"الختمة", khatmaDone:"مبروك! تممت الختمة",
    search:"ابحث في القرآن", searchHint:"اكتب كلمة وابحث", results:"نتائج البحث",
    noResults:"مفيش نتائج", suras:"السور", continueReading:"كمّل من حيث وقفت",
    bookmark:"حفظ الموضع", bookmarked:"تم حفظ الموضع", ayahs:"آية",
    meccan:"مكية", medinan:"مدنية", closeSurah:"إغلاق السورة",
    loadError:"تعذّر تحميل السورة — اتأكد من النت"
  },
  worship: {
    title:"العبادات", morning:"أذكار الصباح", evening:"أذكار المساء", after:"بعد الصلاة",
    duas:"أدعية", tasbih:"السبحة", calendar:"التقويم والزكاة",
    tapToCount:"اضغط الذكر لعدّه", target:"الهدف", total:"الإجمالي", reset:"تصفير",
    doneList:"تم! خدت {p} نقطة", saved:"تم الحفظ",
    hijriToday:"التاريخ الهجري", ramadanDay:"يوم {n} من رمضان", lastTen:"العشر الأواخر",
    oddNights:"الليالي الوترية", qadrReminder:"ليلة القدر في الوتر من العشر الأواخر",
    zakat:"حاسبة زكاة الفطر", persons:"عدد الأفراد", pricePerPerson:"سعر الفرد",
    totalZakat:"الإجمالي", zakatHint:"السعر تحدده دار الإفتاء كل سنة"
  },
  challenges: {
    title:"التحديات", deeds:"أعمال اليوم", progress:"{d} من {t}", another:"بدّل",
    deedDone:"خلصت أعمال اليوم — خدت {p} نقطة",
    fajrTitle:"سجل الفجر", fajrDays:"أيام المشاركة", fajrRecorded:"تم تسجيل فجر النهاردة — {p} نقطة",
    fajrAlready:"مسجل النهاردة بالفعل", fajrHonest:"التسجيل بأمانتك، التطبيق مش بيتحقق من الصلاة",
    badges:"أوسمة الفجر", history:"سجل التسجيل"
  },
  account: {
    title:"حسابي", level:"المستوى", points:"إجمالي النقاط", streak:"أيام متتابعة",
    badges:"الأوسمة", history:"سجل النقاط", noHistory:"لسه مفيش نقاط متزامنة",
    settings:"الإعدادات", city:"المدينة", autoCity:"استخدم موقعي (مرة واحدة)", method:"طريقة الحساب",
    school:"مذهب العصر", shafi:"شافعي", hanafi:"حنفي", adhan:"صوت الأذان", test:"تجربة الصوت",
    suhoorAlert:"تنبيه السحور", iftarAlert:"تنبيه الإفطار", darkMode:"الوضع النهاري",
    refreshTimes:"تحديث المواقيت", backup:"نزّل نسخة احتياطية", reset:"تصفير البيانات",
    resetConfirm:"متأكد؟ هتتمسح كل النقاط", copied:"تم النسخ",
    notifNote:"التنبيهات بتشتغل والتطبيق مفتوح. إشعارات النظام والتطبيق مقفول محتاجة تثبيت التطبيق على الشاشة الرئيسية: أندرويد من ⋮ ← تثبيت التطبيق، وآيفون من المشاركة ← إضافة إلى الشاشة الرئيسية."
  },
  city: {
    title:"المدينة الرمضانية", open:"ادخل المدينة", stage:"مرحلتك الحالية",
    stages:"مراحل مفتوحة", mapAlt:"خريطة المدينة الرمضانية",
    statusOpen:"مفتوحة", locked:"مقفولة", needTitle:"المطلوب", doneTitle:"اللي عملته", of:"من",
    firstLevel:"المرحلة دي مفتوحة من أول لحظة — ابدأ من هنا.",
    opened:"المرحلة دي مفتوحة — كل عمل صالح بيقرّبك للمرحلة اللي بعدها.",
    lockedHint:"لسه مقفولة — كمّل المطلوب فوق وبتفتح لوحدها.",
    noteTitle:"قبل ما تبدأ", noteOk:"تمام",
    noteBody:"المراحل دي للتشجيع بس. النقاط مش مقياس للتقوى ولا للقبول عند الله — ربنا أعلم باللي في القلوب.",
    legendTitle:"إزاي المراحل بتفتح",
    legendBody:"كل مرحلة بتفتح لما تكمّل اللي قبلها واللي مطلوب فيها: صفحات القرآن، الأعمال الصالحة، أذكار الصباح والمساء، الورد، الفجر، والتحديات اليومية. الفانوس بينوّر لما مرحلته تفتح.",
    disclaimer:"النقاط للتشجيع بس، مش مقياس ديني.",
    homeDone:"فتحت كل المراحل — ربنا يتقبل منك.",
    modeRamadan:"المدينة شغالة بوضع رمضان — كل عمل بيلوّن فانوس.",
    modeYear:"برّه رمضان المدينة بتستعد — أعمالك بتتجمع لحد رمضان الجاي.",
    justUnlocked:"فتحت مرحلة {n}",
    statPages:"صفحات قرآن", statDeeds:"أعمال صالحة", statMorning:"أيام أذكار الصباح",
    statEvening:"أيام أذكار المساء", statWird:"أيام الورد", statFajr:"أيام الفجر",
    statChallenges:"أيام التحديات",
    needOneLine:"يتفتح لما تكمّل:",
    goQuran:"روح للقرآن", goDeeds:"روح للتحديات", goAdhkar:"روح للأذكار",
    goWird:"روح للورد", goFajr:"سجّل فجر النهاردة", goChallenges:"روح للتحديات",
    tapHint:"دوس على أي مرحلة تشوف المطلوب منها."
  },
  mode: {
    ramadanTitle:"وضع رمضان", yearTitle:"الوضع العادي (غير رمضان)", on:"مفعّل", off:"استعداد",
    ramadanSub:"يوم {n} من رمضان · {d}",
    yearSub:"باقي {n} على رمضان · يبدأ {d}",
    lockedLine:"وضع رمضان مقفول دلوقتي — بيفتح {d} لوحده، ومش محتاج تفتحه بإيدك",
    label:"وضع التطبيق", auto:"تلقائي (حسب التاريخ الهجري)",
    forceRamadan:"رمضان دايمًا", forceYear:"باقي السنة دايمًا"
  },
  more: {
    title:"المزيد", open:"افتح",
    family:"العائلة", familySub:"أفراد البيت وأهدافهم — كله على الجهاز ده",
    daily:"رسالة اليوم", dailySub:"آية وحديث وفائدة وشرح — بتتغير كل يوم",
    charity:"باب الخير", charitySub:"سجل صدقاتك وأعمالك الحسنة على جهازك",
    planner:"مساعد التنظيم", plannerSub:"خطة لباقي يومك لحد %B",
    note:"كل الأقسام دي على جهازك، وبياناتك محفوظة محليًا."
  },
  daily: {
    title:"رسالة اليوم", verse:"آية اليوم", hadith:"حديث اليوم", fact:"فائدة", explain:"الشرح",
    save:"حفظ", saved:"محفوظة", share:"مشاركة", copied:"تم نسخ الرسالة",
    shareTitle:"رسالة اليوم من رمضان بلس",
    savedList:"الرسائل المحفوظة", noSaved:"لسه مفيش رسائل محفوظة — دوس «حفظ» على أي رسالة.",
    prev:"رسالة أمس", next:"رسالة بكرة", back:"رسالة النهاردة",
    shareFailed:"المشاركة مش مدعومة على المتصفح ده — جرّب النسخ",
    homeHint:"آية وحديث وفائدة النهاردة"
  },
  family: {
    title:"العائلة",
    intro:"مجموعة بينك وبين أهلك على الجهاز ده. كل واحد بيتسجل باسمه، والتقدم بيزيد لما أي حد يعمل حاجة.",
    privacy:"مفيش أرقام فلوس ولا بيانات شخصية هنا — أسماء وأهداف بس.",
    createTitle:"اعمل عيلة", namePh:"اسم العيلة (مثال: بيت أحمد)", create:"أنشئ العيلة",
    joinTitle:"انضم بكود", codePh:"الكود (٤ حروف أو أرقام)", memberPh:"اسمك", join:"انضم",
    codeLabel:"كود العيلة", codeHint:"الكود على الجهاز ده بس — للمشاركة اليدوية مع اللي تحب.",
    members:"الأعضاء", addMember:"أضف عضو", addMemberTitle:"عضو جديد", memberNamePh:"اسم العضو",
    add:"أضف", remove:"حذف", you:"أنت",
    dailyGoals:"أهداف النهاردة", weeklyGoals:"أهداف الأسبوع",
    achievements:"إنجازات البيت", noAchievements:"أول ما حد يخلص هدف، هيظهر هنا.",
    cheers:"كلمات التشجيع", cheer:"اكتب كلمة تشجيع", noCheers:"لسه مفيش كلمات — دوس «اكتب كلمة تشجيع».",
    created:"تم إنشاء العيلة", joined:"انضميت للمجموعة", memberAdded:"اتضاف الفرد",
    wrongCode:"مفيش مجموعة بالكود ده على الجهاز", needName:"اكتب اسم الأول",
    goalDone:"هدف مكتمل", leave:"امسح العيلة", leaveConfirm:"تمسح العيلة؟ الأفراد والأهداف والتقدم بيتشالوا.",
    optional:"المشاركة اختيارية — لو مش عايز، اطلع براحتك ومفيش أي حاجة بتتأثر.",
    progressOf:"{a} من {b}", days:"أيام", membersCount:"{n} أعضاء",
    credit:"سجّل", doneBy:"آخر تسجيل باسم"
  },
  charity: {
    title:"باب الخير",
    intro:"سجّل أي عمل خير عملته. السجل على جهازك، ومش بيتنشر لحاله.",
    type:"نوع العمل", note:"ملاحظة (اختياري)", notePh:"مثال: ساعدت جارنا في مشوار",
    date:"التاريخ", save:"سجّل العمل", saved:"اتسجل — ربنا يتقبل",
    total:"إجمالي الأعمال", thisMonth:"الشهر ده", log:"السجل", empty:"لسه مفيش أعمال مسجلة.",
    monthly:"سجل الشهور", noDate:"بدون تاريخ", delete:"حذف", deleted:"اتحذف",
    noMoney:"مفيش خانة مبالغ — العمل نفسه هو اللي بيتسجل، والأرقام المالية مش بتظهر لحاجة.",
    types:{ sadaqa:"صدقة", help:"مساعدة", food:"إطعام", kin:"صلة رحم", volunteer:"تطوع" }
  },
  planner: {
    title:"مساعد تنظيم رمضان",
    intro:"اختار أهدافك، وهو يوزّع الباقي على الوقت لحد %B. مفيش لوم ولا ضغط.",
    goals:"أهدافك", quran:"صفحات قرآن", adhkar:"أذكار (صباح/مساء)", deeds:"أعمال صالحة",
    remaining:"الباقي عليك", left:"باقي", doneAll:"خلصت كل حاجة النهاردة — ربنا يتقبل.",
    plan:"خطة لحد %B", maghrib:"المغرب", rebuild:"رتّب الخطة من جديد",
    notEnough:"الوقت مش كافي — ابدأ لما تفضى.",
    editHint:"تقدر تعدّل الأرقام في أي وقت، والخطة بتتظبط لوحدها.",
    addTask:"مهمة من عندك", taskPh:"اسم المهمة", minutes:"دقايق", add:"أضف", remove:"شيل",
    noTime:"الوقت ضيق شوية — خد اللي تقدر عليه، والباقي على راحتك بعد %B.",
    custom:"مهامك", gentle:"الخطة اقتراح مش التزام. لو اليوم مشي غير كده، مفيش مشكلة.",
    pages:"صفحة", sets:"مجموعة", deedsUnit:"عمل", until:"لحد", now:"من دلوقتي",
    pageTask:"صفحة قرآن", adhkarTask:"أذكار", deedTask:"عمل صالح", more:"و{n} مهمة كمان",
    planDone:"تم", planUndo:"رجّع"
  }

};


const PRAYER_METHODS = [
  { id: 5,  n: "الهيئة المصرية العامة للمساحة", fajr: 19.5, isha: 17.5 },
  { id: 4,  n: "أم القرى — مكة", fajr: 18.5, isha: 90 },
  { id: 3,  n: "رابطة العالم الإسلامي", fajr: 18, isha: 17 },
  { id: 2,  n: "الجمعية الإسلامية بأمريكا الشمالية", fajr: 15, isha: 15 },
  { id: 1,  n: "جامعة العلوم الإسلامية بكراتشي", fajr: 18, isha: 18 },
  { id: 8,  n: "منطقة الخليج", fajr: 19.5, isha: 90 },
  { id: 9,  n: "الكويت", fajr: 18, isha: 17.5 },
  { id: 10, n: "قطر", fajr: 18, isha: 90 },
  { id: 16, n: "دبي", fajr: 18.2, isha: 18.2 },
  { id: 13, n: "تركيا — ديانت", fajr: 18, isha: 17 },
  { id: 23, n: "الأردن", fajr: 18, isha: 18 },
  { id: 19, n: "الجزائر", fajr: 18, isha: 17 },
  { id: 21, n: "المغرب", fajr: 19, isha: 17 },
  { id: 18, n: "تونس", fajr: 18, isha: 18 }
];

function methodParams(id) {
  for (let i = 0; i < PRAYER_METHODS.length; i++) {
    if (PRAYER_METHODS[i].id === Number(id)) return PRAYER_METHODS[i];
  }
  return PRAYER_METHODS[0];
}

const DEG = Math.PI / 180;

function fixAngle(a) { return ((a % 360) + 360) % 360; }
function fixHour(h) { return ((h % 24) + 24) % 24; }

function julianDay(year, month, day) {
  let y = year, m = month;
  if (m <= 2) { y -= 1; m += 12; }
  const a = Math.floor(y / 100);
  const b = 2 - a + Math.floor(a / 4);
  return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + day + b - 1524.5;
}

function sunPosition(jd) {
  const d = jd - 2451545.0;
  const g = fixAngle(357.529 + 0.98560028 * d);
  const q = fixAngle(280.459 + 0.98564736 * d);
  const l = fixAngle(q + 1.915 * Math.sin(g * DEG) + 0.020 * Math.sin(2 * g * DEG));
  const e = 23.439 - 0.00000036 * d;
  const ra = fixHour(Math.atan2(Math.cos(e * DEG) * Math.sin(l * DEG), Math.cos(l * DEG)) / DEG / 15);
  return { declination: Math.asin(Math.sin(e * DEG) * Math.sin(l * DEG)) / DEG, equation: q / 15 - ra };
}

function solarNoon(jd, guess) {
  return fixHour(12 - sunPosition(jd + (guess || 0.5)).equation);
}

function angleTime(angle, lat, jd, guess, ccw) {
  const decl = sunPosition(jd + guess).declination;
  const noon = solarNoon(jd, guess);
  const cosH = (-Math.sin(angle * DEG) - Math.sin(decl * DEG) * Math.sin(lat * DEG)) /
    (Math.cos(decl * DEG) * Math.cos(lat * DEG));
  if (cosH > 1 || cosH < -1) return null;   /* الشمس ما بتوصلش للزاوية دي */
  const t = Math.acos(cosH) / DEG / 15;
  return noon + (ccw ? -t : t);
}

function asrTime(factor, lat, jd, guess) {
  const decl = sunPosition(jd + guess).declination;
  const angle = -Math.atan(1 / (factor + Math.tan(Math.abs(lat - decl) * DEG))) / DEG;
  return angleTime(angle, lat, jd, guess, false);
}

function tzOffsetHours(timeZone, utcMs) {
  try {
    const fmt = new Intl.DateTimeFormat("en-US", {
      timeZone: timeZone, hour12: false,
      year: "numeric", month: "2-digit", day: "2-digit",
      hour: "2-digit", minute: "2-digit", second: "2-digit"
    });
    const parts = fmt.formatToParts(new Date(utcMs));
    const get = function (type) {
      for (let i = 0; i < parts.length; i++) if (parts[i].type === type) return parts[i].value;
      return "0";
    };
    const asUtc = Date.UTC(Number(get("year")), Number(get("month")) - 1, Number(get("day")),
      Number(get("hour")) % 24, Number(get("minute")), Number(get("second")));
    return (asUtc - utcMs) / 3600000;
  } catch (error) {
    return -new Date(utcMs).getTimezoneOffset() / 60;
  }
}

function localHoursToInstant(year, month, day, hours, timeZone) {
  const h = Math.floor(hours);
  const m = Math.floor((hours - h) * 60 + 0.5);
  const base = Date.UTC(year, month - 1, day, 0, 0, 0) + (h * 60 + m) * 60000;
  let guess = base;
  for (let i = 0; i < 2; i++) {
    guess = base - tzOffsetHours(timeZone, guess) * 3600000;
  }
  return guess;
}

const CITY_TABLE = [
  { n: "القاهرة",        lat: 30.0444, lng: 31.2357, tz: "Africa/Cairo" },
  { n: "الجيزة",         lat: 30.0131, lng: 31.2089, tz: "Africa/Cairo" },
  { n: "الإسكندرية",     lat: 31.2001, lng: 29.9187, tz: "Africa/Cairo" },
  { n: "المنصورة",       lat: 31.0409, lng: 31.3785, tz: "Africa/Cairo" },
  { n: "طنطا",           lat: 30.7865, lng: 31.0004, tz: "Africa/Cairo" },
  { n: "الزقازيق",       lat: 30.5877, lng: 31.5020, tz: "Africa/Cairo" },
  { n: "أسيوط",          lat: 27.1809, lng: 31.1837, tz: "Africa/Cairo" },
  { n: "المنيا",         lat: 28.1099, lng: 30.7503, tz: "Africa/Cairo" },
  { n: "سوهاج",          lat: 26.5591, lng: 31.6957, tz: "Africa/Cairo" },
  { n: "قنا",            lat: 26.1551, lng: 32.7160, tz: "Africa/Cairo" },
  { n: "الأقصر",         lat: 25.6872, lng: 32.6396, tz: "Africa/Cairo" },
  { n: "أسوان",          lat: 24.0889, lng: 32.8998, tz: "Africa/Cairo" },
  { n: "بورسعيد",        lat: 31.2653, lng: 32.3019, tz: "Africa/Cairo" },
  { n: "الإسماعيلية",    lat: 30.5965, lng: 32.2715, tz: "Africa/Cairo" },
  { n: "السويس",         lat: 29.9668, lng: 32.5498, tz: "Africa/Cairo" },
  { n: "دمياط",          lat: 31.4165, lng: 31.8133, tz: "Africa/Cairo" },
  { n: "بني سويف",       lat: 29.0661, lng: 31.0994, tz: "Africa/Cairo" },
  { n: "الفيوم",         lat: 29.3084, lng: 30.8428, tz: "Africa/Cairo" },
  { n: "شرم الشيخ",      lat: 27.9158, lng: 34.3300, tz: "Africa/Cairo" },
  { n: "الغردقة",        lat: 27.2579, lng: 33.8116, tz: "Africa/Cairo" },
  { n: "مكة المكرمة",    lat: 21.4225, lng: 39.8262, tz: "Asia/Riyadh" },
  { n: "المدينة المنورة", lat: 24.4686, lng: 39.6142, tz: "Asia/Riyadh" },
  { n: "الرياض",         lat: 24.7136, lng: 46.6753, tz: "Asia/Riyadh" },
  { n: "جدة",            lat: 21.4858, lng: 39.1925, tz: "Asia/Riyadh" },
  { n: "دبي",            lat: 25.2048, lng: 55.2708, tz: "Asia/Dubai" },
  { n: "الدوحة",         lat: 25.2854, lng: 51.5310, tz: "Asia/Qatar" },
  { n: "الكويت",         lat: 29.3759, lng: 47.9774, tz: "Asia/Kuwait" },
  { n: "عمّان",          lat: 31.9539, lng: 35.9106, tz: "Asia/Amman" }
];

function deviceTimeZone() {
  try { return Intl.DateTimeFormat().resolvedOptions().timeZone || "Africa/Cairo"; }
  catch (error) { return "Africa/Cairo"; }
}

const FALLBACK_CITY = "قنا";

function cityByName(name) {
  for (let i = 0; i < CITY_TABLE.length; i++) if (CITY_TABLE[i].n === name) return CITY_TABLE[i];
  return null;
}

function distanceKm(aLat, aLng, bLat, bLng) {
  const R = 6371;
  const dLat = (bLat - aLat) * Math.PI / 180;
  const dLng = (bLng - aLng) * Math.PI / 180;
  const s = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(aLat * Math.PI / 180) * Math.cos(bLat * Math.PI / 180) *
    Math.sin(dLng / 2) * Math.sin(dLng / 2);
  return 2 * R * Math.asin(Math.min(1, Math.sqrt(s)));
}

function nearestCity(lat, lng) {
  let best = null;
  let bestKm = Infinity;
  CITY_TABLE.forEach(function (city) {
    const km = distanceKm(lat, lng, city.lat, city.lng);
    if (km < bestKm) { bestKm = km; best = city; }
  });
  return best ? { city: best, km: bestKm } : null;
}

function activePlace() {
  if (state.city === "auto") {
    const location = state.location;
    if (location && typeof location.lat === "number" && typeof location.lng === "number") {
      const near = nearestCity(location.lat, location.lng);
      if (near && near.km <= 120) {
        return { n: near.city.n, lat: near.city.lat, lng: near.city.lng, tz: near.city.tz || deviceTimeZone() };
      }
      return { n: "موقعك", lat: location.lat, lng: location.lng, tz: location.tz || deviceTimeZone() };
    }
    return null;
  }
  return cityByName(state.city) || cityByName(state.lastCity) || cityByName(FALLBACK_CITY);
}

function placeLabel() {
  const name = placeName();
  if (state.city === "auto" && state.citySource === "auto" && state.location) {
    return name + " · تلقائي من موقعك";
  }
  if (state.citySource === "fallback") {
    return state.lastCity ? name + " · آخر مدينة اخترتها" : name + " · افتراضي، اختار مدينتك";
  }
  return name;
}

function useFallbackCity() {
  state.citySource = state.lastCity ? "manual" : "fallback";
  saveState();
  const place = cityByName(state.lastCity) || cityByName(FALLBACK_CITY);
  state.times = buildTimes(place);
  saveState();
  renderCurrentScreen();
  pushBridgeSchedule();
  return place;
}

function placeName() {
  const built = state.times && state.times.city;
  if (built) return String(built);
  const place = activePlace();
  if (place) return place.n;
  const last = cityByName(state.lastCity);
  return last ? last.n : FALLBACK_CITY;
}

function computeDayTimes(year, month, day, lat, lng, timeZone, params, school) {
  const jd = julianDay(year, month, day) - lng / 360;
  const offset = tzOffsetHours(timeZone, Date.UTC(year, month - 1, day, 12));
  const raw = {
    Fajr: angleTime(params.fajr, lat, jd, 5 / 24, true),
    Sunrise: angleTime(0.833, lat, jd, 6 / 24, true),
    Dhuhr: solarNoon(jd, 12 / 24),
    Asr: asrTime(Number(school) === 1 ? 2 : 1, lat, jd, 13 / 24),
    Maghrib: angleTime(0.833, lat, jd, 18 / 24, false),
    Isha: null
  };
  if (raw.Maghrib === null) {
    raw.Fajr = null; raw.Sunrise = null; raw.Asr = null;
    return { times: {}, offset: offset };
  }
  raw.Isha = params.isha > 24
    ? raw.Maghrib + params.isha / 60
    : angleTime(params.isha, lat, jd, 18 / 24, false);
  const times = {};
  Object.keys(raw).forEach(function (key) {
    if (raw[key] === null) { times[key] = null; return; }
    times[key] = fixHour(raw[key] + offset - lng / 15);
  });
  return { times: times, offset: offset };
}

function hoursToClock(hours) {
  if (hours === null || hours === undefined || isNaN(hours)) return "--:--";
  const total = Math.round(hours * 60);
  return pad2(Math.floor(total / 60) % 24) + ":" + pad2(total % 60);
}

function buildTimes(place) {
  const now = Date.now();
  const timeZone = place.tz || deviceTimeZone();
  const params = methodParams(state.method);
  const offsetNow = tzOffsetHours(timeZone, now);
  const cityNow = new Date(now + offsetNow * 3600000);
  const year = cityNow.getUTCFullYear();
  const month = cityNow.getUTCMonth() + 1;
  const day = cityNow.getUTCDate();

  const today = computeDayTimes(year, month, day, place.lat, place.lng, timeZone, params, state.school);
  const nextDate = new Date(Date.UTC(year, month - 1, day) + 86400000);
  const tomorrow = computeDayTimes(nextDate.getUTCFullYear(), nextDate.getUTCMonth() + 1,
    nextDate.getUTCDate(), place.lat, place.lng, timeZone, params, state.school);

  const clocks = {};
  const instants = {};
  Object.keys(today.times).forEach(function (key) {
    const hours = today.times[key];
    clocks[key] = hoursToClock(hours);
    instants[key] = hours === null ? null : localHoursToInstant(year, month, day, hours, timeZone);
  });
  const tomorrowFajrHours = tomorrow.times.Fajr;
  const tomorrowFajrAt = tomorrowFajrHours === null ? null
    : localHoursToInstant(nextDate.getUTCFullYear(), nextDate.getUTCMonth() + 1, nextDate.getUTCDate(),
        tomorrowFajrHours, timeZone);

  return {
    dayKey: dateKey(),
    city: place.n,
    place: { lat: place.lat, lng: place.lng, tz: timeZone },
    method: Number(state.method),
    school: Number(state.school),
    today: clocks,
    at: instants,
    tomorrowFajr: hoursToClock(tomorrowFajrHours),
    tomorrowFajrAt: tomorrowFajrAt,
    source: "local",
    hijri: null
  };
}

function crossCheckTimes(place) {
  if (!CONFIG.features.prayerCrossCheck || !navigator.onLine) return;
  const url = CONFIG.api.prayer + "/timings/" + dateKey() + "?latitude=" + place.lat + "&longitude=" + place.lng +
    "&method=" + (Number(state.method) || 5) + "&school=" + (Number(state.school) || 0);
  fetch(url, { signal: AbortSignal.timeout(10000) }).then(function (response) { return response.json(); }).then(function (json) {
    const timings = json && json.data && json.data.timings;
    if (!timings || !state.times || !state.times.at) return;
    let worst = 0;
    let worstKey = "";
    ["Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"].forEach(function (key) {
      const mine = state.times.at[key];
      if (!mine) return;
      const parts = String(timings[key]).split(" ")[0].split(":");
      const theirs = localHoursToInstant(
        Number(dateKey().slice(6)), Number(dateKey().slice(3, 5)), Number(dateKey().slice(0, 2)),
        Number(parts[0]) + Number(parts[1]) / 60, state.times.place.tz);
      const diff = Math.abs(mine - theirs) / 60000;
      if (diff > worst) { worst = diff; worstKey = key; }
    });
    state.times.check = { diffMinutes: Math.round(worst), key: worstKey, at: Date.now() };
    saveState();
    if (currentScreen === "account") renderAccountScreen();
  }).catch(function () { /* التحقق اختياري — لو فشل مش مشكلة */ });
}

const DATA = {
  levels: [
    { n:"مبتدئ", min:0 }, { n:"مجتهد", min:300 }, { n:"مثابر", min:800 },
    { n:"متميز", min:1600 }, { n:"قدوة", min:3000 }, { n:"قمة", min:5000 }
  ],

  fajrBadges: [
    { days:3,  name:"٣ أيام" }, { days:7,  name:"٧ أيام" },
    { days:15, name:"١٥ يومًا" }, { days:30, name:"٣٠ يومًا" }
  ],

  cities: CITY_TABLE,

  methods: PRAYER_METHODS,

  morning: [
    { t:"أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.", n:1 },
    { t:"اللَّهُمَّ بِكَ أَصْبَحْنَا، وَبِكَ أَمْسَيْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ النُّشُورُ.", n:1 },
    { t:"اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ بِذَنْبِي فَاغْفِرْ لِي.", n:1 },
    { t:"سُبْحَانَ اللَّهِ وَبِحَمْدِهِ.", n:100 },
    { t:"أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ.", n:3 },
    { t:"حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ، عَلَيْهِ تَوَكَّلْتُ، وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ.", n:7 },
    { t:"رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا.", n:3 }
  ],

  evening: [
    { t:"أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.", n:1 },
    { t:"اللَّهُمَّ بِكَ أَمْسَيْنَا، وَبِكَ أَصْبَحْنَا، وَبِكَ نَحْيَا، وَبِكَ نَمُوتُ، وَإِلَيْكَ الْمَصِيرُ.", n:1 },
    { t:"اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ بِذَنْبِي فَاغْفِرْ لِي.", n:1 },
    { t:"سُبْحَانَ اللَّهِ وَبِحَمْدِهِ.", n:100 },
    { t:"أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ.", n:3 },
    { t:"اللَّهُمَّ عَافِنِي فِي بَدَنِي، اللَّهُمَّ عَافِنِي فِي سَمْعِي، اللَّهُمَّ عَافِنِي فِي بَصَرِي، لَا إِلَهَ إِلَّا أَنْتَ.", n:3 },
    { t:"بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ، وَهُوَ السَّمِيعُ الْعَلِيمُ.", n:3 }
  ],

  after: [
    { t:"أَسْتَغْفِرُ اللَّهَ.", n:3 },
    { t:"اللَّهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ، تَبَارَكْتَ يَا ذَا الْجَلَالِ وَالْإِكْرَامِ.", n:1 },
    { t:"سُبْحَانَ اللَّهِ.", n:33 },
    { t:"الْحَمْدُ لِلَّهِ.", n:33 },
    { t:"اللَّهُ أَكْبَرُ.", n:33 },
    { t:"لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.", n:1 }
  ],

  duas: [
    "اللَّهُمَّ إِنَّكَ عَفُوٌّ تُحِبُّ الْعَفْوَ فَاعْفُ عَنِّي.",
    "اللَّهُمَّ بَلِّغْنَا رَمَضَانَ، وَأَعِنَّا عَلَى صِيَامِهِ وَقِيَامِهِ.",
    "اللَّهُمَّ تَقَبَّلْ صِيَامَنَا وَقِيَامَنَا وَسَائِرَ أَعْمَالِنَا.",
    "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْجَنَّةَ، وَأَعُوذُ بِكَ مِنَ النَّارِ.",
    "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ.",
    "اللَّهُمَّ اجْعَلِ الْقُرْآنَ رَبِيعَ قَلْبِي وَنُورَ صَدْرِي.",
    "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ.",
    "اللَّهُمَّ اغْفِرْ لِي وَلِوَالِدَيَّ وَلِلْمُؤْمِنِينَ وَالْمُؤْمِنَاتِ.",
    "اللَّهُمَّ ارْزُقْنِي الْإِخْلَاصَ فِي الْقَوْلِ وَالْعَمَلِ.",
    "اللَّهُمَّ اشْفِ مَرْضَانَا وَارْحَمْ مَوْتَانَا."
  ],

  tasbih: ["سُبْحَانَ اللَّهِ", "الْحَمْدُ لِلَّهِ", "اللَّهُ أَكْبَرُ"],

  deeds: [
    "قراءة صفحة من القرآن", "صلاة الفجر في وقتها", "أذكار الصباح", "أذكار المساء",
    "مئة استغفار", "صدقة ولو بالقليل", "صلة الرحم بمكالمة", "مساعدة أحد الوالدين",
    "صلاة الوتر", "قراءة عشر آيات بتدبر", "صلاة الضحى", "تفطير صائم",
    "كتم الغيظ عند الغضب", "تسبيح مئة مرة", "الدعاء للوالدين", "ركعتان بخشوع",
    "ترك جدال أو خصام", "إطعام محتاج", "السؤال عن مريض", "إماطة الأذى عن الطريق",
    "قراءة سورة الكهف", "حفظ آية جديدة", "مراجعة حفظ قديم", "صلاة العشاء في وقتها",
    "التبكير إلى الصلاة", "الصلاة على النبي مئة مرة", "أذكار النوم", "قيام الليل ولو بركعتين",
    "إدخال السرور على مسلم", "الاتصال بصديق قديم", "الصمت عما لا نفع فيه", "الإصلاح بين متخاصمين",
    "كتابة خاطرة إيمانية", "الاستماع لتلاوة قرآنية", "صدقة جارية صغيرة", "ترتيب مكان أو تنظيفه",
    "شكر من أسدى إليك معروفًا", "الدعاء عند الإفطار", "قراءة صفحتين من التفسير", "ركعتا توبة",
    "مساعدة زميل في دراسته", "ترك مشاهدة ما لا ينفع", "صلاة العصر في وقتها",
    "تلاوة سورة الملك قبل النوم", "دعاء ختم اليوم"
  ],
  dailyMessages: [
    { verse:{ t:"شَهْرُ رَمَضَانَ الَّذِي أُنْزِلَ فِيهِ الْقُرْآنُ هُدًى لِلنَّاسِ وَبَيِّنَاتٍ مِنَ الْهُدَىٰ وَالْفُرْقَانِ ۚ فَمَنْ شَهِدَ مِنْكُمُ الشَّهْرَ فَلْيَصُمْهُ ۖ وَمَنْ كَانَ مَرِيضًا أَوْ عَلَىٰ سَفَرٍ فَعِدَّةٌ مِنْ أَيَّامٍ أُخَرَ ۗ يُرِيدُ اللَّهُ بِكُمُ الْيُسْرَ وَلَا يُرِيدُ بِكُمُ الْعُسْرَ وَلِتُكْمِلُوا الْعِدَّةَ وَلِتُكَبِّرُوا اللَّهَ عَلَىٰ مَا هَدَاكُمْ وَلَعَلَّكُمْ تَشْكُرُونَ", ref:"البقرة ١٨٥" },
      hadith:{ t:"«مَنْ صَامَ رَمَضَانَ إِيمَانًا وَاحْتِسَابًا غُفِرَ لَهُ مَا تَقَدَّمَ مِنْ ذَنْبِهِ»", ref:"رواه البخاري (٣٨)" },
      fact:{ t:"شهر رمضان هو الشهر التاسع في التقويم الهجري، والشهور الهجرية ٢٩ أو ٣٠ يومًا.", ref:"التقويم الهجري" },
      note:"الصيام مش بس امتناع عن الأكل — هو تدريب على الصبر والنية الصافية. ابدأ يومك بنية واضحة." },
    { verse:{ t:"وَإِذَا سَأَلَكَ عِبَادِي عَنِّي فَإِنِّي قَرِيبٌ ۖ أُجِيبُ دَعْوَةَ الدَّاعِ إِذَا دَعَانِ ۖ فَلْيَسْتَجِيبُوا لِي وَلْيُؤْمِنُوا بِي لَعَلَّهُمْ يَرْشُدُونَ", ref:"البقرة ١٨٦" },
      hadith:{ t:"«إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى»", ref:"رواه البخاري (١)" },
      fact:{ t:"أول ما نزل من القرآن خمس آيات من سورة العلق، أولها ﴿اقْرَأْ بِاسْمِ رَبِّكَ الَّذِي خَلَقَ﴾.", ref:"العلق ١ · البخاري (٣)" },
      note:"القرب من الله مش محتاج واسطة ولا مكان معيّن. ادعي في أي وقت، وهو بيسمع." },
    { verse:{ t:"فَاذْكُرُونِي أَذْكُرْكُمْ وَاشْكُرُوا لِي وَلَا تَكْفُرُونِ", ref:"البقرة ١٥٢" },
      hadith:{ t:"«أَحَبُّ الأَعْمَالِ أَدْوَمُهَا إِلَى اللَّهِ، وَإِنْ قَلَّ»", ref:"رواه البخاري (٦٤٦٤)" },
      fact:{ t:"عدد سور القرآن ١١٤ سورة، وأطولها سورة البقرة (٢٨٦ آية).", ref:"المصحف الشريف" },
      note:"القليل المستمر أحب إلى الله من الكثير المنقطع. صفحة كل يوم أحسن من ختمة في يوم واحد." },
    { verse:{ t:"الَّذِينَ آمَنُوا وَتَطْمَئِنُّ قُلُوبُهُمْ بِذِكْرِ اللَّهِ ۗ أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", ref:"الرعد ٢٨" },
      hadith:{ t:"«مَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ فَلْيُكْرِمْ ضَيْفَهُ، وَمَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الآخِرِ فَلْيَقُلْ خَيْرًا أَوْ لِيَصْمُتْ»", ref:"رواه البخاري (٦٠١٨)" },
      fact:{ t:"المصحف ٣٠ جزءًا و٦٠ حزبًا.", ref:"المصحف الشريف" },
      note:"القلق مش بيتحل بالتفكير الزيادة. الذكر بيرجّع القلب لحالته الطبيعية." },
    { verse:{ t:"فَإِنَّ مَعَ الْعُسْرِ يُسْرًا ۝ إِنَّ مَعَ الْعُسْرِ يُسْرًا", ref:"الشرح ٥-٦" },
      hadith:{ t:"«وَمَا زَادَ اللَّهُ عَبْدًا بِعَفْوٍ إِلَّا عِزًّا»", ref:"رواه مسلم (٢٥٨٨)" },
      fact:{ t:"فُرض صيام رمضان في السنة الثانية من الهجرة، والنبي ﷺ صام تسع رمضانات.", ref:"كتب السيرة" },
      note:"الآية كررت «مع العسر يسرا» مرتين — يعني اليسر مصاحب للعسر مش بعده بس." },
    { verse:{ t:"وَيَرْزُقْهُ مِنْ حَيْثُ لَا يَحْتَسِبُ ۚ وَمَنْ يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ ۚ إِنَّ اللَّهَ بَالِغُ أَمْرِهِ ۚ قَدْ جَعَلَ اللَّهُ لِكُلِّ شَيْءٍ قَدْرًا", ref:"الطلاق ٣" },
      hadith:{ t:"«لَا يَرْحَمُ اللَّهُ مَنْ لَا يَرْحَمُ النَّاسَ»", ref:"رواه البخاري (٧٣٧٦)" },
      fact:{ t:"زكاة الفطر صاع من طعام عن كل فرد، وتُخرَج قبل صلاة العيد.", ref:"من حديث البخاري (١٥٠٣)" },
      note:"التوكل مش ترك الأسباب — هو إنك تعمل اللي عليك وتسيب النتيجة على الله." },
    { verse:{ t:"۞ قُلْ يَا عِبَادِيَ الَّذِينَ أَسْرَفُوا عَلَىٰ أَنْفُسِهِمْ لَا تَقْنَطُوا مِنْ رَحْمَةِ اللَّهِ ۚ إِنَّ اللَّهَ يَغْفِرُ الذُّنُوبَ جَمِيعًا ۚ إِنَّهُ هُوَ الْغَفُورُ الرَّحِيمُ", ref:"الزمر ٥٣" },
      hadith:{ t:"«مَنْ نَفَّسَ عَنْ مُؤْمِنٍ كُرْبَةً مِنْ كُرَبِ الدُّنْيَا نَفَّسَ اللَّهُ عَنْهُ كُرْبَةً مِنْ كُرَبِ يَوْمِ الْقِيَامَةِ»", ref:"رواه مسلم (٢٦٩٩)" },
      fact:{ t:"ليلة القدر في العشر الأواخر من رمضان، وهي خير من ألف شهر.", ref:"القدر ٣ · متفق عليه" },
      note:"باب الرحمة مفتوح مهما كان اللي فات. الندم نفسه بداية طيبة." },
    { verse:{ t:"مَنْ عَمِلَ صَالِحًا مِنْ ذَكَرٍ أَوْ أُنْثَىٰ وَهُوَ مُؤْمِنٌ فَلَنُحْيِيَنَّهُ حَيَاةً طَيِّبَةً ۖ وَلَنَجْزِيَنَّهُمْ أَجْرَهُمْ بِأَحْسَنِ مَا كَانُوا يَعْمَلُونَ", ref:"النحل ٩٧" },
      hadith:{ t:"«الصَّلَاةُ نُورٌ، وَالصَّدَقَةُ بُرْهَانٌ، وَالصَّبْرُ ضِيَاءٌ»", ref:"رواه مسلم (٢٢٣)" },
      fact:{ t:"عدد الصلوات المفروضة في اليوم والليلة خمس صلوات.", ref:"متفق عليه" },
      note:"العمل الصالح مش لازم يكون كبير. ابتسامة أو كلمة طيبة تدخل في الحساب." },
    { verse:{ t:"وَلَا تَهِنُوا وَلَا تَحْزَنُوا وَأَنْتُمُ الْأَعْلَوْنَ إِنْ كُنْتُمْ مُؤْمِنِينَ", ref:"آل عمران ١٣٩" },
      hadith:{ t:"«خَيْرُكُمْ مَنْ تَعَلَّمَ الْقُرْآنَ وَعَلَّمَهُ»", ref:"رواه البخاري (٥٠٢٧)" },
      fact:{ t:"القرآن نزل على النبي ﷺ مُفرَّقًا في نحو ٢٣ سنة.", ref:"كتب السيرة" },
      note:"تعلّم حاجة صغيرة وعلّمها لحد تبقى صدقة جارية، ولو آية واحدة." },
    { verse:{ t:"وَيُطْعِمُونَ الطَّعَامَ عَلَىٰ حُبِّهِ مِسْكِينًا وَيَتِيمًا وَأَسِيرًا", ref:"الإنسان ٨" },
      hadith:{ t:"«مَنْ دَلَّ عَلَى خَيْرٍ فَلَهُ مِثْلُ أَجْرِ فَاعِلِهِ»", ref:"رواه مسلم (١٨٩٣)" },
      fact:{ t:"تراويح رمضان هي قيام رمضان جماعة في المساجد.", ref:"متفق عليه" },
      note:"إطعام الطعام مش محتاج مناسبة. أي وجبة توصل لحد محتاج هي عمل عظيم." },
    { verse:{ t:"مَثَلُ الَّذِينَ يُنْفِقُونَ أَمْوَالَهُمْ فِي سَبِيلِ اللَّهِ كَمَثَلِ حَبَّةٍ أَنْبَتَتْ سَبْعَ سَنَابِلَ فِي كُلِّ سُنْبُلَةٍ مِائَةُ حَبَّةٍ ۗ وَاللَّهُ يُضَاعِفُ لِمَنْ يَشَاءُ ۗ وَاللَّهُ وَاسِعٌ عَلِيمٌ", ref:"البقرة ٢٦١" },
      hadith:{ t:"«مَنْ تَصَدَّقَ بِعَدْلِ تَمْرَةٍ مِنْ كَسْبٍ طَيِّبٍ ... يُرَبِّيهَا لَهُ كَمَا يُرَبِّي أَحَدُكُمْ فَلُوَّهُ»", ref:"رواه البخاري (١٤١٠)" },
      fact:{ t:"الاعتكاف سنة في العشر الأواخر من رمضان.", ref:"متفق عليه" },
      note:"الصدقة الصغيرة بتبقى كبيرة عند الله. متستصغرش أي مبلغ أو أي معروف." },
    { verse:{ t:"لَنْ تَنَالُوا الْبِرَّ حَتَّىٰ تُنْفِقُوا مِمَّا تُحِبُّونَ ۚ وَمَا تُنْفِقُوا مِنْ شَيْءٍ فَإِنَّ اللَّهَ بِهِ عَلِيمٌ", ref:"آل عمران ٩٢" },
      hadith:{ t:"«لَا يُؤْمِنُ أَحَدُكُمْ حَتَّى يُحِبَّ لِأَخِيهِ مَا يُحِبُّ لِنَفْسِهِ»", ref:"رواه البخاري (١٣)" },
      fact:{ t:"يُعرف دخول رمضان برؤية الهلال، ويُفطر برؤية هلال شوال.", ref:"من حديث البخاري (١٩٠٩)" },
      note:"الإيمان مش كلام — بيتقاس باللي بتقدمه لحد تاني ولو كان حاجة بتحبها." },
    { verse:{ t:"هَلْ جَزَاءُ الْإِحْسَانِ إِلَّا الْإِحْسَانُ", ref:"الرحمن ٦٠" },
      hadith:{ t:"«اتَّقِ اللَّهَ حَيْثُمَا كُنْتَ، وَأَتْبِعِ السَّيِّئَةَ الْحَسَنَةَ تَمْحُهَا، وَخَالِقِ النَّاسَ بِخُلُقٍ حَسَنٍ»", ref:"رواه الترمذي (١٩٨٧) وحسّنه" },
      fact:{ t:"سورة الكوثر أقصر سور القرآن، وعدد آياتها ثلاث.", ref:"المصحف الشريف" },
      note:"الإحسان بيعود عليك قبل اللي بتحسن له. اتعامل مع الناس باللي تحب تتعامل بيه." },
    { verse:{ t:"وَالَّذِينَ جَاهَدُوا فِينَا لَنَهْدِيَنَّهُمْ سُبُلَنَا ۚ وَإِنَّ اللَّهَ لَمَعَ الْمُحْسِنِينَ", ref:"العنكبوت ٦٩" },
      hadith:{ t:"«الْمُسْلِمُ أَخُو الْمُسْلِمِ، لَا يَظْلِمُهُ وَلَا يَخْذُلُهُ وَلَا يَحْقِرُهُ»", ref:"رواه مسلم (٢٥٦٤)" },
      fact:{ t:"الشهور الهجرية ٢٩ أو ٣٠ يومًا، فالسنة الهجرية أقصر من الميلادية بنحو ١١ يومًا.", ref:"التقويم الهجري" },
      note:"كل خطوة صغيرة في الطريق بتفتح طريق أوضح. الاستمرار نفسه هداية." }
  ],

  familyGoals: {
    daily: [
      { k:"pages", n:"صفحات قرآن", t:5, u:"صفحة" },
      { k:"deeds", n:"أعمال صالحة", t:3, u:"عمل" },
      { k:"adhkar", n:"أذكار (صباح/مساء)", t:2, u:"ورد" },
      { k:"kind", n:"أعمال خير", t:1, u:"عمل" }
    ],
    weekly: [
      { k:"pages", n:"صفحات قرآن", t:35, u:"صفحة" },
      { k:"deeds", n:"أعمال صالحة", t:21, u:"عمل" },
      { k:"days", n:"أيام نشاط", t:5, u:"يوم" }
    ]
  },

  familyAchievements: [
    { k:"first", n:"أول هدف يومي مكتمل", d:"كل أفراد البيت كملوا أهداف اليوم" },
    { k:"week", n:"أسبوع مع بعض", d:"٧ أيام فيهم نشاط" },
    { k:"pages100", n:"١٠٠ صفحة جماعية", d:"البيت قرأ ١٠٠ صفحة في الأسبوع" },
    { k:"kind20", n:"٢٠ عمل خير", d:"عشرين عمل خير في الأسبوع" },
    { k:"three", n:"٣ أفراد", d:"البيت بقى ٣ أفراد" }
  ],

  cheers: [
    "ربنا يبارك فيكم، كمّلوا كده.",
    "خطوة كل يوم أحسن من خطوة كبيرة مرة واحدة.",
    "الله يجعله في ميزان حسناتكم.",
    "إحنا مع بعض، وكل واحد بيعمل اللي يقدر عليه.",
    "القرآن أنس القلب — كمّلوا صفحة كمان.",
    "ربنا يتقبل منكم كل عمل صغير قبل الكبير.",
    "جهدكم مش ضايع، حتى لو مش حاسين بيه دلوقتي.",
    "خير الأعمال أدومها وإن قل."
  ],

  charityTypes: [
    { k:"sadaqa", n:"صدقة", i:"hands" },
    { k:"help", n:"مساعدة", i:"users" },
    { k:"food", n:"إطعام", i:"food" },
    { k:"kin", n:"صلة رحم", i:"phone" },
    { k:"volunteer", n:"تطوع", i:"leaf" }
  ]

};

const STORAGE_KEY = "ramadan_plus_v1";
const TIMES_KEY = "ramadan_plus_times";

const DEFAULT_STATE = {
  points: 0,              // إجمالي النقاط
  day: "",                // تاريخ اليوم الحالي
  streak: 0,              // أيام متتابعة
  lastActive: "",         // آخر يوم اتسجلت فيه نقاط
  tasbihTotal: 0,         // إجمالي السبحة
  tasbihTarget: 33,       // هدف السبحة
  tasbihWord: 0,          // كلمة السبحة المختارة
  city: CONFIG.defaultCity,
  location: null,          // إحداثيات محفوظة لما يختار «موقعي»
  citySource: "auto",      // auto = اتحددت من موقعك، manual = اخترتها، fallback = الموقع مش متاح
  lastCity: "",            // آخر مدينة اختارها بنفسه — بنرجع لها لو الموقع فشل
  geoAsked: false,         // اتسأل عن الموقع مرة قبل كده
  method: CONFIG.calculationMethod,
  school: CONFIG.school,
  theme: "dark",
  adhanSound: true,           // الأذان مسموع افتراضيًا
  wordHighlight: true,        // تظليل الكلمة بكلمة مع التلاوة
  themeLayer: "midnight",     // midnight = طبقة الزجاج، classic = الشكل القديم
  adhanPrayers: { Fajr: true, Dhuhr: true, Asr: true, Maghrib: true, Isha: true }, // أذان لكل صلاة
  iqamaMinutes: { Fajr: 0, Dhuhr: 0, Asr: 0, Maghrib: 0, Isha: 0 },               // الإقامة بعد الأذان بكام دقيقة
  suhoorAlert: true,
  iftarAlert: true,
  fajrDays: [],           // أيام تسجيل الفجر
  wrdGoal: CONFIG.wrdGoal,
  khatmaPages: 0,         // صفحات الختمة
  bookmark: null,         // آخر موضع في القرآن
  favourites: [],         // أدعية محفوظة
  history: [],            // سجل النقاط
  deedsPool: [],          // أعمال لسه ما استخدمتش
  today: null,            // بيانات اليوم
  times: null,            // مواقيت اليوم
  hijri: null,            // التاريخ الهجري
  modeOverride: "auto",   // "auto" حسب التاريخ · "ramadan" دايمًا رمضان · "year" دايمًا باقي السنة
  mode: "year",           // الوضع الحالي (بيتحسب لوحده)
  cityProgress: {         // تقدّم المدينة الرمضانية — بيزيد مع كل عمل
    pages: 0, deeds: 0, morning: 0, evening: 0, wird: 0, fajr: 0, challenges: 0,
    selected: 0,          // المرحلة المختارة على الخريطة
    seen: 1,              // أعلى مرحلة اتعرضت (عشان تأثير الفتح يظهر مرة واحدة)
    just: -1,             // المرحلة اللي لسه فاتحة دلوقتي (للوميض)
    noteSeen: false       // اتقال إن النقاط للتشجيع بس
  },
  daily: { view: 0, saved: [] },                 // رسالة اليوم: اليوم المعروض والرسائل المحفوظة
  charity: { log: [], draft: { type: "sadaqa", note: "", date: "" } },  // باب الخير
  planner: { goals: { quran: CONFIG.wrdGoal, adhkar: 2, deeds: 3 }, custom: [], done: {}, day: "" },
  family: { on: false, name: "", code: "", members: [], active: "", progress: null, achievements: [], cheers: [] },
  assistant: { history: [] },
  quran: { fontSize: 1, mode: "night" },
  groups: { list: [], active: "" },
  backend: { baseUrl: "", token: "", mode: "demo" }
};



let state = loadState();
window.state = state;   /* الغلاف بيقرا window.state كل ١٠ ثواني — لازم يبقى متاح */
/* الجسر بياخد منه زوايا الحساب (angles) عشان يطابق نفس الطريقة */
window.methodParams = methodParams;
try {
  if (!state.adhanMigrated) {
    var rawAdhan = null;
    try { rawAdhan = JSON.parse(localStorage.getItem(STORAGE_KEY) || "null"); } catch (e) { rawAdhan = null; }
    var hadAdhanValue = !!(rawAdhan && Object.prototype.hasOwnProperty.call(rawAdhan, "adhanSound"));
    if (!hadAdhanValue) state.adhanSound = true;
    state.adhanMigrated = true;
    saveState();
  }
} catch (error) {}
let currentScreen = "home";

function emptyDay() {
  return {
    prayers: {},        // الصلوات المسجلة
    adhkar: {},         // عدادات الأذكار
    adhkarDone: {},     // الأذكار اللي خدت نقاطها
    afterDone: false,   // أذكار بعد الصلاة
    deeds: [],          // أعمال اليوم المختارة
    deedsDone: {},      // الأعمال المنجزة
    deedsPointsGiven: false,
    wrdPages: 0,
    wrdDone: false,
    pagePoints: {},     // كل صفحة خدت نقاطها مرة واحدة
    tasbihToday: 0,
    fajrRecorded: false,
    duaCount: 0,
    notified: {}        // التنبيهات اللي اتنفذت النهاردة
  };
}

function loadState() {
  try {
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || "{}");
    const merged = Object.assign({}, DEFAULT_STATE, saved);
    merged.cityProgress = Object.assign({}, DEFAULT_STATE.cityProgress, saved.cityProgress || {});
    merged.daily = Object.assign({ view: 0, saved: [] }, saved.daily || {});
    if (!Array.isArray(merged.daily.saved)) merged.daily.saved = [];
    merged.charity = Object.assign({ log: [], draft: {} }, saved.charity || {});
    merged.charity.draft = Object.assign({ type: "sadaqa", note: "", date: "" }, (saved.charity || {}).draft || {});
    merged.planner = Object.assign({ custom: [], done: {}, day: "" }, saved.planner || {});
    merged.planner.goals = Object.assign({ quran: CONFIG.wrdGoal, adhkar: 2, deeds: 3 }, (saved.planner || {}).goals || {});
    merged.family = Object.assign({ on: false, name: "", code: "", members: [], active: "", progress: null, achievements: [], cheers: [] }, saved.family || {});    merged.quran = Object.assign({ fontSize: 1, mode: "night" }, saved.quran || {});
    merged.assistant = Object.assign({ history: [] }, saved.assistant || {});
    if (!Array.isArray(merged.assistant.history)) merged.assistant.history = [];    merged.groups = Object.assign({ list: [], active: "" }, saved.groups || {});
    if (!Array.isArray(merged.groups.list)) merged.groups.list = [];
    merged.backend = Object.assign({ baseUrl: "", token: "", mode: "demo" }, saved.backend || {});


    merged.times = normalizeTimesInPlace(merged.times);
    if (merged.times && merged.times.tomorrowFajrAt !== undefined) {
      const tf = toDateValue(merged.times.tomorrowFajrAt);
      if (tf) merged.times.tomorrowFajrAt = tf;
    }
    return merged;
  } catch (error) {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) localStorage.setItem(STORAGE_KEY + "_unreadable_" + Date.now(), raw);
    } catch (e) {}
    return JSON.parse(JSON.stringify(DEFAULT_STATE));
  }
}


function backupSummary(data) {
  if (!data || typeof data !== "object") return "ملف غير مفهوم";
  const today = data.today || {};
  const prayers = today.prayers ? Object.keys(today.prayers).filter(function (k) { return today.prayers[k]; }).length : 0;
  return "اليوم " + (data.day || "—") + " · " + (Number(data.points) || 0) + " نقطة" +
    " · صلوات " + prayers + "/5" +
    " · ختمة " + (Number(data.khatmaPages) || 0) + " صفحة" +
    " · ورد " + (Number(today.wrdPages) || 0) + "/" + (Number(data.wrdGoal) || 0);
}

function stateHasProgress(st) {
  if (!st || typeof st !== "object") return false;
  const city = st.cityProgress || {};
  const citySum = ["pages", "deeds", "morning", "evening", "wird", "fajr", "challenges"].reduce(function (sum, k) {
    return sum + (Number(city[k]) || 0);
  }, 0);
  const history = st.assistant && Array.isArray(st.assistant.history) ? st.assistant.history.length : 0;
  return (Number(st.points) || 0) > 0 || (Number(st.khatmaPages) || 0) > 0 ||
    (Number(st.streak) || 0) > 0 || citySum > 0 || history > 0 ||
    (Array.isArray(st.fajrDays) && st.fajrDays.length > 0);
}

(function watchOtherTabs() {
  if (typeof window === "undefined" || !window.addEventListener) return;
  window.addEventListener("storage", function (ev) {
    if (!ev || ev.key !== STORAGE_KEY || !ev.newValue) return;
    let incoming = null;
    try { incoming = JSON.parse(ev.newValue); } catch (error) { return; }
    if (!incoming || !state) return;
    let changed = false;
    const myPages = Number(state.khatmaPages) || 0;
    const theirPages = Number(incoming.khatmaPages) || 0;
    if (theirPages > myPages) { state.khatmaPages = theirPages; changed = true; }
    if (Number(incoming.points) > Number(state.points || 0)) { state.points = incoming.points; changed = true; }
    if (incoming.today && state.today && Number(incoming.today.tasbihToday) > Number(state.today.tasbihToday || 0)) {
      state.today.tasbihToday = incoming.today.tasbihToday; changed = true;
    }
    if (incoming.today && state.today && incoming.today.deedsDone) {
      Object.keys(incoming.today.deedsDone).forEach(function (k) {
        if (incoming.today.deedsDone[k] && !state.today.deedsDone[k]) { state.today.deedsDone[k] = true; changed = true; }
      });
    }
    if (!changed) return;
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch (error) {}
    try { renderCurrentScreen(); } catch (error) {}
  });
})();

function saveState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw && !stateHasProgress(state)) {
      let stored = null;
      try { stored = JSON.parse(raw); } catch (e) { stored = null; }
      if (stateHasProgress(stored)) {
        const rescued = loadState();
        state = rescued;
        window.state = state;
        showToast("استعدت بياناتك المحفوظة — مفيش حاجة اتضاعت");
        return;
      }
    }
  } catch (e) {}
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch (error) {
    showToast("مش قادر أحفظ البيانات على الجهاز");
  }
  checkCityUnlocks();
}

function ensureToday() {
  const key = dateKey();
  if (!state.today || state.day !== key) {
    state.day = key;
    state.today = emptyDay();
    const pending = Number(state.wrdGoalPending);
    if (pending > 0) { state.wrdGoal = pending; state.wrdGoalPending = null; }
    saveState();
  }
}

function $(selector) {
  return document.querySelector(selector);
}

function pad2(number) {
  return String(number).padStart(2, "0");
}

function dateKey(date) {
  const d = date || new Date();
  return pad2(d.getDate()) + "-" + pad2(d.getMonth() + 1) + "-" + d.getFullYear();
}

function yesterdayKey() {
  const d = new Date();
  d.setDate(d.getDate() - 1);
  return dateKey(d);
}

function escapeHtml(text) {
  return String(text).replace(/[&<>"]/g, function (ch) {
    return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[ch];
  });
}

function shuffleArray(list) {
  for (let i = list.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    const temp = list[i];
    list[i] = list[j];
    list[j] = temp;
  }
  return list;
}

function showToast(message, ms) {
  if (document.body.classList.contains("city-ask-open")) return;
  const toast = $("#toast");
  toast.textContent = arabicDigitsText(message);
  toast.classList.add("show");
  clearTimeout(toast.hideTimer);
  const life = Math.min(3000, Number(ms) > 0 ? Number(ms) : 2600);
  toast.hideTimer = setTimeout(function () { toast.classList.remove("show"); }, life);
}

function copyText(text) {
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      return navigator.clipboard.writeText(text).then(
        function () { return true; },
        function () { return legacyCopy(text); }
      );
    }
  } catch (error) { /* بنكمل بالطريقة القديمة */ }
  return Promise.resolve(legacyCopy(text));
}

function legacyCopy(text) {
  try {
    const area = document.createElement("textarea");
    area.value = text;
    area.style.position = "fixed";
    area.style.opacity = "0";
    document.body.appendChild(area);
    area.select();
    const ok = document.execCommand("copy");
    document.body.removeChild(area);
    return ok;
  } catch (error) {
    return false;
  }
}

function pluralAr(n, one, few, many) {
  const value = Number(n) || 0;
  if (value === 1) return one;
  if (value === 2) return few;
  if (value >= 3 && value <= 10) return many;
  return many;
}

function fillTemplate(template, values) {
  return template.replace(/\{(\w+)\}/g, function (all, key) {
    return values[key] !== undefined ? values[key] : all;
  });
}

const PRAYER_LIST = [
  ["Fajr", "الفجر"], ["Sunrise", "الشروق"], ["Dhuhr", "الظهر"],
  ["Asr", "العصر"], ["Maghrib", "المغرب"], ["Isha", "العشاء"]
];
const COUNTED_PRAYERS = ["Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"];

function cleanTime(value) {
  return String(value || "").split(" ")[0];
}

function prayerName(key) {
  for (let i = 0; i < PRAYER_LIST.length; i++) {
    if (PRAYER_LIST[i][0] === key) return PRAYER_LIST[i][1];
  }
  return key;
}

function timeOnDate(hhmm, plusDays) {
  const parts = String(hhmm || "00:00").split(":");
  const d = new Date();
  d.setDate(d.getDate() + (plusDays || 0));
  d.setHours(parseInt(parts[0], 10) || 0, parseInt(parts[1], 10) || 0, 0, 0);
  return d;
}

function nextPrayer() {
  const times = state.times;
  if (!times || !times.at) return null;
  const now = Date.now();
  for (let i = 0; i < COUNTED_PRAYERS.length; i++) {
    const key = COUNTED_PRAYERS[i];
    const at = times.at[key];
    if (at && at > now) return { key: key, name: prayerName(key), at: new Date(at) };
  }
  if (times.tomorrowFajrAt) {
    return { key: "Fajr", name: "الفجر", at: new Date(times.tomorrowFajrAt), tomorrow: true };
  }
  return null;
}

function getPosition() {
  return new Promise(function (resolve, reject) {
    if (!navigator.geolocation) return reject(new Error("no geolocation"));
    navigator.geolocation.getCurrentPosition(resolve, reject, { timeout: 9000, maximumAge: 600000 });
  });
}

/* أي مدينة معروضة على الشاشة — افتراضية أو مختارة أو من الموقع — لازم تتبعت
   للتطبيق بنفس مسار جدول المواقيت. الافتراضي مش حالة عرض، هو حالة تسليح كاملة:
   لو الجدول ما وصلش، منبهات الأذان مش بتتسلح خالص. */
function pushBridgeSchedule() {
  try {
    if (window.RPBridge && typeof RPBridge.pushSchedule === "function") return RPBridge.pushSchedule(true);
  } catch (error) {}
  return null;
}

async function loadPrayerTimes() {
  try {
    let place = activePlace();
    if (!place) {
      try {
        const position = await getPosition();
        state.location = {
          lat: position.coords.latitude,
          lng: position.coords.longitude,
          tz: deviceTimeZone(),
          at: Date.now()
        };
        state.citySource = "auto";
        saveState();
        place = activePlace();
      } catch (error) {
        /* رفض الإذن ≠ انقطاع نت: رفض الإذن مش خطأ في الاتصال، فمفيش داعي لرسالة
           «الموقع مش متاح» وهو أونلاين. بنحسب على المدينة الافتراضية وبنقولها بهدوء. */
        place = useFallbackCity();
        var denied = error && (error.code === 1 || /denied|permission/i.test(String(error.message || "")));
        if (denied) {
          showToast("بنحسب على " + place.n + " — تقدر تغيّر مدينتك من حسابي");
        } else if (navigator.onLine === false) {
          showToast("مفيش نت دلوقتي — بنحسب على " + place.n);
        } else {
          showToast("الموقع مش متاح دلوقتي — بنحسب على " + place.n + "، وتقدر تغيّرها من حسابي");
        }
      }
    }
    if (!place) place = cityByName(state.lastCity) || cityByName(FALLBACK_CITY);
    if (!place) { pushBridgeSchedule(); renderCurrentScreen(); return; }
    state.times = buildTimes(place);
    saveState();
    renderCurrentScreen();
    pushBridgeSchedule();
    crossCheckTimes(place);
  } catch (error) {
    renderCurrentScreen();
  }
}

async function loadHijriDate() {
  if (hijriFromIntl()) return;
  if (state.times && state.times.hijri) { state.hijri = state.times.hijri; return; }
  try {
    const response = await fetch(CONFIG.api.prayer + "/gToH/" + dateKey(), { signal: AbortSignal.timeout(10000) });
    const json = await response.json();
    state.hijri = json.data.hijri;
    saveState();
  } catch (error) {
    /* صامت-مقصود: التاريخ الهجري زينة فوق التاريخ الميلادي؛ فشله ما بيمنعش
       أي وظيفة، والشاشة بتعرض الميلادي زي ما هي. مفيش داعي لرسالة خطأ. */
  }
}

const HIJRI_MONTHS = [
  "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
  "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
];
const HIJRI_MONTHS_EN = [
  "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
  "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhul Qadah", "Dhul Hijjah"
];

function hijriFromIntl(date) {
  try {
    const target = date || new Date();
    const format = new Intl.DateTimeFormat("en-u-ca-islamic-umalqura", {
      day: "numeric", month: "numeric", year: "numeric", timeZone: "UTC"
    });
    const parts = format.formatToParts(
      new Date(Date.UTC(target.getFullYear(), target.getMonth(), target.getDate(), 12))
    );
    const values = {};
    parts.forEach(function (part) { values[part.type] = part.value; });
    const monthNumber = parseInt(values.month, 10);
    const year = parseInt(String(values.year).replace(/[^0-9]/g, ""), 10);
    const day = parseInt(values.day, 10);
    if (!monthNumber || !year || !day) return null;
    return { day: day, monthNumber: monthNumber, year: year };
  } catch (error) {
    return null;
  }
}

function hijriFallback(date) {
  const target = date || new Date();
  const day = target.getDate();
  const month = target.getMonth() + 1;
  const year = target.getFullYear();
  let m = month;
  let y = year;
  if (m < 3) { y -= 1; m += 12; }
  const a = Math.floor(y / 100);
  let b = 2 - a + Math.floor(a / 4);
  if (y < 1583) b = 0;
  if (y === 1582) {
    if (m > 10) b = -10;
    if (m === 10 && day > 4) b = -10;
  }
  const jd = Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + day + b - 1524;
  let l = jd - 1948440 + 10632;
  const n = Math.floor((l - 1) / 10631);
  l = l - 10631 * n + 354;
  const j = Math.floor((10985 - l) / 5316) * Math.floor((50 * l) / 17719) +
    Math.floor(l / 5670) * Math.floor((43 * l) / 15238);
  l = l - Math.floor((30 - j) / 15) * Math.floor((17719 * j) / 50) -
    Math.floor(j / 16) * Math.floor((15238 * j) / 43) + 29;
  const hijriMonth = Math.floor((24 * l) / 709);
  const hijriDay = l - Math.floor((709 * hijriMonth) / 24);
  const hijriYear = 30 * n + j - 30;
  return { day: hijriDay, monthNumber: hijriMonth, year: hijriYear };
}

function hijriObject(parts) {
  const index = Math.min(11, Math.max(0, Number(parts.monthNumber) - 1));
  return {
    day: parts.day,
    year: parts.year,
    month: {
      number: Number(parts.monthNumber),
      ar: HIJRI_MONTHS[index],
      en: HIJRI_MONTHS_EN[index]
    }
  };
}

function hijriToday(date) {
  return hijriObject(hijriFromIntl(date) || hijriFallback(date));
}

function hijriLabel(hijri) {
  if (!hijri || !hijri.month) return "";
  return arabicDigits(hijri.day) + " " + hijri.month.ar + " " + arabicDigits(hijri.year) + " هـ";
}

let ramadanCache = { day: "", days: 0, start: null };

function daysToRamadan() {
  const today = dateKey();
  if (ramadanCache.day === today) return ramadanCache.days;
  const now = new Date();
  let days = 0;
  let start = null;
  for (let i = 0; i <= 400; i++) {
    const probe = new Date(now.getFullYear(), now.getMonth(), now.getDate() + i);
    const hijri = hijriToday(probe);
    if (Number(hijri.month.number) === 9 && hijri.day === 1) {
      days = i;
      start = probe;
      break;
    }
  }
  ramadanCache = { day: today, days: days, start: start };
  return days;
}

function ramadanStartLabel() {
  daysToRamadan();
  const start = ramadanCache.start;
  if (!start) return "";
  const months = ["يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"];
  return start.getDate() + " " + months[start.getMonth()];
}

function isRamadanMode() {
  if (state.modeOverride === "ramadan") return true;
  if (state.modeOverride === "year") return false;
  const hijri = state.hijri || hijriToday();
  return Number(hijri.month && hijri.month.number) === 9;
}

function updateMode() {
  state.hijri = hijriToday();
  state.mode = isRamadanMode() ? "ramadan" : "year";
  return state.mode;
}

function modeInfo() {
  const hijri = state.hijri || hijriToday();
  if (isRamadanMode()) {
    if (Number(hijri.month && hijri.month.number) === 9) {
      return { ramadan: true, sub: fillTemplate(TXT.mode.ramadanSub, { n: hijri.day, d: hijriLabel(hijri) }) };
    }
    return { ramadan: true, sub: "وضع رمضان مفعّل · " + hijriLabel(hijri) };
  }
  return {
    ramadan: false,
    sub: fillTemplate(TXT.mode.yearSub, { n: arUnit(daysToRamadan(), "day"), d: arabicDigits(ramadanStartLabel()) })
  };
}

function computeLevel() {
  const levels = DATA.levels;
  let index = 0;
  for (let i = 0; i < levels.length; i++) {
    if (state.points >= levels[i].min) index = i;
  }
  const current = levels[index];
  const next = levels[index + 1];
  return {
    name: current.n,
    percent: next ? Math.min(100, Math.round((state.points - current.min) / (next.min - current.min) * 100)) : 100,
    nextMin: next ? next.min : 0,
    remaining: next ? next.min - state.points : 0
  };
}

/* ===== سجل أحداث النقاط =====
   العميل بيقول «إيه اللي حصل» بس، ومش بيقول قيمته. السيرفر هو اللي بيحسب النقاط
   وبيرفض التكرار بنفسه، فالدفع التاني لنفس الحدث مش بيزوّد حاجة (duplicate = نجاح). */
function isoDate(d) {
  const x = d || new Date();
  return x.getFullYear() + "-" + pad2(x.getMonth() + 1) + "-" + pad2(x.getDate());
}

function pointEvent(kind, extra) {
  try {
    if (!state.rpEvents) state.rpEvents = [];
    const ev = Object.assign({
      client_id: "ev-" + Date.now().toString(36) + "-" + Math.random().toString(36).slice(2, 8),
      kind: kind,
      /* السيرفر بياخد ISO (YYYY-MM-DD)؛ dateKey المحلي شكله DD-MM-YYYY */
      date: isoDate()
    }, extra || {});
    state.rpEvents.push(ev);
    if (state.rpEvents.length > 400) state.rpEvents = state.rpEvents.slice(-400);
    saveState();
    pushPointEvents();
  } catch (error) {}
}

let pushingEvents = false;
function pushPointEvents() {
  try {
    if (pushingEvents) return;
    if (!window.RPServer || !RPServer.isSignedIn() || typeof RPServer.pushEvents !== "function") return;
    if (!state.rpEvents || !state.rpEvents.length) return;
    const batch = state.rpEvents.slice(0, 200);
    pushingEvents = true;
    RPServer.pushEvents(batch).then(function (res) {
      pushingEvents = false;
      if (!res || !res.ok) return;
      const data = res.data || {};
      const sent = {};
      batch.forEach(function (e) { sent[e.client_id] = true; });
      state.rpEvents = (state.rpEvents || []).filter(function (e) { return !sent[e.client_id]; });
      /* السيرفر هو المرجع في الرصيد */
      if (typeof data.balance === "number") state.points = data.balance;
      saveState();
      if (state.rpEvents.length) pushPointEvents();
    }).catch(function () { pushingEvents = false; });
  } catch (error) { pushingEvents = false; }
}
window.RP_pushPointEvents = pushPointEvents;
window.RP_pointEvent = pointEvent;
/* الاسم اللي sync-device بيدوّر عليه — كان ناقص فحدث العمل ما كانش بيتدفع للسيرفر */
window.pointEvent = pointEvent;

function addPoints(amount, reason) {
  state.points += amount;
  const today = dateKey();
  if (state.lastActive !== today) {
    state.streak = state.lastActive === yesterdayKey() ? state.streak + 1 : 1;
    state.lastActive = today;
  }
  state.history.unshift({ at: Date.now(), points: amount, reason: reason });

  state.history = state.history.slice(0, 80);
  saveState();
  showToast((amount >= 0 ? "+" : "−") + arUnit(Math.abs(amount), "point") + " · " + reason);
  refreshPointsDisplay();
}

function currentStreak() {
  const today = dateKey();
  const yest = yesterdayKey();
  if (state.lastActive === today || state.lastActive === yest) return Number(state.streak) || 0;
  return 0;
}

function refreshPointsDisplay() {
  const pointsValue = $("#points-value");
  if (pointsValue) pointsValue.textContent = (typeof arabicDigits === "function" ? arabicDigits(state.points) : state.points);

  const level = computeLevel();
  const levelName = $("#level-name");
  if (levelName) levelName.textContent = level.name;
  const levelBar = $("#level-bar");
  if (levelBar) levelBar.style.width = level.percent + "%";
  const streakValue = $("#streak-value");
  if (streakValue) streakValue.textContent = arStreak(currentStreak());
}

let audioContext = null;

function nativeHandlesAdhan() {
  const app = window.RamadanApp;
  return !!(app && app.handlesAdhan === true);
}

function adhanSoundGate() {
  try {
    if (nativeHandlesAdhan()) return false;
    if (!CONFIG.features || !CONFIG.features.adhanSound) return false;
    return true;
  } catch (e) { return false; }
}

function soundUrl(path) {
  const v = String(path || "");
  if (!v) return v;
  if (/^https?:\/\//i.test(v)) return v;
  try { return new URL(v, location.href).href; } catch (e) { return v; }
}
const ADHAN_SRC = "sounds/adhan_makkah_maghrib.mp3";
function adhanSrcNow() {
  try {
    const chosen = localStorage.getItem("rp-adhan-voice");
    if (chosen && /^[a-z0-9_.-]+$/i.test(chosen)) return "sounds/" + chosen;
  } catch (error) {}
  return ADHAN_SRC;
}
let adhanAudio = null;

function playAdhanTone(prayer) {
  if (!adhanSoundGate()) return;   /* الجسر بيملك الأذان — الصفحة ما تلمسش */
  /* نفس شروط إشعار الأذان: الصوت مقفول أو أذان الصلاة دي مقفول → مفيش صوت */
  if (!state.adhanSound) return;
  if (prayer && state.adhanPrayers && state.adhanPrayers[prayer] === false) return;
  try {
    const wantedSrc = adhanSrcNow();
    if (!adhanAudio || adhanAudio.getAttribute("data-src") !== wantedSrc) {
      adhanAudio = new Audio(soundUrl(wantedSrc));
      adhanAudio.setAttribute("data-src", wantedSrc);
    }
    adhanAudio.currentTime = 0;
    adhanAudio.volume = 0.9;
    const started = adhanAudio.play();
    if (started && started.catch) {
      started.catch(function () { playAdhanBeep(); });
    }
    return;
  } catch (error) {
  }
  playAdhanBeep();
}

function playAdhanBeep() {
  if (!adhanSoundGate()) return;
  try {
    audioContext = audioContext || new (window.AudioContext || window.webkitAudioContext)();
    const notes = [523.25, 659.25, 783.99, 1046.5];
    const start = audioContext.currentTime;
    notes.forEach(function (frequency, index) {
      const when = start + index * 0.6;
      const oscillator = audioContext.createOscillator();
      const gain = audioContext.createGain();
      oscillator.type = "sine";
      oscillator.frequency.value = frequency;
      gain.gain.setValueAtTime(0, when);
      gain.gain.linearRampToValueAtTime(0.22, when + 0.05);
      gain.gain.exponentialRampToValueAtTime(0.001, when + 1.5);
      oscillator.connect(gain);
      gain.connect(audioContext.destination);
      oscillator.start(when);
      oscillator.stop(when + 1.6);
    });
  } catch (error) {
  }
}

function sendNotification(title, body, opts) {
  showToast(title + " — " + body);
  try {
    if (window.Notification && Notification.permission === "granted") {
      const opts = { body: body, dir: "rtl", lang: "ar", tag: "rp-" + title, renotify: false };
      if (navigator.serviceWorker && navigator.serviceWorker.ready) {
        navigator.serviceWorker.ready.then(function (reg) {
          if (reg && reg.showNotification) reg.showNotification(title, opts);
          else { try { new Notification(title, opts); } catch (e) {} }
        }).catch(function () { try { new Notification(title, opts); } catch (e) {} });
      } else {
        try { new Notification(title, opts); } catch (e) {}
      }
    }
  } catch (error) {
  }
  const prayer = opts && opts.prayer;
  const wanted = adhanSoundGate() && state.adhanSound && !!prayer &&
    (!state.adhanPrayers || state.adhanPrayers[prayer] !== false) &&
    (!opts || opts.adhanNow !== false);
  if (wanted) playAdhanTone(prayer);
}

function checkReminders() {
  if (!CONFIG.features.reminders) return;
  const times = state.times;
  if (!times || !times.at || !state.today) return;
  const fajrAt = times.at.Fajr;
  const maghribAt = times.at.Maghrib;
  if (!fajrAt || !maghribAt) return;

  const now = Date.now();
  const notified = state.today.notified;
  const suhoorAt = fajrAt - CONFIG.suhoorMinutesBeforeFajr * 60000;
  const iftarAt = maghribAt - CONFIG.iftarMinutesBeforeMaghrib * 60000;

  if (state.suhoorAlert && !notified.suhoor && now >= suhoorAt && now < fajrAt) {
    notified.suhoor = now;
    saveState();
    sendNotification("تنبيه السحور", "فاضل " + CONFIG.suhoorMinutesBeforeFajr + " دقيقة لأذان الفجر");
  }

  if (state.iftarAlert && !notified.iftar && now >= iftarAt && now < maghribAt) {
    const minsLeft = Math.max(1, Math.round((maghribAt - now) / 60000));
    notified.iftar = now;
    saveState();
    sendNotification("تنبيه الإفطار", "المغرب بعد " + arabicDigits(minsLeft) + (minsLeft === 1 ? " دقيقة" : " دقايق"));
  }

  const leadMin = Number(state.preAdhanMinutes) || 0;
  if (leadMin > 0) {
    COUNTED_PRAYERS.forEach(function (key) {
      const at = times.at[key];
      if (!at) return;
      const fireAt = at - leadMin * 60000;
      const flag = "pre-" + key;
      if (now >= fireAt && now < at && !notified[flag]) {
        notified[flag] = now;
        saveState();
        sendNotification("قرب أذان " + prayerName(key),
          "فاضل " + leadMin + " دقيقة لأذان " + prayerName(key), { preAdhan: key, preAdhanVoice: pradhanVoice(), iqamaClip: iqamaClip() });
        if (adhanSoundGate()) { try { playAdhanBeep(); } catch (e) {} }
      }
    });
  }

  COUNTED_PRAYERS.forEach(function (key) {
    const at = times.at[key];
    const mins = Number((state.iqamaMinutes || {})[key] || 0);
    if (!at || !mins) return;
    const fireAt = at + mins * 60000;
    const flag = "iqama-" + key;
    if (now >= fireAt && now < fireAt + 15 * 60000 && !notified[flag]) {
      notified[flag] = now;
      saveState();
      sendNotification("إقامة " + prayerName(key), "قد قامت الصلاة — " + prayerName(key) + " بعد الأذان بـ" + mins + " دقيقة");
    }
  });

  COUNTED_PRAYERS.forEach(function (key) {
    const at = times.at[key];
    if (at && now >= at && now < at + 15 * 60000 && !notified["prayer-" + key]) {
      notified["prayer-" + key] = now;
      saveState();
      sendNotification("أذان " + prayerName(key), cleanTime((times.today || {})[key]),
          { prayer: key, adhanNow: (now - at) <= 2 * 60000, preAdhanVoice: pradhanVoice(), iqamaClip: iqamaClip() });
    }
  });
}

const DEEDS_PER_DAY = 30;

const DEED_CATS = [
  "قرآن", "فرائض", "ذكر", "ذكر", "ذكر", "صدقة", "صلة رحم", "صلة رحم", "فرائض", "قرآن",
  "فرائض", "صدقة", "خلق", "ذكر", "دعاء", "فرائض", "خلق", "صدقة", "مساعدة", "مساعدة",
  "قرآن", "قرآن", "قرآن", "فرائض", "فرائض", "ذكر", "ذكر", "فرائض", "مساعدة", "صلة رحم",
  "خلق", "خلق", "دعاء", "قرآن", "صدقة", "مساعدة", "خلق", "دعاء", "قرآن", "فرائض",
  "مساعدة", "خلق", "فرائض", "قرآن", "دعاء"
];

const DEED_QUOTA = { "فرائض": 6, "قرآن": 6, "ذكر": 4, "خلق": 4, "صدقة": 3, "دعاء": 3, "صلة رحم": 2, "مساعدة": 2 };

function seedFromKey(text) {
  let h = 2166136261;
  const str = String(text || "");
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 16777619); }
  return h >>> 0;
}
function mulberry32(seed) {
  let a = seed >>> 0;
  return function () {
    a = (a + 0x6D2B79F5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
function seededShuffle(list, seed) {
  const out = list.slice();
  const rand = mulberry32(seed);
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(rand() * (i + 1));
    const tmp = out[i]; out[i] = out[j]; out[j] = tmp;
  }
  return out;
}

function deedCategory(index) {
  return DEED_CATS[Number(index)] || "خلق";
}

function drawDailyDeeds() {
  const target = DEEDS_PER_DAY;
  const same = Array.isArray(state.today.deeds) && state.today.deeds.length === target &&
    state.today.deedsDate === dateKey();
  if (same) return;
  const seed = seedFromKey(dateKey() + "|deeds");
  const byCat = {};
  DATA.deeds.forEach(function (_, index) {
    const cat = deedCategory(index);
    (byCat[cat] = byCat[cat] || []).push(index);
  });
  let picked = [];
  Object.keys(DEED_QUOTA).forEach(function (cat, order) {
    const list = seededShuffle(byCat[cat] || [], seed + order * 977);
    picked = picked.concat(list.slice(0, DEED_QUOTA[cat]));
  });
  if (picked.length < target) {
    const rest = DATA.deeds.map(function (_, i) { return i; })
      .filter(function (i) { return picked.indexOf(i) < 0; });
    picked = picked.concat(seededShuffle(rest, seed + 7).slice(0, target - picked.length));
  }
  state.today.deeds = seededShuffle(picked.slice(0, target), seed + 13);
  state.today.deedsDate = dateKey();
  state.deedsPool = DATA.deeds.map(function (_, i) { return i; })
    .filter(function (i) { return state.today.deeds.indexOf(i) < 0; });
  const done = state.today.deedsDone || {};
  const kept = {};
  state.today.deeds.forEach(function (i) { if (done[i]) kept[i] = done[i]; });
  state.today.deedsDone = kept;
  saveState();
}

function replaceDeed(position) {
  const current = state.today.deeds[position];
  const cat = deedCategory(current);
  const unused = DATA.deeds.map(function (_, i) { return i; })
    .filter(function (i) { return state.today.deeds.indexOf(i) < 0; });
  const sameCat = unused.filter(function (i) { return deedCategory(i) === cat; });
  const pool = sameCat.length ? sameCat : unused;
  if (!pool.length) return;
  const newDeed = pool[Math.floor(Math.random() * pool.length)];
  delete state.today.deedsDone[current];
  state.today.deeds[position] = newDeed;
  state.deedsPool = unused.filter(function (i) { return i !== newDeed; });
  saveState();
  renderChallengesScreen();
}

function completedDeeds() {
  var done = state.today.deedsDone || {};
  return Object.keys(done).filter(function (k) { return !!done[k]; }).length;
}

const SURAH_LIST_KEY = "ramadan_plus_surah_list";
let surahList = [];
let surahListError = false;            // قائمة السور
let quranView = { mode: "list" };  // list أو read أو search
let searchResults = [];
let searchTerm = "";

async function loadSurahList() {
  if (surahList.length) return surahList;

  try {
    const cached = JSON.parse(localStorage.getItem(SURAH_LIST_KEY) || "null");
    if (cached && cached.length) {
      surahList = cached;
      return surahList;
    }
  } catch (error) { /* لا يوجد تخزين مؤقت */ }

  try {
    const response = await fetch(CONFIG.api.quran + "/surah", { signal: AbortSignal.timeout(10000) });
    const json = await response.json();
    surahList = json.data.map(function (surah) {
      return {
        number: surah.number,
        name: surah.name,
        ayahCount: surah.numberOfAyahs,
        place: surah.revelationType === "Meccan" ? TXT.quran.meccan : TXT.quran.medinan
      };
    });
    localStorage.setItem(SURAH_LIST_KEY, JSON.stringify(surahList));
  } catch (error) {
    /* مفيش كاش ومفيش نت: لازم المستخدم يعرف إن دي مشكلة اتصال مش «مفيش سور» */
    surahList = [];
    surahListError = true;
    showToast("مش قادر أجيب قائمة السور — جرّب تاني لما النت يرجع");
  }
  return surahList;
}

async function openSurah(number, scrollToAyah) {
  quranView = { mode: "read", number: number, loading: true, scrollToAyah: scrollToAyah || 0 };
  pushNavState("quran", "list");
  renderQuranScreen();

  let surah = null;
  const cacheKey = "ramadan_plus_surah_" + number;
  try {
    const cached = JSON.parse(localStorage.getItem(cacheKey) || "null");
    if (cached && cached.ayahs) surah = cached;
  } catch (error) { /* لا يوجد تخزين مؤقت */ }

  if (!surah) {
    try {
      const response = await fetch(CONFIG.api.quran + "/surah/" + number + "/" + CONFIG.api.quranEdition, { signal: AbortSignal.timeout(10000) });
      const json = await response.json();
      surah = {
        number: number,
        name: json.data.name,
        ayahs: json.data.ayahs.map(function (ayah) {
          return { number: ayah.numberInSurah, text: ayah.text };
        })
      };
      localStorage.setItem(cacheKey, JSON.stringify(surah));
    } catch (error) {
      quranView = { mode: "read", number: number, error: true };
      renderQuranScreen();
      return;
    }
  }

  quranView = { mode: "read", number: number, surah: surah, scrollToAyah: scrollToAyah || 0 };
  renderQuranScreen();

  if (scrollToAyah) {
    const target = document.getElementById("ayah-" + scrollToAyah);
    if (target) target.scrollIntoView({ block: "center" });
  }
}

function quranSearchVariants(term) {
  const raw = String(term || "").trim();
  if (!raw) return [];
  const strip = function (t) {
    return t.replace(/[\u064B-\u0652\u0670\u06D6-\u06ED\u0640]/g, "");
  };
  const norm = strip(raw)
    .replace(/[أإآٱ]/g, "ا")
    .replace(/ى/g, "ي")
    .replace(/ؤ/g, "و")
    .replace(/ئ/g, "ي");
  const out = [];
  const add = function (v) { const t = String(v || "").trim(); if (t && out.indexOf(t) < 0) out.push(t); };
  add(raw);
  add(norm);
  add(norm.replace(/ة/g, "ه"));
  add(norm.replace(/ة/g, "ه").replace(/ا/g, "و"));
  add(norm.replace(/ا/g, "و"));
  add(norm.replace(/ه$/, "ة"));
  add(norm.replace(/و/g, "ا"));
  return out.slice(0, 5);
}

let searchFailed = false;

async function searchQuran(term) {
  searchTerm = term.trim();
  if (!searchTerm) return;
  quranView = { mode: "search", loading: true };
  renderQuranScreen();

  try {
    const variants = quranSearchVariants(searchTerm);
    let matches = [];
    let answered = false;
    const seenRef = {};
    for (let v = 0; v < variants.length && matches.length < 12; v++) {
      try {
        const response = await fetch(CONFIG.api.quran + "/search/" + encodeURIComponent(variants[v]) + "/all/" + CONFIG.api.quranEdition, { signal: AbortSignal.timeout(12000) });
        const json = await response.json();
        answered = true;
        (json && json.data && json.data.matches ? json.data.matches : []).forEach(function (m) {
          const ref = (m.surah ? m.surah.number : 0) + ":" + (m.numberInSurah || m.aya || 0);
          if (seenRef[ref]) return;
          seenRef[ref] = 1;
          matches.push(m);
        });
      } catch (e) { /* صامت-مقصود: بنعدّي على الصيغة اللي فشلت ونكمل الباقي؛ لو كلهم فشلوا بنقول للمستخدم */ console.warn("quran search variant failed", e && e.message); }
    }
    if (!answered) {
      searchResults = [];
      searchFailed = true;
      quranView = { mode: "search", failed: true };
      renderQuranScreen();
      return;
    }
    searchFailed = false;
    const json = { data: { matches: matches } };
    searchResults = (json.data.matches || []).slice(0, 25).map(function (match) {
      return {
        surah: match.surah ? match.surah.number : 0,
        surahName: match.surah ? match.surah.name : "",
        ayah: match.numberInSurah || 0,
        text: match.text
      };
    });
  } catch (error) {
    searchResults = [];
  }
  quranView = { mode: "search" };
  renderQuranScreen();
}

function saveBookmark(surahNumber, surahName, ayahNumber) {
  state.bookmark = { surah: surahNumber, name: surahName, ayah: ayahNumber };
  saveState();
  showToast(TXT.quran.bookmarked);
}

function markKhatmaPage(page) {
  const p = Number(page) || 0;
  if (!p || state.khatmaDone) return { counted: false, closed: false };
  const before = Number(state.khatmaPages) || 0;
  if (p <= before) return { counted: false, closed: false };
  state.khatmaPages = Math.min(p, CONFIG.khatmaPages);
  const closed = state.khatmaPages >= CONFIG.khatmaPages;
  if (closed) {
    state.khatmaDone = true;
    state.khatmas = (Number(state.khatmas) || 0) + 1;
    if (state.today) state.today.khatmaDone = true;
    state.khatmaFinishedAt = Date.now();
    addPoints(CONFIG.points.khatma, "إكمال الختمة");
  }
  saveState();
  return { counted: true, closed: closed };
}
window.markKhatmaPage = markKhatmaPage;

function startNewKhatma() {
  state.khatmaPages = 0;
  state.khatmaDone = false;
  state.khatmaFinishedAt = 0;
  state.khatmaStartedAt = Date.now();
  if (state.today) state.today.khatmaDone = false;
  saveState();
  showToast("ختمة جديدة — ربنا يوفقك");
  renderCurrentScreen();
}
window.startNewKhatma = startNewKhatma;

function addWrdPage() {
  const pageNumber = state.today.wrdPages + 1;
  state.today.wrdPages = pageNumber;
  bumpCity("pages");
  bumpFamily("pages", 1);

  if (!state.today.pagePoints[pageNumber]) {
    state.today.pagePoints[pageNumber] = true;
    addPoints(CONFIG.points.quranPage, "صفحة قرآن");
    pointEvent("quran_page", { page: pageNumber });
  }

  markKhatmaPage((Number(state.khatmaPages) || 0) + 1);

  if (state.today.wrdPages >= state.wrdGoal && !state.today.wrdDone) {
    state.today.wrdDone = true;
    bumpCity("wird");
    addPoints(CONFIG.points.wrd, "إكمال الورد");
    pointEvent("wird_complete");
  }

  saveState();
  renderCurrentScreen();
  return { counted: true, closed: !!state.khatmaDone && Number(state.khatmaPages) >= CONFIG.khatmaPages, page: pageNumber };
}

function removeWrdPage() {
  if (state.today.wrdPages <= 0) return;
  state.today.wrdPages -= 1;
  saveState();
  renderCurrentScreen();
}

const SCREEN_RENDERERS = {
  home: renderHomeScreen,
  quran: renderQuranUnavailable,
  worship: renderWorshipScreen,
  challenges: renderChallengesScreen,
  account: renderAccountLegacy,
  city: renderCityScreen,
  journey: renderJourneyScreen,
  place: renderPlaceScreen,
  more: renderMoreScreen,
  daily: renderDailyScreen,
  charity: renderCharityScreen,
  planner: renderPlannerScreen,
  family: renderFamilyScreen,
  assistant: renderAssistantScreen,  groups: renderGroupsScreen,


};
let quranBootWait = null;
function renderQuranUnavailable() {
  const host = document.getElementById("screen-quran");
  if (!host) return;
  /* لو محرّك المصحف لسه ما اشتغلش (سكربت متأخر)، ده تحميل مش خطأ —
     نستنى لحد ما يسجّل نفسه ونعيد الرسم بدل ما نقول للمستخدم «تعذّر». */
  if (!window.DKQuran || !window.DKQuran.render) {
    host.innerHTML = sectionTitle("القرآن") +
      '<div class="card"><b>بنجهّز المصحف…</b>' +
        '<div class="muted small mt">بنحمّل نص القرآن وملفاته أول مرة. ثانية كمان.</div></div>';
    if (!quranBootWait) {
      const started = Date.now();
      quranBootWait = setInterval(function () {
        if (window.DKQuran && window.DKQuran.render) {
          clearInterval(quranBootWait); quranBootWait = null;
          SCREEN_RENDERERS.quran = window.DKQuran.render;
          try { renderCurrentScreen(); } catch (e) {}
          return;
        }
        if (Date.now() - started > 12000) {
          clearInterval(quranBootWait); quranBootWait = null;
          renderQuranUnavailableHard();
        }
      }, 150);
    }
    return;
  }
  SCREEN_RENDERERS.quran = window.DKQuran.render;
  try { window.DKQuran.render(); } catch (e) { renderQuranUnavailableHard(); }
}

function renderQuranUnavailableHard() {
  const host = document.getElementById("screen-quran");
  if (!host) return;
  host.innerHTML = sectionTitle("القرآن") +
    '<div class="card"><b>تعذّر تحميل شاشة القرآن</b>' +
      '<div class="muted small mt">الشاشة دي محتاجة ملفات المصحف، وملفاتها ما وصلتش. اتأكد من الاتصال وجرّب تاني.</div>' +
      '<button class="btn gold mt" data-action="reload-quran">حاول تاني</button></div>';
}
window.renderQuranUnavailable = renderQuranUnavailable;
SCREEN_RENDERERS.quran = renderQuranUnavailable;
SCREEN_RENDERERS["prayer-settings"] = renderPrayerSettingsScreen;
if (window.DKQuran && window.DKQuran.MODULE === true && window.DKQuran.render) SCREEN_RENDERERS.quran = window.DKQuran.render;
window.SCREEN_RENDERERS = SCREEN_RENDERERS;

const SCREEN_CHANGE_HOOKS = [];
const RP = {
  register: function (screen, fn) {
    if (!screen || typeof fn !== "function") return;
    SCREEN_RENDERERS[screen] = fn;
    /* موديول بيتحمّل بعد ما الشاشة تكون فتحت: نرسمها فورًا.
       الشرط القديم كان «الشاشة فاضية» — وكارت الخطأ بيملأها، فالموديول كان
       بيوصل ومبيتعرضش أبدًا. أي موديول بيوصل بقى بيعيد رسم شاشته. */
    try {
      if (typeof currentScreen !== "undefined" && currentScreen === screen) {
        fn();
      }
    } catch (error) {}
  },
  render: function (screen) { const r = SCREEN_RENDERERS[screen || currentScreen]; return r ? r() : undefined; },
  onScreenChange: function (fn) { if (typeof fn === "function") SCREEN_CHANGE_HOOKS.push(fn); },
  go: function (screen, opts) { return showScreen(screen, opts); }
};
window.RP = RP;
try { RP.onScreenChange(syncAssistFab); } catch (e) {}
try {
  RP.onScreenChange(function () {
    const t = document.getElementById("toast");
    if (t) { clearTimeout(t.hideTimer); t.classList.remove("show"); }
  });
} catch (e) {}
try {
  RP.onScreenChange(function (name) {
    if (name !== "quran") return;
    setTimeout(function () { try { ensureWirdSlotOnQuran(); } catch (error) {} }, 60);
  });
} catch (e) {}
function renderQuranScreen() { return RP.render("quran"); }
function appVersionLabel() {
  try {
    if (window.RAMADAN_APP_VERSION) return String(window.RAMADAN_APP_VERSION);
    const build = window.DK_DHIKR_BUILD || "";
    if (build) return "نسخة الويب · بناء " + String(build);   /* معرّف تقني — بيتعرض بـdata-latin */
  } catch (error) {}
  return "نسخة الويب";
}

function prayerSettingsGroupHtml() {
  const schoolLabel = Number(state.school) === 1 ? TXT.account.hanafi : TXT.account.shafi;
  const preAdhanLabel = Number(state.preAdhanMinutes) ? ("قبلها " + arabicDigits(state.preAdhanMinutes) + " دقيقة") : "مقفول";
  const voiceLabel = (PRADHAN_VOICES.filter(function (v) { return v[0] === pradhanVoice(); })[0] || ["a", "A"])[1];
  const clipLabel = (IQAMA_CLIPS.filter(function (c) { return c[0] === iqamaClip(); })[0] || ["", "apbif"])[1];
  const iqamaLabel = function (key) {
    const m = (state.iqamaMinutes && state.iqamaMinutes[key]) || 0;
    return m ? arabicDigits(m) + " دقيقة" : "بدون إقامة";
  };
  return iosGroup("المواقيت والأذان", [
      iosValueRow("طريقة الحساب", "choice-open", methodParams(state.method).n, "method-pick"),
      iosValueRow("مذهب العصر", "choice-open", schoolLabel, "school-pick"),
      iosSwitchRow("صوت الأذان", "toggle-adhan", !!state.adhanSound),
      iosValueRow("تذكير قبل الأذان", "choice-open", preAdhanLabel, "pre-adhan-pick"),
      iosValueRow("صوت ما قبل الأذان", "choice-open", voiceLabel, "pre-adhan-voice"),
      iosValueRow("مقطع الإقامة", "choice-open", clipLabel, "iqama-clip"),
      '<div class="ios-row ios-row-note"><span class="ios-row-label">أذان كل صلاة</span></div>'
    ].concat(COUNTED_PRAYERS.map(function (key) {
      return iosSwitchRow("أذان " + prayerName(key), "toggle-adhan-prayer", !!state.adhanPrayers[key], key);
    })).concat([
      '<div class="ios-row ios-row-note"><span class="ios-row-label">إقامة كل صلاة</span></div>'
    ]).concat(COUNTED_PRAYERS.map(function (key) {
      return iosValueRow("إقامة " + prayerName(key), "choice-open", iqamaLabel(key), "iqama-" + key);
    })).concat([
      iosSwitchRow("إشعار السحور", "toggle-suhoor", !!state.suhoorAlert),
      iosSwitchRow("إشعار الإفطار", "toggle-iftar", !!state.iftarAlert),
      iosActionRow("مركز الإشعارات", "notif-center")
    ]), timesSourceLine(true));
}

function syncAlertFlags() {
  const flags = {
    suhoor: state.suhoorAlert !== false,
    imsak: state.imsakAlert !== false,
    fajrMen: state.fajrMenAlert !== false,
    deed: state.deedAlert !== false
  };
  try { localStorage.setItem("rp-alert-flags", JSON.stringify(flags)); } catch (error) {}
  try {
    const app = window.RamadanApp;
    if (app && typeof app.setAlertFlags === "function") app.setAlertFlags(flags);
  } catch (error) {}
  return flags;
}

function renderAccountScreen() { return RP.render("account"); }

function renderPrayerSettingsScreen() {
  const host = $("#screen-prayer-settings");
  if (!host) return;
  host.innerHTML = sectionTitle("إعدادات الصلاة والأذان") +
    '<div class="card"><button class="ios-row ios-row-action" data-action="go-screen" data-screen="place">' +
      '<span class="ios-row-label">المدينة والموقع</span>' +
      '<span class="ios-row-value">' + escapeHtml(placeName()) + "</span>" +
      '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>' +
      '<button class="ios-row ios-row-action" data-action="go-screen" data-screen="adhan">' +
      '<span class="ios-row-label">أصوات الأذان (المؤذن)</span>' +
      '<span class="ios-row-value">' + escapeHtml((window.DKAdhan && DKAdhan.currentName && DKAdhan.currentName()) || "الافتراضي") + "</span>" +
      '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button></div>' +
    prayerSettingsGroupHtml();
}


const NAV_ICONS = {
  home: '<path d="M3 11l9-7 9 7v9a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/>',
  quran: '<path d="M4 6a2 2 0 0 1 2-2h5v16H6a2 2 0 0 1-2-2z"/><path d="M20 6a2 2 0 0 0-2-2h-5v16h5a2 2 0 0 0 2-2z"/>',
  worship: '<path d="M4 20h16"/><path d="M6 20v-6a6 6 0 0 1 12 0v6"/><path d="M12 4v3"/>',
  challenges: '<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3"/>',
  account: '<circle cx="12" cy="8" r="4"/><path d="M4 20a8 8 0 0 1 16 0"/>',
  city: '<path d="M3 20h18"/><path d="M5 20v-6h4v6"/><path d="M11 20V8h4v12"/><path d="M17 20v-4h3v4"/><path d="M13 5V3"/>',
  assistant: '<path d="M12 3l1.9 4.7 4.6 1.9-4.6 1.9L12 16.2l-1.9-4.7L5.5 9.6l4.6-1.9z"/>' +
             '<path d="M18.2 15.4l.8 1.9 1.9.8-1.9.8-.8 1.9-.8-1.9-1.9-.8 1.9-.8z"/>',
  dhikr: '<circle cx="12" cy="4.6" r="1.9"/><circle cx="18.4" cy="8.4" r="1.9"/><circle cx="18.4" cy="15.6" r="1.9"/>' +
         '<circle cx="12" cy="19.4" r="1.9"/><circle cx="5.6" cy="15.6" r="1.9"/><circle cx="5.6" cy="8.4" r="1.9"/>',
  journey: '<circle cx="12" cy="12" r="8.6"/><path d="M15.6 8.4l-2.1 5.1-5.1 2.1 2.1-5.1z"/>',
  more: '<circle cx="6" cy="7" r="1.6"/><circle cx="12" cy="7" r="1.6"/><circle cx="18" cy="7" r="1.6"/>'
      + '<circle cx="6" cy="13" r="1.6"/><circle cx="12" cy="13" r="1.6"/><circle cx="18" cy="13" r="1.6"/>'
      + '<circle cx="6" cy="19" r="1.6"/><circle cx="12" cy="19" r="1.6"/><circle cx="18" cy="19" r="1.6"/>'
};

const NAV_SETS = [
  ["home", "quran", "worship", "journey", "more"]
];
const NAV_LABELS = { dhikr: "رفيق الذكر", assistant: "المساعد", challenges: "التحديات", daily: "رسالة", account: "حسابي" };
const NAV_SHORT = { home: "الرئيسية", quran: "قرآن", worship: "عبادات", journey: "رحلتي", more: "المزيد" };
let navSet = 0;

function navSetHtml(set) {
  let names = NAV_SETS[set].slice();
  if (set === 1 && names.indexOf(currentScreen) === -1 && NAV_ICONS[currentScreen]) names.push(currentScreen);
  return names.map(function (name) {
    const icon = NAV_ICONS[name] || NAV_ICONS.more;
    return '<button class="nav-btn" data-screen="' + name + '">' +
      '<svg viewBox="0 0 24 24">' + icon + "</svg>" +
      "<span>" + (NAV_SHORT[name] || TXT.tabs[name] || NAV_LABELS[name] || name) + "</span></button>";
  }).join("");
}

function buildNavigation() {
  $("#nav").innerHTML =
    '<div class="nav-set" id="nav-set">' + navSetHtml(navSet) + "</div>" +
    (NAV_SETS.length > 1 ? '<button class="nav-more" id="nav-more" aria-label="باقي الأقسام"><svg viewBox="0 0 24 24"><path d="M9 6l6 6-6 6"/></svg></button>' : "") ;

  $("#nav").addEventListener("click", function (event) {
    const button = event.target.closest(".nav-btn");
    if (button) {
      quranView = { mode: "list" };
      showScreen(button.dataset.screen);
      return;
    }
    if (event.target.closest("#nav-more") && NAV_SETS.length > 1) {
      navSet = navSet === 0 ? 1 : 0;
      paintNavSet();
    }
  });

  const nav = $("#nav");
  let startX = null, moved = 0;
  nav.addEventListener("pointerdown", function (e) { startX = e.clientX; moved = 0; });
  nav.addEventListener("pointermove", function (e) { if (startX !== null) moved = e.clientX - startX; });
  nav.addEventListener("pointerup", function () {
    if (startX !== null && Math.abs(moved) > 30) {
      navSet = moved < 0 ? 1 : 0;   /* السحب لليسار بيفتح التاني (الاتجاه في RTL معكوس) */
      paintNavSet();
    }
    startX = null;
  });
  paintNavSet();
  wireNavScroll();
}

function wireNavScroll() {
  if (window.__navScrollWired) return;
  window.__navScrollWired = true;
  const nav = document.getElementById("nav");
  if (!nav) return;
  let lastY = window.scrollY || 0, travel = 0, idle = null;
  const reduce = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  function collapse(on) {
    if (reduce) return;
    nav.classList.toggle("nav-collapsed", on);
  }
  window.addEventListener("scroll", function () {
    const y = window.scrollY || 0;
    const delta = y - lastY;
    lastY = y;
    if (Math.abs(delta) < 3) return;
    travel = delta > 0 ? Math.max(0, travel + delta) : Math.min(0, travel + delta);
    if (travel > 12) { collapse(true); travel = 0; }
    else if (travel < -8) { collapse(false); travel = 0; }
    if (y <= 10) collapse(false);
    clearTimeout(idle);
    idle = setTimeout(function () { collapse(false); }, 600);
  }, { passive: true });
}

function paintNavSet() {
  const set = document.getElementById("nav-set");
  const more = document.getElementById("nav-more");
  if (set) {
    set.innerHTML = navSetHtml(navSet);
    set.classList.remove("nav-swap");
    void set.offsetWidth;          /* إعادة تشغيل الأنيميشن */
    set.classList.add("nav-swap");
  }
  if (more) more.classList.toggle("flipped", navSet === 1);
  document.querySelectorAll("#nav .nav-btn").forEach(function (b) {
    b.classList.toggle("active", b.dataset.screen === currentScreen);
  });
}

let navGoingBack = false;

const TOP_TABS = ["home", "quran", "worship", "assistant", "dhikr", "city", "more"];

function pushNavState(name, view) {
  if (navGoingBack) return;
  const state_ = { rpScreen: name, rpQuran: view || null };
  try {
    const sameTab = TOP_TABS.indexOf(name) !== -1 && TOP_TABS.indexOf(currentScreen) !== -1;
    if (sameTab) history.replaceState(state_, "", location.pathname + location.search);
    else history.pushState(state_, "", location.pathname + location.search);
  } catch (error) { /* بعض المتصفحات بتمنع تعديل التاريخ */ }
}

window.addEventListener("popstate", function (event) {
  /* لو شيت المساعد مفتوح، الرجوع يقفله الأول — مش يغيّر الشاشة اللي تحته */
  if (document.getElementById("assist-sheet")) {
    try { closeAssistSheet(); } catch (e) {}
    return;
  }
  const target = (event.state && event.state.rpScreen) || "home";
  const quranMode = (event.state && event.state.rpQuran) || "list";
  navGoingBack = true;
  quranView = { mode: quranMode, number: (quranView && quranView.number) || null };
  showScreen(target);
  navGoingBack = false;
});

function syncTabInk(root) {
  (root || document).querySelectorAll(".tabs").forEach(function (strip) {
    const active = strip.querySelector(".tab.active") || strip.querySelector(".tab.done");
    let ink = strip.querySelector(".tabs-ink");
    if (!active) { if (ink) ink.remove(); return; }
    if (!ink) { ink = document.createElement("i"); ink.className = "tabs-ink"; strip.appendChild(ink); }
    const tr = strip.getBoundingClientRect(), ar = active.getBoundingClientRect();
    ink.style.width = Math.max(10, Math.round(ar.width - 16)) + "px";
    ink.style.transform = "translateX(" + Math.round(ar.left - tr.left + 8) + "px)";
  });
}
document.addEventListener("click", function (event) {
  const tab = event.target && event.target.closest ? event.target.closest(".tab") : null;
  if (!tab) return;
  const strip = tab.parentNode;
  if (strip) {
    strip.querySelectorAll(".tab").forEach(function (t) { t.classList.remove("active"); });
    tab.classList.add("active");
  }
  setTimeout(function () { syncTabInk(); }, 0);
}, true);
window.addEventListener("resize", function () { try { syncTabInk(); } catch (e) {} });

(function () {
  let lastY = 0, idle = null;
  window.addEventListener("scroll", function () {
    const fab = document.querySelector(".assist-fab");
    if (!fab) return;
    const y = window.scrollY || document.documentElement.scrollTop || 0;
    if (Math.abs(y - lastY) > 2) {
      fab.classList.add("fab-tucked");
      lastY = y;
    }
    clearTimeout(idle);
    idle = setTimeout(function () { fab.classList.remove("fab-tucked"); fab.classList.remove("scrolled"); }, 300);
  }, { passive: true });
})();

function showScreen(name) {
  const rpPrev = currentScreen;
  if (name !== "quran") {
    stopSurahAudio();
    if (quranState().audioOn) { quranState().audioOn = false; saveState(); }
  }
  if (!navGoingBack && currentScreen && currentScreen !== name) {
    pushNavState(name, name === "quran" ? "list" : null);
  }
  currentScreen = name;
  try { localStorage.setItem("rp-last-screen", name); } catch (e) {}
  if (name !== "quran") hideQuranNowPlaying();
  try {
    ["theme-sheet", "notif-sheet", "choice-sheet", "dk-intro", "dk-sheet", "dk-player", "city-stage-sheet"].forEach(function (id) {
      const el = document.getElementById(id);
      if (el) closeSheet(el);
    });
    document.querySelectorAll(".dk-modal, .notif-scrim, .dhikr-intro, .dk-overlay, .city-stage-sheet").forEach(function (el) {
      if (el && el.parentNode) el.remove();
    });
  } catch (e) {}
  if (name === "home") { if (installPrompt) showInstallBar(); } else { hideInstallBar(); }
  document.body.classList.toggle("dk-on", name === "dhikr");
  try { if (typeof syncAssistFab === "function") syncAssistFab(); } catch (e) {}
  if (name === "home" && typeof homeSyncTick === "function") { try { homeSyncTick(); } catch (e) {} }
  /* أوّل ما التطبيق يفتح: نحمّل نص القرآن في الخلفية، عشان شاشة القرآن تفتح جاهزة */
  if (name === "home" && window.DKQuran && typeof DKQuran.isReady === "function" && !DKQuran.isReady()) {
    const kick = function () { try { DKQuran.load && DKQuran.load().catch(function () {}); } catch (e) {} };
    if (window.requestIdleCallback) requestIdleCallback(kick, { timeout: 2500 });
    else setTimeout(kick, 1200);
  }
  document.querySelectorAll(".screen").forEach(function (section) {
    section.classList.toggle("active", section.id === "screen-" + name);
  });
  document.querySelectorAll(".nav-btn").forEach(function (button) {
    button.classList.toggle("active", button.dataset.screen === name);
  });
  (function () {
    const ORDER = ["home", "quran", "worship", "journey", "more", "account", "daily", "charity", "planner", "family", "challenges", "assistant", "city", "dhikr", "place", "groups"];
    const a = ORDER.indexOf(rpPrev), b = ORDER.indexOf(name);
    const dir = (a >= 0 && b >= 0 && b < a) ? -1 : 1;
    const el = document.getElementById("screen-" + name);
    if (!el) return;
    el.style.setProperty("--rp-dir", String(dir));
    el.classList.remove("rp-enter");
    void el.offsetWidth;
    el.classList.add("rp-enter");
  })();
  renderCurrentScreen();
  clearUpdateBarClass();
  if (name === "home" && window.__rpUpdatePending) {
    setTimeout(function () { try { showUpdateBanner(); } catch (e) {} }, 500);
  }
  setTimeout(function () { try { syncTabInk(); } catch (e) {} }, 0);
  SCREEN_CHANGE_HOOKS.forEach(function (fn) { try { fn(name); } catch (e) {} });
  try {
    if (typeof navSet !== "undefined" && typeof paintNavSet === "function") {
      const has = document.querySelector('#nav-set [data-screen="' + name + '"]');
      if (!has && typeof navSetHtml === "function") {
        const other = navSet === 0 ? 1 : 0;
        if (navSetHtml(other).indexOf('data-screen="' + name + '"') >= 0) { navSet = other; paintNavSet(); }
      }
    }
  } catch (e) {}
  window.scrollTo(0, 0);
}

function resetScreenScroll() {
  try { window.scrollTo(0, 0); } catch (e) {}
  try {
    const host = document.getElementById("screen-" + currentScreen);
    if (host) host.scrollTop = 0;
    document.querySelectorAll(".screen").forEach(function (el) { el.scrollTop = 0; });
  } catch (e) {}
}

function renderCurrentScreen() {
  const renderer = SCREEN_RENDERERS[currentScreen];
  if (renderer) renderer();
  arDigitsDom(document.getElementById("screen-" + currentScreen) || document.body);
  resetScreenScroll();
}

function themeToggleButton() {
  const light = state.theme === "light";
  const icon = light
    ? '<path d="M20 14.5A8 8 0 0 1 9.5 4 8.5 8.5 0 1 0 20 14.5z"/>'
    : '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5L19 19M19 5l-1.5 1.5M6.5 17.5L5 19"/>';
  return '<button class="icon-btn theme-btn" data-action="theme-picker" aria-label="اختر الثيم — ' +
    THEME_NAMES[state.theme] + '"><svg viewBox="0 0 24 24">' + icon + "</svg></button>";
}

function sectionTitle(text, extraClass) {
  return '<div class="app-bar' + (extraClass ? " " + extraClass : "") + '">' +
    '<h2 class="screen-title"><span class="mark" aria-hidden="true">' +
      '<svg viewBox="0 0 24 24"><path d="M15 3a9 9 0 1 0 6 15.5A7.5 7.5 0 0 1 15 3z"/></svg>' +
    "</span>" + text + "</h2>" +
    themeToggleButton() +
    "</div>";
}

function progressBar(percent) {
  return '<div class="progress"><i style="width:' + Math.min(100, Math.max(0, percent)) + '%"></i></div>';
}


function iqamaLine(next) {
  if (!next || !next.key) return "";
  const mins = Number((state.iqamaMinutes || {})[next.key] || 0);
  if (mins <= 0) return "";
  const at = new Date(next.at.getTime() + mins * 60000);
  const hh = pad2(at.getHours()) + ":" + pad2(at.getMinutes());
  const today = new Date();
  const sameDay = at.getDate() === today.getDate() || next.tomorrow;
  if (!sameDay && at.getDate() !== next.at.getDate()) { /* لسه بنحسبها على وقت الصلاة نفسها */ }
  return '<div class="muted tiny" style="margin-top:6px">إقامة ' + next.name + " " + hh + " (بعد " + mins + " دقيقة)</div>";
}


function greetingNow() {
  const times = state.times && state.times.at ? state.times.at : null;
  const now = Date.now();
  if (times && times.Fajr && times.Dhuhr) {
    const fajr = new Date(times.Fajr).getTime();
    const dhuhr = new Date(times.Dhuhr).getTime();
    if (now >= fajr && now < dhuhr) return TXT.home.morningGreeting;
    return TXT.home.eveningGreeting;
  }
  const hour = new Date().getHours();
  return hour >= 5 && hour < 12 ? TXT.home.morningGreeting : TXT.home.eveningGreeting;
}

function heroCard() {
  const next = nextPrayer();
  const place = placeLabel();
  const greeting = greetingNow();

  let hijriText = "";
  if (state.hijri && state.hijri.month) {
    hijriText = arabicDigits(state.hijri.day) + " " + state.hijri.month.ar + " " + arabicDigits(state.hijri.year) + " هـ";
  }

  let prayerBlock = '<div class="muted small">' + TXT.home.fetchingTimes + "</div>";
  if (next) {
    prayerBlock =
      '<div class="muted small">' + TXT.home.nextPrayer + "</div>" +
      '<div class="prayer-name">' + next.name +
      (next.tomorrow ? ' <span class="tag">' + TXT.home.tomorrow + "</span>" : "") + "</div>" +
      '<div class="prayer-time">' + pad2(next.at.getHours()) + ":" + pad2(next.at.getMinutes()) + "</div>" +
      '<div class="countdown" id="countdown">--:--:--</div>' +
      '<div class="muted tiny">' + TXT.home.remaining + " · " + place + "</div>" +
      iqamaLine(next);
  } else if (state.times === null) {
    prayerBlock = '<div class="muted small">' + TXT.home.fetchingTimes + "</div>";
  } else {
    prayerBlock = '<div class="muted small">' + TXT.home.noTimes + "</div>";
  }

  return '<div class="card hero">' +
    '<svg class="hero-star" viewBox="0 0 100 100"><g fill="currentColor">' +
    '<rect x="26" y="26" width="48" height="48" rx="4"/>' +
    '<rect x="26" y="26" width="48" height="48" rx="4" transform="rotate(45 50 50)"/>' +
    "</g></svg>" +
    '<div class="greeting-sub muted small">' + greeting + "</div>" +
    (String(state.userName || "").trim() ? '<div class="greeting-name">' + escapeHtml(String(state.userName).trim()) + "</div>" : "") +
    (hijriText ? '<div class="muted tiny mt">' + hijriText + "</div>" : "") +
    '<div class="mt">' + prayerBlock + "</div>" +
    '<div class="row mt"><span class="muted tiny" style="flex:1">' +
      (state.citySource === "manual"
        ? "المواقيت على " + escapeHtml(state.city === "auto" ? "تلقائي" : state.city)
        : "المواقيت على " + escapeHtml(state.city === "auto" ? "تلقائي" : state.city) + " — " + (state.citySource === "fallback" ? "موقعك مش متاح" : "افتراضي") + "، اختار مدينتك") +
      '</span><select id="city-select" class="pill compact" style="max-width:44%">' + cityOptions() + "</select></div>" +
    "</div>";
}

function iftarCard() {
  const times = state.times;
  if (!times || !times.at || !times.at.Maghrib) return "";

  const now = Date.now();
  const maghrib = times.at.Maghrib;
  const fajrTomorrow = times.tomorrowFajrAt || (maghrib + 9 * 3600000);
  const isBeforeMaghrib = now < maghrib;
  const target = isBeforeMaghrib ? maghrib : fajrTomorrow - CONFIG.suhoorMinutesBeforeFajr * 60000;
  const label = isBeforeMaghrib ? TXT.home.iftarIn : TXT.home.suhoorIn;

  return '<div class="card"><div class="row">' +
    '<div><div class="muted small">فاضل على ' + (isBeforeMaghrib ? "الإفطار" : "السحور") + "</div>" +
    '<div class="big-number" id="meal-countdown">--</div>' +
    '<div class="muted tiny">بيتحدث كل ثانية</div></div>' +
    '<div class="muted tiny center">' +
    (isBeforeMaghrib ? "المغرب " + cleanTime(times.today.Maghrib) : "الفجر " + cleanTime(times.tomorrowFajr)) +
    "</div></div></div>";
}

function askNameOnce() {
  try { if (state.userName) { localStorage.setItem("rp-name-asked", "1"); return; } } catch (error) {}
  try {
    if (localStorage.getItem("rp-name-asked") === "1") return;
    if (state.userName) { localStorage.setItem("rp-name-asked", "1"); return; }
  } catch (e) { return; }
  if (document.getElementById("name-ask")) return;
  const overlay = document.createElement("div");
  overlay.id = "name-ask";
  overlay.className = "city-ask-overlay";
  overlay.innerHTML =
    '<div class="city-ask-card" role="dialog" aria-modal="true">' +
      '<button class="city-ask-x" data-action="name-ask-later" aria-label="إغلاق">×</button>' +
      '<div class="city-ask-title">نناديك إيه؟</div>' +
      '<div class="city-ask-body">اكتب الاسم اللي تحب التطبيق يناديك بيه في أول الشاشة. تقدر تغيّره بعدين من حسابي.</div>' +
      '<input id="name-ask-input" class="field city-ask-select" placeholder="اسمك" value="' + escapeHtml(state.userName || "") + '">' +
      '<button class="city-ask-btn primary" data-action="name-ask-save">تمام</button>' +
      '<button class="city-ask-btn ghost" data-action="name-ask-later">سيبها بعدين</button>' +
    "</div>";
  document.body.appendChild(overlay);
  document.body.classList.add("city-ask-open");
  const input = document.getElementById("name-ask-input");
  if (input) setTimeout(function () { try { input.focus(); } catch (e) {} }, 120);
}

function closeNameAsk() {
  const el = document.getElementById("name-ask");
  if (el) el.remove();
  document.body.classList.remove("city-ask-open");
  try { localStorage.setItem("rp-name-asked", "1"); } catch (e) {}
}

function askCityOnce() {
  try {
    if (localStorage.getItem("rp-city-asked") === "1") return;
    if (state.citySource === "manual") { localStorage.setItem("rp-city-asked", "1"); return; }
  } catch (e) { return; }
  if (document.getElementById("city-ask")) return;
  const overlay = document.createElement("div");
  overlay.id = "city-ask";
  overlay.className = "city-ask-overlay";
  overlay.innerHTML =
    '<div class="city-ask-card" role="dialog" aria-modal="true">' +
      '<button class="city-ask-x" data-action="city-ask-later" aria-label="إغلاق">×</button>' +
      '<div class="city-ask-title">إنت فين؟</div>' +
      '<div class="city-ask-body">المواقيت بتتحسب على مدينتك، عشان الأذان والإفطار والسحور يبقوا مضبوطين.</div>' +
      '<select id="city-ask-select" class="ios-select city-ask-select">' + cityOptions() + "</select>" +
      '<button class="city-ask-btn primary" data-action="city-ask-save">استخدم المدينة دي</button>' +
      '<button class="city-ask-btn" data-action="city-ask-gps">جيب موقعي تلقائي</button>' +
      '<button class="city-ask-btn ghost" data-action="city-ask-later">بعدين</button>' +
    "</div>";
  document.body.appendChild(overlay);
  document.body.classList.add("city-ask-open");
}

function closeCityAsk() {
  const el = document.getElementById("city-ask");
  if (el) el.remove();
  document.body.classList.remove("city-ask-open");
  try { localStorage.setItem("rp-city-asked", "1"); } catch (e) {}
  setTimeout(function () { try { askNameOnce(); } catch (e) {} }, 400);
}


let onboardStep = 0;
let obCity = "auto";
function tickSvg() {
  return '<svg class="ob-tick" viewBox="0 0 24 24"><path d="M4 12.5l5 5L20 6.5"/></svg>';
}

function onboardFinish() {
  try {
    localStorage.setItem("rp-onboarded", "1");
    localStorage.setItem("rp-name-asked", "1");
    localStorage.setItem("rp-city-asked", "1");
  } catch (e) {}
  const el = document.getElementById("onboarding");
  if (el) el.remove();
  document.body.classList.remove("city-ask-open");
  onboardStep = 0;
  try { if (window.Dhikr && Dhikr.ui && Dhikr.ui.showIntroIfNeeded) setTimeout(function () { Dhikr.ui.showIntroIfNeeded(); }, 700); } catch (e) {}
}

function maybeOnboard() {
  try {
    if (localStorage.getItem("rp-onboarded") === "1") return;
    const named = state.userName && state.userName !== CONFIG.userName;
    if (named && state.citySource === "manual") { localStorage.setItem("rp-onboarded", "1"); return; }
  } catch (e) { return; }
  if (document.getElementById("onboarding")) return;
  const dkIntro = document.getElementById("dk-intro");
  if (dkIntro) {
    const sc = dkIntro.__scrim || document.querySelector(".dk-overlay-scrim");
    if (sc) sc.remove();
    dkIntro.remove();
  }
  onboardStep = 0;
  obCity = state.citySource === "manual" && state.city ? state.city : "auto";
  renderOnboarding();
}

function onboardNotifCard() {
  const perm = (typeof Notification !== "undefined" && Notification.permission) ? Notification.permission : "unsupported";
  if (perm === "granted") {
    return '<div class="ob-card ok"><b>الإشعارات شغالة ✓</b>' +
      '<div class="ob-note">هنبعتلك الأذان والسحور والإفطار وأذكار الصباح والمساء في وقتهم.</div></div>';
  }
  if (perm === "denied") {
    return '<div class="ob-card warn"><b>الإشعارات مقفولة من المتصفح</b>' +
      '<div class="ob-note">التطبيق مش هيقدر ينبّهك. افتحها من إعدادات الموقع في المتصفح (أيقونة القفل جنب العنوان) وارجع فعّلها من «الإشعارات» في حسابي.</div></div>';
  }
  if (perm === "unsupported") {
    return '<div class="ob-card warn"><b>المتصفح ده مش بيدعم الإشعارات</b>' +
      '<div class="ob-note">تقدر تكمّل عادي، والتنبيهات هتفضل جوه التطبيق بس.</div></div>';
  }
  return '<div class="ob-card"><b>فعّل الإشعارات؟</b>' +
    '<div class="ob-note">عشان تعرف وقت الأذان والسحور والإفطار من غير ما تفتح التطبيق.</div></div>';
}

function renderOnboarding() {
  let el = document.getElementById("onboarding");
  if (!el) {
    el = document.createElement("div");
    el.id = "onboarding";
    el.className = "city-ask-overlay";
    document.body.appendChild(el);
  }
  document.body.classList.add("city-ask-open");
  const dots = [0, 1, 2].map(function (i) {
    return '<i class="ob-dot' + (i === onboardStep ? " on" : "") + '"></i>';
  }).join("");

  let body = "";
  if (onboardStep === 0) {
    body = '<div class="city-ask-title">نناديك إيه؟</div>' +
      '<div class="city-ask-body">الاسم اللي التطبيق يناديك بيه في أول الشاشة. تقدر تغيّره بعدين من حسابي.</div>' +
      '<input id="ob-name" class="field city-ask-select" placeholder="اسمك" value="' + escapeHtml(state.userName || "") + '">' +
      '<button class="city-ask-btn primary" data-ob="next">التالي</button>' +
      '<button class="city-ask-btn ghost" data-ob="skip">تخطي</button>';
  } else if (onboardStep === 1) {
    body = '<div class="city-ask-title">إنت فين؟</div>' +
      '<div class="city-ask-body">المواقيت بتتحسب على مدينتك، عشان الأذان والإفطار والسحور يبقوا مضبوطين.</div>' +
      '<div class="ob-list" id="ob-city-list">' +
        '<button class="ob-city' + (obCity === "auto" ? " on" : "") + '" data-ob="city" data-city="auto">' +
          '<span>تلقائي — استخدم موقعي</span>' + (obCity === "auto" ? tickSvg() : "") + "</button>" +
        CITY_TABLE.map(function (c) {
          return '<button class="ob-city' + (obCity === c.n ? " on" : "") + '" data-ob="city" data-city="' + escapeHtml(c.n) + '">' +
            "<span>" + escapeHtml(c.n) + "</span>" + (obCity === c.n ? tickSvg() : "") + "</button>";
        }).join("") +
      "</div>" +
      '<button class="city-ask-btn" data-ob="gps">جيب موقعي تلقائي</button>' +
      '<button class="city-ask-btn primary" data-ob="next">استخدم المدينة دي</button>' +
      '<button class="city-ask-btn ghost" data-ob="skip">تخطي</button>';
  } else {
    body = '<div class="city-ask-title">الإشعارات</div>' +
      '<div class="city-ask-body">آخر خطوة. اختار لو تحب ننبّهك، وتقدر تظبط كل نوع بعدين من الإعدادات.</div>' +
      onboardNotifCard() +
      ((typeof Notification !== "undefined" && Notification.permission === "default")
        ? '<button class="city-ask-btn primary" data-ob="notif">فعّل الإشعارات</button>' : "") +
      '<button class="city-ask-btn' + (typeof Notification !== "undefined" && Notification.permission === "default" ? "" : " primary") + '" data-ob="finish">ابدأ</button>' +
      '<button class="city-ask-btn ghost" data-ob="skip">تخطي</button>';
  }

  el.innerHTML = '<div class="city-ask-card" role="dialog" aria-modal="true">' +
      '<div class="ob-dots">' + dots + "</div>" + body + "</div>";

  const input = document.getElementById("ob-name");
  if (input) setTimeout(function () { try { input.focus(); } catch (e) {} }, 120);
}

document.addEventListener("click", function (ev) {
  const el = ev.target && ev.target.closest ? ev.target.closest("[data-ob]") : null;
  if (!el) return;
  const act = el.getAttribute("data-ob");
  if (act === "city") {
    obCity = el.getAttribute("data-city") || "auto";
    renderOnboarding();
    return;
  }
  if (act === "next") {
    if (onboardStep === 0) {
      const v = (document.getElementById("ob-name") || {}).value || "";
      const name = String(v).trim();
      if (name) { state.userName = name; saveState(); }
      onboardStep = 1;
      renderOnboarding();
      return;
    }
    if (onboardStep === 1) {
      applyCityPick(obCity || "auto");
      onboardStep = 2;
      renderOnboarding();
      return;
    }
  }
  if (act === "gps") {
    obCity = "auto";
    applyCityPick("auto");
    onboardStep = 2;
    renderOnboarding();
    return;
  }
  if (act === "notif") {
    if (typeof Notification === "undefined") { renderOnboarding(); return; }
    Notification.requestPermission().then(function () { renderOnboarding(); });
    return;
  }
  if (act === "finish") { onboardFinish(); showToast("أهلاً بيك في رمضان+"); return; }
  if (act === "skip") {
    if (onboardStep < 2) { onboardStep += 1; renderOnboarding(); }
    else onboardFinish();
    return;
  }
});

function ensureWirdSlotOnQuran() {
  const host = document.getElementById("screen-quran");
  if (!host) return;
  let slot = document.getElementById("wird-reminder-slot");
  if (!slot) {
    slot = document.createElement("div");
    slot.id = "wird-reminder-slot";
  }
  if (slot.parentNode !== host) host.appendChild(slot);
  try { if (window.DKWird && DKWird.mount) DKWird.mount(); } catch (error) {}
  [200, 600, 1200].forEach(function (delay) {
    setTimeout(function () {
      if (currentScreen !== "quran") return;
      const target = document.getElementById("screen-quran");
      let node = document.getElementById("wird-reminder-slot");
      if (!target) return;
      if (!node) {
        node = document.createElement("div");
        node.id = "wird-reminder-slot";
      }
      if (node.parentNode !== target) {
        target.appendChild(node);
        try { if (window.DKWird && DKWird.mount) DKWird.mount(); } catch (error) {}
      }
    }, delay);
  });
}

function wirdHomeCard() {
  const pct = Math.round((state.today.wrdPages / state.wrdGoal) * 100);
  const done = state.today.wrdPages >= state.wrdGoal;
  return '<div class="card h2-wird h2-wird-mini">' +
    '<div class="h2-wird-top"><b class="h2-wird-title">' + TXT.home.wrdToday + "</b>" +
      '<span class="h2-wird-count">' + arabicDigits(state.today.wrdPages) + "/" + arabicDigits(state.wrdGoal) + " " + TXT.home.pages + "</span></div>" +
    '<div class="h2-wird-bar">' + progressBar(pct) + "</div>" +
    '<button class="btn gold wide mt" data-action="go-screen" data-screen="quran">' +
      (done ? "تم ورد النهاردة ✓ — اقرا زيادة" : "كمّل") + "</button></div>";
}

function adhkarHomeCard() {
  const t = state.times || {};
  const now = Date.now();
  const at = function (hhmm) {
    const m = /^(\d{1,2}):(\d{2})/.exec(String(hhmm || ""));
    if (!m) return null;
    const d = new Date(); d.setHours(Number(m[1]), Number(m[2]), 0, 0); return d.getTime();
  };
  const fajr = at(t.Fajr), sunrise = at(t.Sunrise), asr = at(t.Asr), maghrib = at(t.Maghrib);
  let key = "morning", title = TXT.worship.morning, windowText = "";
  if (fajr && sunrise && now >= fajr && now < sunrise) { key = "morning"; windowText = "وقتها دلوقتي"; }
  else if (asr && maghrib && now >= asr && now < maghrib) { key = "evening"; title = TXT.worship.evening; windowText = "وقتها دلوقتي"; }
  else if (asr && now < asr) { key = "morning"; title = TXT.worship.morning; windowText = "بعد الفجر"; }
  else { key = "evening"; title = TXT.worship.evening; windowText = "بعد العصر"; }
  const list = key === "morning" ? DATA.morning : DATA.evening;
  let count = 0;
  let doneFromStore = false;
  try {
    const comp = (window.DhikrCompanion && DhikrCompanion.get) ? DhikrCompanion.get() : null;
    const box = comp && comp.adhkar ? comp.adhkar[key] : null;
    const progress = box && box.progress ? box.progress : null;
    const today = (typeof adhkarToday === "function") ? adhkarToday() : "";
    if (progress && (!progress.date || progress.date === today)) {
      const ids = Array.isArray(progress.doneIds) ? progress.doneIds : [];
      count = ids.length;
      doneFromStore = (list || []).length > 0 && ids.length >= (list || []).length;
    }
  } catch (error) {}
  if (!count) {
    (list || []).forEach(function (item, i) {
      if ((state.today.adhkar[key + "-" + i] || 0) >= item.n) count++;
    });
  }
  const done = doneFromStore || !!(state.today && state.today.adhkarDone && state.today.adhkarDone[key]);
  return '<button class="card h2-shortcut" data-action="adhkar-open" data-key="' + key + '">' +
    '<span class="h2-sc-title">' + escapeHtml(title) + "</span>" +
    '<span class="h2-sc-sub">' + (done ? "خلصتها ✓" : windowText + " · " + arabicDigits(count) + "/" + arabicDigits((list || []).length)) + "</span>" +
    '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>';
}

function minHHMMLocal(ms) {
  const d = new Date(ms);
  return (d.getHours() < 10 ? "0" : "") + d.getHours() + ":" + (d.getMinutes() < 10 ? "0" : "") + d.getMinutes();
}

function nextReminderCard() {
  let next = null;
  try {
    const scheduler = window.Dhikr && Dhikr.DhikrScheduler;
    if (scheduler && typeof scheduler.slotsFor === "function") {
      const now = Date.now();
      scheduler.slotsFor(new Date()).forEach(function (slot) {
        if (!slot || !slot.atMs || slot.atMs <= now) return;
        if (scheduler.isFired && scheduler.isFired(slot)) return;
        const mins = Math.max(1, Math.round((slot.atMs - now) / 60000));
        if (!next || mins < next.mins) {
          next = { mins: mins, at: slot.time || minHHMMLocal(slot.atMs), title: slot.title || "تذكير" };
        }
      });
    }
  } catch (e) {}
  const mins = next ? Math.max(1, Number(next.mins) || 0) : 0;
  return '<button class="card h2-shortcut" data-action="go-dhikr-schedule">' +
    '<span class="h2-sc-title">أقرب تذكير</span>' +
    '<span class="h2-sc-sub">' + (next ? '<bdi dir="ltr">' + escapeHtml(next.at) + "</bdi> · " + escapeHtml(next.title) + " — بعد " + arabicDigits(mins) + " دقيقة" : "مفيش تذكير جاي النهاردة") + "</span>" +
    '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>';
}


const PC_ICONS = {
  Fajr: '<path d="M4 18h16"/><path d="M12 4v4"/><path d="M6 10l2 2"/><path d="M18 10l-2 2"/><path d="M3 18a9 9 0 0 1 18 0"/>',
  Sunrise: '<path d="M4 18h16"/><path d="M12 10V4"/><path d="M8 8l4-4 4 4"/><path d="M3 18a9 9 0 0 1 18 0"/>',
  Dhuhr: '<circle cx="12" cy="12" r="4"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2"/>',
  Asr: '<circle cx="12" cy="12" r="4"/><path d="M12 3v2M12 19v2M3 12h2M19 12h2M6 6l1.5 1.5M16.5 16.5L18 18M18 6l-1.5 1.5M7.5 16.5L6 18"/>',
  Maghrib: '<path d="M4 18h16"/><path d="M12 14V6"/><path d="M8 10l4 4 4-4"/><path d="M3 18a9 9 0 0 1 18 0"/>',
  Isha: '<path d="M20 14.5A8 8 0 1 1 10 4a6.5 6.5 0 0 0 10 10.5z"/>'
};
const PC_KEYS = [["Fajr", "الفجر"], ["Sunrise", "الشروق"], ["Dhuhr", "الظهر"], ["Asr", "العصر"], ["Maghrib", "المغرب"], ["Isha", "العشاء"]];


function toDateValue(value) {
  if (value === null || value === undefined || value === "") return null;
  if (value instanceof Date) return isNaN(value.getTime()) ? null : value;
  if (typeof value === "number") { const d = new Date(value); return isNaN(d.getTime()) ? null : d; }
  if (typeof value === "string") {
    const m = /^(\d{1,2}):(\d{2})/.exec(value.trim());
    if (m) { const d = new Date(); d.setHours(Number(m[1]), Number(m[2]), 0, 0); return d; }
    const d = new Date(value);
    return isNaN(d.getTime()) ? null : d;
  }
  if (typeof value === "object" && typeof value.at === "string") return toDateValue(value.at);
  return null;
}

function normalizeTimesInPlace(times) {
  if (!times || typeof times !== "object" || !times.at) return times;
  Object.keys(times.at).forEach(function (key) {
    const d = toDateValue(times.at[key]);
    if (d) times.at[key] = d;
  });
  return times;
}

function safeCard(label, fn) {
  try { return fn(); } catch (error) {
    try { console.warn("card failed:", label, error && error.message); } catch (e) {}
    return '<div class="card"><div class="muted small">مش قادر أعرض ' + escapeHtml(label) + " دلوقتي.</div></div>";
  }
}

function pcClock(value) {
  const d = toDateValue(value);
  if (!d) return "--:--";
  return pad2(d.getHours()) + ":" + pad2(d.getMinutes());
}
function pcTime(key) {
  return pcClock(state.times && state.times.at ? state.times.at[key] : null);
}

function pcDates() {
  const now = new Date();
  const greg = now.toLocaleDateString("ar-EG", { day: "numeric", month: "long", year: "numeric" });
  const weekday = now.toLocaleDateString("ar-EG", { weekday: "long" });
  let hijri = "";
  if (state.hijri && state.hijri.month) hijri = state.hijri.day + " " + state.hijri.month.ar + " " + state.hijri.year + " هـ";
  return { greg: greg, weekday: weekday, hijri: hijri };
}


function pcPlaceholderNote() {
  if (state.citySource === "fallback" || (state.city === "auto" && state.citySource !== "auto")) {
    return '<button class="pc-note pc-city-btn" data-action="go-screen" data-screen="place">مواقيت افتراضية على ' +
      escapeHtml(placeName()) + ' — دوس لتغيير مدينتك ›</button>';
  }
  return "";
}

function pcTimesList(nextKey) {
  /* لو الصلاة الجاية فجر بكرة، فجر النهاردة اللي في القائمة رقم تاني — لازم يتقال */
  const next = (typeof nextPrayer === "function") ? nextPrayer() : null;
  const nextIsTomorrow = !!(next && next.tomorrow);
  return '<div class="pc-times">' + PC_KEYS.map(function (pair) {
    const on = pair[0] === nextKey ? " on" : "";
    const dayTag = (nextIsTomorrow && pair[0] === "Fajr") ? ' <i class="pc-daytag">النهاردة</i>' : "";
    return '<div class="pc-trow' + on + '">' +
      '<span class="pc-ico"><svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true">' + PC_ICONS[pair[0]] + "</svg></span>" +
      '<span class="pc-tname">' + pair[1] + dayTag + "</span>" +
      '<span class="pc-tval">' + pcTime(pair[0]) + "</span></div>";
  }).join("") + "</div>";
}


function setFajrRecorded(on) {
  const today = dateKey();
  if (!Array.isArray(state.fajrDays)) state.fajrDays = [];
  const todayKey = fajrSortKey(today);
  const has = state.fajrDays.some(function (d) { return fajrSortKey(d) === todayKey; });
  state.today.fajrRecorded = has;   /* مرآة للقراءة القديمة، مش مصدر */
  if (on && !has) {
    state.fajrDays.push(today);
    state.today.fajrRecorded = true;
    if (state.today.prayers) state.today.prayers.Fajr = true;
    bumpCity("fajr");
    addPoints(CONFIG.points.fajr, "سجل الفجر");
    pointEvent("fajr_record");
  } else if (!on && has) {
    for (let i = state.fajrDays.length - 1; i >= 0; i--) {
      if (fajrSortKey(state.fajrDays[i]) === todayKey) state.fajrDays.splice(i, 1);
    }
    state.today.fajrRecorded = false;
    if (state.today.prayers) state.today.prayers.Fajr = false;
    addPoints(-CONFIG.points.fajr, "تراجع عن تسجيل الفجر");
    showToast("اتشال تسجيل فجر النهاردة");
  }
}

function pcPrayerChips() {
  if (typeof ensureToday === "function") ensureToday();
  var today = (state.today && state.today.prayers) || {};
  var chips = COUNTED_PRAYERS.map(function (key) {
    var done = !!today[key];
    return '<button class="pill' + (done ? " done" : "") + '" data-action="toggle-prayer" data-key="' + key +
      '" aria-pressed="' + (done ? "true" : "false") + '">' +
      (done ? "✓ " : "") + prayerName(key) + "</button>";
  }).join("");
  var fjs = fajrStats();
  var fajrDone = fjs.recordedToday;
  var days = fjs.count;
  return '<div class="pc-prayers-label">سجّل اللي صليته — اضغط على الصلاة تاني عشان تشيلها</div>' +
    '<div class="pc-prayers">' + chips + "</div>" +
    '<div class="pc-streak">' + (days > 0 ? arUnit(days, "day") + " في الفجر" : "لسه ما سجلتش فجر") + "</div>";
}

function prayerCardHtml(shape) {
  const next = nextPrayer();
  const d = pcDates();
  /* لو الوقت الجاي بتاع بكرة، لازم يتقال — عشان ما يختلفش مع القائمة اللي تحته */
  const nextName = next ? (next.tomorrow ? next.name + " بكرة" : next.name) : "—";
  const nextKey = next ? next.key : "";
  const nextTime = next ? pcClock(next.at) : "--:--";
  const countdown = '<div class="pc-count" data-pc-count>--:--:--</div>';
  const ready = !!(state.times && state.times.at);

  if (!ready) {
    return '<div class="card pc pc-' + shape + '">' +
      '<div class="pc-head"><span class="pc-hijri">' + escapeHtml(arabicDigits(d.hijri)) + "</span>" +
      '<span class="pc-greg">' + escapeHtml(d.weekday + " · " + d.greg) + "</span></div>" +
      '<div class="muted small mt">' + (state.times === null ? TXT.home.fetchingTimes : TXT.home.noTimes) + "</div></div>";
  }

  if (shape === "wide") {
    return '<div class="card pc pc-wide">' +
      '<div class="pc-side">' + pcPlaceholderNote() + pcTimesList(nextKey) + "</div>" +
      '<div class="pc-main">' +
        '<span class="pc-ico big"><svg viewBox="0 0 24 24" width="28" height="28" aria-hidden="true">' + (PC_ICONS[nextKey] || PC_ICONS.Dhuhr) + "</svg></span>" +
        '<div class="pc-next">باقي على ' + nextName + "</div>" +
        countdown +
        '<div class="pc-when">' + nextTime + "</div>" +
        pcPrayerChips() +
      "</div></div>";
  }

  if (shape === "compact") {
    return '<div class="card pc pc-compact">' +
      '<div class="pc-row"><b>' + nextName + '</b><span class="pc-when">' + nextTime + "</span></div>" +
      '<div class="pc-next">باقي على الأذان</div>' +
      countdown.replace("--:--:--", "") +
      pcPrayerChips() +
      "</div>";
  }

  return '<div class="card pc pc-full">' +
    '<div class="pc-head"><span class="pc-hijri">' + escapeHtml(arabicDigits(d.hijri)) + "</span>" +
    '<span class="pc-greg">' + escapeHtml(d.weekday + " · " + d.greg) + "</span></div>" +
    '<div class="pc-hero">' +
      '<div class="pc-next">باقي على ' + nextName + "</div>" +
      countdown +
      '<div class="pc-when">الأذان ' + nextTime + " · " + escapeHtml(placeLabel()) + "</div>" +
    "</div>" +
    pcPlaceholderNote() +
    pcTimesList(nextKey) +
    pcPrayerChips() +
    "</div>";
}


function h2RecordButton(key) {
  const done = !!(state.today && state.today.prayers && state.today.prayers[key]);
  return '<button class="h2-rec' + (done ? " done" : "") + '" data-action="toggle-prayer" data-key="' + key +
    '" aria-label="' + (done ? "تمت " : "سجّل ") + escapeHtml(prayerName(key)) + '" aria-pressed="' + (done ? "true" : "false") + '">' +
    (done ? '<svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true"><path d="M20 6L9 17l-5-5" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/></svg>'
          : '<svg viewBox="0 0 24 24" width="16" height="16" aria-hidden="true"><circle cx="12" cy="12" r="8" fill="none" stroke="currentColor" stroke-width="2"/></svg>') +
    "</button>";
}

function h2TimesTable(nextKey) {
  /* نفس السبب: فجر النهاردة في الجدول رقم، وفجر بكرة في الكارت رقم تاني */
  const np = (typeof nextPrayer === "function") ? nextPrayer() : null;
  const nextIsTomorrow = !!(np && np.tomorrow);
  return '<div class="h2-table">' + PC_KEYS.map(function (pair) {
    const key = pair[0];
    const isFard = COUNTED_PRAYERS.indexOf(key) >= 0;
    const done = isFard && !!(state.today && state.today.prayers && state.today.prayers[key]);
    return '<div class="h2-row' + (key === nextKey ? " on" : "") + (done ? " done" : "") + '">' +
      '<span class="h2-name">' + escapeHtml(pair[1]) + (done ? ' <i class="h2-word">تمت</i>' : "") +
        (nextIsTomorrow && key === "Fajr" ? ' <i class="pc-daytag">النهاردة</i>' : "") + "</span>" +
      '<span class="h2-time" dir="ltr"><bdi>' + pcTime(key) + "</bdi></span>" +
      (isFard ? h2RecordButton(key) : '<span class="h2-rec-space"></span>') +
      "</div>";
  }).join("") + "</div>";
}

function prayerCardV2() {
  const next = nextPrayer();
  const d = pcDates();
  const nextName = next ? (next.tomorrow ? next.name + " بكرة" : next.name) : "—";
  const nextKey = next ? next.key : "";
  const nextTime = next ? pcClock(next.at) : "--:--";
  const ready = !!(state.times && state.times.at);
  if (!ready) {
    return '<div class="card h2-prayer"><div class="h2-head"><b class="h2-title">مواقيت اليوم</b>' +
      '<span class="h2-hijri">' + escapeHtml(arabicDigits(d.hijri)) + "</span></div>" +
      '<div class="muted small mt">' + (state.times === null ? TXT.home.fetchingTimes : TXT.home.noTimes) + "</div></div>";
  }
  const placeholder = state.citySource === "fallback" || (state.city === "auto" && state.citySource !== "auto");
  return '<div class="card h2-prayer">' +
    '<div class="h2-head"><b class="h2-title">مواقيت اليوم</b>' +
      '<span class="h2-hijri">' + escapeHtml(arabicDigits(d.hijri)) + "</span></div>" +
    '<div class="h2-count">' +
      '<div class="h2-label">باقي على ' + escapeHtml(nextName) + "</div>" +
      '<div class="h2-digits" data-pc-count>--:--:--</div>' +
      '<div class="h2-unit">ساعة : دقيقة : ثانية</div>' +
      '<div class="h2-when">الأذان <bdi dir="ltr">' + nextTime + "</bdi> · " + escapeHtml(placeLabel()) + "</div>" +
    "</div>" +
    (placeholder ? '<div class="h2-city"><button class="h2-badge" data-action="go-screen" data-screen="place">مواقيت افتراضية — دوس لتغيير مدينتك ›</button></div>' : "") +
    h2TimesTable(nextKey) +
    "</div>";
}

function fajrStreakRow() {
  const fjs = fajrStats();
  const days = fjs.count;
  const done = fjs.recordedToday;
  const next = fjs.next;
  const hint = next
    ? "باقي " + arUnit(next.left, "day") + " على وسام «" + next.badge.name + "»"
    : "خدت كل أوسمة الفجر — " + arUnit(days, "day") + " فجر متتابع";
  return '<div class="card h2-fajr" data-action="go-fajr" role="button" tabindex="0">' +
    '<span class="h2-fajr-ico"><svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true"><path d="M17 12a5 5 0 1 1-5-5 6.5 6.5 0 1 0 5 5z" fill="currentColor"/></svg></span>' +
    '<span class="h2-fajr-title">سجل الفجر</span>' +
    '<span class="h2-fajr-days">' + arUnit(days, "day") + "</span>" +
    (done ? '<span class="h2-fajr-done">✓ تمت</span>' : "") +
    '<svg class="ios-chev h2-fajr-chev" viewBox="0 0 24 24" aria-hidden="true"><path d="M15 5l-7 7 7 7"/></svg>' +
    '<span class="h2-fajr-hint">' + escapeHtml(hint) + "</span>" +
    "</div>";
}

function homeSyncTick() {
  if (!window.RPServer || !RPServer.isSignedIn()) return;
  RPServer.syncNow().then(function (res) {
    if (!res || !res.ok || !res.data) return;
    state.serverSnapshot = { at: Date.now(), data: { points: res.data.points, daily: res.data.daily, rewards: res.data.rewards } };
    /* GET /sync بيرجّع points.balance — هو المرجع، ولو اختلف عن المحلي فالمحلي هو الغلط */
    const bal = (res.data.points && typeof res.data.points === "object")
      ? Number(res.data.points.balance)
      : Number(res.data.points);
    if (isFinite(bal) && bal >= 0) state.points = bal;
    saveState();
    if (typeof pushPointEvents === "function") pushPointEvents();
  });
}

var SURPRISE_VERSES = [{"s": 2,"a": 152,"t": "فَٱذْكُرُونِىٓ أَذْكُرْكُمْ وَٱشْكُرُوا۟ لِى وَلَا تَكْفُرُونِ"},{"s": 2,"a": 186,"t": "وَإِذَا سَأَلَكَ عِبَادِى عَنِّى فَإِنِّى قَرِيبٌ أُجِيبُ دَعْوَةَ ٱلدَّاعِ إِذَا دَعَانِ فَلْيَسْتَجِيبُوا۟ لِى وَلْيُؤْمِنُوا۟ بِى لَعَلَّهُمْ يَرْشُدُونَ"},{"s": 2,"a": 216,"t": "كُتِبَ عَلَيْكُمُ ٱلْقِتَالُ وَهُوَ كُرْهٌ لَّكُمْ وَعَسَىٰٓ أَن تَكْرَهُوا۟ شَيْـًٔا وَهُوَ خَيْرٌ لَّكُمْ وَعَسَىٰٓ أَن تُحِبُّوا۟ شَيْـًٔا وَهُوَ شَرٌّ لَّكُمْ وَٱللَّهُ يَعْلَمُ وَأَنتُمْ لَا تَعْلَمُونَ"},{"s": 2,"a": 286,"t": "لَا يُكَلِّفُ ٱللَّهُ نَفْسًا إِلَّا وُسْعَهَا لَهَا مَا كَسَبَتْ وَعَلَيْهَا مَا ٱكْتَسَبَتْ رَبَّنَا لَا تُؤَاخِذْنَآ إِن نَّسِينَآ أَوْ أَخْطَأْنَا رَبَّنَا وَلَا تَحْمِلْ عَلَيْنَآ إِصْرًا كَمَا حَمَلْتَهُۥ عَلَى ٱلَّذِينَ مِن قَبْلِنَا رَبَّنَا وَلَا تُحَمِّلْنَا مَا لَا طَاقَةَ لَنَا بِهِۦ وَٱعْفُ عَنَّا وَٱغْفِرْ لَنَا وَٱرْحَمْنَآ أَنتَ مَوْلَىٰنَا فَٱنصُرْنَا عَلَى ٱلْقَوْمِ ٱلْكَٰفِرِينَ"},{"s": 2,"a": 45,"t": "وَٱسْتَعِينُوا۟ بِٱلصَّبْرِ وَٱلصَّلَوٰةِ وَإِنَّهَا لَكَبِيرَةٌ إِلَّا عَلَى ٱلْخَٰشِعِينَ"},{"s": 3,"a": 139,"t": "وَلَا تَهِنُوا۟ وَلَا تَحْزَنُوا۟ وَأَنتُمُ ٱلْأَعْلَوْنَ إِن كُنتُم مُّؤْمِنِينَ"},{"s": 3,"a": 159,"t": "فَبِمَا رَحْمَةٍ مِّنَ ٱللَّهِ لِنتَ لَهُمْ وَلَوْ كُنتَ فَظًّا غَلِيظَ ٱلْقَلْبِ لَٱنفَضُّوا۟ مِنْ حَوْلِكَ فَٱعْفُ عَنْهُمْ وَٱسْتَغْفِرْ لَهُمْ وَشَاوِرْهُمْ فِى ٱلْأَمْرِ فَإِذَا عَزَمْتَ فَتَوَكَّلْ عَلَى ٱللَّهِ إِنَّ ٱللَّهَ يُحِبُّ ٱلْمُتَوَكِّلِينَ"},{"s": 3,"a": 173,"t": "ٱلَّذِينَ قَالَ لَهُمُ ٱلنَّاسُ إِنَّ ٱلنَّاسَ قَدْ جَمَعُوا۟ لَكُمْ فَٱخْشَوْهُمْ فَزَادَهُمْ إِيمَٰنًا وَقَالُوا۟ حَسْبُنَا ٱللَّهُ وَنِعْمَ ٱلْوَكِيلُ"},{"s": 6,"a": 17,"t": "وَإِن يَمْسَسْكَ ٱللَّهُ بِضُرٍّ فَلَا كَاشِفَ لَهُۥٓ إِلَّا هُوَ وَإِن يَمْسَسْكَ بِخَيْرٍ فَهُوَ عَلَىٰ كُلِّ شَىْءٍ قَدِيرٌ"},{"s": 9,"a": 40,"t": "إِلَّا تَنصُرُوهُ فَقَدْ نَصَرَهُ ٱللَّهُ إِذْ أَخْرَجَهُ ٱلَّذِينَ كَفَرُوا۟ ثَانِىَ ٱثْنَيْنِ إِذْ هُمَا فِى ٱلْغَارِ إِذْ يَقُولُ لِصَٰحِبِهِۦ لَا تَحْزَنْ إِنَّ ٱللَّهَ مَعَنَا فَأَنزَلَ ٱللَّهُ سَكِينَتَهُۥ عَلَيْهِ وَأَيَّدَهُۥ بِجُنُودٍ لَّمْ تَرَوْهَا وَجَعَلَ كَلِمَةَ ٱلَّذِينَ كَفَرُوا۟ ٱلسُّفْلَىٰ وَكَلِمَةُ ٱللَّهِ هِىَ ٱلْعُلْيَا وَٱللَّهُ عَزِيزٌ حَكِيمٌ"},{"s": 10,"a": 62,"t": "أَلَآ إِنَّ أَوْلِيَآءَ ٱللَّهِ لَا خَوْفٌ عَلَيْهِمْ وَلَا هُمْ يَحْزَنُونَ"},{"s": 12,"a": 87,"t": "يَٰبَنِىَّ ٱذْهَبُوا۟ فَتَحَسَّسُوا۟ مِن يُوسُفَ وَأَخِيهِ وَلَا تَا۟يْـَٔسُوا۟ مِن رَّوْحِ ٱللَّهِ إِنَّهُۥ لَا يَا۟يْـَٔسُ مِن رَّوْحِ ٱللَّهِ إِلَّا ٱلْقَوْمُ ٱلْكَٰفِرُونَ"},{"s": 13,"a": 11,"t": "لَهُۥ مُعَقِّبَٰتٌ مِّنۢ بَيْنِ يَدَيْهِ وَمِنْ خَلْفِهِۦ يَحْفَظُونَهُۥ مِنْ أَمْرِ ٱللَّهِ إِنَّ ٱللَّهَ لَا يُغَيِّرُ مَا بِقَوْمٍ حَتَّىٰ يُغَيِّرُوا۟ مَا بِأَنفُسِهِمْ وَإِذَآ أَرَادَ ٱللَّهُ بِقَوْمٍ سُوٓءًا فَلَا مَرَدَّ لَهُۥ وَمَا لَهُم مِّن دُونِهِۦ مِن وَالٍ"},{"s": 13,"a": 28,"t": "ٱلَّذِينَ ءَامَنُوا۟ وَتَطْمَئِنُّ قُلُوبُهُم بِذِكْرِ ٱللَّهِ أَلَا بِذِكْرِ ٱللَّهِ تَطْمَئِنُّ ٱلْقُلُوبُ"},{"s": 14,"a": 7,"t": "وَإِذْ تَأَذَّنَ رَبُّكُمْ لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ وَلَئِن كَفَرْتُمْ إِنَّ عَذَابِى لَشَدِيدٌ"},{"s": 16,"a": 97,"t": "مَنْ عَمِلَ صَٰلِحًا مِّن ذَكَرٍ أَوْ أُنثَىٰ وَهُوَ مُؤْمِنٌ فَلَنُحْيِيَنَّهُۥ حَيَوٰةً طَيِّبَةً وَلَنَجْزِيَنَّهُمْ أَجْرَهُم بِأَحْسَنِ مَا كَانُوا۟ يَعْمَلُونَ"},{"s": 17,"a": 82,"t": "وَنُنَزِّلُ مِنَ ٱلْقُرْءَانِ مَا هُوَ شِفَآءٌ وَرَحْمَةٌ لِّلْمُؤْمِنِينَ وَلَا يَزِيدُ ٱلظَّٰلِمِينَ إِلَّا خَسَارًا"},{"s": 20,"a": 114,"t": "فَتَعَٰلَى ٱللَّهُ ٱلْمَلِكُ ٱلْحَقُّ وَلَا تَعْجَلْ بِٱلْقُرْءَانِ مِن قَبْلِ أَن يُقْضَىٰٓ إِلَيْكَ وَحْيُهُۥ وَقُل رَّبِّ زِدْنِى عِلْمًا"},{"s": 24,"a": 35,"t": "ٱللَّهُ نُورُ ٱلسَّمَٰوَٰتِ وَٱلْأَرْضِ مَثَلُ نُورِهِۦ كَمِشْكَوٰةٍ فِيهَا مِصْبَاحٌ ٱلْمِصْبَاحُ فِى زُجَاجَةٍ ٱلزُّجَاجَةُ كَأَنَّهَا كَوْكَبٌ دُرِّىٌّ يُوقَدُ مِن شَجَرَةٍ مُّبَٰرَكَةٍ زَيْتُونَةٍ لَّا شَرْقِيَّةٍ وَلَا غَرْبِيَّةٍ يَكَادُ زَيْتُهَا يُضِىٓءُ وَلَوْ لَمْ تَمْسَسْهُ نَارٌ نُّورٌ عَلَىٰ نُورٍ يَهْدِى ٱللَّهُ لِنُورِهِۦ مَن يَشَآءُ وَيَضْرِبُ ٱللَّهُ ٱلْأَمْثَٰلَ لِلنَّاسِ وَٱللَّهُ بِكُلِّ شَىْءٍ عَلِيمٌ"},{"s": 29,"a": 69,"t": "وَٱلَّذِينَ جَٰهَدُوا۟ فِينَا لَنَهْدِيَنَّهُمْ سُبُلَنَا وَإِنَّ ٱللَّهَ لَمَعَ ٱلْمُحْسِنِينَ"},{"s": 33,"a": 3,"t": "وَتَوَكَّلْ عَلَى ٱللَّهِ وَكَفَىٰ بِٱللَّهِ وَكِيلًا"},{"s": 39,"a": 53,"t": "قُلْ يَٰعِبَادِىَ ٱلَّذِينَ أَسْرَفُوا۟ عَلَىٰٓ أَنفُسِهِمْ لَا تَقْنَطُوا۟ مِن رَّحْمَةِ ٱللَّهِ إِنَّ ٱللَّهَ يَغْفِرُ ٱلذُّنُوبَ جَمِيعًا إِنَّهُۥ هُوَ ٱلْغَفُورُ ٱلرَّحِيمُ"},{"s": 40,"a": 60,"t": "وَقَالَ رَبُّكُمُ ٱدْعُونِىٓ أَسْتَجِبْ لَكُمْ إِنَّ ٱلَّذِينَ يَسْتَكْبِرُونَ عَنْ عِبَادَتِى سَيَدْخُلُونَ جَهَنَّمَ دَاخِرِينَ"},{"s": 41,"a": 30,"t": "إِنَّ ٱلَّذِينَ قَالُوا۟ رَبُّنَا ٱللَّهُ ثُمَّ ٱسْتَقَٰمُوا۟ تَتَنَزَّلُ عَلَيْهِمُ ٱلْمَلَٰٓئِكَةُ أَلَّا تَخَافُوا۟ وَلَا تَحْزَنُوا۟ وَأَبْشِرُوا۟ بِٱلْجَنَّةِ ٱلَّتِى كُنتُمْ تُوعَدُونَ"},{"s": 48,"a": 4,"t": "هُوَ ٱلَّذِىٓ أَنزَلَ ٱلسَّكِينَةَ فِى قُلُوبِ ٱلْمُؤْمِنِينَ لِيَزْدَادُوٓا۟ إِيمَٰنًا مَّعَ إِيمَٰنِهِمْ وَلِلَّهِ جُنُودُ ٱلسَّمَٰوَٰتِ وَٱلْأَرْضِ وَكَانَ ٱللَّهُ عَلِيمًا حَكِيمًا"},{"s": 50,"a": 16,"t": "وَلَقَدْ خَلَقْنَا ٱلْإِنسَٰنَ وَنَعْلَمُ مَا تُوَسْوِسُ بِهِۦ نَفْسُهُۥ وَنَحْنُ أَقْرَبُ إِلَيْهِ مِنْ حَبْلِ ٱلْوَرِيدِ"},{"s": 57,"a": 4,"t": "هُوَ ٱلَّذِى خَلَقَ ٱلسَّمَٰوَٰتِ وَٱلْأَرْضَ فِى سِتَّةِ أَيَّامٍ ثُمَّ ٱسْتَوَىٰ عَلَى ٱلْعَرْشِ يَعْلَمُ مَا يَلِجُ فِى ٱلْأَرْضِ وَمَا يَخْرُجُ مِنْهَا وَمَا يَنزِلُ مِنَ ٱلسَّمَآءِ وَمَا يَعْرُجُ فِيهَا وَهُوَ مَعَكُمْ أَيْنَ مَا كُنتُمْ وَٱللَّهُ بِمَا تَعْمَلُونَ بَصِيرٌ"},{"s": 64,"a": 11,"t": "مَآ أَصَابَ مِن مُّصِيبَةٍ إِلَّا بِإِذْنِ ٱللَّهِ وَمَن يُؤْمِنۢ بِٱللَّهِ يَهْدِ قَلْبَهُۥ وَٱللَّهُ بِكُلِّ شَىْءٍ عَلِيمٌ"},{"s": 65,"a": 2,"t": "فَإِذَا بَلَغْنَ أَجَلَهُنَّ فَأَمْسِكُوهُنَّ بِمَعْرُوفٍ أَوْ فَارِقُوهُنَّ بِمَعْرُوفٍ وَأَشْهِدُوا۟ ذَوَىْ عَدْلٍ مِّنكُمْ وَأَقِيمُوا۟ ٱلشَّهَٰدَةَ لِلَّهِ ذَٰلِكُمْ يُوعَظُ بِهِۦ مَن كَانَ يُؤْمِنُ بِٱللَّهِ وَٱلْيَوْمِ ٱلْـَٔاخِرِ وَمَن يَتَّقِ ٱللَّهَ يَجْعَل لَّهُۥ مَخْرَجًا"},{"s": 65,"a": 3,"t": "وَيَرْزُقْهُ مِنْ حَيْثُ لَا يَحْتَسِبُ وَمَن يَتَوَكَّلْ عَلَى ٱللَّهِ فَهُوَ حَسْبُهُۥٓ إِنَّ ٱللَّهَ بَٰلِغُ أَمْرِهِۦ قَدْ جَعَلَ ٱللَّهُ لِكُلِّ شَىْءٍ قَدْرًا"},{"s": 67,"a": 2,"t": "ٱلَّذِى خَلَقَ ٱلْمَوْتَ وَٱلْحَيَوٰةَ لِيَبْلُوَكُمْ أَيُّكُمْ أَحْسَنُ عَمَلًا وَهُوَ ٱلْعَزِيزُ ٱلْغَفُورُ"},{"s": 73,"a": 8,"t": "وَٱذْكُرِ ٱسْمَ رَبِّكَ وَتَبَتَّلْ إِلَيْهِ تَبْتِيلًا"},{"s": 89,"a": 28,"t": "ٱرْجِعِىٓ إِلَىٰ رَبِّكِ رَاضِيَةً مَّرْضِيَّةً"},{"s": 93,"a": 3,"t": "مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَىٰ"},{"s": 93,"a": 5,"t": "وَلَسَوْفَ يُعْطِيكَ رَبُّكَ فَتَرْضَىٰٓ"},{"s": 94,"a": 5,"t": "فَإِنَّ مَعَ ٱلْعُسْرِ يُسْرًا"},{"s": 94,"a": 6,"t": "إِنَّ مَعَ ٱلْعُسْرِ يُسْرًا"},{"s": 95,"a": 4,"t": "لَقَدْ خَلَقْنَا ٱلْإِنسَٰنَ فِىٓ أَحْسَنِ تَقْوِيمٍ"},{"s": 103,"a": 3,"t": "إِلَّا ٱلَّذِينَ ءَامَنُوا۟ وَعَمِلُوا۟ ٱلصَّٰلِحَٰتِ وَتَوَاصَوْا۟ بِٱلْحَقِّ وَتَوَاصَوْا۟ بِٱلصَّبْرِ"},{"s": 112,"a": 1,"t": "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ قُلْ هُوَ ٱللَّهُ أَحَدٌ"}];

function dayOfYearNow() {
  const now = new Date();
  const start = new Date(now.getFullYear(), 0, 1);
  return Math.floor((now - start) / 86400000) + 1;
}

function todaySurprise() {
  if (!SURPRISE_VERSES.length) return null;
  return SURPRISE_VERSES[(dayOfYearNow() - 1) % SURPRISE_VERSES.length];
}

function surpriseCard() {
  const v = todaySurprise();
  if (!v) return "";
  const name = (typeof SURAH_NAMES !== "undefined" && SURAH_NAMES[v.s - 1]) ? SURAH_NAMES[v.s - 1] : "سورة " + v.s;
  return '<div class="card">' +
    '<b>مفاجأة اليوم</b>' +
    '<div class="muted small mt">آية النهاردة · ' + escapeHtml(name) + " · آية " + arabicDigits(v.a) + "</div>" +
    '<div class="sp-verse">' + escapeHtml(v.t) + "</div>" +
    '<div class="row mt"><button class="btn gold" data-action="open-ayah" data-s="' + v.s + '" data-a="' + v.a + '">افتحها في المصحف</button></div>' +
    "</div>";
}

function openAyahInMushaf(s, a) {
  const q = window.DKQuran;
  if (!q || !q.state) { showToast("المصحف لسه بيتحمّل — جرّب بعد لحظة"); return; }
  try {
    q.state.surah = Number(s);
    q.state.ayah = Number(a);
    q.state.mode = "read";
    if (q.H && q.H.save) q.H.save();
  } catch (error) {}
  showScreen("quran");
  try { q.render(); } catch (error) {}
}
window.openAyahInMushaf = openAyahInMushaf;

function prayerTimePassed(key) {
  const holder = (state && state.times) || {};
  const clocks = holder.today || holder.clocks || {};
  const instants = holder.at || holder.instants || {};
  const atMs = Number(instants[key]);
  if (atMs && isFinite(atMs)) return Date.now() >= atMs;
  const raw = clocks[key] || holder[key];
  if (!raw) return true;                 /* مفيش وقت محسوب → مش بنمنع */
  const m = /^(\d{1,2}):(\d{2})/.exec(String(raw));
  if (!m) return true;
  const at = new Date();
  at.setHours(Number(m[1]), Number(m[2]), 0, 0);
  return Date.now() >= at.getTime();
}

function renderKeepScroll(render) {
  const screen = document.querySelector(".screen.active");
  const screenTop = screen ? screen.scrollTop : 0;
  const pageTop = window.scrollY || document.documentElement.scrollTop || 0;
  try { render(); } catch (error) {}
  if (screen) screen.scrollTop = screenTop;
  try { window.scrollTo(0, pageTop); } catch (error) {}
}

function remindersTruth() {
  try {
    const p = (window.Dhikr && Dhikr.UserPreferences && Dhikr.UserPreferences.get) ? Dhikr.UserPreferences.get() : null;
    if (!p) return null;
    let count = 0;
    try {
      const scheduler = window.Dhikr && Dhikr.DhikrScheduler;
      if (scheduler && typeof scheduler.slotsFor === "function") count = scheduler.slotsFor(new Date()).length;
    } catch (error) {}
    return {
      periodicOn: p.periodicOn !== false,
      every: Number((p.periodic && p.periodic.every) || 0) || 30,
      morningOn: p.morningOn !== false,
      eveningOn: p.eveningOn !== false,
      count: count
    };
  } catch (error) { return null; }
}

function levelNameFor(points) {
  let name = "بداية الطريق";
  try {
    (DATA.levels || []).forEach(function (level) { if (Number(points) >= Number(level.min)) name = level.n; });
  } catch (error) {}
  return name;
}

function refreshAdhkarHomeCard() {
  try {
    if (typeof currentScreen === "string" && currentScreen === "home") renderKeepScroll(renderHomeScreen);
    else {
      const host = document.getElementById("screen-home");
      if (host && host.classList.contains("active")) renderKeepScroll(renderHomeScreen);
    }
  } catch (error) {}
}

function backendConfigured() {
  try {
    const b = window.state && state.backend;
    return !!(b && b.baseUrl && b.mode === "live");
  } catch (error) { return false; }
}

function renderHomeScreen() {
  ensureToday();
  const level = computeLevel();
  const wrdPercent = Math.round(state.today.wrdPages / state.wrdGoal * 100);

  let prayerChips = "";
  COUNTED_PRAYERS.forEach(function (key) {
    const done = state.today.prayers[key] ? " done" : "";
    prayerChips += '<button class="pill' + done + '" data-action="toggle-prayer" data-key="' + key + '">' +
      prayerName(key) + "</button>";
  });

  const fajrDone = !!(state.today.prayers && state.today.prayers.Fajr);

  $("#screen-home").innerHTML =
    sectionTitle(CONFIG.appName) +
    safeCard("التحية", function () {
      var greet = (typeof greetingNow === "function") ? greetingNow() : "";
      var name = state.userName || CONFIG.userName || "";
      return '<div class="home-greet"><span class="hg-hello">' + escapeHtml(greet) +
        (name ? " يا " + escapeHtml(name) : "") + '</span><span class="hg-date">' +
        escapeHtml(pcDates().weekday + " · " + pcDates().greg) + "</span></div>";
    }) +
    modeBanner() +
    safeCard("كارت المواقيت", function () {
      return (state.prayerCardShape && state.prayerCardShape !== "full") ? prayerCardHtml(state.prayerCardShape) : prayerCardV2();
    }) +
    (modeInfo().ramadan ? safeCard("الإفطار", iftarCard) : "") +
    safeCard("سجل الفجر", fajrStreakRow) +
    safeCard("الورد", wirdHomeCard) +
    safeCard("الأذكار", adhkarHomeCard) +
    safeCard("أقرب تذكير", nextReminderCard) +
    safeCard("رسالة اليوم", dailyHomeCard);

  refreshPointsDisplay();
  updateCountdowns();
  try { if (window.DKWird && window.DKWird.mount) window.DKWird.mount(); } catch (error) {}
}

function wrdGoalRow() {
  const current = Number(state.wrdGoal) || CONFIG.wrdGoal;
  const pending = Number(state.wrdGoalPending) || 0;
  const options = [5, 10, 15, 20, 30, 40, 60];
  const shown = pending > 0 ? pending : current;
  let opts = options.map(function (n) {
    return '<option value="' + n + '"' + (n === shown ? " selected" : "") + ">" + arabicDigits(n) + " صفحة</option>";
  }).join("");
  return '<div class="row mt"><span class="muted small">هدف الورد اليومي</span>' +
    '<select id="wrd-goal" class="pill compact" aria-label="هدف الورد اليومي">' + opts + "</select></div>" +
    (pending && pending !== current
      ? '<div class="muted tiny mt">النهاردة ' + arabicDigits(current) + " صفحة · من بكرة " + arabicDigits(pending) + " صفحة.</div>"
      : '<div class="muted tiny mt">التغيير بيسري من بكرة، مش على النهاردة.</div>');
}

function showQuranNowPlaying(surahIndex) {
  let bar = document.getElementById("rp-now-playing");
  if (!bar) {
    bar = document.createElement("div");
    bar.id = "rp-now-playing";
    bar.className = "rp-now-playing";
    document.body.appendChild(bar);
  }
  bar.innerHTML = '<span class="rp-np-text">بشتغل سورة ' + escapeHtml(SURAH_NAMES[surahIndex]) + "</span>" +
    '<button class="rp-np-stop" data-action="stop-quran-audio">إيقاف</button>';
}

function hideQuranNowPlaying() {
  const bar = document.getElementById("rp-now-playing");
  if (bar) bar.remove();
}

function renderQuranLegacy() {
  ensureToday();
  stopSurahAudio();
  const box = $("#screen-quran");

  if (quranView.mode === "read") {
    renderSurahReading(box);
    return;
  }
  if (quranView.mode === "search") {
    renderSearchResults(box);
    return;
  }
  renderQuranHome(box);
}

function renderQuranHome(box) {
  const wrdPercent = Math.round(state.today.wrdPages / state.wrdGoal * 100);
  const khatmaPercent = Math.round((state.khatmaPages || 0) / CONFIG.khatmaPages * 100);

  let bookmarkCard = "";
  if (state.bookmark) {
    bookmarkCard = '<div class="card">' +
      '<div class="row"><div><div class="muted small">' + TXT.quran.continueReading + "</div>" +
      "<b>" + escapeHtml(state.bookmark.name) + " · " + TXT.quran.ayahs + " " + arabicDigits(state.bookmark.ayah) + "</b></div>" +
      '<button class="btn gold" data-action="open-surah" data-number="' + state.bookmark.surah +
      '" data-ayah="' + state.bookmark.ayah + '">' + TXT.quran.continueReading + "</button></div></div>";
  }

  let listHtml = '<div class="loading">' + TXT.common.loading + "</div>";
  if (surahList.length) {
    listHtml = "";
    surahList.forEach(function (surah) {
      listHtml += '<div class="surah-row" data-action="open-surah" data-number="' + surah.number + '">' +
        '<div class="surah-number">' + surah.number + "</div>" +
        "<div style=\"flex:1\"><b>" + escapeHtml(surah.name) + "</b>" +
        '<div class="muted tiny">' + surah.place + " · " + arabicDigits(surah.ayahCount) + " " + TXT.quran.ayahs + "</div></div>" +
        '<span class="muted tiny">›</span></div>';
    });
  } else {
    loadSurahList().then(function () { if (currentScreen === "quran" && quranView.mode === "list") renderQuranScreen(); });
  }

  box.innerHTML =
    sectionTitle(TXT.quran.title) +
    '<div class="card">' +
      '<div class="row"><b>' + TXT.quran.wrd + "</b>" +
      '<span class="muted small">' + arabicDigits(state.today.wrdPages) + "/" + arabicDigits(state.wrdGoal) + " " + TXT.home.pages + "</span></div>" +
      '<div class="mt">' + progressBar(wrdPercent) + "</div>" +
      '<div class="row mt">' +
        '<button class="btn" data-action="wrd-remove">−</button>' +
        '<button class="btn gold" data-action="wrd-add">' + TXT.home.addPage + "</button>" +
      "</div>" +
      '<div class="muted tiny mt">' +
        (state.today.wrdDone ? TXT.quran.wrdDone :
          arabicDigits(fillTemplate(TXT.quran.wrdHint, { n: Math.max(0, state.wrdGoal - state.today.wrdPages), p: CONFIG.points.wrd }))) +
      "</div>" +
      wrdGoalRow() +
    "</div>" +
    '<div class="card">' +
      '<div class="row"><b>' + TXT.quran.khatma + "</b>" +
      '<span class="muted small">' + arabicDigits(state.khatmaPages || 0) + "/" + arabicDigits(CONFIG.khatmaPages) + "</span></div>" +
      '<div class="mt">' + progressBar(khatmaPercent) + "</div>" +
      '<div class="muted tiny mt">' + (state.khatmaDone ? TXT.quran.khatmaDone : "") + "</div>" +
      (state.khatmaDone ? '<div class="mt"><button class="btn gold" data-action="khatma-new">ابدأ ختمة جديدة</button></div>' : "") +
    "</div>" +
    bookmarkCard +
    '<div class="card">' +
      '<div class="muted small mb">' + TXT.quran.search + "</div>" +
      '<div class="row">' +
        '<input class="field" id="search-input" placeholder="' + TXT.quran.searchHint + '" value="' + escapeHtml(searchTerm) + '">' +
        '<button class="btn gold" data-action="search-quran">بحث</button>' +
      "</div>" +
    "</div>" +
    '<div class="card"><b>' + TXT.quran.suras + "</b>" + listHtml + "</div>";
}

const QURAN_FONTS = [["صغير", 0], ["متوسط", 1], ["كبير", 2]];
const QURAN_MODES = [["ليلي", "night"], ["سيبيا", "sepia"], ["نهاري", "light"]];

function quranState() {
  if (!state.quran || typeof state.quran !== "object") state.quran = { fontSize: 1, mode: "night" };
  if ([0, 1, 2].indexOf(Number(state.quran.fontSize)) < 0) state.quran.fontSize = 1;
  if (["night", "sepia", "light"].indexOf(state.quran.mode) < 0) state.quran.mode = "night";
  /* مصدر واحد للافتراضي: العفاسي، زي DKQuran.state.reciter في محرك المصحف */
  if (!RECITERS[state.quran.reciter]) state.quran.reciter = "afasy";
  return state.quran;
}

function arabicDigits(value) {
  return String(value).replace(/[0-9]/g, function (d) { return "٠١٢٣٤٥٦٧٨٩"[d]; });
}
const AR_UNITS = {
  day:    { one: "يوم واحد",   two: "يومين",   few: "أيام",  many: "يومًا", unit: "يوم" },
  page:   { one: "صفحة واحدة", two: "صفحتين",  few: "صفحات", many: "صفحة",  unit: "صفحة" },
  point:  { one: "نقطة واحدة", two: "نقطتين",  few: "نقاط",  many: "نقطة",  unit: "نقطة" },
  juz:    { one: "جزء واحد",   two: "جزأين",   few: "أجزاء", many: "جزءًا", unit: "جزء" },
  ayah:   { one: "آية واحدة",  two: "آيتين",   few: "آيات",  many: "آية",   unit: "آية" },
  member: { one: "عضو واحد",   two: "عضوين",   few: "أعضاء", many: "عضوًا", unit: "عضو" }
};
function arUnit(count, key) {
  const n = Math.abs(Number(count) || 0);
  const f = AR_UNITS[key] || AR_UNITS.day;
  if (n === 1) return f.one;
  if (n === 2) return f.two;
  if (n >= 3 && n <= 10) return arabicDigits(n) + " " + f.few;
  if (n === 0) return arabicDigits(0) + " " + f.unit;
  return arabicDigits(n) + " " + f.many;
}
function arStreak(count) {
  const n = Math.abs(Number(count) || 0);
  if (n === 1) return "يوم واحد متتابع";
  if (n === 2) return "يومين متتابعين";
  if (n >= 3 && n <= 10) return arabicDigits(n) + " أيام متتابعة";
  if (n === 0) return arabicDigits(0) + " يوم";
  return arabicDigits(n) + " يومًا متتابعة";
}

function arUnitSelfTest() {
  return {
    zero: arUnit(0, "day"), one: arUnit(1, "day"), two: arUnit(2, "day"),
    three: arUnit(3, "day"), ten: arUnit(10, "day"), eleven: arUnit(11, "day"), many: arUnit(17, "day"),
    zeroPage: arUnit(0, "page"), zeroPoint: arUnit(0, "point")
  };
}
/* ===== فورماتر واحد لكل رقم بيتعرض =====
   أي نص بيتحط في الشاشة بيعدّي من هنا: 0-9 → ٠-٩.
   استثناءات مقصودة: عناصر عليها data-latin (بناء، تراخيص، روابط)، وscript/style. */
function arDigitsDom(root) {
  const host = root || document.body;
  if (!host || typeof document.createTreeWalker !== "function") return;
  const skipTag = { script: 1, style: 1, textarea: 1, input: 1 };
  const walker = document.createTreeWalker(host, NodeFilter.SHOW_TEXT, {
    acceptNode: function (node) {
      if (!/[0-9]/.test(node.nodeValue || "")) return NodeFilter.FILTER_REJECT;
      let el = node.parentElement;
      while (el) {
        const tag = el.tagName ? el.tagName.toLowerCase() : "";
        if (skipTag[tag]) return NodeFilter.FILTER_REJECT;
        if (el.hasAttribute && el.hasAttribute("data-latin")) return NodeFilter.FILTER_REJECT;
        el = el.parentElement;
      }
      return NodeFilter.FILTER_ACCEPT;
    }
  });
  const nodes = [];
  while (walker.nextNode()) nodes.push(walker.currentNode);
  for (let i = 0; i < nodes.length; i++) nodes[i].nodeValue = arabicDigits(nodes[i].nodeValue);
}
window.arDigitsDom = arDigitsDom;

/* الرقم بيتكتب أحيانًا بعد الرسم (عدّاد، بيانات من السيرفر، رد مساعد) — فبنراقب
   التغييرات نفسها، مش الرسم. التحويل بيتكرر لحد ما يبقى مفيش أرقام لاتينية. */
function watchDigits() {
  if (typeof MutationObserver !== "function") return;
  const obs = new MutationObserver(function (muts) {
    for (let i = 0; i < muts.length; i++) {
      const m = muts[i];
      if (m.type === "characterData") {
        const host = m.target.parentElement;
        if (host && /[0-9]/.test(m.target.nodeValue || "")) arDigitsDom(host);
      } else if (m.addedNodes) {
        for (let j = 0; j < m.addedNodes.length; j++) {
          const n = m.addedNodes[j];
          if (n.nodeType === 1) arDigitsDom(n);
          else if (n.nodeType === 3 && n.parentElement && /[0-9]/.test(n.nodeValue || "")) arDigitsDom(n.parentElement);
        }
      }
    }
  });
  obs.observe(document.body, { childList: true, subtree: true, characterData: true });
}
try { if (document.body) watchDigits(); else document.addEventListener("DOMContentLoaded", watchDigits); } catch (e) {}

function arabicDigitsText(text) {
  return String(text).split(/(\d{1,2}:\d{2}(?::\d{2})?)/).map(function (part, i) {
    return (i % 2) ? part : arabicDigits(part);
  }).join("");
}

function surahMeta(number) {
  for (let i = 0; i < surahList.length; i++) if (surahList[i].number === number) return surahList[i];
  return null;
}

function quranToolbar() {
  const view = quranState();
  let fonts = "";
  QURAN_FONTS.forEach(function (item) {
    fonts += '<button class="pill' + (Number(view.fontSize) === item[1] ? " done" : "") +
      '" data-action="quran-font" data-size="' + item[1] + '">' + item[0] + "</button>";
  });
  let modes = "";
  QURAN_MODES.forEach(function (item) {
    modes += '<button class="pill' + (view.mode === item[1] ? " done" : "") +
      '" data-action="quran-mode" data-mode="' + item[1] + '">' + item[0] + "</button>";
  });
  return '<div class="card">' +
    '<div class="row"><span class="muted tiny">حجم الخط</span>' +
      '<span class="chips">' + fonts + "</span></div>" +
    '<div class="row mt"><span class="muted tiny">وضع القراءة</span>' +
      '<span class="chips">' + modes + "</span></div>" +
    "</div>";
}

function quranProgressCard(number, ayahCount) {
  const at = (state.bookmark && Number(state.bookmark.surah) === Number(number)) ? Number(state.bookmark.ayah) : 0;
  const surahPercent = ayahCount ? Math.round(at / ayahCount * 100) : 0;
  const khatmaPercent = Math.min(100, Math.round(Number(state.khatmaPages || 0) / CONFIG.khatmaPages * 100));
  return '<div class="card">' +
    '<div class="row"><span class="small">موضعك في السورة</span>' +
      '<span class="muted tiny">' + (at ? "الآية " + arabicDigits(at) + " من " + arabicDigits(ayahCount) : "من أول السورة") + "</span></div>" +
    progressBar(surahPercent) +
    '<div class="row mt"><span class="small">الختمة</span>' +
      '<span class="muted tiny">' + arabicDigits(state.khatmaPages || 0) + " من " + arabicDigits(CONFIG.khatmaPages) + " صفحة</span></div>" +
    progressBar(khatmaPercent) +
    '<div class="row mt"><span class="muted tiny">صفحة قرأتها = ' + CONFIG.points.quranPage + " نقاط</span>" +
      '<button class="btn gold" data-action="wrd-add">+ صفحة</button></div>' +
    "</div>";
}

function surahTitle(name) {
  const clean = String(name || "").trim();
  if (/^(سُورَةُ|سورة)\s/.test(clean)) return escapeHtml(clean);
  return "سورة " + escapeHtml(clean);
}

const RECITERS = {
  yasser:     { name: "ياسر الدوسري", base: "https://cdn.mp3quran.net/audio/yasser-dosari/r1/" },
  mustafa:    { name: "مصطفى إسماعيل", base: "https://cdn.mp3quran.net/audio/mustafa-ismail/r1/" },
  abdulbasit: { name: "عبدالباسط عبدالصمد", base: "https://cdn.mp3quran.net/audio/abdulbasit-abdulsamad/r3/" },
  minshawi:   { name: "محمد صديق المنشاوي", base: "https://cdn.mp3quran.net/audio/muhammad-minshawi/r1/" },
  husary:     { name: "محمود خليل الحصري", base: "https://cdn.mp3quran.net/audio/mahmoud-husary/r1/" },
  rifaat:     { name: "محمد رفعت", base: "https://cdn.mp3quran.net/audio/muhammad-refaat/r1/",
    surahs: [1, 10, 11, 12, 17, 18, 19, 20, 48, 54, 55, 56, 69, 72, 73, 75, 76, 77, 78, 79, 81, 82, 83, 85, 86, 87, 88, 89, 96, 98, 100] },
  afasy:      { name: "مشاري راشد العفاسي", base: "https://cdn.mp3quran.net/audio/mishary-alafasy/r1/" }
};

function reciterHas(key, number) {
  const reciter = RECITERS[key];
  if (!reciter) return false;
  if (!reciter.surahs) return true;
  return reciter.surahs.indexOf(Number(number)) >= 0;
}

function surahAudioError() {
  showToast("التلاوة مش متاحة للسورة دي عند الشيخ ده — جرّب شيخ تاني");
}

function surahAudioUrl(key, number) {
  const reciter = RECITERS[key] || RECITERS.yasser;
  const pad = String(Number(number) || 1).padStart(3, "0");
  return reciter.base + pad + ".mp3";
}

function surahAudioEl() {
  return document.getElementById("surah-audio");
}

function stopSurahAudio() {
  const audio = surahAudioEl();
  if (audio && !audio.paused) { try { audio.pause(); } catch (error) {} }
}

function playReciter(key, number) {
  const audio = surahAudioEl();
  if (!audio) return;
  const view = quranState();
  if (!RECITERS[key]) key = "yasser";
  if (!reciterHas(key, number)) {
    showToast(RECITERS[key].name + " مالهوش تلاوة للسورة دي — اختار سورة تانية أو شيخ تاني");
    return;
  }
  view.reciter = key;
  saveState();
  audio.src = surahAudioUrl(view.reciter, number);
  audio.load();
  const started = audio.play();
  if (started && started.catch) {
    started.catch(function () {
      showToast("مش قادر أشغّل التلاوة — اتأكد من النت وجرّب تاني");
    });
  }
  const buttons = document.querySelectorAll('[data-action="play-reciter"]');
  for (let i = 0; i < buttons.length; i++) {
    buttons[i].classList.toggle("done", buttons[i].dataset.reciter === view.reciter);
  }
}

function audioActive() {
  const view = quranState();
  return !!view.audioOn;
}

function listenButton(number) {
  return '<button class="btn listen-btn mt" data-action="open-audio" data-number="' + number + '">' +
    '<svg class="ico" viewBox="0 0 24 24" aria-hidden="true"><path d="M8 5v14l11-7z"/></svg>' +
    " استمع للتلاوة</button>";
}

function fmtTime(sec) {
  const value = Math.max(0, Math.floor(Number(sec) || 0));
  return Math.floor(value / 60) + ":" + pad2(value % 60);
}

function audioPlayer(number) {
  const view = quranState();
  let current = RECITERS[view.reciter] ? view.reciter : "yasser";
  if (!reciterHas(current, number)) {
    const fallback = Object.keys(RECITERS).filter(function (key) { return reciterHas(key, number); })[0];
    if (fallback) current = fallback;
  }
  let chips = "";
  Object.keys(RECITERS).forEach(function (key) {
    const ok = reciterHas(key, number);
    chips += '<button class="pill' + (key === current ? " done" : "") + (ok ? "" : " off") +
      '" data-action="play-reciter" data-reciter="' + key + '" data-number="' + number + '">' +
      RECITERS[key].name + "</button>";
  });
  return '<div class="player" id="quran-player">' +
    '<div class="player-head">' +
      '<div class="player-meta">' +
        '<b>' + (surahList.length ? surahTitle(surahMeta(number) ? surahMeta(number).name : "") : "التلاوة") + '</b>' +
        '<span class="muted tiny">' + RECITERS[current].name + '</span>' +
      "</div>" +
      '<button class="player-close" data-action="close-audio">إغلاق</button>' +
    "</div>" +
    '<div class="player-bar"><i id="player-fill"></i></div>' +
    '<div class="player-times"><span id="player-now">0:00</span><span id="player-total">0:00</span></div>' +
    '<div class="player-controls">' +
      '<button class="player-skip" data-action="player-back" aria-label="ارجع ١٠ ثواني">−10</button>' +
      '<button class="player-play" data-action="player-toggle" aria-label="تشغيل/إيقاف">' +
        '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 5v14l11-7z"/></svg></button>' +
      '<button class="player-skip" data-action="player-fwd" aria-label="قدّم ١٠ ثواني">+10</button>' +
    "</div>" +
    '<div class="chips mt">' + chips + "</div>" +
    '<audio id="surah-audio" preload="none" src="' + surahAudioUrl(current, number) + '" onerror="surahAudioError()"></audio>' +
    "</div>";
}

function wirePlayer() {
  const audio = surahAudioEl();
  if (!audio) return;
  const fill = document.getElementById("player-fill");
  const now = document.getElementById("player-now");
  const total = document.getElementById("player-total");
  const playBtn = document.querySelector('[data-action="player-toggle"]');
  function paint() {
    if (fill) fill.style.width = (audio.duration ? (audio.currentTime / audio.duration) * 100 : 0) + "%";
    if (now) now.textContent = fmtTime(audio.currentTime);
    if (total) total.textContent = fmtTime(audio.duration);
    if (playBtn) playBtn.classList.toggle("playing", !audio.paused);
  }
  audio.addEventListener("timeupdate", paint);
  audio.addEventListener("loadedmetadata", paint);
  audio.addEventListener("play", paint);
  audio.addEventListener("pause", paint);
  paint();
}

function recitationCard(number) {
  const view = quranState();
  let current = RECITERS[view.reciter] ? view.reciter : "yasser";
  if (!reciterHas(current, number)) {
    const fallback = Object.keys(RECITERS).filter(function (key) { return reciterHas(key, number); })[0];
    if (fallback) current = fallback;
  }
  let chips = "";
  Object.keys(RECITERS).forEach(function (key) {
    const ok = reciterHas(key, number);
    chips += '<button class="pill' + (key === current ? " done" : "") + (ok ? "" : " off") +
      '" data-action="play-reciter" data-reciter="' + key + '" data-number="' + number + '"' +
      (ok ? "" : ' title="مالوش تلاوة للسورة دي"') + ">▶ " + RECITERS[key].name + "</button>";
  });
  return '<div class="card audio-card">' +
    '<div class="row"><b>تلاوة السورة</b><span class="muted tiny">محتاجة نت</span></div>' +
    '<div class="chips mt">' + chips + "</div>" +
    '<audio id="surah-audio" controls preload="none" controlsList="nodownload" ' +
      'onerror="surahAudioError()" src="' + surahAudioUrl(current, number) + '"></audio>' +
    '<div class="muted tiny mt">اضغط على اسم الشيخ عشان تسمع السورة من أولها.</div>' +
    "</div>";
}

function ayahAtTop() {
  const runs = document.querySelectorAll("#screen-quran .mushaf-text .ayah-run");
  for (let i = 0; i < runs.length; i++) {
    const rect = runs[i].getBoundingClientRect();
    if (rect.bottom > 80) return Number(runs[i].dataset.ayah || 0);
  }
  return 0;
}

function keepAyahPosition(change) {
  const keep = ayahAtTop();
  change();
  if (!keep) return;
  const target = document.getElementById("ayah-" + keep);
  if (target) target.scrollIntoView({ block: "start" });
}

function renderSurahReading(box) {
  const view = quranView;
  const look = quranState();

  let body = "";
  if (view.loading) {
    body = '<div class="card"><div class="loading">' + TXT.common.loading + "</div></div>";
  } else if (view.error) {
    body = '<div class="card center muted">' + TXT.quran.loadError + "</div>";
  } else {
    const surah = view.surah;
    const meta = surahMeta(surah.number);
    const place = meta ? meta.place : "";
    const ayahCount = meta ? meta.ayahCount : surah.ayahs.length;

    let text = "";
    surah.ayahs.forEach(function (ayah) {
      text += '<span class="ayah-run" id="ayah-' + ayah.number + '" data-action="bookmark-ayah" ' +
        'data-surah="' + surah.number + '" data-ayah="' + ayah.number + '">' +
        escapeHtml(ayah.text) +
        '<span class="ayah-mark">' + arabicDigits(ayah.number) + "</span></span> ";
    });

    body =
      (audioActive() ? "" : listenButton(surah.number)) +
      '<div class="mushaf ' + look.mode + ' size-' + Number(look.fontSize) + '">' +
        '<div class="mushaf-head">' +
          '<div class="mushaf-name">' + surahTitle(surah.name) + "</div>" +
          '<div class="mushaf-sub">' + escapeHtml(place) + " · " + arabicDigits(ayahCount) + " " +
            (ayahCount >= 3 && ayahCount <= 10 ? "آيات" : "آية") + "</div>" +
        "</div>" +
        '<div class="mushaf-text">' + text + "</div>" +
        '<div class="mushaf-foot">' + arabicDigits(surah.number) + " من " + arabicDigits(114) + "</div>" +
      "</div>" +
      quranProgressCard(surah.number, ayahCount) +
      (audioActive() ? audioPlayer(surah.number) : "");
  }

  box.innerHTML =
    '<div class="row mb">' +
      '<button class="btn" data-action="quran-back">' + TXT.common.back + "</button>" +
      (view.surah ? '<b>' + escapeHtml(view.surah.name) + "</b>" : "") +
    "</div>" +
    (view.surah && !view.loading && !view.error ? quranToolbar() : "") +
    body;
  const quranScreen = document.getElementById("screen-quran");
  if (quranScreen) quranScreen.classList.toggle("audio-on", !!(view.surah && audioActive()));
  if (view.surah && audioActive()) wirePlayer();
}

function renderSearchResults(box) {
  if (searchFailed) {
    box.innerHTML = '<div class="card"><b>البحث مش شغال دلوقتي</b>' +
      '<div class="muted small mt">مصدر البحث مش رادّ — دي مش معناها إن الكلمة مش في القرآن. جرّب تاني بعد شوية.</div></div>';
    return;
  }
  let body = '<div class="loading">' + TXT.common.loading + "</div>";

  if (!quranView.loading) {
    if (!searchResults.length) {
      body = '<div class="card center muted">' + TXT.quran.noResults + "</div>";
    } else {
      body = '<div class="card">';
      searchResults.forEach(function (result) {
        body += '<div class="ayah" data-action="open-surah" data-number="' + result.surah + '" data-ayah="' + result.ayah + '">' +
          '<div class="muted tiny mb">' + escapeHtml(result.surahName) + " · " + TXT.quran.ayahs + " " + result.ayah + "</div>" +
          escapeHtml(result.text) + "</div>";
      });
      body += "</div>";
    }
  }

  box.innerHTML =
    '<div class="row mb">' +
      '<button class="btn" data-action="quran-back">' + TXT.common.back + "</button>" +
      '<b>' + TXT.quran.results + ": " + escapeHtml(searchTerm) + "</b>" +
    "</div>" + body;
}

let worshipTab = "morning";

function adhkarCard(listKey, items, listTitle) {
  let html = '<div class="card"><div class="row"><b>' + listTitle + "</b>" +
    '<span class="muted tiny">' + TXT.worship.tapToCount + "</span></div>";
  items.forEach(function (item, index) {
    const id = listKey + "-" + index;
    const count = state.today.adhkar[id] || 0;
    const done = count >= item.n ? " done" : "";
    html += '<button class="card dhikr' + done + '" data-action="count-dhikr" data-list="' + listKey + '" data-index="' + index + '">' +
      '<div class="dhikr-text">' + escapeHtml(item.t) + "</div>" +
      '<div class="dhikr-count">' + arabicDigits(count) + " من " + arabicDigits(item.n) + "</div></button>";
  });
  html += "</div>";
  return html;
}

function updateTasbihLive() {
  try {
    const host = document.getElementById("screen-worship");
    if (!host) return;
    const big = host.querySelector(".big-number");
    if (big) big.textContent = String(state.today.tasbihToday);
    const line = big && big.nextElementSibling;
    if (line) {
      line.textContent = TXT.worship.target + ": " + arabicDigits(state.tasbihTarget) +
        " · " + TXT.worship.total + ": " + arabicDigits(state.tasbihTotal);
    }
    const btn = host.querySelector(".tasbih-button");
    if (btn) { btn.classList.remove("tap"); void btn.offsetWidth; btn.classList.add("tap"); }
  } catch (error) {}
}

function tasbihCard() {
  const word = DATA.tasbih[state.tasbihWord] || DATA.tasbih[0];
  let targets = "";
  [33, 99, 100].forEach(function (value) {
    targets += '<button class="pill' + (state.tasbihTarget === value ? " done" : "") +
      '" data-action="tasbih-target" data-value="' + value + '">' + arabicDigits(value) + "</button>";
  });
  let words = "";
  DATA.tasbih.forEach(function (text, index) {
    words += '<button class="pill' + (state.tasbihWord === index ? " done" : "") +
      '" data-action="tasbih-word" data-value="' + index + '">' + text + "</button>";
  });

  return '<div class="ios-group-title">السبحة</div>' +
    '<div class="card" style="padding:0">' +
      '<button class="ios-row" data-action="tasbih-goal-open">' +
        '<span class="ios-row-label">هدف السبحة</span>' +
        '<span class="ios-row-value">' + arabicDigits(state.tasbihTarget) + '</span>' +
        '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>' +
    "</div>" +
    '<div class="card center">' +
    '<button class="tasbih-button" data-action="tasbih-count">' + word + "</button>" +
    '<div class="big-number">' + state.today.tasbihToday + "</div>" +
    '<div class="muted small">' + TXT.worship.target + ": " + arabicDigits(state.tasbihTarget) +
      " · " + TXT.worship.total + ": " + arabicDigits(state.tasbihTotal) + "</div>" +
    '<div class="chips mt" style="justify-content:center">' + targets + "</div>" +
    '<div class="chips mt" style="justify-content:center">' + words + "</div>" +
    '<button class="btn mt" data-action="tasbih-reset">' + TXT.worship.reset + "</button>" +
    "</div>";
}

let duaQuery = "";
function foldDua(t) {
  let out = "";
  const src = String(t || "");
  for (let i = 0; i < src.length; i++) {
    const c = src.charAt(i), code = src.charCodeAt(i);
    if ((code >= 0x064B && code <= 0x0652) || code === 0x0670 || (code >= 0x06D6 && code <= 0x06ED) || code === 0x0640) continue;
    if (c === "أ" || c === "إ" || c === "آ" || c === "ٱ") out += "ا";
    else if (c === "ى") out += "ي";
    else if (c === "ة") out += "ه";
    else out += c;
  }
  return out.trim();
}
function duaSourceLine(item) {
  if (item.ref && item.ref.surah) {
    return "سورة " + SURAH_NAMES[Number(item.ref.surah) - 1] + " · آية " + item.ref.ayah;
  }
  if (item.src) return String(item.src);
  return "";
}
function duaSearchCard() {
  const cats = window.DK_DUAS || [];
  const items = [];
  cats.forEach(function (cat) {
    (cat.items || []).forEach(function (item, i) {
      items.push({ t: item.t, src: item.src || "", ref: item.ref || null, cat: cat.name, key: cat.id + "-" + i });
    });
  });
  const q = foldDua(duaQuery);
  let list = items, fuzzy = false;
  if (q) {
    const exact = items.filter(function (x) {
      return foldDua(x.t).indexOf(q) >= 0 || foldDua(x.cat).indexOf(q) >= 0;
    });
    if (exact.length) list = exact;
    else {
      const words = q.split(/\s+/).filter(Boolean);
      list = items.map(function (x) {
        const hay = foldDua(x.t);
        const score = words.filter(function (w) { return hay.indexOf(w) >= 0; }).length;
        return { x: x, s: score };
      }).filter(function (o) { return o.s > 0; })
        .sort(function (a, b) { return b.s - a.s; })
        .slice(0, 5).map(function (o) { return o.x; });
      fuzzy = list.length > 0;
    }
  }
  const rows = list.slice(0, 40).map(function (item) {
    const src = duaSourceLine(item);
    return '<div class="card" style="margin-top:8px">' +
      '<div class="deed-text" style="font-size:14.5px;line-height:1.85">' + escapeHtml(item.t) + "</div>" +
      (src ? '<div class="muted tiny" style="margin-top:8px">' + escapeHtml(src) + "</div>" : "") +
      "</div>";
  }).join("");
  return '<div class="card"><div class="row"><b>أدعية بمصادرها</b>' +
    '<span class="muted small">' + arabicDigits(items.length) + "</span></div>" +
    '<div class="row mt"><input class="field" id="dua-search" placeholder="ابحث في الأدعية" value="' + escapeHtml(duaQuery) + '">' +
    '<button class="btn" data-action="dua-mic" style="flex:0 0 auto">🎙️</button></div>' +
    (fuzzy ? '<div class="muted tiny mt">مفيش نص مطابق بالحرف — دي أقرب النصوص، اختار اللي تقصده.</div>' : "") +
    (q && !list.length ? '<div class="muted tiny mt">مفيش دعاء فيه الكلمة دي.</div>' : "") +
    "</div>" + rows;
}

function duasCard() {
  let html = duaSearchCard() + '<div class="card">';
  DATA.duas.forEach(function (text, index) {
    const saved = state.favourites.indexOf(index) >= 0;
    html += '<div class="deed"><div class="deed-text" style="font-size:14.5px;line-height:1.8">' +
      escapeHtml(text) + "</div>" +
      '<button class="pill' + (saved ? " done" : "") + '" data-action="save-dua" data-index="' + index + '">' +
      (saved ? "★" : "☆") + "</button></div>";
  });
  html += "</div>";
  return html;
}

const ZAKAT_SUGGESTED = 30;

function calendarCard() {
  const hijri = state.hijri;
  let hijriText = "—";
  let ramadanText = "";
  let lastTen = "";

  if (hijri && hijri.month) {
    hijriText = arabicDigits(hijri.day) + " " + hijri.month.ar + " " + arabicDigits(hijri.year) + " هـ";
    if (Number(hijri.month.number) === 9) {
      ramadanText = fillTemplate(TXT.worship.ramadanDay, { n: hijri.day });
    }
    const oddNights = [21, 23, 25, 27, 29];
    let nights = "";
    for (let day = 21; day <= 30; day++) {
      const isOdd = oddNights.indexOf(day) >= 0;
      nights += '<div class="badge' + (isOdd ? " on" : "") + '"><b>' + day + "</b>" +
        (isOdd ? "وتر" : "زوج") + "</div>";
    }
    lastTen = '<div class="badges mt">' + nights + "</div>" +
      '<div class="muted tiny mt">' + TXT.worship.qadrReminder + "</div>";
  }

  let zakat = "";
  if (CONFIG.features.zakatCalculator) {
    const persons = Number(state.zakatPersons || 1);
    const storedPrice = Number(state.zakatPrice || 0);
    const price = storedPrice || ZAKAT_SUGGESTED;
    zakat = '<div class="card">' +
      '<b>' + TXT.worship.zakat + "</b>" +
      '<div class="mt"><div class="muted tiny mb">' + TXT.worship.persons + "</div>" +
      '<input class="field" type="number" min="1" inputmode="numeric" id="zakat-persons" value="' + persons + '"></div>' +
      '<div class="mt"><div class="muted tiny mb">' + TXT.worship.pricePerPerson + "</div>" +
      '<input class="field" type="number" min="0" inputmode="numeric" id="zakat-price" placeholder="سعر الفطر في منطقتك بالجنيه" value="' + (price > 0 ? price : ZAKAT_SUGGESTED) + '"></div>' +
      (storedPrice > 0 ? "" : '<div class="muted tiny mt">السعر المقترح ' + ZAKAT_SUGGESTED + ' جنيه — عدّله لسعر دار الإفتاء في بلدك.</div>') +
      '<div class="row mt"><b>' + TXT.worship.totalZakat + "</b>" +
      '<span class="big-number" id="zakat-total" data-empty="0">' + (persons * price) + "</span></div>" +
      '<div class="muted tiny mt">' + TXT.worship.zakatHint + "</div>" +
      '<div class="muted tiny mt">السعر مش مفترض من التطبيق — انت اللي بتحدده كل سنة حسب دار الإفتاء في بلدك.</div></div>';
  }

  return '<div class="card"><div class="row"><b>' + TXT.worship.hijriToday + "</b>" +
    '<span class="muted small">' + hijriText + "</span></div>" +
    (ramadanText ? '<div class="mt small">' + ramadanText + "</div>" : "") + "</div>" +
    '<div class="card"><b>' + TXT.worship.lastTen + "</b>" +
    '<div class="muted tiny mt">' + TXT.worship.oddNights + "</div>" + lastTen + "</div>" +
    zakat;
}


function arRepeat(n) {
  const v = Number(n) || 0;
  if (v === 1) return "مرة واحدة";
  if (v === 2) return "مرتين";
  if (v >= 3 && v <= 10) return arabicDigits(v) + " مرات";
  return arabicDigits(v) + " مرة";
}

function sanadCard(which) {
  const list = (window.DK_ADHKAR || []).filter(function (item) {
    return String(item.times || "").indexOf(which === "morning" ? "morning" : "evening") >= 0;
  });
  if (!list.length) return "";
  const rows = list.map(function (item) {
    return '<div class="card" style="margin-top:8px">' +
      '<div class="row"><b>' + escapeHtml(item.title || "") + "</b>" +
      '<span class="muted tiny adhkar-count">' + escapeHtml(item.repeat ? arRepeat(item.repeat) : "") + "</span></div>" +
      '<div class="muted tiny" style="margin-top:6px;line-height:1.7">' + escapeHtml(item.reference || "") +
      (item.note ? " · " + escapeHtml(item.note) : "") + "</div></div>";
  }).join("");
  return '<div class="card"><div class="row"><b>أسانيد الأذكار</b>' +
    '<span class="muted small">' + arabicDigits(list.length) + "</span></div>" +
    '<div class="muted tiny mt">حصن المسلم من أذكار الكتاب والسنة — قسم أذكار الصباح والمساء. المصدر المطبوع لكل ذكر مكتوب تحته، والنص منسوخ حرفيًا من الكتاب.</div>' +
    rows + "</div>";
}

const PRADHAN_VOICES = [
  ["a", "A — قصير وواضح"],
  ["b", "B — أطول وأبطأ"],
  ["c", "C — مصدر أرشيفي 16kHz (صوته أنحف من A وB)"],
  ["d", "D — عام بدون اسم الصلاة (ملف واحد لكل الصلوات)"]
];
const IQAMA_CLIPS = [
  ["iqama-apbif", "قصير — «قد قامت الصلاة» مرتين"],
  ["iqama-alafasy", "العفاسي"]
];
function pradhanVoice() {
  const v = String(state.preAdhanVoice || "a").toLowerCase();
  return PRADHAN_VOICES.some(function (x) { return x[0] === v; }) ? v : "a";
}
function iqamaClip() {
  const v = String(state.iqamaClip || "iqama-apbif");
  return IQAMA_CLIPS.some(function (x) { return x[0] === v; }) ? v : "iqama-apbif";
}
function pradhanUrl(voice) {
  const v = voice || pradhanVoice();
  let prayer = "any";
  if (v !== "d") {
    try {
      const next = nextPrayer();
      prayer = String((next && next.key) || "fajr").toLowerCase();
    } catch (e) { prayer = "fajr"; }
  }
  return "sounds/pre_adhan/pradhan-" + v + "-" + prayer + ".mp3";
}
let previewAudio = null;
function playPreview(url) {
  try { if (previewAudio) { previewAudio.pause(); previewAudio = null; } } catch (e) {}
  try {
    previewAudio = new Audio(soundUrl(url));
    previewAudio.volume = 1;
    window.__lastPreviewSrc = url;
    const pr = previewAudio.play();
    if (pr && pr.catch) pr.catch(function () {});
    return true;
  } catch (e) { return false; }
}

function timesSettingsCard() {
  const cityName = (state.city && state.city !== "auto") ? state.city : TXT.home.myLocation;
  return '<div class="card" id="times-settings-card"><div class="row"><b>المواقيت والأذان</b>' +
      '<span class="muted small">' + escapeHtml(String(cityName)) + "</span></div>" +
    '<div class="muted small mt">المدينة وطريقة الحساب والإقامة وأذان كل صلاة — من هنا على طول.</div>' +
    '<div class="mt">' + iosSelectRow(TXT.account.city, "city-select", cityOptions()) +
      iosSelectRow(TXT.account.method, "method-select", methodOptions()) +
      iosSelectRow("مذهب العصر", "school-select",
        '<option value="0"' + (Number(state.school) === 0 ? " selected" : "") + ">" + TXT.account.shafi + "</option>" +
        '<option value="1"' + (Number(state.school) === 1 ? " selected" : "") + ">" + TXT.account.hanafi + "</option>") +
    "</div>" +
    '<div class="mt">' + iosSwitchRow("صوت الأذان", "toggle-adhan", !!state.adhanSound) +
      iosSelectRow("تذكير قبل الأذان", "pre-adhan-select",
        '<option value="0"' + (!Number(state.preAdhanMinutes) ? " selected" : "") + ">مقفول</option>" +
        [5, 10, 15, 30].map(function (m) {
          return '<option value="' + m + '"' + (Number(state.preAdhanMinutes) === m ? " selected" : "") + ">قبلها " + m + " دقيقة</option>";
        }).join("")) +
      "</div>" +
    '<div class="mt">' + COUNTED_PRAYERS.map(function (key) {
      return iosSwitchRow("أذان " + prayerName(key), "toggle-adhan-prayer", !!state.adhanPrayers[key], key);
    }).join("") + "</div>" +
    '<div class="mt">' + COUNTED_PRAYERS.map(function (key) {
      return iosSelectRow("إقامة " + prayerName(key) + " بعد الأذان", "iqama-select", iqamaOptions(key), key);
    }).join("") + "</div>" +
    '<div class="muted tiny mt">' + timesSourceLine(true) + "</div></div>";
}

function timesSummaryCard() {
  const cityName = (state.city && state.city !== "auto") ? state.city : TXT.home.myLocation;
  const adhanOn = COUNTED_PRAYERS.filter(function (k) { return !!state.adhanPrayers[k]; }).length;
  return '<div class="card" id="times-summary-card">' +
      '<div class="row"><b>المواقيت والأذان</b>' +
        '<span class="muted small">' + escapeHtml(String(cityName)) + "</span></div>" +
      '<div class="muted small mt">' + escapeHtml(methodParams(state.method).n) +
        " · أذان " + arabicDigits(adhanOn) + " من " + arabicDigits(COUNTED_PRAYERS.length) +
        (Number(state.preAdhanMinutes) ? " · تذكير قبلها " + arabicDigits(state.preAdhanMinutes) + " دقيقة" : "") +
      "</div>" +
      '<button class="btn gold mt" data-action="go-prayer-settings">إعدادات المواقيت</button>' +
      '<div class="muted tiny mt">المدينة وطريقة الحساب والإقامة وأذان كل صلاة في «حسابي ← المواقيت والأذان».</div>' +
    "</div>";
}

function renderWorshipScreen() {
  ensureToday();
  const tabs = [
    ["dhikr", "رفيق الذكر"],
    ["morning", TXT.worship.morning],
    ["evening", TXT.worship.evening],
    ["after", TXT.worship.after],
    ["duas", TXT.worship.duas],
    ["tasbih", TXT.worship.tasbih],
    ["calendar", TXT.worship.calendar]
  ];

  let tabsHtml = '<div class="tabs">';
  tabs.forEach(function (tab) {
    tabsHtml += '<button class="tab' + (worshipTab === tab[0] ? " active" : "") +
      '" data-action="worship-tab" data-tab="' + tab[0] + '">' + tab[1] + "</button>";
  });
  tabsHtml += "</div>";

  let body = "";
  if (worshipTab === "dhikr") body = '<div id="worship-dhikr" class="worship-dhikr"></div>';
  else if (worshipTab === "morning") body = adhkarCard("morning", DATA.morning, TXT.worship.morning) + sanadCard("morning");
  else if (worshipTab === "evening") body = adhkarCard("evening", DATA.evening, TXT.worship.evening) + sanadCard("evening");
  else if (worshipTab === "after") body = adhkarCard("after", DATA.after, TXT.worship.after);
  else if (worshipTab === "duas") body = duasCard();
  else if (worshipTab === "tasbih") body = tasbihCard();
  else body = calendarCard();

  $("#screen-worship").innerHTML = sectionTitle(TXT.worship.title) +
    prayerCardHtml("compact") + timesSummaryCard() + tabsHtml + body;
  try {
    if (worshipTab !== renderWorshipScreen._lastTab) {
      renderWorshipScreen._lastTab = worshipTab;
      const activeTab = document.querySelector("#screen-worship .tab.active");
      if (activeTab && activeTab.parentElement && activeTab.offsetLeft) {
        activeTab.parentElement.scrollLeft = Math.max(0, activeTab.offsetLeft - 60);
      }
    }
  } catch (e) {}
  if (worshipTab === "dhikr" && window.Dhikr && Dhikr.ui) {
    const host = document.getElementById("worship-dhikr");
    if (host) { Dhikr.ui.embedRoot = host; Dhikr.ui.view = "home"; Dhikr.ui.render(); }
  }
}

function fajrStats() {
  const list = (Array.isArray(state.fajrDays) ? state.fajrDays : []).filter(Boolean).slice().sort(function (a, b) {
    return fajrSortKey(a) - fajrSortKey(b);
  });
  const todayKey = fajrSortKey(dateKey());
  const recordedToday = list.some(function (d) { return fajrSortKey(d) === todayKey; });
  const count = list.length;
  const next = nextFajrBadge(count);
  return {
    list: list,
    count: count,
    recordedToday: recordedToday,
    next: next,
    left: next ? next.left : 0,
    last: list.slice(-5).reverse()
  };
}

function fajrSortKey(day) {
  const m = /^(\d{2,4})-(\d{1,2})-(\d{2,4})$/.exec(String(day || ""));
  if (!m) return 0;
  const y = m[1].length === 4 ? m[1] : m[3];
  const mo = m[2];
  const d = m[1].length === 4 ? m[3] : m[1];
  return Number(y) * 10000 + Number(mo) * 100 + Number(d);
}

const FAJR_MONTHS = ["يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
  "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"];
function fajrDayLabel(day) {
  const m = /^(\d{2,4})-(\d{1,2})-(\d{2,4})$/.exec(String(day || ""));
  if (!m) return String(day || "");
  const year = m[1].length === 4 ? m[1] : m[3];
  const month = m[1].length === 4 ? m[2] : m[2];
  const dayOfMonth = m[1].length === 4 ? m[3] : m[1];
  if (String(year).length !== 4) return String(day || "");
  return arabicDigits(Number(dayOfMonth)) + " " + (FAJR_MONTHS[Number(month) - 1] || month);
}

function nextFajrBadge(days) {
  const list = DATA.fajrBadges.slice().sort(function (a, b) { return a.days - b.days; });
  for (let i = 0; i < list.length; i++) {
    if (days < list[i].days) return { badge: list[i], left: list[i].days - days };
  }
  return null;
}

function fajrCompass(days) {
  const next = nextFajrBadge(days);
  const onChallenges = currentScreen === "challenges";
  const target = onChallenges ? "home" : "challenges";
  const where = onChallenges ? "افتح سجل الفجر في الرئيسية" : "أوسمة الفجر في التحديات";
  const line = next
    ? "باقي " + arUnit(next.left, "day") + " على وسام «" + next.badge.name + "»"
    : "خدت كل أوسمة الفجر — " + arUnit(days, "day") + " فجر متتابع";
  return '<button class="ios-row ios-row-action" data-action="go-screen" data-screen="' + target + '" style="margin-top:12px">' +
      '<span class="ios-row-label">' + escapeHtml(where) + "</span>" +
      '<span class="ios-row-value">' + escapeHtml(line) + "</span>" +
      '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>';
}

function fajrCard() {
  const fjs = fajrStats();
  const days = fjs.count;
  let badges = "";
  DATA.fajrBadges.forEach(function (badge) {
    const on = days >= badge.days ? " on" : "";
    badges += '<div class="badge' + on + '"><b>★</b>' + badge.name + "</div>";
  });

  const recorded = fjs.recordedToday;
  let history = "";
  fjs.last.forEach(function (day) {
    history += '<div class="muted tiny">' + fajrDayLabel(day) + "</div>";
  });

  return '<div class="card">' +
    '<div class="row"><b>' + TXT.challenges.fajrTitle + "</b>" +
    '<span class="muted small">المشاركة: ' + arUnit(days, "day") + "</span></div>" +
    '<div class="muted small mt">' +
    (recorded ? "فجر النهاردة متسجل ✓ — بيتسجل من شيب «صلوات اليوم» فوق" : "لسه ما سجلتش فجر النهاردة — سجّله من شيب «صلوات اليوم» فوق") +
    "</div>" +
    fajrCompass(days) +
    '<div class="muted tiny mt">' + TXT.challenges.fajrHonest + "</div>" +
    '<div class="mt"><div class="muted tiny mb">' + TXT.challenges.badges + "</div>" +
    '<div class="badges">' + badges + "</div></div>" +
    (history ? '<div class="mt"><div class="muted tiny mb">' + TXT.challenges.history + "</div>" + history + "</div>" : "") +
    "</div>";
}

function deedsCard() {
  /* أعمال اليوم بقت من كتالوج السيرفر: نفس الأسماء اللي السيرفر بيحسبها،
     والمش مسند النهاردة بيفضل ظاهر ومقفول بسبب واضح. */
  var model = null;
  try { model = window.DKSync && DKSync.deedsModel ? DKSync.deedsModel() : null; } catch (e) { model = null; }
  if (model) {
    var rows = model.rows.map(function (r) {
      if (!r.assigned) {
        return '<div class="deed locked">' +
          '<div class="check off">•</div>' +
          '<div class="deed-text">' + escapeHtml(r.title) + "</div>" +
          '<span class="deed-lock">مش مسند النهاردة</span></div>';
      }
      return '<div class="deed' + (r.done ? " done" : "") + '">' +
        '<div class="check' + (r.done ? " on" : "") + '" data-action="toggle-deed-id" data-id="' + r.deed_id + '">✓</div>' +
        '<button class="deed-text" data-action="toggle-deed-id" data-id="' + r.deed_id + '">' + escapeHtml(r.title) + "</button>" +
        '<span class="deed-lock deed-pts">' + arabicDigits(r.points) + " نقطة</span></div>";
    }).join("");
    return '<div class="card">' +
      '<div class="row"><b>' + TXT.challenges.deeds + "</b>" +
      '<span class="muted small">' + arabicDigits(model.done + " من " + model.assigned) + "</span></div>" +
      '<div class="mt">' + progressBar(model.assigned ? model.done / model.assigned * 100 : 0) + "</div>" +
      rows +
      '<div class="muted tiny mt">الأعمال من السيرفر — اللي مكتوب عليه «مش مسند النهاردة» بيدخل دوره في يوم تاني.</div>' +
      "</div>";
  }
  if (window.DKSync) {
    return '<div class="card">' +
      '<div class="row"><b>' + TXT.challenges.deeds + "</b></div>" +
      '<div class="muted small mt">أعمال اليوم بتجيلنا من السيرفر. مفيش نت دلوقتي، فمش بنعرض قايمة بأسماء تانية — جرّب تاني لما النت يرجع.</div>' +
      "</div>";
  }
  const total = state.today.deeds.length;
  const done = completedDeeds();

  let list = "";
  state.today.deeds.forEach(function (deedIndex, position) {
    const text = DATA.deeds[deedIndex];
    const isDone = state.today.deedsDone[deedIndex] ? " done" : "";
    list += '<div class="deed' + isDone + '">' +
      '<div class="check' + (state.today.deedsDone[deedIndex] ? " on" : "") +
        '" data-action="toggle-deed" data-index="' + deedIndex + '">✓</div>' +
      '<button class="deed-text" data-action="toggle-deed" data-index="' + deedIndex + '">' + escapeHtml(text) + "</button>" +
      '<button class="swap-deed" data-action="swap-deed" data-pos="' + position + '" aria-label="' + TXT.challenges.another + '" title="' + TXT.challenges.another + '">↻</button></div>';
  });

  return '<div class="card">' +
    '<div class="row"><b>' + TXT.challenges.deeds + "</b>" +
    '<span class="muted small">' + arabicDigits(fillTemplate(TXT.challenges.progress, { d: done, t: total })) + "</span></div>" +
    '<div class="mt">' + progressBar(total ? done / total * 100 : 0) + "</div>" +
    list + "</div>";
}

function renderChallengesScreen() {
  ensureToday();
  drawDailyDeeds();

  $("#screen-challenges").innerHTML =
    sectionTitle("سجل الفجر والتحديات", "fajr-title") +
    deedsCard() +
    '<div id="fajr-block">' + fajrCard() + "</div>";
}

function badgeRow() {
  let html = "";
  DATA.levels.forEach(function (level) {
    const on = state.points >= level.min ? " on" : "";
    html += '<div class="badge' + on + '"><b>★</b>' + level.n + "</div>";
  });
  return '<div class="badges-wrap"><div class="badges-scroll">' + html + "</div>" +
    '<div class="badges-fade" aria-hidden="true"></div></div>';
}

function historyList() {
  if (!state.history.length) {
    return '<div class="muted small">' + TXT.account.noHistory + "</div>";
  }
  let html = "";
  state.history.slice(0, 10).forEach(function (item) {
    const when = new Date(item.at);
    html += '<div class="row" style="padding:6px 0">' +
      '<span class="small">' + escapeHtml(item.reason) + "</span>" +
      '<span class="muted tiny">+' + arUnit(item.points, "point") + " · " +
      pad2(when.getHours()) + ":" + pad2(when.getMinutes()) + "</span></div>";
  });
  return html;
}

function cityOptions() {
  let html = '<option value="auto">تلقائي — استخدم موقعي</option>';
  CITY_TABLE.forEach(function (city) {
    const selected = state.city === city.n ? " selected" : "";
    html += '<option value="' + escapeHtml(city.n) + '"' + selected + ">" + escapeHtml(city.n) + "</option>";
  });
  return html;
}

function iqamaOptions(key) {
  const current = (state.iqamaMinutes && state.iqamaMinutes[key]) || 0;
  let html = "";
  [0, 5, 10, 12, 15, 20, 25, 30].forEach(function (m) {
    html += '<option value="' + m + '"' + (current === m ? " selected" : "") + ">" +
      (m === 0 ? "بدون إقامة" : m + " دقيقة") + "</option>";
  });
  return html;
}

function methodOptions() {
  let html = "";
  PRAYER_METHODS.forEach(function (method) {
    const selected = Number(state.method) === method.id ? " selected" : "";
    html += '<option value="' + method.id + '"' + selected + ">" + escapeHtml(method.n) + "</option>";
  });
  return html;
}





function timesSourceLine(compact) {
  if (compact) {
    if (state.citySource === "fallback") return "مواقيت افتراضية — اختار مدينتك";
    return "المواقيت محسوبة على الجهاز";
  }
  const check = state.times && state.times.check;
  let line = "";
  if (state.city === "auto" && state.citySource === "auto" && state.location) {
    line += "المدينة دي اتحددت تلقائي من موقعك: " + placeName() + ". ";
  } else if (state.citySource === "fallback") {
    line += (state.lastCity
      ? "الموقع مش متاح دلوقتي، فبنحسب على آخر مدينة اخترتها: " + placeName() + "."
      : "الموقع مش متاح ولسه ماختارتش مدينة، فبنحسب على " + placeName() + " كافتراضي.") +
      " اختار مدينة من فوق لو عايز تغيّرها. ";
  }
  line += "المواقيت بتتحسب على الجهاز فلكيًا من إحداثيات المدينة — مش محتاجة نت.";
  if (state.times && state.times.at) {
    line += " الطريقة: " + methodParams(state.method).n + ".";
  }
  if (check) {
    line += check.diffMinutes <= 3
      ? " التحقق الخارجي: مطابق (±" + check.diffMinutes + " دقيقة)."
      : " التحقق الخارجي: فرق " + check.diffMinutes + " دقيقة في " + prayerName(check.key) + ".";
  }
  return line;
}


let accOpen = {};
let accQuery = "";
function accSearchQuery() { return accQuery; }

function accFold(title, rows, note) {
  const open = !!accOpen[title];
  return '<details class="ios-group acc-fold" data-fold="' + escapeHtml(title) + '"' + (open ? " open" : "") + ">" +
    '<summary class="ios-group-title acc-sum"><span>' + escapeHtml(title) + "</span>" +
      '<b class="acc-count">' + arabicDigits(rows.length) + " إعداد</b></summary>" +
    '<div class="ios-list">' + rows.join("") + "</div>" +
    (note ? '<div class="ios-group-note">' + note + "</div>" : "") +
    "</details>";
}

function filterAccountSettings(query) {
  const host = document.getElementById("screen-account");
  if (!host) return;
  const q = String(query || "").trim();
  host.querySelectorAll(".acc-fold").forEach(function (fold) {
    const title = fold.getAttribute("data-fold") || "";
    const titleHit = !!q && title.indexOf(q) >= 0;
    let shown = 0;
    fold.querySelectorAll(".ios-row, .acc-link").forEach(function (row) {
      const hit = !q || titleHit || (row.innerText || "").indexOf(q) >= 0;
      row.style.display = hit ? "" : "none";
      if (hit) shown++;
    });
    fold.style.display = (!q || shown) ? "" : "none";
    const count = fold.querySelector(".acc-count");
    if (count) count.textContent = arabicDigits(q ? shown : fold.querySelectorAll(".ios-row, .acc-link").length);
    if (q && shown) fold.open = true;
  });
}

document.addEventListener("input", function (event) {
  if (event.target && event.target.id === "acc-search") {
    accQuery = event.target.value || "";
    filterAccountSettings(accQuery);
  }
}, true);
document.addEventListener("toggle", function (event) {
  const el = event.target;
  if (el && el.classList && el.classList.contains("acc-fold")) {
    accOpen[el.getAttribute("data-fold") || ""] = !!el.open;
  }
}, true);

function iosGroup(title, rows, note) {
  return '<div class="ios-group">' +
    (title ? '<div class="ios-group-title">' + escapeHtml(title) + "</div>" : "") +
    '<div class="ios-list">' + rows.join("") + "</div>" +
    (note ? '<div class="ios-group-note">' + note + "</div>" : "") +
    "</div>";
}
function iosSelectRow(label, id, options, key) {
  return '<label class="ios-row"><span class="ios-row-label">' + escapeHtml(label) + "</span>" +
    '<select class="ios-select" id="' + id + '"' + (key ? ' data-key="' + escapeHtml(key) + '"' : "") + ">" + options + "</select></label>";
}
function iosSwitchRow(label, action, on, key) {
  return '<div class="ios-row"><span class="ios-row-label">' + escapeHtml(label) + "</span>" +
    '<button class="ios-switch' + (on ? " on" : "") + '" role="switch" aria-checked="' + (on ? "true" : "false") +
    '" data-action="' + action + '"' + (key ? ' data-key="' + escapeHtml(key) + '"' : "") + '><i></i></button></div>';
}
function iosActionRow(label, action, tone) {
  return '<button class="ios-row ios-row-action' + (tone === "danger" ? " danger" : "") + '" data-action="' + action + '">' +
    '<span class="ios-row-label">' + escapeHtml(label) + "</span>" +
    '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>';
}
function iosValueRow(label, action, value, choiceKey, tone) {
  return '<button class="ios-row ios-row-action' + (tone === "danger" ? " danger" : "") + '" data-action="' + action + '"' +
    (choiceKey ? ' data-choice="' + escapeHtml(choiceKey) + '"' : "") + ">" +
    '<span class="ios-row-label">' + escapeHtml(label) + "</span>" +
    (value ? '<span class="ios-row-value">' + escapeHtml(value) + "</span>" : "") +
    '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>';
}

function backupSummaryObject(st) {
  const s = st || {};
  const today = s.today || {};
  const prayers = today.prayers || {};
  return {
    userName: s.userName || "",
    city: s.city || "",
    points: Number(s.points || 0),
    streak: Number(s.streak || 0),
    prayersDoneToday: Object.keys(prayers).filter(function (k) { return prayers[k]; }).length,
    adhkarItems: (function () {
      const todayAdhkar = today.adhkar || {};
      return Object.keys(todayAdhkar).filter(function (k) {
        const v = Number(todayAdhkar[k]) || 0;
        if (v <= 0) return false;
        const dash = k.lastIndexOf("-");
        if (dash < 0) return false;
        const list = DATA[k.slice(0, dash)];
        const item = list && list[Number(k.slice(dash + 1))];
        const target = item ? (Number(item.n) || 1) : 1;
        return v >= target;
      }).length;
    })(),
    wrdPages: Number(today.wrdPages || 0),
    fajrDays: Array.isArray(s.fajrDays) ? s.fajrDays.length : 0,
    reminders: (function () {
      try { return (window.Dhikr && Dhikr.DailySchedule) ? Dhikr.DailySchedule.list().length : 0; } catch (e) { return 0; }
    })()
  };
}

function validateBackupDoc(data) {
  if (!data || typeof data !== "object") return { ok: false, why: "الملف مش JSON صالح" };
  if (data.app !== undefined || data.schemaVersion !== undefined || data.state !== undefined) {
    if (data.app !== "ramadan-plus") return { ok: false, why: "الملف ده مش من رمضان بلس" };
    if (Number(data.schemaVersion) !== 2) return { ok: false, why: "إصدار نسخة غير مدعوم: " + data.schemaVersion };
    if (!data.state || typeof data.state !== "object") return { ok: false, why: "الملف مش فيه بيانات" };
    return { ok: true, state: data.state };
  }
  if (data.today && data.points !== undefined) return { ok: true, state: data, legacy: true };
  return { ok: false, why: "الملف مش نسخة احتياطية صالحة" };
}

const QURAN_NOTES_KEY = "rp-quran-notes";
function readQuranNotes() {
  try {
    const raw = JSON.parse(localStorage.getItem(QURAN_NOTES_KEY) || "{}");
    return (raw && typeof raw === "object" && !Array.isArray(raw)) ? raw : {};
  } catch (error) { return {}; }
}
function cleanQuranNotes(raw) {
  const out = {};
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) return out;
  Object.keys(raw).forEach(function (key) {
    if (!/^\d+:\d+$/.test(key)) return;
    const value = raw[key];
    if (typeof value !== "string") return;
    const text = value.trim().slice(0, 2000);
    if (text) out[key] = text;
  });
  return out;
}
function writeQuranNotes(obj) {
  try { localStorage.setItem(QURAN_NOTES_KEY, JSON.stringify(obj || {})); } catch (error) {}
  try { if (window.DKNotes && window.DKNotes.decorate) window.DKNotes.decorate(); } catch (error) {}
}

let lastBackupUndo = null;
let lastBackupUndoNotes = null;

function accLabels() {
  const comp = (window.DhikrCompanion && DhikrCompanion.get) ? DhikrCompanion.get() : null;
  const offsetOf = function (kind) {
    return Number(comp && comp.adhkar && comp.adhkar[kind] ? comp.adhkar[kind].offsetMin : 0) || 0;
  };
  const offsetLabel = function (kind, edge) {
    const m = offsetOf(kind);
    return m === 0 ? "مع " + edge : "بعد " + edge + " " + m + " دقيقة";
  };
  const shapeLabel = { full: "كامل", wide: "مقسوم عريض", compact: "مربّع صغير" };
  const modeKey = ["auto", "ramadan", "year"].indexOf(state.modeOverride) >= 0 ? state.modeOverride : "auto";
  const modeLabel = { auto: TXT.mode.auto, ramadan: TXT.mode.forceRamadan, year: TXT.mode.forceYear };
  const voiceLabel = (PRADHAN_VOICES.filter(function (v) { return v[0] === pradhanVoice(); })[0] || ["a", "A"])[1];
  const clipLabel = (IQAMA_CLIPS.filter(function (c) { return c[0] === iqamaClip(); })[0] || ["", "apbif"])[1];
  const qs = (window.DKQuran && DKQuran.state) || {};
  const qSizeLabel = ["صغير", "متوسط", "كبير"][Number(qs.size) || 0] || "متوسط";
  const qModeLabel = ({ home: "الورد والختمة", read: "قراءة", learn: "تعلّم", adultpage: "صوت وصورة", kidsmap: "أطفال", audio: "صوت فقط" })[qs.mode] || "قراءة";
  const qRecLabel = ((window.DKQuran && DKQuran.reciters) || []).filter(function (r) { return r.id === qs.reciter; }).map(function (r) { return r.name; })[0] || "مشاور";
  const schoolLabel = Number(state.school) === 1 ? TXT.account.hanafi : TXT.account.shafi;
  const preAdhanLabel = Number(state.preAdhanMinutes) ? ("قبلها " + arabicDigits(state.preAdhanMinutes) + " دقيقة") : "مقفول";
  const iqamaLabel = function (key) {
    const m = (state.iqamaMinutes && state.iqamaMinutes[key]) || 0;
    return m ? arabicDigits(m) + " دقيقة" : "بدون إقامة";
  };
  const reminders = remindersTruth();
  const notifPerm = (typeof Notification !== "undefined" && Notification.permission) ? Notification.permission : "default";
  const notifPermLabel = notifPerm === "granted" ? "مسموح" : notifPerm === "denied" ? "مرفوض" : "لسه مسؤولناش";
  return {
    comp: comp,
    morningOn: !!(comp && comp.adhkar && comp.adhkar.morning.enabled),
    eveningOn: !!(comp && comp.adhkar && comp.adhkar.evening.enabled),
    periodicOn: reminders ? reminders.periodicOn : !!(comp && comp.periodic && comp.periodic.enabled),
    offsetOf: offsetOf, offsetLabel: offsetLabel, shapeLabel: shapeLabel, modeKey: modeKey,
    modeLabel: modeLabel, voiceLabel: voiceLabel, clipLabel: clipLabel, qs: qs,
    qSizeLabel: qSizeLabel, qModeLabel: qModeLabel, qRecLabel: qRecLabel, schoolLabel: schoolLabel,
    preAdhanLabel: preAdhanLabel, iqamaLabel: iqamaLabel, notifPermLabel: notifPermLabel,
    notifPerm: notifPerm
  };
}

function mb(bytes) { return arabicDigits((Number(bytes || 0) / 1048576).toFixed(1)) + " ميجا"; }

function offlinePackCard() {
  return '<div class="card" id="offline-pack-card">' +
    '<div class="row"><div><b>نزّل للاستخدام أوفلاين</b>' +
      '<div class="muted small mt" id="offline-size">بحسب الحجم…</div></div></div>' +
    '<div class="qz-progress mt"><i id="offline-bar" style="width:0%"></i></div>' +
    '<div class="muted small mt" id="offline-line">صفحات المصحف الـ٦٠٤ + كل الأصوات.</div>' +
    '<div class="qz-bar mt"><button class="btn gold" data-action="offline-start" id="offline-start">ابدأ التحميل</button>' +
      '<button class="btn" data-action="offline-stop" id="offline-stop">إيقاف</button></div>' +
    '<div class="ios-row ios-row-static" style="padding-inline:0"><span class="ios-row-label">واي فاي بس</span>' +
      '<span class="ios-row-value"><input type="checkbox" id="offline-wifi" data-action="offline-wifi"></span></div>' +
    '<div class="muted tiny" id="offline-hint"></div></div>';
}

function refreshOfflineCard() {
  var card = document.getElementById("offline-pack-card");
  if (!card || !window.DKOffline) return;
  var sizeEl = document.getElementById("offline-size");
  var line = document.getElementById("offline-line");
  var bar = document.getElementById("offline-bar");
  var hint = document.getElementById("offline-hint");
  var wifi = document.getElementById("offline-wifi");
  var startBtn = document.getElementById("offline-start");
  if (wifi) wifi.checked = DKOffline.wifiOnly();
  DKOffline.estimate().then(function (e) {
    if (sizeEl) sizeEl.textContent = "الحجم: " + mb(e.total) + " (" + arabicDigits(e.pages) + " صفحة + " + arabicDigits(e.soundCount) + " صوت)";
  }).catch(function () {});
  DKOffline.status().then(function (s) {
    if (bar) bar.style.width = Math.max(0, Math.min(100, s.pct)) + "%";
    if (line) line.textContent = "متخزّن: " + arabicDigits(s.pages) + " من " + arabicDigits(s.pagesTotal) + " صفحة · " +
      arabicDigits(s.sounds) + " من " + arabicDigits(s.soundsTotal) + " صوت · " + arabicDigits(s.pct) + "٪ · مساحة مستخدمة " + mb(s.bytes);
    if (hint) hint.textContent = s.running ? "بيحمّل دلوقتي — سيب الشاشة مفتوحة، وبيكمّل من حيث وقف لو النت قطع."
      : (s.finishedAt ? "خلص التحميل. الصفحات كلها بتفتح أوفلاين." : (s.pages ? "متوقف — بيكمّل من حيث وقف." : ""));
    if (startBtn) startBtn.disabled = !!s.running;
  }).catch(function () {});
}

/* رقم واحد رسمي: رصيد السيرفر. نقاط الجهاز بتتحته بسطر صغير، ومش بنعرض
   رقمين كبار جنب بعض. لو مفيش اتصال، بنقول إن الرقم المعروض هو بتاع الجهاز. */
function applyPointsSource() {
  var big = document.getElementById("acc-pts-big");
  var note = document.getElementById("acc-pts-note");
  if (!big || !note) return;
  var local = Number(state.points || 0);
  var srv = (window.DKSync && DKSync.state && DKSync.state.me) ? Number(DKSync.state.me.points || 0) : null;
  if (srv === null) {
    big.textContent = arabicDigits(local);
    note.textContent = "على الجهاز — لسه ما اتزامناش";
    return;
  }
  big.textContent = arabicDigits(srv);
  note.textContent = "على الجهاز: " + arabicDigits(local) + " — هتتضاف لما تتزامن";
}

function renderAccountLegacy() {
  ensureToday();
  setTimeout(function () { try { refreshOfflineCard(); } catch (e) {} }, 60);
  setTimeout(function () { try { applyPointsSource(); } catch (e) {} }, 80);
  const level = computeLevel();
  const L = accLabels();
  const comp = L.comp, morningOn = L.morningOn, eveningOn = L.eveningOn, periodicOn = L.periodicOn;
  const offsetOf = L.offsetOf, offsetLabel = L.offsetLabel, shapeLabel = L.shapeLabel, modeKey = L.modeKey;
  const modeLabel = L.modeLabel, voiceLabel = L.voiceLabel, clipLabel = L.clipLabel, qs = L.qs;
  const qSizeLabel = L.qSizeLabel, qModeLabel = L.qModeLabel, qRecLabel = L.qRecLabel, schoolLabel = L.schoolLabel;
  const preAdhanLabel = L.preAdhanLabel, iqamaLabel = L.iqamaLabel, notifPermLabel = L.notifPermLabel, notifPerm = L.notifPerm;
  const adhanOnCount = COUNTED_PRAYERS.filter(function (k) { return !!state.adhanPrayers[k]; }).length;

  const myName = String(state.userName || CONFIG.userName || "أ");
  const levelGot = DATA.levels.filter(function (l) { return state.points >= l.min; }).length;
  const fajrDaysNow = fajrStats().count;

  $("#screen-account").innerHTML =
    sectionTitle(TXT.account.title) +
    '<input class="qz-search acc-search" id="acc-search" placeholder="ابحث في الإعدادات" value="' + escapeHtml(accSearchQuery()) + '">' +
    '<div class="card acc-head">' +
      '<div class="acc-top">' +
        '<div class="acc-ava">' + escapeHtml(myName.trim().slice(0, 1)) + "</div>" +
        '<div class="acc-who">' +
          '<div class="acc-name">' + escapeHtml(myName) + "</div>" +
          '<div class="acc-sub"><span id="level-name">' + escapeHtml(level.name) + "</span>" +
            (level.remaining > 0 ? " · باقي " + arUnit(level.remaining, "point") : " · أعلى مستوى") + "</div>" +
        "</div>" +
        '<div class="acc-pts"><b id="acc-pts-big">' + arabicDigits(Number(state.points || 0)) + "</b><span>" + TXT.common.points + "</span>" +
          '<i class="acc-pts-note" id="acc-pts-note"></i></div>' +
      "</div>" +
      '<div class="acc-bar"><i id="level-bar" style="width:' + level.percent + '%"></i></div>' +
      '<div class="acc-chips">' +
        '<span class="acc-chip"><b id="streak-value">' + arStreak(currentStreak()) + "</b></span>" +
        '<span class="acc-chip">' + (fajrDaysNow > 0 ? '<b>' + arUnit(fajrDaysNow, "day") + "</b> من الفجر" : "لسه ما سجلتش فجر") + "</span>" +
        '<span class="acc-chip">★ <b>' + arabicDigits(levelGot) + "</b> من " + arabicDigits(DATA.levels.length) + " أوسمة</span>" +
      "</div>" +
      '<details class="acc-badges-fold"><summary class="acc-badges-title">' + TXT.account.badges +
        '<b class="acc-count">' + arabicDigits(levelGot) + " من " + arabicDigits(DATA.levels.length) + "</b></summary>" +
        badgeRow() +
        '<button class="acc-link" data-action="go-screen" data-screen="challenges">أوسمة الفجر والتحديات</button>' +
      "</details>" +
    "</div>" +


    /* الإعدادات بقت قسم واحد مقفول بدل ٨ صفوف فوق بعض — بضغطة واحدة
       بتفتح نفس الـ٨ أقسام زي ما كانت، مفيش إعداد اتشال. */
    '<details class="acc-settings"><summary class="ios-group-title acc-sum"><span>الإعدادات</span>' +
      '<b class="acc-count">٨ أقسام</b></summary>' +
    '<div id="acc-prayer">' + accFold("الصلاة والأذان", [
      '<button class="ios-row ios-row-action" data-action="go-screen" data-screen="permissions"><span class="ios-row-label">الأذان والصلاحيات</span><span class="ios-row-value" id="acc-perm-state"></span><svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>' +
      iosActionRow("إعدادات الصلاة والأذان", "go-prayer-settings"),
    ]) + "</div>" +

    accFold("رفيق الذكر", [
      iosActionRow("افتح رفيق الذكر", "go-dhikr"),
      '<button class="ios-row ios-row-action" data-action="adhkar-open" data-key="morning"><span class="ios-row-label">أذكار الصباح — ابدأ أو كمّل</span><svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>',
      iosSwitchRow("أذكار الصباح في وقتها", "companion-adhkar", morningOn, "morning"),
      iosValueRow("وقت أذكار الصباح", "choice-open", offsetLabel("morning", "الفجر"), "adhkar-offset-morning"),
      '<button class="ios-row ios-row-action" data-action="adhkar-open" data-key="evening"><span class="ios-row-label">أذكار المساء — ابدأ أو كمّل</span><svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>',
      iosSwitchRow("أذكار المساء في وقتها", "companion-adhkar", eveningOn, "evening"),
      iosValueRow("وقت أذكار المساء", "choice-open", offsetLabel("evening", "العصر"), "adhkar-offset-evening"),
      iosSwitchRow("تنبيهات الذكر الدورية", "companion-periodic", periodicOn)
    ], escapeHtml(adhkarWindowsState()) || "أذكار الصباح والمساء بتشتغل على مواقيت مدينتك، مش ساعة ثابتة.") +

    accFold("القرآن", [
      iosValueRow("حجم خط المصحف", "choice-open", qSizeLabel, "quran-size"),
      iosValueRow("الوضع اللي بيفتح عليه", "choice-open", qModeLabel, "quran-mode"),
      iosValueRow("القارئ", "choice-open", qRecLabel, "quran-reciter"),
      iosValueRow("هدف الورد اليومي", "choice-open", arabicDigits(Number(state.wrdGoal) || 4) + " صفحة", "wird-goal"),
      iosActionRow((window.DhikrVoice && window.DhikrVoice.enabled()) ? "نطق الأذكار: شغال" : "نطق الأذكار: مقفول", "adhkar-voice-toggle") +
      '<button class="ios-row ios-row-action" data-action="go-screen" data-screen="dhikr-repeat"><span class="ios-row-label">ذكر متكرر بالصوت</span>' +
        '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>' +
      iosActionRow("منبّه الورد", "open-wird-alarm")
    ], "المصحف والتعلّم والصوت كله في قسم قرآن، والإعدادات دي بتتحكم في اللي بيفتح عليه.") +

    accFold("المظهر", [
      iosValueRow("الثيم", "theme-picker", THEME_NAMES[state.theme] || "ليلي"),
      iosSwitchRow("طبقة الزجاج", "toggle-theme-layer", state.themeLayer !== "classic"),
      iosValueRow("شكل كارت المواقيت", "choice-open", shapeLabel[state.prayerCardShape || "full"] || "كامل", "prayer-card-select"),
      iosValueRow(TXT.mode.label, "choice-open", modeLabel[modeKey], "mode-select")
    ], "الثيم بيغيّر كل الشاشات: ليلي، نهاري، وهادئ.") +

    accFold("الملف الشخصي", [
      '<button class="ios-row ios-row-action" data-action="go-screen" data-screen="rewards"><span class="ios-row-label">الألقاب والشهادات</span><span class="ios-row-value" id="acc-rewards-count"></span><svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>' +
      '<button class="ios-row ios-row-action" data-action="go-screen" data-screen="profile"><span class="ios-row-label">الصورة واسم المستخدم والنبذة</span>' +
        '<span class="ios-row-value muted tiny">' + escapeHtml((state.profile && state.profile.username) || "") + '</span>' +
        '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg></button>'
    ]) +
    accFold("الإشعارات", [
      iosValueRow("إذن الإشعارات", "notif-permission", notifPermLabel),
      iosActionRow("مركز الإشعارات", "notif-center"),
      iosSwitchRow("إشعار السحور", "toggle-suhoor", !!state.suhoorAlert),
      iosSwitchRow("إشعار الإمساك", "toggle-imsak", state.imsakAlert !== false),
      iosSwitchRow("إشعار الإفطار", "toggle-iftar", !!state.iftarAlert),
      iosSwitchRow("إشعار سجل الفجر", "toggle-fajr-men", state.fajrMenAlert !== false),
      iosSwitchRow("إشعار عمل اليوم", "toggle-deed", state.deedAlert !== false),
      '<div class="ios-row ios-row-note"><span class="ios-row-label">الشغّال دلوقتي</span><span class="ios-row-value">' +
        "أذان " + arabicDigits(adhanOnCount) + " من " + arabicDigits(COUNTED_PRAYERS.length) + " · " + (state.suhoorAlert ? "سحور" : "بدون سحور") +
        " · " + (state.iftarAlert ? "إفطار" : "بدون إفطار") + " · " + (periodicOn ? "ذكر دوري" : "بدون ذكر دوري") +
      "</span></div>"
    ], notifPerm === "denied"
      ? "الإشعارات مرفوضة من المتصفح. افتحها من إعدادات الموقع في المتصفح، وبعدها ارجع هنا."
      : "التفاصيل بتتظبط في مجموعاتها: الأذان في «المواقيت والأذان»، والذكر في «رفيق الذكر».") +

    accFold("البيانات", [
      iosActionRow(TXT.account.refreshTimes, "refresh-times"),
      iosActionRow("استخدم موقعي", "use-my-location"),
      iosActionRow(TXT.account.backup, "backup"),
      iosActionRow("استرجاع نسخة احتياطية", "restore"),
      iosActionRow("رجّع اللي كان (بعد استرجاع)", "restore-undo"),
      iosActionRow(TXT.account.reset, "reset-data", "danger")
    ], "كل حاجة محفوظة على جهازك، والنسخة الاحتياطية ملف انت اللي بتنزّله.") +

    accFold("عن التطبيق", [
      iosActionRow("المصادر والتراخيص", "about-app"),
      iosActionRow("فهرس التطبيق", "app-index"),
      '<div class="ios-row"><span class="ios-row-label">الإصدار</span><span class="ios-row-value" data-latin>' +
        escapeHtml(appVersionLabel()) +
      "</span></div>"
    ], "كل نص ديني في التطبيق بسنده، وكل صوت بترخيصه.") +
    "</details>" +
    offlinePackCard() +
    '<div class="card"><b>' + TXT.account.history + "</b>" + historyList() + "</div>";
}

let openChoice = null;

function compOffset(kind) {
  try {
    const st = (window.DhikrCompanion && DhikrCompanion.get) ? DhikrCompanion.get() : null;
    const node = st && st.adhkar ? st.adhkar[kind] : null;
    return Number(node ? node.offsetMin : 0) || 0;
  } catch (e) { return 0; }
}

const CHOICE_SHEETS = {
  "pre-adhan-voice": function () {
    return {
      title: "صوت إعلان ما قبل الأذان",
      current: pradhanVoice(),
      options: PRADHAN_VOICES.map(function (v) { return { v: v[0], label: v[1], preview: true }; }),
      pick: function (v) { applyPreAdhanVoice(v); },
      preview: function (v) { playPreview(pradhanUrl(v)); }
    };
  },
  "iqama-clip": function () {
    return {
      title: "مقطع الإقامة",
      current: iqamaClip(),
      options: IQAMA_CLIPS.map(function (c) { return { v: c[0], label: c[1] }; }),
      pick: function (v) { applyIqamaClip(v); }
    };
  },
  "adhkar-offset-morning": function () {
    return {
      title: "وقت أذكار الصباح",
      current: String(compOffset("morning")),
      options: [0, 15, 30, 60].map(function (m) {
        return { v: String(m), label: m === 0 ? "عند الفجر" : "بعد الفجر " + m + " دقيقة" };
      }),
      pick: function (v) { applyAdhkarOffset("morning", Number(v) || 0); }
    };
  },
  "adhkar-offset-evening": function () {
    return {
      title: "وقت أذكار المساء",
      current: String(compOffset("evening")),
      options: [0, 15, 30, 60].map(function (m) {
        return { v: String(m), label: m === 0 ? "عند العصر" : "بعد العصر " + m + " دقيقة" };
      }),
      pick: function (v) { applyAdhkarOffset("evening", Number(v) || 0); }
    };
  },
  "prayer-card-select": function () {
    return {
      title: "شكل كارت المواقيت",
      current: state.prayerCardShape || "full",
      options: [
        { v: "full", label: "كامل — تاريخ وستة مواقيت" },
        { v: "wide", label: "مقسوم عريض — المواقيت جنب العدّاد" },
        { v: "compact", label: "مربّع صغير — الصلاة القادمة بس" }
      ],
      pick: function (v) { applyPrayerCardShape(v); }
    };
  },
  "mode-select": function () {
    const key = ["auto", "ramadan", "year"].indexOf(state.modeOverride) >= 0 ? state.modeOverride : "auto";
    return {
      title: TXT.mode.label,
      current: key,
      options: [
        { v: "auto", label: TXT.mode.auto },
        { v: "ramadan", label: TXT.mode.forceRamadan },
        { v: "year", label: TXT.mode.forceYear }
      ],
      pick: function (v) { applyModeOverride(v); }
    };
  }
};


function applyCityPick(value) {
  state.city = String(value);
  localStorage.removeItem(TIMES_KEY);
  state.times = null;
  if (state.city === "auto") {
    state.citySource = "auto";
    saveState();
    showToast("بنحدّث المواقيت...");
    requestLocationNow();
  } else {
    state.citySource = "manual";
    state.lastCity = state.city;
    saveState();
    showToast("بنحدّث المواقيت...");
    loadPrayerTimes().then(pushBridgeSchedule);
  }
  renderAccountScreen();
}
function applyMethodPick(value) {
  state.method = Number(value);
  saveState();
  localStorage.removeItem(TIMES_KEY);
  state.times = null;
  loadPrayerTimes().then(pushBridgeSchedule);
  renderAccountScreen();
  showToast("طريقة الحساب: " + methodParams(state.method).n);
}
function applySchoolPick(value) {
  state.school = Number(value);
  saveState();
  localStorage.removeItem(TIMES_KEY);
  state.times = null;
  loadPrayerTimes().then(pushBridgeSchedule);
  renderAccountScreen();
  showToast(Number(state.school) === 1 ? "العصر على المذهب الحنفي" : "العصر على مذهب الجمهور");
}
function applyPreAdhanPick(value) {
  state.preAdhanMinutes = Number(value) || 0;
  saveState();
  renderAccountScreen();
  showToast(state.preAdhanMinutes ? ("هنفكرك قبل الأذان بـ" + arabicDigits(state.preAdhanMinutes) + " دقيقة") : "تذكير ما قبل الأذان اتقفل");
}
function applyIqamaPick(key, value) {
  state.iqamaMinutes = state.iqamaMinutes || {};
  state.iqamaMinutes[key] = Number(value) || 0;
  saveState();
  renderAccountScreen();
  showToast("إقامة " + prayerName(key) + (Number(value) ? " بعد " + value + " دقيقة" : " مقفولة"));
}
function applyQuranSize(value) {
  var v = Number(value) || 0;
  /* لو وحدة القرآن لسه ما اتحمّلتش، بنحفظ الاختيار في حالة التطبيق —
     ممنوع الزرار يبقى ميت من غير أي أثر */
  if (window.DKQuran && DKQuran.state) {
    DKQuran.state.size = v;
    try { DKQuran.H.save(); } catch (e) {}
    try { DKQuran.render(); } catch (e) {}
  } else {
    try { state.quranSize = v; saveState(); } catch (e) {}
  }
  try { renderAccountScreen(); } catch (e) {}
  showToast("حجم خط المصحف: " + (["صغير", "متوسط", "كبير"][v] || "متوسط"));
}
function applyQuranMode(value) {
  if (!window.DKQuran || !DKQuran.state) return;
  DKQuran.state.mode = String(value || "read");
  try { DKQuran.H.save(); } catch (e) {}
  try { DKQuran.render(); } catch (e) {}
  renderAccountScreen();
  showToast("قسم قرآن هيفتح على الوضع ده");
}
function applyQuranReciter(value) {
  if (!window.DKQuran || !DKQuran.state) return;
  DKQuran.state.reciter = String(value || "alafasy");
  try { DKQuran.H.save(); } catch (e) {}
  const name = (DKQuran.reciters || []).filter(function (r) { return r.id === DKQuran.state.reciter; }).map(function (r) { return r.name; })[0] || "";
  renderAccountScreen();
  showToast(name ? ("القارئ بقى " + name) : "القارئ اتغير");
}
function applyWirdGoal(value) {
  state.wrdGoal = Number(value) || 4;
  saveState();
  try { renderHomeScreen(); } catch (e) {}
  renderAccountScreen();
  showToast("هدف الورد بقى " + arabicDigits(state.wrdGoal) + " صفحة في اليوم");
}

CHOICE_SHEETS["city-pick"] = function () {
  return {
    title: TXT.account.city,
    current: state.city,
    options: [{ v: "auto", label: "تلقائي — استخدم موقعي" }].concat(CITY_TABLE.map(function (c) {
      return { v: c.n, label: c.n };
    })),
    pick: function (v) { applyCityPick(v); }
  };
};
CHOICE_SHEETS["method-pick"] = function () {
  return {
    title: TXT.account.method,
    current: String(state.method),
    options: PRAYER_METHODS.map(function (m) { return { v: String(m.id), label: m.n }; }),
    pick: function (v) { applyMethodPick(v); }
  };
};
CHOICE_SHEETS["school-pick"] = function () {
  return {
    title: "مذهب العصر",
    current: String(Number(state.school) || 0),
    options: [{ v: "0", label: TXT.account.shafi + " — الظل لما يبقى قدّه" }, { v: "1", label: TXT.account.hanafi + " — الظل لما يبقى قدّين" }],
    pick: function (v) { applySchoolPick(v); }
  };
};
CHOICE_SHEETS["pre-adhan-pick"] = function () {
  return {
    title: "تذكير قبل الأذان",
    current: String(Number(state.preAdhanMinutes) || 0),
    options: [{ v: "0", label: "مقفول" }].concat([5, 10, 15, 30].map(function (m) {
      return { v: String(m), label: "قبلها " + m + " دقيقة" };
    })),
    pick: function (v) { applyPreAdhanPick(v); }
  };
};
COUNTED_PRAYERS.forEach(function (key) {
  CHOICE_SHEETS["iqama-" + key] = function () {
    const cur = (state.iqamaMinutes && state.iqamaMinutes[key]) || 0;
    return {
      title: "إقامة " + prayerName(key),
      current: String(cur),
      options: [0, 5, 10, 12, 15, 20, 25, 30].map(function (m) {
        return { v: String(m), label: m === 0 ? "بدون إقامة" : m + " دقيقة" };
      }),
      pick: function (v) { applyIqamaPick(key, v); }
    };
  };
});
CHOICE_SHEETS["quran-size"] = function () {
  const cur = Number((window.DKQuran && DKQuran.state && DKQuran.state.size) || 0);
  return {
    title: "حجم خط المصحف",
    current: String(cur),
    options: [{ v: "0", label: "صغير" }, { v: "1", label: "متوسط" }, { v: "2", label: "كبير" }],
    pick: function (v) { applyQuranSize(v); }
  };
};
CHOICE_SHEETS["quran-mode"] = function () {
  const cur = (window.DKQuran && DKQuran.state && DKQuran.state.mode) || "read";
  return {
    title: "الوضع اللي بيفتح عليه",
    current: String(cur),
    /* قايمة واحدة للأوضاع — نفس اللي في شريط الأوضاع، مفيش وضع مخفي */
    options: [
      { v: "read", label: "قراءة" },
      { v: "audio", label: "صوت فقط" },
      { v: "page", label: "صفحة مصحف" },
      { v: "learn", label: "تعلّم" },
      { v: "adultpage", label: "صوت وصورة" },
      { v: "kidsmap", label: "أطفال" },
      { v: "kids", label: "أطفال — صفحة" },
      { v: "search", label: "بحث في القرآن" },
      { v: "home", label: "الورد والختمة" }
    ],
    pick: function (v) { applyQuranMode(v); }
  };
};
CHOICE_SHEETS["quran-reciter"] = function () {
  const cur = (window.DKQuran && DKQuran.state && DKQuran.state.reciter) || "alafasy";
  return {
    title: "القارئ",
    current: String(cur),
    options: ((window.DKQuran && DKQuran.reciters) || []).map(function (r) {
      return { v: r.id, label: r.name + (r.country ? " — " + r.country : "") };
    }),
    pick: function (v) { applyQuranReciter(v); }
  };
};
CHOICE_SHEETS["wird-goal"] = function () {
  return {
    title: "هدف الورد اليومي",
    current: String(Number(state.wrdGoal) || 4),
    options: [1, 2, 3, 4, 5, 8, 10, 15, 20, 30, 60].map(function (n) {
      return { v: String(n), label: n + " صفحة في اليوم" };
    }),
    pick: function (v) { applyWirdGoal(v); }
  };
};

function openChoiceSheet(key) {
  const def = CHOICE_SHEETS[key] ? CHOICE_SHEETS[key]() : null;
  if (!def) return;
  const old = document.getElementById("choice-sheet");
  if (old) closeSheet(old);
  const themeOpen = document.getElementById("theme-sheet");
  if (themeOpen) themeOpen.remove();
  openChoice = { key: key, def: def };
  const sheet = document.createElement("div");
  sheet.id = "choice-sheet";
  sheet.className = "choice-sheet";
  sheet.innerHTML = '<div class="row"><b>' + escapeHtml(def.title) + "</b>" +
      '<button class="btn" data-action="choice-close" style="flex:0 0 auto">إغلاق</button></div>' +
    '<div class="choice-list">' +
      def.options.map(function (o) {
        const on = String(o.v) === String(def.current);
        return '<div class="choice-row' + (on ? " on" : "") + '">' +
          '<button class="choice-main' + (on ? " current" : "") + '" data-action="choice-pick" data-v="' + escapeHtml(o.v) + '">' +
            '<span>' + escapeHtml(o.label) + "</span>" +
            (on ? '<svg viewBox="0 0 24 24"><path d="M4 12.5l5 5L20 6.5"/></svg>' : "") +
          "</button>" +
          (o.preview ? '<button class="choice-play" data-action="choice-preview" data-v="' + escapeHtml(o.v) + '" aria-label="معاينة">' +
            '<svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg></button>' : "") +
        "</div>";
      }).join("") +
    "</div>";
  const staleScrim = document.querySelector(".notif-scrim");
  if (staleScrim) staleScrim.remove();
  const scrim = document.createElement("div");
  scrim.className = "notif-scrim";
  scrim.setAttribute("data-action", "choice-close");
  document.body.appendChild(scrim);
  sheet.__scrim = scrim;
  document.body.appendChild(sheet);
}

function applyPreAdhanVoice(value) {
  state.preAdhanVoice = String(value || "a").toLowerCase();
  saveState();
  renderAccountScreen();
  showToast("صوت الإعلان بقى " + state.preAdhanVoice.toUpperCase());
}
function applyIqamaClip(value) {
  state.iqamaClip = String(value || "iqama-apbif");
  saveState();
  renderAccountScreen();
  showToast(state.iqamaClip === "iqama-apbif" ? "الإقامة بقت المقطع القصير" : "الإقامة بقت العفاسي");
}
function applyPrayerCardShape(value) {
  state.prayerCardShape = value;
  saveState();
  renderHomeScreen();
  renderAccountScreen();
  showToast("شكل كارت المواقيت اتغير");
}
function applyModeOverride(value) {
  state.modeOverride = value;
  saveState();
  updateMode();
  showToast(state.mode === "ramadan" ? TXT.mode.ramadanTitle : TXT.mode.yearTitle);
  try { renderCurrentScreen(); } catch (error) { renderAccountScreen(); }
}
function applyAdhkarOffset(kind, mins) {
  const key = kind === "evening" ? "evening" : "morning";
  if (!window.DhikrCompanion) return;
  DhikrCompanion.update(function (st) { st.adhkar[key].offsetMin = Number(mins) || 0; }).then(function () {
    renderAccountScreen();
    showToast((key === "morning" ? "الصباح" : "المساء") + (mins ? " بعد " + mins + " دقيقة" : " مع وقت الصلاة"));
  });
}

const ADHKAR_STREAMS = { morning: "https://qurango.net/radio/athkar_sabah", evening: "https://qurango.net/radio/athkar_masa" };
let adhkarAudio = null;
let adhkarNow = null;   /* {kind} */

function adhkarList(kind) { return (DATA[kind] || []); }
function adhkarToday() { const d = new Date(); return d.getFullYear() + "-" + pad2(d.getMonth() + 1) + "-" + pad2(d.getDate()); }

function adhkarProgress(kind) {
  const comp = (window.DhikrCompanion && DhikrCompanion.get) ? DhikrCompanion.get() : null;
  const p = comp && comp.adhkar && comp.adhkar[kind] ? comp.adhkar[kind].progress : null;
  if (!p) return { date: adhkarToday(), doneIds: [], cursorId: null, paused: false };
  if (p.date !== adhkarToday()) {
    p.date = adhkarToday(); p.doneIds = []; p.cursorId = null; p.paused = false;
    try {
      if (window.DhikrCompanion && DhikrCompanion.update) {
        DhikrCompanion.update(function (st2) {
          var q = st2.adhkar[kind].progress;
          q.date = adhkarToday(); q.doneIds = []; q.cursorId = null; q.paused = false;
        });
      }
    } catch (e) {}
  }
  return p;
}

function adhkarSave(kind, patch) {
  if (!window.DhikrCompanion) return Promise.resolve();
  return DhikrCompanion.update(function (st) {
    const t = adhkarToday();
    if (!st.adhkar || typeof st.adhkar !== "object") st.adhkar = {};
    if (!st.adhkar[kind] || typeof st.adhkar[kind] !== "object") {
      st.adhkar[kind] = { order: "sequential", repeatEach: 1, progress: {} };
    }
    const cur = st.adhkar[kind].progress || {};
    if (cur.date !== t) { cur.date = t; cur.doneIds = []; cur.cursorId = null; cur.paused = false; }
    Object.keys(patch).forEach(function (k) { cur[k] = patch[k]; });
    st.adhkar[kind].progress = cur;
  });
}

function adhkarIndex(kind, id) {
  const list = adhkarList(kind);
  for (let i = 0; i < list.length; i++) if (String(i) === String(id)) return i;
  return -1;
}

function adhkarWindowLine(kind) {
  const comp = (window.DhikrCompanion && DhikrCompanion.get) ? DhikrCompanion.get() : null;
  if (!comp) return "";
  const start = DhikrCompanion.resolveWindow(kind, state.times);
  if (!start) return "";
  const edge = kind === "morning" ? "الفجر" : "العصر";
  const off = Number(comp.adhkar[kind].offsetMin) || 0;
  const hhmm = pad2(start.getHours()) + ":" + pad2(start.getMinutes());
  return (off ? ("بعد " + edge + " بـ" + off + " دقيقة — " + hhmm) : ("مع " + edge + " — " + hhmm));
}


function adhkarWindowsState() {
  if (!window.DhikrCompanion) return "";
  const now = Date.now();
  const morning = DhikrCompanion.resolveWindow("morning", state.times);
  const evening = DhikrCompanion.resolveWindow("evening", state.times);
  const fmt = function (d) { return d ? pad2(d.getHours()) + ":" + pad2(d.getMinutes()) : null; };
  const m = morning ? morning.getTime() : null, e = evening ? evening.getTime() : null;
  if (m && now >= m && now < m + 3 * 3600000) return "وقت أذكار الصباح دلوقتي — بدأ " + fmt(morning);
  if (e && now >= e && now < e + 3 * 3600000) return "وقت أذكار المساء دلوقتي — بدأ " + fmt(evening);
  const next = (m && m > now) ? { name: "الصباح", at: morning } : (e && e > now) ? { name: "المساء", at: evening } : (m ? { name: "الصباح بكرة", at: morning } : null);
  if (!next) return "";
  return "مفيش نافذة مفتوحة دلوقتي — الجاية أذكار " + next.name + " الساعة " + fmt(next.at);
}

function openAdhkarPlayer(kind) {
  adhkarNow = { kind: kind };
  renderAdhkarPlayer();
  const prog = adhkarProgress(kind);
  adhkarVoiceAutostart(kind, Math.max(0, adhkarIndex(kind, prog.cursorId)));
}

function closeAdhkarPlayer() {
  if (adhkarAudio && !adhkarAudio.paused) adhkarAudio.pause();
  try { if (window.DhikrVoice) window.DhikrVoice.stop(); } catch (error) {}
  adhkarNow = null;
  closeSheet(document.getElementById("adhkar-player"));
}

function renderAdhkarPlayer() {
  if (!adhkarNow) return;
  const kind = adhkarNow.kind;
  const list = adhkarList(kind);
  const prog = adhkarProgress(kind);
  const idx = Math.max(0, adhkarIndex(kind, prog.cursorId));
  const item = list[idx] || list[0];
  const doneCount = prog.doneIds.length;
  const title = kind === "morning" ? "أذكار الصباح" : "أذكار المساء";

  let sheet = document.getElementById("adhkar-player");
  if (!sheet) {
    const stale = document.querySelector(".notif-scrim");
    if (stale) stale.remove();
    const scrim = document.createElement("div");
    scrim.className = "notif-scrim";
    scrim.setAttribute("data-action", "adhkar-close");
    document.body.appendChild(scrim);
    sheet = document.createElement("div");
    sheet.id = "adhkar-player";
    sheet.className = "notif-sheet adhkar-player";
    document.body.appendChild(sheet);
    sheet.__scrim = scrim;
  }
  sheet.innerHTML =
    '<div class="row"><b>' + title + '</b><span style="display:flex;gap:8px;flex:0 0 auto">' +
      '<button class="btn" data-action="adhkar-restart" style="padding:6px 10px">من الأول</button>' +
      '<button class="btn" data-action="adhkar-close" style="padding:6px 10px">إغلاق</button></span></div>' +
    '<div class="muted tiny" style="margin:6px 0 10px">' + escapeHtml(adhkarWindowLine(kind)) + " · " + arabicDigits(idx + 1) + " من " + arabicDigits(list.length) + " · خلّصت " + arabicDigits(doneCount) + "</div>" +
    '<div class="adhkar-text">' + escapeHtml(item ? item.t : "") + "</div>" +
    (item && item.n > 1 ? '<div class="muted small center" style="margin-top:8px">تتقال ' + arabicDigits(item.n) + " مرة</div>" : "") +
    voiceRowHtml(item, kind);
}

function voiceRowHtml(item, kind) {
  const voice = window.DhikrVoice;
  const playing = !!(voice && voice.isPlaying());
  const on = !!(voice && voice.enabled());
  const inside = !!(voice && voice.available());
  const audioPlaying = !!(adhkarAudio && !adhkarAudio.paused);
  const note = !inside
    ? '<div class="muted tiny center" style="margin-top:10px">النطق جوه التطبيق بس.</div>'
    : (on ? "" : '<div class="muted tiny center" style="margin-top:10px">النطق مقفول — شغّله من هنا أو من «حسابي».</div>');
  return '<div class="adhkar-controls">' +
    '<button class="btn gold" data-action="adhkar-next">خلّصت — اللي بعده</button>' +
    '<button class="btn" data-action="adhkar-skip">تخطي</button>' +
    '<button class="btn" data-action="adhkar-toggle">' + (audioPlaying ? "إيقاف الصوت" : "اسمع") + "</button>" +
    '<button class="btn" data-action="adhkar-voice-item">اسمع اللي بعده</button>' +
    (playing
      ? '<button class="btn gold" data-action="adhkar-voice-stop">قف</button>'
      : '<button class="btn" data-action="adhkar-voice-play">اسمع الذكر</button>') +
    '<button class="btn" data-action="adhkar-voice-toggle">' + (on ? "النطق: شغال" : "النطق: مقفول") + "</button>" +
    "</div>" + note;
}

function adhkarVoiceAutostart(kind, index) {
  const voice = window.DhikrVoice;
  if (!voice || !voice.available() || !voice.enabled()) return;
  voice.playKind(kind, index);
}

function adhkarStep(dir, skip) {
  if (!adhkarNow) return;
  const kind = adhkarNow.kind;
  const list = adhkarList(kind);
  const prog = adhkarProgress(kind);
  const idx = Math.max(0, adhkarIndex(kind, prog.cursorId));
  const done = prog.doneIds.slice();
  if (!skip && list[idx] && done.indexOf(idx) === -1) done.push(idx);
  const nextIdx = Math.min(list.length - 1, idx + dir);
  if (!skip && list[idx]) {
    const key = kind + "-" + idx;
    state.today.adhkar[key] = Math.max(Number(state.today.adhkar[key]) || 0, Number(list[idx].n) || 1);
    saveState();
  }
  checkAdhkarComplete(kind, list);
  const allDone = !!state.today.adhkarDone[kind];
  adhkarSave(kind, { doneIds: done, cursorId: String(nextIdx), paused: false }).then(function () {
    renderAdhkarPlayer();
    if (allDone) showToast("خلصت " + (kind === "morning" ? "أذكار الصباح" : "أذكار المساء") + " ✓");
  });
}

function adhkarToggleAudio() {
  if (!adhkarNow) return;
  const kind = adhkarNow.kind;
  if (!adhkarAudio) {
    adhkarAudio = new Audio(ADHKAR_STREAMS[kind]);
    adhkarAudio.preload = "none";
  }
  if (adhkarAudio.paused) {
    try { if (typeof stopSurahAudio === "function") stopSurahAudio(); } catch (e) {}
    try { if (window.DKQuran && DKQuran.stop) DKQuran.stop(); } catch (e) {}
    adhkarAudio.src = ADHKAR_STREAMS[kind];
    adhkarAudio.play().catch(function () { showToast("مش قادر أشغّل البث دلوقتي"); });
  } else {
    adhkarAudio.pause();
  }
  setTimeout(renderAdhkarPlayer, 200);
}

function openAboutApp() {
  const old = document.getElementById("about-sheet");
  if (old) { closeSheet(old); return; }
  const stale = document.querySelector(".notif-scrim");
  if (stale) stale.remove();
  const scrim = document.createElement("div");
  scrim.className = "notif-scrim";
  scrim.setAttribute("data-action", "about-close");
  document.body.appendChild(scrim);
  const sheet = document.createElement("div");
  sheet.id = "about-sheet";
  sheet.className = "notif-sheet";
  sheet.innerHTML =
    '<div class="row"><b>المصادر والتراخيص</b><button class="btn" data-action="about-close" style="flex:0 0 auto">إغلاق</button></div>' +
    '<div class="about-list">' +
      '<div class="about-item"><b>تسجيل الأذان</b><span>Beautiful adhan — Adam-synagda، ويكيميديا كومنز، رخصة CC0 (ملك عام).</span></div>' +
      '<div class="about-item"><b>بث الأذكار</b><span>qurango.net — أذكار الصباح والمساء. الترخيص مش معلن على موقعهم؛ مذكور هنا بالنص.</span></div>' +
      '<div class="about-item"><b>كتالوج التلاوات</b><span>Islamic Network CDN وEveryAyah.com — تلاوات متاحة للاستخدام العام.</span></div>' +
      '<div class="about-item"><b>نص القرآن</b><span>نص مصحف المدينة (604 صفحات) وتوقيتات الكلمات من Quran Foundation.</span></div>' +
      '<div class="about-item"><b>الأذكار والأدعية</b><span>من مكتبتنا بسندها؛ كل ذكر ودعاء بيظهر بمصدره، واللي مالوش مصدر ما بيظهرش له سطر مصدر.</span></div>' +
      '<div class="about-item"><b>الأصوات</b><span>قائمة الأصوات وتراخيصها في sounds.json على نفس الموقع.</span></div>' +
      '<div class="about-item"><b>تلاوة الأدعية</b><span>«Recitation by Muhammad Jumah for OpenDua» — مجموعة OpenDua (v0.0.5) مرخّصة CC BY 4.0، والتسجيلات بتتحمّل عند الطلب من audio.opendua.org.</span></div>' +
    "</div>";
  document.body.appendChild(sheet);
  sheet.__scrim = scrim;
}

let lastPrayerKey = "";

function updateCountdowns() {
  const next = nextPrayer();
  const countdown = $("#countdown");
  if (next) {
    const seconds = Math.max(0, Math.floor((next.at.getTime() - Date.now()) / 1000));
    const hours = Math.floor(seconds / 3600);
    const minutes = Math.floor((seconds % 3600) / 60);
    const rest = seconds % 60;
    const text = arabicDigits(pad2(hours) + ":" + pad2(minutes) + ":" + pad2(rest));
    if (countdown) countdown.textContent = text;
    document.querySelectorAll("[data-pc-count]").forEach(function (el) { el.textContent = text; });
  }

  const mealBox = $("#meal-countdown");
  if (mealBox && state.times && state.times.at && state.times.at.Maghrib) {
    const now = Date.now();
    const maghrib = state.times.at.Maghrib;
    const fajrTomorrow = state.times.tomorrowFajrAt || (maghrib + 9 * 3600000);
    const target = now < maghrib ? maghrib : fajrTomorrow - CONFIG.suhoorMinutesBeforeFajr * 60000;
    const seconds = Math.max(0, Math.floor((target - now) / 1000));
    const hours = Math.floor(seconds / 3600);
    const minutes = Math.floor((seconds % 3600) / 60);
    mealBox.textContent = hours > 0 ? (hours + " ساعة و" + pad2(minutes) + " دقيقة") : (minutes + " دقيقة");
  }
}

function resumeRefresh() {
  let dayChanged = false;
  try {
    const before = state.day;
    ensureToday();
    dayChanged = before !== state.day;
  } catch (e) {}
  try {
    const place = activePlace() || cityByName(state.lastCity) || cityByName(FALLBACK_CITY);
    if (place) { state.times = buildTimes(place); saveState(); }
    else if (typeof loadPrayerTimes === "function") loadPrayerTimes();
  } catch (e) {}
  try { updateMode(); } catch (e) {}
  try { if (dayChanged && typeof lastPrayerKey !== "undefined") lastPrayerKey = ""; } catch (e) {}
  try { renderCurrentScreen(); } catch (e) {}
  try { checkReminders(); } catch (e) {}
  try { checkSnoozes(); } catch (e) {}
  return dayChanged;
}

document.addEventListener("visibilitychange", function () {
  if (document.visibilityState === "visible") resumeRefresh();
});
window.addEventListener("pageshow", function () { resumeRefresh(); });

function tick() {
  updateCountdowns();
  checkReminders();
  checkSnoozes();
  const next = nextPrayer();
  const key = next ? next.key + next.at.toDateString() : "";
  if (currentScreen === "home" && key && key !== lastPrayerKey) {
    lastPrayerKey = key;
    renderHomeScreen();
  }
}

let notificationAsked = false;

function notifPermissionText() {
  try {
    if (!window.Notification) return "الإشعارات مش مدعومة على المتصفح ده";
    if (Notification.permission === "granted") return "مسموحة — بتوصلك والتطبيق في الخلفية";
    if (Notification.permission === "denied") return "مرفوضة من إعدادات المتصفح — افتحها من هناك";
    return "لسه مش مفعّلة";
  } catch (error) { return "مش معروف"; }
}

function notifCanAsk() {
  try { return !!window.Notification && Notification.permission === "default"; } catch (error) { return false; }
}

function notifFlagTitle(key) {
  const k = String(key || "");
  if (k.indexOf("prayer-") === 0) return "أذان " + prayerName(k.replace("prayer-", ""));
  if (k.indexOf("pre-") === 0) return "قبل أذان " + prayerName(k.replace("pre-", ""));
  if (k.indexOf("iqama-") === 0) return "إقامة " + prayerName(k.replace("iqama-", ""));
  const names = { suhoor: "تنبيه السحور", iftar: "تنبيه الإفطار", morning: "أذكار الصباح",
    evening: "أذكار المساء", wird: "الورد اليومي", deed: "عمل صالح", daily: "رسالة اليوم" };
  return names[k] || "تذكير";
}

function notifFlagKind(key) {
  const k = String(key || "");
  if (k.indexOf("prayer-") === 0) return "adhan";
  if (k.indexOf("iqama-") === 0 || k.indexOf("pre-") === 0) return "adhan";
  return "adhkar";
}

function notifSnoozeAll() {
  try {
    const raw = localStorage.getItem("rp-notif-snooze");
    const obj = raw ? JSON.parse(raw) : {};
    return (obj && typeof obj === "object") ? obj : {};
  } catch (e) { return {}; }
}

function notifSnoozeSave(map) {
  try { localStorage.setItem("rp-notif-snooze", JSON.stringify(map || {})); } catch (e) {}
}

function notifSnoozeAdd(key, title, kind, minutes) {
  const map = notifSnoozeAll();
  map[key] = { title: String(title || "تذكير"), kind: String(kind || "dhikr"),
    at: Date.now() + (Number(minutes) || 10) * 60000 };
  notifSnoozeSave(map);
  return map[key];
}

function checkSnoozes() {
  if (!state.today) return;
  const map = notifSnoozeAll();
  const now = Date.now();
  let changed = false;
  Object.keys(map).forEach(function (key) {
    const entry = map[key];
    if (!entry || !entry.at || entry.at > now) return;
    if (!state.today.notified) state.today.notified = {};
    state.today.notified["snooze-" + key] = now;
    try { sendNotification(entry.title + " (مؤجل)", "ده التذكير اللي أجّلته"); } catch (e) {}
    delete map[key];
    changed = true;
  });
  if (changed) { notifSnoozeSave(map); saveState(); }
}

function refreshOpenNotifSheet() {
  if (!document.getElementById("notif-sheet")) return;
  handleAction("notif-center", null);
  handleAction("notif-center", null);
}

function hhmmToMin(v) {
  const m = /^(\d{1,2}):(\d{2})$/.exec(String(v || ""));
  return m ? Number(m[1]) * 60 + Number(m[2]) : 0;
}

function notifChannelBlock() {
  const comp = (window.DhikrCompanion && DhikrCompanion.get) ? DhikrCompanion.get() : null;
  const morningOn = !!(comp && comp.adhkar && comp.adhkar.morning.enabled);
  const eveningOn = !!(comp && comp.adhkar && comp.adhkar.evening.enabled);
  const remindersNow = remindersTruth();
  const periodicOn = remindersNow ? remindersNow.periodicOn : !!(comp && comp.periodic && comp.periodic.enabled);
  const leadMin = Number(state.preAdhanMinutes) || 0;
  let scheduleCount = 0;
  try {
    scheduleCount = (window.Dhikr && Dhikr.DailySchedule)
      ? Dhikr.DailySchedule.list().filter(function (x) { return x.on !== false; }).length : 0;
  } catch (e) {}
  return '<div class="nf-channels"><b class="nf-channels-title">القنوات</b>' +
    iosSwitchRow("السحور", "toggle-suhoor", !!state.suhoorAlert) +
    iosSwitchRow("الإفطار", "toggle-iftar", !!state.iftarAlert) +
    iosActionRow("قبل الأذان — " + (leadMin ? "قبلها " + leadMin + " دقيقة" : "مقفول"), "go-times-settings") +
    iosSwitchRow("أذكار الصباح", "companion-adhkar", morningOn, "morning") +
    iosSwitchRow("أذكار المساء", "companion-adhkar", eveningOn, "evening") +
    iosSwitchRow("الذكر الدوري", "companion-periodic", periodicOn) +
    iosActionRow("تذكيراتي — " + (scheduleCount ? scheduleCount + " شغّال" : "مفيش تذكير شغّال"), "go-dhikr-schedule") +
  "</div>";
}

function notifSystemStateBlock() {
  return '<div class="nf-system">' +
    '<div class="nf-system-txt"><b>إشعارات النظام</b><span>' + escapeHtml(notifPermissionText()) + "</span></div>" +
    (notifCanAsk() ? '<button class="btn gold" data-action="ask-notifications" style="flex:0 0 auto">تفعيل</button>' : "") +
  "</div>";
}

function askNotificationPermission() {
  try {
    if (!window.Notification) { showToast("الإشعارات مش مدعومة على المتصفح ده"); return; }
    if (Notification.permission === "granted") { showToast("الإشعارات مسموحة بالفعل"); return; }
    if (Notification.permission === "denied") { showToast("الإشعارات مرفوضة — تفتحها من إعدادات المتصفح"); return; }
    Notification.requestPermission().then(function (result) {
      showToast(result === "granted" ? "الإشعارات اتفعّلت" : "الإشعارات لسه مقفولة");
      if (currentScreen === "account") renderAccountScreen();
      if (document.getElementById("notif-sheet")) { handleAction("notif-center", null); handleAction("notif-center", null); }
    });
  } catch (error) { showToast("المتصفح مش راضي يطلب الإذن"); }
}

function handleAction(action, element) {
  switch (action) {
    case "notif-permission": {
      if (typeof Notification === "undefined") { showToast("المتصفح ده مش بيدعم الإشعارات"); break; }
      if (Notification.permission === "granted") { showToast("الإشعارات مسموحة"); break; }
      if (Notification.permission === "denied") { showToast("الإشعارات مرفوضة من المتصفح — افتحها من إعدادات الموقع"); break; }
      Notification.requestPermission().then(function () {
        try { renderAccountScreen(); } catch (e) {}
        showToast(Notification.permission === "granted" ? "الإشعارات اتفتحت" : "الإشعارات لسه مقفولة");
      });
      break;
    }

    case "open-wird-alarm": {
      showScreen("quran");
      setTimeout(function () {
        ensureWirdSlotOnQuran();
        const slot = document.getElementById("wird-reminder-slot");
        if (slot) slot.scrollIntoView({ block: "center", behavior: "smooth" });
      }, 420);
      break;
    }

    case "app-index": {
      const oldIdx = document.getElementById("app-index-sheet");
      if (oldIdx) { closeSheet(oldIdx); break; }
      const byPlace = {};
      settingsIndex().forEach(function (row) {
        const place = (row.places && row.places[0]) || "غير محدد";
        (byPlace[place] = byPlace[place] || []).push(row);
      });
      const groups = Object.keys(byPlace).map(function (place) { return [place, byPlace[place]]; });
      const sheet = document.createElement("div");
      sheet.id = "app-index-sheet";
      sheet.className = "choice-sheet";
      sheet.innerHTML = '<div class="row"><b>فهرس التطبيق</b>' +
          '<button class="btn" data-action="app-index-close" style="flex:0 0 auto">إغلاق</button></div>' +
        groups.map(function (g) {
          return '<div class="ios-group-title">' + escapeHtml(g[0]) + "</div>" +
            '<div class="choice-list">' + g[1].map(function (it) {
              const val = settingsValue(it);
              return '<div class="choice-row"><button class="choice-main" data-action="app-index-go" data-label="' + escapeHtml(it.label) + '"><span>' + escapeHtml(it.label) + "</span>" +
                (val ? '<small class="muted tiny">' + escapeHtml(val) + "</small>" : "") + "</button></div>";
            }).join("") + "</div>";
        }).join("");
      const scrim = document.createElement("div");
      scrim.className = "notif-scrim";
      scrim.setAttribute("data-action", "app-index-close");
      document.body.appendChild(scrim);
      sheet.__scrim = scrim;
      document.body.appendChild(sheet);
      break;
    }

    case "app-index-close": {
      const idx = document.getElementById("app-index-sheet");
      if (idx) closeSheet(idx);
      break;
    }

    case "app-index-go": {
      const idx = document.getElementById("app-index-sheet");
      if (idx) closeSheet(idx);
      const target = element.getAttribute("data-screen");
      const label = (element.getAttribute("data-label") || "").trim();
      if (label) {
        showScreen("account");
        setTimeout(function () {
          const rows = document.querySelectorAll("#screen-account .ios-row, #screen-account .ios-row-label");
          for (let i = 0; i < rows.length; i++) {
            if (rows[i].textContent.trim().indexOf(label) === 0) { rows[i].scrollIntoView({ block: "center" }); break; }
          }
        }, 80);
        break;
      }
      if (target) showScreen(target);
      break;
    }

    case "assist-go": {
      showScreen("account");
      const want = (element.getAttribute("data-label") || "").trim();
      setTimeout(function () {
        const rows = document.querySelectorAll("#screen-account .ios-row, #screen-account .ios-row-label");
        for (let i = 0; i < rows.length; i++) {
          if (rows[i].textContent.trim().indexOf(want) === 0) { rows[i].scrollIntoView({ block: "center" }); break; }
        }
      }, 80);
      break;
    }

    case "go-screen":
      quranView = { mode: "list" };
      showScreen(element.dataset.screen);
      break;

    case "city-select": {
      state.cityProgress.selected = Number(element.dataset.level) || 0;
      saveState();
      renderCityScreen();
      openCityStageSheet(Number(state.cityProgress.selected) || 0);
      break;
    }

    case "city-stage-close": {
      const sheet = document.getElementById("city-stage-sheet");
      if (sheet) closeSheet(sheet);
      else { const sc = document.querySelector(".notif-scrim"); if (sc) sc.remove(); }
      break;
    }

    case "city-reset": {
      if (!window.confirm("هيتمسح تقدّم المدينة بس (المراحل والعدادات). النقط والأعمال والتحديات مش هتتأثر. تكمل؟")) break;
      state.cityProgress = emptyCity();
      state.cityProgress.noteSeen = true;
      saveState();
      renderCityScreen();
      showToast("اتمسح تقدّم المدينة — النقط زي ما هي");
      break;
    }

    case "city-note-ok":
      state.cityProgress.noteSeen = true;
      saveState();
      renderCityScreen();
      break;

    case "wrd-add": {
      if (state.khatmaDone) { showToast("الختمة خلصت — ابدأ ختمة جديدة الأول"); break; }
      const wr = addWrdPage();
      if (wr && wr.closed) showToast("مبروك! تممت الختمة — ربنا يتقبل");
      if (currentScreen === "quran") { try { RP.render("quran"); } catch (e) {} }
      break;
    }

    case "khatma-new":
      startNewKhatma();
      break;

    case "wrd-remove":
      removeWrdPage();
      break;

    case "toggle-prayer": {
      const key = element.dataset.key;
      /* ضغطتين سريعتين ما يلغوش التسجيل بصمت: بنمنع التكرار في أقل من ثانية */
      const nowTap = Date.now();
      if (state.__lastPrayerTap && state.__lastPrayerTap.key === key && nowTap - state.__lastPrayerTap.at < 900) {
        showToast("استنى لحظة — التسجيل اتسجل خلاص");
        break;
      }
      state.__lastPrayerTap = { key: key, at: nowTap };
      if (state.today.prayers[key]) {
        state.today.prayers[key] = false;
        if (key === "Fajr") setFajrRecorded(false);
        saveState();
        renderCurrentScreen();
        showToast("شيلنا تسجيل " + prayerName(key) + " — اضغط تاني لو ده مش مقصود");
        break;
      }
      {
        if (!prayerTimePassed(key)) {
          showToast("لسه مجاش وقت " + prayerName(key) + " — مش بينفع يتسجل قبل وقته");
          break;
        }
        state.today.prayers[key] = true;
        if (key === "Fajr") setFajrRecorded(true);
        saveState();
        renderCurrentScreen();
      }
      break;
    }

    case "reload-quran": {
      showToast("بحمّل شاشة القرآن…");
      const tag = document.createElement("script");
      /* رقم البناء الثابت بدل Date.now — الكاش ما يتكسرش مع كل تحميل */
      tag.src = "quran-mushaf.js?v=" + (window.DK_DHIKR_BUILD || "1");
      tag.onload = function () {
        if (window.DKQuran && window.DKQuran.render) {
          SCREEN_RENDERERS.quran = window.DKQuran.render;
          renderCurrentScreen();
        } else {
          showToast("لسه فيه مشكلة في ملفات المصحف");
        }
      };
      tag.onerror = function () { showToast("لسه مش قادر يحمّل — اتأكد من الاتصال"); };
      document.body.appendChild(tag);
      break;
    }

    case "open-app-permissions": {
      const bridge = window.RamadanApp || null;
      let opened = false;
      try {
        if (bridge && typeof bridge.openAppSettings === "function") { bridge.openAppSettings(); opened = true; }
        else if (bridge && typeof bridge.openPermissions === "function") { bridge.openPermissions(); opened = true; }
      } catch (error) {}
      showToast(opened ? "فتحنا إعدادات التطبيق" : "من إعدادات النظام: الإشعارات والمنبه الدقيق والبطارية");
      break;
    }

    case "go-prayer-settings": {
      showScreen("prayer-settings");
      break;
    }

    case "record-fajr": {
      if (fajrStats().recordedToday) {
        showToast(TXT.challenges.fajrAlready);
        break;
      }
      state.today.prayers = state.today.prayers || {};
      state.today.prayers.Fajr = true;
      setFajrRecorded(true);   /* نفس الكاتب بتاع الشيب */
      saveState();
      renderCurrentScreen();
      break;
    }

    case "stop-quran-audio": {
      try { if (window.DKQuran && DKQuran.stop) DKQuran.stop(); } catch (e) {}
      try { stopSurahAudio(); } catch (e) {}
      hideQuranNowPlaying();
      showToast("وقفت التلاوة");
      break;
    }

    case "offline-start": {
      if (!window.DKOffline) break;
      DKOffline.start({ allowData: !DKOffline.wifiOnly() }).then(function (r) {
        if (r && r.error === "not_wifi") showToast("التحميل على الواي فاي بس — شيل العلامة لو عايز تستخدم بياناتك");
        refreshOfflineCard();
      });
      showToast("بدأ التحميل — بيكمّل لوحده لو النت قطع");
      setTimeout(refreshOfflineCard, 800);
      break;
    }
    case "offline-stop": {
      if (window.DKOffline) DKOffline.stop();
      showToast("وقفنا التحميل — بيكمّل من حيث وقف");
      setTimeout(refreshOfflineCard, 500);
      break;
    }
    case "offline-wifi": {
      if (window.DKOffline) DKOffline.setWifiOnly(!DKOffline.wifiOnly());
      refreshOfflineCard();
      break;
    }

    case "mode-open": {
      openChoiceSheet("mode-select");
      break;
    }

    case "worship-tab":
      worshipTab = element.dataset.tab;
      renderWorshipScreen();
      if (currentScreen !== "worship") showScreen("worship");
      break;

    case "count-dhikr": {
      const listKey = element.dataset.list;
      const index = element.dataset.index;
      const id = listKey + "-" + index;
      const items = DATA[listKey];
      const item = items[Number(index)];
      const current = state.today.adhkar[id] || 0;
      if (current >= item.n) break;
      state.today.adhkar[id] = current + 1;
      saveState();
      if (state.today.adhkar[id] >= item.n && typeof window.adhkarProgress === "function" && typeof window.adhkarSave === "function") {
        const prog = window.adhkarProgress(listKey) || {};
        const doneIds = (prog.doneIds || []).slice();
        if (doneIds.indexOf(Number(index)) < 0) doneIds.push(Number(index));
        window.adhkarSave(listKey, { doneIds: doneIds, cursorId: String(index), paused: true });
      }
      checkAdhkarComplete(listKey, items);
      try { if (window.DhikrVoice) window.DhikrVoice.speakOnTap(item ? item.t : ""); } catch (error) {}
      const nowCount = state.today.adhkar[id];
      const cardEl = element.closest ? element.closest(".dhikr") : null;
      if (cardEl) {
        const countEl = cardEl.querySelector(".dhikr-count");
        if (countEl) countEl.textContent = arabicDigits(nowCount) + " من " + arabicDigits(item.n);
        cardEl.classList.toggle("done", nowCount >= item.n);
      }
      if (nowCount >= item.n) renderKeepScroll(renderWorshipScreen);
      break;
    }

    case "tasbih-count": {
      state.tasbihTotal += 1;
      state.today.tasbihToday += 1;
      if (state.today.tasbihToday % state.tasbihTarget === 0) {
        addPoints(CONFIG.points.tasbihRound, "سبحة " + state.tasbihTarget);
      }
      saveState();
      updateTasbihLive();
      break;
    }

    case "tasbih-goal-open": {
      const oldGoal = document.getElementById("tasbih-goal-sheet");
      if (oldGoal) { closeSheet(oldGoal); break; }
      const sheet = document.createElement("div");
      sheet.id = "tasbih-goal-sheet";
      sheet.className = "choice-sheet";
      sheet.innerHTML = '<div class="row"><b>هدف السبحة</b>' +
          '<button class="btn" data-action="tasbih-goal-close" style="flex:0 0 auto">إغلاق</button></div>' +
        '<div class="choice-list">' + [33, 99, 100].map(function (v) {
          const isNow = state.tasbihTarget === v;
          return '<div class="choice-row"><button class="choice-main' + (isNow ? " current no-mark" : "") + '" data-action="tasbih-target" data-value="' + v + '">' +
            "<span>" + arabicDigits(v) + "</span>" +
            (isNow ? '<small class="muted tiny">الحالي</small>' : "") + "</button></div>";
        }).join("") + "</div>";
      const scrim = document.createElement("div");
      scrim.className = "notif-scrim";
      scrim.setAttribute("data-action", "tasbih-goal-close");
      document.body.appendChild(scrim);
      sheet.__scrim = scrim;
      document.body.appendChild(sheet);
      break;
    }

    case "tasbih-goal-close": {
      const sh = document.getElementById("tasbih-goal-sheet");
      if (sh) closeSheet(sh);
      break;
    }

    case "tasbih-target":
      state.tasbihTarget = Number(element.dataset.value);
      saveState();
      renderWorshipScreen();
      { const sh = document.getElementById("tasbih-goal-sheet"); if (sh) closeSheet(sh); }
      break;

    case "tasbih-word":
      state.tasbihWord = Number(element.dataset.value);
      saveState();
      renderWorshipScreen();
      break;

    case "tasbih-reset":
      state.today.tasbihToday = 0;
      saveState();
      renderWorshipScreen();
      break;

    case "save-dua": {
      const index = Number(element.dataset.index);
      const position = state.favourites.indexOf(index);
      if (position >= 0) state.favourites.splice(position, 1);
      else state.favourites.push(index);
      if (!state.today.duaCount) {
        state.today.duaCount = 1;
        addPoints(CONFIG.points.dua, "دعاء");
      }
      saveState();
      const isSaved = state.favourites.indexOf(index) >= 0;
      if (element) {
        element.textContent = isSaved ? "★" : "☆";
        element.classList.toggle("done", isSaved);
      }
      break;
    }

    case "adhkar-open":
      openAdhkarPlayer(element.dataset.key === "evening" ? "evening" : "morning");
      break;

    case "adhkar-close":
      closeAdhkarPlayer();
      try { if (window.Dhikr && Dhikr.ui && Dhikr.ui.render) Dhikr.ui.render(); } catch (e) {}
      break;

    case "adhkar-next":
      adhkarStep(1, false);
      break;

    case "adhkar-skip":
      adhkarStep(1, true);
      break;

    case "adhkar-voice-stop": {
      if (window.DhikrVoice) window.DhikrVoice.stop();
      renderAdhkarPlayer();
      break;
    }

    case "adhkar-voice-play": {
      if (!window.DhikrVoice) break;
      const kind = adhkarNow ? adhkarNow.kind : "morning";
      const prog = adhkarProgress(kind);
      window.DhikrVoice.playKind(kind, Math.max(0, adhkarIndex(kind, prog.cursorId)));
      renderAdhkarPlayer();
      break;
    }

    case "adhkar-voice-item": {
      if (!window.DhikrVoice) break;
      const kind = adhkarNow ? adhkarNow.kind : "morning";
      const list = adhkarList(kind);
      const prog = adhkarProgress(kind);
      const idx = Math.min(list.length - 1, Math.max(0, adhkarIndex(kind, prog.cursorId)) + 1);
      const item = list[idx];
      window.DhikrVoice.stop();
      window.DhikrVoice.speak(item ? item.t : "");
      showToast("بسمع الذكر");
      break;
    }

    case "adhkar-voice-toggle": {
      if (!window.DhikrVoice) break;
      const next = !window.DhikrVoice.enabled();
      window.DhikrVoice.setEnabled(next);
      if (!next) window.DhikrVoice.stop();
      if (next && !window.DhikrVoice.available()) showToast("النطق جوه التطبيق بس");
      else showToast(next ? "النطق شغال" : "النطق مقفول");
      if (document.getElementById("adhkar-player")) renderAdhkarPlayer();
      renderCurrentScreen();
      break;
    }

    case "adhkar-toggle":
      adhkarToggleAudio();
      break;

    case "adhkar-restart":
      if (adhkarNow) adhkarSave(adhkarNow.kind, { cursorId: "0", doneIds: [], paused: false }).then(renderAdhkarPlayer);
      break;

    case "go-dhikr":
      showScreen("dhikr");
      break;

    case "go-quran":
      showScreen("quran");
      break;

    case "about-app":
      openAboutApp();
      break;

    case "about-close":
      closeSheet(document.getElementById("about-sheet"));
      break;

    case "companion-adhkar": {
      const kind = element.dataset.key === "evening" ? "evening" : "morning";
      const on = element.getAttribute("aria-checked") !== "true";
      if (window.DhikrCompanion) {
        DhikrCompanion.update(function (st) { st.adhkar[kind].enabled = on; }).then(function () {
          renderAccountScreen();
          showToast(on ? ("أذكار " + (kind === "morning" ? "الصباح" : "المساء") + " اتشغلت") : "الأذكار دي اتقفلت");
        });
      }
      break;
    }

    case "companion-periodic": {
      const on = element.getAttribute("aria-checked") !== "true";
      if (window.DhikrCompanion) {
        DhikrCompanion.update(function (st) { st.periodic.enabled = on; }).then(function () {
          renderAccountScreen();
          showToast(on ? "التنبيهات الدورية اتشغلت" : "التنبيهات الدورية اتقفلت");
        });
      }
      break;
    }

    case "toggle-pre-adhan":
      state.preAdhan = !state.preAdhan;
      saveState();
      renderAccountScreen();
      refreshOpenNotifSheet();
      showToast(state.preAdhan ? "هنفكرك قبل الأذان" : "تذكير ما قبل الأذان اتقفل");
      break;

    case "preview-pradhan": {
      const v = element.dataset.voice || "a";
      const ok = playPreview(pradhanUrl(v));
      showToast(ok ? ("معاينة صوت " + String(v).toUpperCase()) : "مش قادر أشغّل المعاينة");
      break;
    }

    case "go-dhikr-schedule": {
      showScreen("dhikr");
      const openSchedule = function (tries) {
        let ok = false;
        try {
          if (window.Dhikr && Dhikr.ui) { Dhikr.ui.view = "schedule"; Dhikr.ui.render(); ok = true; }
        } catch (e) { ok = false; }
        if (!ok && (tries || 0) < 6) setTimeout(function () { openSchedule((tries || 0) + 1); }, 200);
      };
      openSchedule(0);
      break;
    }

    case "go-fajr": {
      showScreen("challenges");
      const jump = function (tries) {
        const block = document.getElementById("fajr-block");
        if (block) { block.scrollIntoView({ block: "start", behavior: "smooth" }); return; }
        if ((tries || 0) < 6) setTimeout(function () { jump((tries || 0) + 1); }, 180);
      };
      jump(0);
      break;
    }

    case "go-times-settings":
      showScreen("worship");
      setTimeout(function () {
        const card = document.getElementById("times-settings-card");
        if (card) card.scrollIntoView({ behavior: "smooth", block: "start" });
      }, 60);
      showToast("المواقيت والأذان في العبادات");
      break;

    case "toggle-deed": {
      const index = Number(element.dataset.index);
      if (state.today.deedsDone[index]) {
        state.today.deedsDone[index] = false;
        if (state.today.deedsPointsGiven && completedDeeds() < state.today.deeds.length) {
          state.today.deedsPointsGiven = false;
          state.points = Math.max(0, Number(state.points) - CONFIG.points.dailyDeed);
        }
        saveState();
        showToast("شيلنا علامة العمل");
        renderChallengesScreen();
        break;
      }
      state.today.deedsDone[index] = true;
      try { if (window.DKSync && DKSync.deedCompleted) DKSync.deedCompleted(state.today.deeds[index]); } catch (e) {}
      bumpCity("deeds");
      bumpFamily("deeds", 1);
      if (completedDeeds() >= state.today.deeds.length && !state.today.deedsPointsGiven) {
        state.today.deedsPointsGiven = true;
        bumpCity("challenges");
        addPoints(CONFIG.points.dailyDeed, "أعمال اليوم");
        showToast(fillTemplate(TXT.challenges.deedDone, { p: CONFIG.points.dailyDeed }));
      }
      saveState();
      renderChallengesScreen();
      break;
    }

    case "toggle-deed-id": {
      const id = element.dataset.id;
      if (!id) break;
      const m = (window.DKSync && DKSync.deedsModel) ? DKSync.deedsModel() : null;
      const row = m ? m.rows.filter(function (r) { return r.deed_id === id; })[0] : null;
      if (!row || !row.assigned) { showToast("العمل ده مش مسند النهاردة"); break; }
      if (!state.today.deedsDoneById) state.today.deedsDoneById = {};
      const wasDone = !!state.today.deedsDoneById[id];
      if (wasDone) {
        delete state.today.deedsDoneById[id];
        saveState();
        showToast("شيلنا علامة العمل");
        renderChallengesScreen();
        break;
      }
      state.today.deedsDoneById[id] = true;
      const res = window.DKSync && DKSync.deedCompleted ? DKSync.deedCompletedById(id) : null;
      bumpCity("deeds");
      bumpFamily("deeds", 1);
      const m2 = DKSync.deedsModel();
      if (m2 && m2.done >= m2.assigned && !state.today.deedsPointsGiven) {
        state.today.deedsPointsGiven = true;
        bumpCity("challenges");
        addPoints(CONFIG.points.dailyDeed, "أعمال اليوم");
        showToast(fillTemplate(TXT.challenges.deedDone, { p: CONFIG.points.dailyDeed }));
      }
      saveState();
      renderChallengesScreen();
      if (res && res.sent === false && res.reason === "not_assigned") showToast("العمل ده مش مسند النهاردة");
      break;
    }

    case "swap-deed": {
      const pos = Number(element.dataset.pos);
      const deedIndex = state.today.deeds[pos];
      if (state.today.deedsDone[deedIndex]) {
        showToast("العمل ده متعلّم — شيل العلامة الأول لو عايز تبدله");
        break;
      }
      replaceDeed(pos);
      break;
    }

    case "open-surah":
      openSurah(Number(element.dataset.number), Number(element.dataset.ayah || 0));
      break;

    case "bookmark-ayah":
      saveBookmark(Number(element.dataset.surah), quranView.surah ? quranView.surah.name : "", Number(element.dataset.ayah));
      break;

    case "quran-back":
      quranView = { mode: "list" };
      renderQuranScreen();
      break;

    case "play-reciter":
      playReciter(element.dataset.reciter || "yasser", Number(element.dataset.number || 1));
      break;

    case "open-ayah":
      openAyahInMushaf(element.dataset.s, element.dataset.a);
      break;

    case "apply-update":
      markUpdateSeen();
      try {
        if (navigator.serviceWorker && navigator.serviceWorker.controller) {
          navigator.serviceWorker.controller.postMessage({ type: "rp-skip-waiting" });
        }
      } catch (error) {}
      try { location.reload(); } catch (error) {}
      break;

    case "dismiss-update": {
      markUpdateSeen();
      const bar = document.getElementById("rp-update-bar");
      if (bar) bar.remove();
      document.body.classList.remove("has-update-bar");
      document.body.classList.remove("has-update-bar");
      break;
    }

    case "install-app":
      if (!askInstall()) {
        showToast("التثبيت بيظهر من قائمة المتصفح: «إضافة إلى الشاشة الرئيسية»");
      }
      break;

    case "install-later":
      try { localStorage.setItem("rp-install-dismissed", "1"); } catch (error) {}
      hideInstallBar();
      break;

    case "search-quran": {
      const input = $("#search-input");
      if (input) searchQuran(input.value);
      break;
    }

    case "name-ask-save": {
      const input = document.getElementById("name-ask-input");
      const name = input ? String(input.value || "").trim().slice(0, 24) : "";
      if (!name) { showToast("اكتب اسمك الأول"); break; }
      state.userName = name;
      saveState();
      closeNameAsk();
      renderHomeScreen();
      showToast("أهلاً " + name);
      break;
    }

    case "name-ask-later":
      closeNameAsk();
      break;

    case "city-ask-save": {
      const sel = document.getElementById("city-ask-select");
      const city = sel ? sel.value : "";
      closeCityAsk();
      if (city && city !== "auto") {
        state.city = city;
        state.citySource = "manual";
        state.lastCity = city;
        state.times = null;
        saveState();
        loadPrayerTimes();
        renderHomeScreen();
        showToast("المواقيت اتحسبت على " + city);
      }
      break;
    }

    case "city-ask-gps":
      closeCityAsk();
      if (typeof requestLocationNow === "function") requestLocationNow();
      break;

    case "city-ask-later":
      closeCityAsk();
      break;

    case "toggle-theme-layer":
      state.themeLayer = state.themeLayer === "classic" ? "midnight" : "classic";
      applyTheme();
      saveState();
      showToast(state.themeLayer === "classic" ? "رجعت للشكل القديم" : "طبقة الزجاج شغالة");
      renderAccountScreen();
      refreshOpenNotifSheet();
      break;

    case "toggle-word-highlight":
      state.wordHighlight = element.dataset.on ? element.dataset.on === "1" : state.wordHighlight === false;
      saveState();
      showToast(state.wordHighlight ? "التظليل كلمة بكلمة شغال" : "التظليل كلمة بكلمة مقفول — الآية بس");
      renderCurrentScreen();
      break;

    case "assist-mode":
      assistSetMode(element.dataset.mode);
      showToast(element.dataset.mode === "deep" ? "وضع تفكير عميق: بيدور وبيستشهد" : "وضع عادي: رد سريع");
      break;

    case "dua-mic": {
      const bridgeApp = window.RamadanApp;
      if (bridgeApp && typeof bridgeApp.voiceAvailable === "function") {
        let available = false;
        try { available = !!bridgeApp.voiceAvailable(); } catch (e) { available = false; }
        if (available && typeof bridgeApp.listenVoice === "function") {
          const once = function (event) {
            window.removeEventListener("ramadan-voice", once);
            const detail = (event && event.detail) || {};
            if (detail.text) { duaQuery = String(detail.text); renderWorshipScreen(); }
            else if (detail.error) { showToast(String(detail.error)); }
          };
          window.addEventListener("ramadan-voice", once);
          try { bridgeApp.listenVoice(); showToast("اتكلم…"); } catch (e) { showToast("المايك مش شغال"); }
          break;
        }
      }
      const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
      if (!SR) { showToast("المتصفح ده مش بيدعم البحث بالصوت"); break; }
      const rec = new SR();
      rec.lang = "ar-EG";
      rec.interimResults = false;
      rec.maxAlternatives = 1;
      rec.onresult = function (event) {
        const said = event.results && event.results[0] && event.results[0][0] ? event.results[0][0].transcript : "";
        if (said) { duaQuery = said; renderWorshipScreen(); showToast("بحثت عن: " + said); }
      };
      rec.onerror = function () { showToast("ما سمعتش — جرّب تاني"); };
      try { rec.start(); showToast("اتكلم…"); } catch (e) { showToast("المايك مش شغال"); }
      break;
    }

    case "toggle-adhan-prayer": {
      const key = element.dataset.key;
      if (key) {
        state.adhanPrayers = state.adhanPrayers || {};
        state.adhanPrayers[key] = !state.adhanPrayers[key];
        saveState();
        showToast((state.adhanPrayers[key] ? "أذان " : "سكوت ") + prayerName(key));
        renderAccountScreen();
      }
      break;
    }

    case "toggle-theme": {
      const index = THEMES.indexOf(state.theme);
      state.theme = THEMES[(index + 1) % THEMES.length];
      applyTheme();
      saveState();
      renderCurrentScreen();
      break;
    }

    case "theme-picker": {
      const notifOpen = document.getElementById("notif-sheet");
      if (notifOpen) notifOpen.remove();
      const old = document.getElementById("theme-sheet");
      if (old) { old.remove(); break; }
      const sheet = document.createElement("div");
      sheet.id = "theme-sheet";
      sheet.className = "theme-sheet";
      sheet.innerHTML = '<div class="muted small" style="margin-bottom:8px">الثيم</div>' + themeChoiceGroup();
      document.body.appendChild(sheet);
      break;
    }

    case "set-theme": {
      state.theme = element.dataset.theme;
      applyTheme();
      saveState();
      closeSheet(document.getElementById("theme-sheet"));
      renderCurrentScreen();
      break;
    }

    case "toggle-adhan":
      state.adhanSound = !state.adhanSound;
      saveState();
      renderAccountScreen();
      refreshOpenNotifSheet();
      break;

    case "test-adhan":
      if (!adhanSoundGate()) {
        showToast(nativeHandlesAdhan() ? "الأذان بيتشغّل من التطبيق نفسه" : "صوت الأذان مقفول");
        break;
      }
      playAdhanTone(prayer);
      showToast("صوت الأذان");
      break;

    case "toggle-suhoor":
      state.suhoorAlert = !state.suhoorAlert;
      saveState();
      if (state.suhoorAlert) askNotificationPermission();
      renderAccountScreen();
      refreshOpenNotifSheet();
      break;

    case "toggle-imsak":
      state.imsakAlert = !(state.imsakAlert !== false);
      saveState();
      if (state.imsakAlert) askNotificationPermission();
      syncAlertFlags();
      renderAccountScreen();
      break;

    case "toggle-fajr-men":
      state.fajrMenAlert = !(state.fajrMenAlert !== false);
      saveState();
      if (state.fajrMenAlert) askNotificationPermission();
      syncAlertFlags();
      renderAccountScreen();
      break;

    case "toggle-deed":
      state.deedAlert = !(state.deedAlert !== false);
      saveState();
      if (state.deedAlert) askNotificationPermission();
      syncAlertFlags();
      renderAccountScreen();
      break;

    case "ask-notifications":
      askNotificationPermission();
      break;

    case "choice-open":
      openChoiceSheet(element.dataset.choice);
      break;

    case "choice-pick": {
      const picked = element.dataset.v;
      const active = openChoice;
      closeSheet(document.getElementById("choice-sheet"));
      openChoice = null;
      if (active && active.def.pick) active.def.pick(picked);
      break;
    }

    case "choice-preview": {
      const active = openChoice;
      if (active && active.def.preview) active.def.preview(element.dataset.v);
      break;
    }

    case "choice-close":
      closeSheet(document.getElementById("choice-sheet"));
      openChoice = null;
      break;

    case "toggle-iftar":
      state.iftarAlert = !state.iftarAlert;
      saveState();
      if (state.iftarAlert) askNotificationPermission();
      renderAccountScreen();
      refreshOpenNotifSheet();
      break;

    case "refresh-times":
      showToast("بنحدّث المواقيت...");
      Promise.resolve(loadPrayerTimes()).then(function () {
        showToast("تم تحديث المواقيت · " + placeName());
      }).catch(function () { showToast("تعذّر تحديث المواقيت — جرّب تاني"); });
      break;

    case "notif-center": {
      const themeOpen = document.getElementById("theme-sheet");
      if (themeOpen) themeOpen.remove();
      const old = document.getElementById("notif-sheet");
      if (old) { closeSheet(old); break; }
      const app = window.RamadanApp;
      const inApp = !!(app && app.isApp);
      const nowMs = Date.now();
      const items = [];
      const seen = {};
      const push = function (it) {
        const key = it.key || (String(it.title) + "|" + Math.round((it.ts || 0) / 60000));
        if (seen[key]) return;
        seen[key] = 1;
        it.key = key;
        items.push(it);
      };

      if (inApp && typeof app.nextReminders === "function") {
        let list = [];
        try { list = app.nextReminders() || []; } catch (e) { list = []; }
        list.forEach(function (r) {
          const at = r.at || r.time || r.when || "";
          const ts = Date.parse(at);
          const title = r.title || r.label || r.name || "تذكير";
          push({ key: "app:" + (r.id || title) + "@" + at, title: title, kind: r.kind || "dhikr",
            ts: isNaN(ts) ? 0 : ts, timeText: isNaN(ts) ? String(at) : "",
            status: isNaN(ts) ? "pending" : (ts <= nowMs ? "fired" : "pending") });
        });
      }
      try {
        const prefs = (window.Dhikr && Dhikr.UserPreferences && Dhikr.UserPreferences.get) ? Dhikr.UserPreferences.get() : null;
        (prefs && Array.isArray(prefs.log) ? prefs.log : []).forEach(function (x) {
          const ts = x.at ? new Date(x.at).getTime() : 0;
          if (!ts) return;
          const title = x.name || x.label || "تذكير";
          push({ key: "log:" + ts + ":" + title, title: title, kind: x.kind || "dhikr",
            ts: ts, timeText: "", status: "fired" });
        });
      } catch (e) {}
      if (state.today && state.today.notified) {
        Object.keys(state.today.notified).forEach(function (k) {
          const raw = state.today.notified[k];
          const ts = (typeof raw === "number" && isFinite(raw) && raw > 1000000000000) ? raw : 0;
          push({ key: "flag:" + k, title: notifFlagTitle(k), kind: notifFlagKind(k),
            ts: ts, timeText: "", status: "fired" });
        });
      }
      try {
        const list = (window.Dhikr && Dhikr.DailySchedule) ? Dhikr.DailySchedule.list() : [];
        const day = new Date().getDay();
        list.filter(function (x) { return x.on && (!x.days || x.days.indexOf(day) !== -1); }).forEach(function (x) {
          const m = /^(\d{1,2}):(\d{2})/.exec(x.at || "");
          if (!m) return;
          const d = new Date(); d.setHours(Number(m[1]), Number(m[2]), 0, 0);
          if (d.getTime() <= nowMs) return;
          const title = x.title || "تذكير";
          push({ key: "sched:" + (x.id || (x.at + title)), title: title, kind: x.kind || "dhikr",
            ts: d.getTime(), timeText: x.at, status: "pending" });
        });
      } catch (e) {}

      try {
        const prefs = (window.Dhikr && Dhikr.UserPreferences && Dhikr.UserPreferences.get) ? Dhikr.UserPreferences.get() : null;
        const per = prefs && prefs.periodic ? prefs.periodic : null;
        const periodicOn = !!(prefs && prefs.periodicOn !== false);
        if (per && periodicOn) {
          const day = new Date().getDay();
          const activeDay = !per.days || !per.days.length || per.days.indexOf(day) !== -1;
          const every = Math.max(5, Number(per.every) || 30);
          const fromM = hhmmToMin(per.from || "08:00");
          const toM = hhmmToMin(per.to || "22:00");
          const nowMin = new Date().getHours() * 60 + new Date().getMinutes();
          if (activeDay && nowMin >= fromM && nowMin <= toM) {
            const elapsed = nowMin - fromM;
            const nextMin = fromM + Math.ceil((elapsed + 1) / every) * every;
            if (nextMin <= toM) {
              const d = new Date(); d.setHours(Math.floor(nextMin / 60), nextMin % 60, 0, 0);
              push({ key: "periodic", title: "الذكر الدوري", kind: "dhikr", ts: d.getTime(),
                timeText: pad2(Math.floor(nextMin / 60)) + ":" + pad2(nextMin % 60), status: "pending" });
            }
          }
        }
      } catch (e) {}

      const snoozes = notifSnoozeAll();
      items.forEach(function (it) {
        const sn = snoozes[it.key];
        if (sn && sn.at && sn.at > 0) {
          it.ts = sn.at;
          it.timeText = "";
          it.status = "pending";
          it.snoozed = true;
        }
      });

      items.sort(function (a, b) { return (a.ts || 0) - (b.ts || 0); });

      const dayOf = function (ts) {
        const d = ts ? new Date(ts) : new Date();
        return d.getFullYear() + "-" + pad2(d.getMonth() + 1) + "-" + pad2(d.getDate());
      };
      const dayLabelOf = function (ts) {
        const today = new Date(); today.setHours(0, 0, 0, 0);
        const base = ts ? new Date(ts) : new Date();
        const d0 = new Date(base.getFullYear(), base.getMonth(), base.getDate()).getTime();
        if (d0 === today.getTime()) return "النهاردة";
        if (d0 === today.getTime() - 86400000) return "أمبارح";
        try {
          return new Intl.DateTimeFormat("ar-EG", { day: "numeric", month: "long" }).format(new Date(d0));
        } catch (e) { return dayOf(ts); }
      };

      const ICONS = {
        adhkar: '<circle cx="12" cy="12" r="8"/><path d="M12 8v4l3 2"/>',
        adhan: '<path d="M4 20h16"/><path d="M6 20v-6a6 6 0 0 1 12 0v6"/><path d="M12 4v3"/>',
        quran: '<path d="M4 6a2 2 0 0 1 2-2h5v16H6a2 2 0 0 1-2-2z"/><path d="M20 6a2 2 0 0 0-2-2h-5v16h5a2 2 0 0 0 2-2z"/>',
        dhikr: '<circle cx="12" cy="5" r="2"/><circle cx="18" cy="12" r="2"/><circle cx="12" cy="19" r="2"/><circle cx="6" cy="12" r="2"/>'
      };
      const KIND_NAME = { adhkar: "ذكر", adhan: "أذان", quran: "قرآن", dhikr: "تذكير" };
      const PILL = { fired: "اتشغل", pending: "لسه", passed: "فات" };
      const fmtTime = function (it) {
        let h = null, m = null;
        if (it.timeText) {
          const mm = /^(\d{1,2}):(\d{2})/.exec(String(it.timeText));
          if (mm) { h = Number(mm[1]); m = Number(mm[2]); }
        }
        if (h === null && it.ts) { const d = new Date(it.ts); h = d.getHours(); m = d.getMinutes(); }
        if (h === null) return "";
        return "\u2066" + '<span class="nf-time" dir="ltr">' + pad2(h) + ":" + pad2(m) + "</span>" + "\u2069";
      };
      const rowHtml = function (it) {
        const kind = ICONS[it.kind] ? it.kind : "dhikr";
        const icoCls = kind === "quran" ? "quran" : (kind === "adhkar" || kind === "adhan") ? "" : "muted";
        const snoozeBtn = it.status === "pending"
          ? '<button class="nf-snooze" data-action="notif-snooze" data-key="' + escapeHtml(String(it.key)) +
              '" data-title="' + escapeHtml(String(it.title)) + '" data-kind="' + escapeHtml(String(kind)) +
              '" aria-label="أجّل ١٠ دقايق">+10 د</button>'
          : "";
        return '<div class="nf-row" data-row-key="' + escapeHtml(String(it.key)) + '">' +
          '<span class="nf-pill ' + it.status + '">' + PILL[it.status] + "</span>" +
          '<span class="nf-ico ' + icoCls + '"><svg viewBox="0 0 24 24">' + ICONS[kind] + "</svg></span>" +
          '<span class="nf-txt"><span class="nf-title">' + escapeHtml(String(it.title)) + "</span>" +
            '<span class="nf-sub"> ' + fmtTime(it) +
              (it.snoozed ? " · مؤجل" : "") +
              (String(it.title).indexOf(KIND_NAME[kind] || "تذكير") === -1 ? " · " + (KIND_NAME[kind] || "تذكير") : "") +
            "</span></span>" + snoozeBtn + "</div>";
      };

      const dayGroups = [];
      const dayIndex = {};
      items.forEach(function (it) {
        const k = dayOf(it.ts);
        if (!dayIndex[k]) { dayIndex[k] = { key: k, label: dayLabelOf(it.ts), rows: [], max: 0 }; dayGroups.push(dayIndex[k]); }
        dayIndex[k].rows.push(it);
        dayIndex[k].max = Math.max(dayIndex[k].max, it.ts || 0);
      });
      dayGroups.sort(function (a, b) { return b.max - a.max; });

      let body = "";
      if (!items.length) {
        let nextLine = "";
        try {
          const list = (window.Dhikr && Dhikr.DailySchedule) ? Dhikr.DailySchedule.list() : [];
          const day = new Date().getDay();
          const nowMin = new Date().getHours() * 60 + new Date().getMinutes();
          let next = null;
          list.filter(function (x) { return x.on && (!x.days || x.days.indexOf(day) !== -1); }).forEach(function (x) {
            const m = /^(\d{1,2}):(\d{2})/.exec(x.at || "");
            if (!m) return;
            const mins = Number(m[1]) * 60 + Number(m[2]);
            if (mins <= nowMin) return;
            if (!next || mins < next.mins) next = { mins: mins, at: x.at, title: x.title || "تذكير" };
          });
          if (next) {
            const h24 = Number(String(next.at).split(":")[0]);
            const mm = String(next.at).split(":")[1];
            nextLine = "تذكير «" + escapeHtml(String(next.title)) + "» القادم الساعة " + pad2(h24) + ":" + mm;
          }
        } catch (e) {}
        body = '<div class="nf-empty"><span class="circ"><svg viewBox="0 0 24 24"><path d="M6 8a6 6 0 0 1 12 0v4l2 4H4l2-4z"/>' +
          '<path d="M10 20a2 2 0 0 0 4 0"/></svg></span>' +
          "<b>مفيش حاجة اشتغلت النهاردة</b>" +
          "<p>" + (nextLine || (inApp
            ? "لما يبدأ موعد تذكير أو يشتغل ذكر خلال اليوم، هيظهر هنا تلقائيًا"
            : "اللي بيتجدول والصفحة مفتوحة هيظهر هنا أول بأول")) + "</p></div>";
      } else {
        dayGroups.forEach(function (g) {
          body += '<div class="nf-day">' + escapeHtml(g.label) + '</div><div class="nf-list">' +
            g.rows.map(rowHtml).join("") + "</div>";
        });
      }

      let bannerHidden = false;
      try { bannerHidden = localStorage.getItem("rp-notif-banner") === "off"; } catch (e) {}
      const banner = bannerHidden ? "" :
        '<div class="nf-banner"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M12 11v5"/><path d="M12 8h.01"/></svg>' +
        "<span>" + (inApp ? "الإشعارات دي من التطبيق نفسه، وبتفضل شغالة والموبايل مقفول."
                          : "في المتصفح المركز بيعرض اللي الصفحة جدولته وهي مفتوحة — إشعارات النظام محتاجة التطبيق.") + "</span>" +
        '<button class="nf-banner-x" data-action="notif-banner-off" aria-label="إخفاء">×</button></div>';

      const staleScrim = document.querySelector(".notif-scrim");
      if (staleScrim) staleScrim.remove();
      const scrim = document.createElement("div");
      scrim.className = "notif-scrim";
      scrim.setAttribute("data-action", "notif-close");
      document.body.appendChild(scrim);
      const sheet = document.createElement("div");
      sheet.id = "notif-sheet";
      sheet.className = "notif-sheet";
      sheet.innerHTML = '<div class="row"><b>مركز الإشعارات</b>' +
        '<button class="btn" data-action="notif-close" style="flex:0 0 auto">إغلاق</button></div>' +
        banner + notifChannelBlock() + body + notifSystemStateBlock();
      document.body.appendChild(sheet);
      sheet.__scrim = scrim;
      break;
    }

    case "notif-snooze": {
      const key = String(element.dataset.key || "");
      if (!key) break;
      notifSnoozeAdd(key, element.dataset.title || "تذكير", element.dataset.kind || "dhikr", 10);
      showToast("هيذكّرك تاني بعد ١٠ دقايق");
      handleAction("notif-center", null);
      handleAction("notif-center", null);
      break;
    }

    case "notif-banner-off": {
      try { localStorage.setItem("rp-notif-banner", "off"); } catch (e) {}
      const b = document.querySelector(".nf-banner");
      if (b) b.remove();
      break;
    }

    case "notif-close": {
      closeSheet(document.getElementById("notif-sheet"));
      break;
    }

    case "restore": {
      const pick = document.createElement("input");
      pick.type = "file";
      pick.accept = "application/json,.json";
      pick.onchange = function () {
        const file = pick.files && pick.files[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = function () {
          let data = null;
          try { data = JSON.parse(String(reader.result || "")); } catch (e) { data = null; }
          const check = validateBackupDoc(data);
          if (!check.ok) {
            showToast(check.why || "الملف مش نسخة احتياطية صالحة");
            return;
          }
          const incoming = check.state;
          const incomingNotes = cleanQuranNotes(data && data.notes);
          const notesLine = Object.keys(incomingNotes).length
            ? "\n\nومعاهم " + Object.keys(incomingNotes).length + " ملاحظة قرآنية."
            : "";
          const msg = "النسخة اللي في الملف:\n" + backupSummary(incoming) + notesLine +
            "\n\nاللي عندك دلوقتي (هيتشال):\n" + backupSummary(state) +
            "\n\nهيستبدل كل حاجة في الملف، ومش بيدمج. تكمل؟";
          if (!window.confirm(msg)) return;
          try {
            lastBackupUndo = JSON.parse(JSON.stringify(state));
            lastBackupUndoNotes = readQuranNotes();
          } catch (e) {}
          state = incoming;
          window.state = state;
          applyTheme();
          saveState();
          ensureToday();
          if (data && data.notes !== undefined) writeQuranNotes(incomingNotes);
          renderCurrentScreen();
          showToast("اترجعت النسخة الاحتياطية — و«رجّع اللي كان» متاح");
        };
        reader.readAsText(file);
      };
      pick.click();
      break;
    }

    case "restore-undo": {
      if (!lastBackupUndo) { showToast("مفيش استرجاع حصل في الجلسة دي عشان ترجّعه"); break; }
      if (stateHasProgress(state) && !stateHasProgress(lastBackupUndo)) {
        showToast("الحالة اللي هترجع فيها بيانات أقل من اللي عندك — مش هرجّعها");
        break;
      }
      const back = lastBackupUndo;
      const backNotes = lastBackupUndoNotes;
      lastBackupUndo = null;
      lastBackupUndoNotes = null;
      if (backNotes) writeQuranNotes(backNotes);
      try { localStorage.removeItem("rp-backup-undo"); } catch (e) {}
      state = back;
      window.state = state;
      applyTheme();
      saveState();
      ensureToday();
      renderCurrentScreen();
      showToast("رجّعت الحالة اللي كانت قبل الاسترجاع");
      break;
    }

    case "backup": {
      const doc = {
        app: "ramadan-plus",
        schemaVersion: 2,
        exportedAt: new Date().toISOString(),
        summary: backupSummaryObject(state),
        state: state
      };
      const notesToSave = cleanQuranNotes(readQuranNotes());
      if (Object.keys(notesToSave).length) doc.notes = notesToSave;
      const json = JSON.stringify(doc, null, 1);
      let downloaded = false;
      try {
        const blob = new Blob([json], { type: "application/json" });
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = "ramadan-plus-backup-" + dateKey() + ".json";
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        setTimeout(function () { URL.revokeObjectURL(url); }, 4000);
        downloaded = true;
      } catch (error) { downloaded = false; }
      if (downloaded) {
        showToast("اتنزّل ملف النسخة الاحتياطية — " + json.length + " حرف");
      } else {
        copyText(json).then(function (ok) {
          showToast(ok ? "النسخة اتنسخت — الصقها في أي مكان آمن" : "النسخ مش مدعوم على المتصفح ده، والتنزيل اتقفل");
        }).catch(function () {
          showToast("مقدرتش أعمل نسخة على المتصفح ده");
        });
      }
      break;
    }


    case "daily-browse":
      state.daily.view = Number(state.daily.view || 0) + Number(element.dataset.dir || 0);
      saveState();
      renderDailyScreen();
      break;

    case "daily-save": {
      const index = Number(element.dataset.index);
      const position = state.daily.saved.indexOf(index);
      if (position >= 0) state.daily.saved.splice(position, 1);
      else state.daily.saved.push(index);
      saveState();
      renderDailyScreen();
      break;
    }

    case "daily-share": {
      const entry = DATA.dailyMessages[Number(element.dataset.index)];
      if (entry) shareDailyMessage(entry);
      break;
    }

    case "charity-type":
      state.charity.draft.type = element.dataset.type;
      saveState();
      renderCharityScreen();
      break;

    case "charity-open-form": {
      const old = document.getElementById("charity-form-sheet");
      if (old) { closeSheet(old); break; }
      const d = state.charity.draft || {};
      const sheet = document.createElement("div");
      sheet.id = "charity-form-sheet";
      sheet.className = "choice-sheet";
      sheet.innerHTML = '<div class="row"><b>' + TXT.charity.save + "</b>" +
          '<button class="btn" data-action="charity-close-form" style="flex:0 0 auto">إغلاق</button></div>' +
        '<div class="muted tiny mb mt">' + TXT.charity.type + "</div>" +
        '<div class="chips">' + charityTypeChips() + "</div>" +
        '<div class="mt"><div class="muted tiny mb">' + TXT.charity.note + "</div>" +
          '<input class="field" id="charity-note" maxlength="80" placeholder="' + TXT.charity.notePh +
          '" value="' + escapeHtml(d.note || "") + '"></div>' +
        '<div class="mt"><div class="muted tiny mb">' + TXT.charity.date + "</div>" +
          arDateField(d.date) + "</div>" +
        '<button class="btn gold mt" style="width:100%" data-action="charity-save">' + TXT.charity.save + "</button>";
      const scrim = document.createElement("div");
      scrim.className = "notif-scrim";
      scrim.setAttribute("data-action", "charity-close-form");
      document.body.appendChild(scrim);
      sheet.__scrim = scrim;
      document.body.appendChild(sheet);
      break;
    }

    case "charity-close-form": {
      const sheet = document.getElementById("charity-form-sheet");
      if (sheet) closeSheet(sheet);
      break;
    }

    case "charity-save": {
      saveCharityEntry();
      const sheet = document.getElementById("charity-form-sheet");
      if (sheet) closeSheet(sheet);
      break;
    }

    case "charity-delete":
      deleteCharityEntry(element.dataset.id);
      break;

    case "plan-check": {
      const keys = String(element.dataset.key || "").split(",").filter(Boolean);
      const planner = plannerState();
      const allDone = keys.length > 0 && keys.every(function (k) { return !!planner.done[k]; });
      keys.forEach(function (k) { if (allDone) delete planner.done[k]; else planner.done[k] = true; });
      saveState();
      renderPlannerScreen();
      break;
    }

    case "plan-rebuild":
      plannerState().done = {};
      saveState();
      renderPlannerScreen();
      showToast(TXT.planner.rebuild);
      break;

    case "plan-add": {
      const nameInput = $("#plan-task-name");
      const minutesInput = $("#plan-task-minutes");
      const name = nameInput ? String(nameInput.value || "").trim().slice(0, 30) : "";
      if (!name) { showToast(TXT.planner.taskPh); break; }
      const minutes = Math.max(5, Math.min(120, Number(minutesInput ? minutesInput.value : 15) || 15));
      plannerState().custom.push({ id: "t" + Date.now(), n: name, m: minutes });
      saveState();
      renderPlannerScreen();
      break;
    }

    case "plan-remove":
      plannerState().custom = plannerState().custom.filter(function (task) {
        return task.id !== element.dataset.id;
      });
      saveState();
      renderPlannerScreen();
      break;

    case "family-save-name": {
      const input = $("#family-display-name");
      const name = input ? String(input.value || "").trim() : "";
      if (!name) { showToast("اكتب اسمك الأول"); break; }
      RPServer.setName(name).then(function (res) {
        if (!res.ok) { showToast("الاسم ما اتحفظش — جرّب تاني"); return; }
        showToast("اتحفظ اسمك: " + name);
        renderFamilyScreen();
      });
      break;
    }

    case "family-open-groups":
      showScreen("groups");
      break;

    case "family-create":
      createFamilyGroup();
      break;

    case "family-copy-code": {
      const fam = familyState();
      copyText(String(fam.code || "")).then(function (ok) {
        showToast(ok ? "اتنسخ الكود — ابعته لأهل البيت يدويًا" : "النسخ مش مدعوم على المتصفح ده");
      });
      break;
    }

    case "family-join":
      joinFamilyGroup();
      break;

    case "family-add":
      addFamilyMember();
      break;

    case "family-active":
      familyState().active = element.dataset.id;
      saveState();
      renderFamilyScreen();
      break;

    case "family-remove": {
      const family = familyState();
      family.members = family.members.filter(function (member) { return member.id !== element.dataset.id; });
      if (family.active === element.dataset.id) {
        family.active = family.members[0] ? family.members[0].id : "";
      }
      saveState();
      renderFamilyScreen();
      break;
    }

    case "family-bump":
      bumpFamily(element.dataset.key, 1);
      renderFamilyScreen();
      break;

    case "family-cheer": {
      const family = familyState();
      const text = DATA.cheers[Math.floor(Math.random() * DATA.cheers.length)];
      family.cheers.unshift({ text: text, at: Date.now() });
      saveState();
      renderFamilyScreen();
      showToast(text);
      break;
    }

    case "family-leave":
      if (confirm(TXT.family.leaveConfirm)) {
        state.family = { on: false, name: "", code: "", members: [], active: "", progress: null, achievements: [], cheers: [] };
        saveState();
        renderFamilyScreen();
      }
      break;

    case "assist-send": {
      const input = $("#assist-input");
      /* الخانة فاضية = مفيش إرسال. مش بنبعت مسودة مخزّنة من غير ما المستخدم يشوفها. */
      if (input && String(input.value || "").trim()) assistSend(input.value);
      break;
    }

    case "assist-ask":
      assistSend(element.dataset.q || "");
      break;

    case "assist-clear":
      assistState().history = [];
      saveState();
      renderAssistantScreen();
      break;

    case "group-create":
      createGroupFlow();
      break;

    case "group-join":
      joinGroupFlow();
      break;

    case "group-open":
      groupsState().active = element.dataset.id || "";
      saveState();
      renderGroupsScreen();
      loadGroupLive(element.dataset.id || "");
      break;

    case "groups-home":
      groupsState().active = "";
      saveState();
      renderGroupsScreen();
      break;

    case "group-send":
      sendGroupFlow();
      break;

    case "group-copy":
      copyText(element.dataset.code || "").then(function (ok) {
        showToast(ok ? GROUP_TXT.codeCopied : "النسخ مش مدعوم على المتصفح ده");
      });
      break;

    case "group-add-member":
      addGroupMemberDemo();
      break;

    case "group-as":
      setGroupWriter(element.dataset.id || "");
      break;

    case "group-leave":
      leaveGroupFlow();
      break;

    case "group-delete":
      deleteGroupFlow();
      break;

    case "open-audio": {
      const number = Number(element.dataset.number || (quranView && quranView.number) || 1);
      quranState().audioOn = true;
      saveState();
      renderQuranScreen();
      const audio = surahAudioEl();
      if (audio) {
        wirePlayer();
        const started = audio.play();
        if (started && started.catch) started.catch(function () { showToast("اضغط تشغيل عشان تسمع التلاوة"); });
      }
      break;
    }

    case "close-audio":
      stopSurahAudio();
      quranState().audioOn = false;
      saveState();
      renderQuranScreen();
      break;

    case "player-toggle": {
      const audio = surahAudioEl();
      if (!audio) break;
      if (audio.paused) {
        const started = audio.play();
        if (started && started.catch) started.catch(function () { showToast("مش قادر أشغّل التلاوة — اتأكد من النت"); });
      } else {
        audio.pause();
      }
      break;
    }

    case "player-back": {
      const audio = surahAudioEl();
      if (audio) audio.currentTime = Math.max(0, audio.currentTime - 10);
      break;
    }

    case "player-fwd": {
      const audio = surahAudioEl();
      if (audio && audio.duration) audio.currentTime = Math.min(audio.duration, audio.currentTime + 10);
      break;
    }

    case "quran-font":
      keepAyahPosition(function () {
        quranState().fontSize = Number(element.dataset.size);
        saveState();
        renderQuranScreen();
      });
      break;

    case "quran-mode":
      keepAyahPosition(function () {
        quranState().mode = element.dataset.mode;
        saveState();
        renderQuranScreen();
      });
      break;

    case "geo-notice-close":
      try { localStorage.setItem(GEO_NOTICE_KEY, "1"); } catch (e) {}
      hideGeoNotice();
      break;

    case "use-my-location":
      resetGeoNotice();   /* طلب تحديد الموقع من المستخدم بيرجّع التنبيه لحالته */
      showScreen("place");
      useMyLocationNow();
      break;

    case "place-gps":
      resetGeoNotice();
      useMyLocationNow();
      break;

    case "place-pick":
      applyCityPick(element.getAttribute("data-city") || "auto");
      if (currentScreen === "place") renderPlaceScreen();
      break;

    case "reset-data":
      if (confirm(TXT.account.resetConfirm)) {
        state = JSON.parse(JSON.stringify(DEFAULT_STATE));
        window.state = state;
        localStorage.removeItem(STORAGE_KEY);
        localStorage.removeItem(TIMES_KEY);
        state = loadState();
        ensureToday();
        renderCurrentScreen();
      }
      break;
  }
}

function checkAdhkarComplete(listKey, items) {
  if (state.today.adhkarDone[listKey]) return;
  for (let i = 0; i < items.length; i++) {
    const count = state.today.adhkar[listKey + "-" + i] || 0;
    if (count < items[i].n) return;
  }
  state.today.adhkarDone[listKey] = true;
  refreshAdhkarHomeCard();
  bumpFamily("adhkar", 1);
  if (listKey === "morning") bumpCity("morning");
  if (listKey === "evening") bumpCity("evening");
  if (listKey === "morning") addPoints(CONFIG.points.morningAdhkar, "أذكار الصباح");
  if (listKey === "evening") addPoints(CONFIG.points.eveningAdhkar, "أذكار المساء");
  if (listKey === "after") addPoints(CONFIG.points.afterPrayer, "أذكار بعد الصلاة");
}

document.addEventListener("click", function (event) {
  let node = event.target;
  let element = null;
  while (node && node !== document) {
    if (node.dataset && node.dataset.action) { element = node; break; }
    if (typeof node.closest === "function") {
      const found = node.closest("[data-action]");
      if (found) { element = found; break; }
    }
    node = node.parentNode;
  }
  if (!element) return;
  handleAction(element.dataset.action, element);
});

document.addEventListener("change", function (event) {
  const target = event.target;
  if (target.id === "wrd-goal") {
    const value = Number(target.value) || 0;
    if (value > 0) {
      state.wrdGoalPending = value;
      saveState();
      renderQuranScreen();
      showToast("هدف الورد " + value + " صفحة — بيبدأ من بكرة");
    }
    return;
  }
  if (target.id === "mode-select") {
    applyModeOverride(target.value);
  }
  if (target.id === "dua-search") {
    duaQuery = target.value;
    renderWorshipScreen();
  }
  if (target.id === "adhkar-offset") {
    applyAdhkarOffset(target.dataset.key === "evening" ? "evening" : "morning", Number(target.value) || 0);
  }
  if (target.id === "pre-adhan-voice") {
    applyPreAdhanVoice(target.value);
  }
  if (target.id === "iqama-clip") {
    applyIqamaClip(target.value);
  }
  if (target.id === "pre-adhan-select") {
    state.preAdhanMinutes = Number(target.value) || 0;
    saveState();
    renderAccountScreen();
    showToast(state.preAdhanMinutes ? ("هنفكرك قبل الأذان بـ" + arabicDigits(state.preAdhanMinutes) + " دقيقة") : "تذكير ما قبل الأذان اتقفل");
  }
  if (target.id === "prayer-card-select") {
    applyPrayerCardShape(target.value);
  }
  if (target.id === "iqama-select") {
    const key = target.dataset.key;
    if (key) {
      state.iqamaMinutes = state.iqamaMinutes || {};
      state.iqamaMinutes[key] = Number(target.value) || 0;
      saveState();
      showToast("إقامة " + prayerName(key) + (Number(target.value) ? " بعد " + target.value + " دقيقة" : " مقفولة"));
    }
  }
  if (target.id === "city-select") {
    state.city = target.value;
    localStorage.removeItem(TIMES_KEY);
    state.times = null;
    if (state.city === "auto") {
      state.citySource = "auto";
      saveState();
      showToast("بنحدّث المواقيت...");
      requestLocationNow();
    } else {
      state.citySource = "manual";
      state.lastCity = state.city;
      saveState();
      showToast("بنحدّث المواقيت...");
      loadPrayerTimes();
    }
  }
  if (target.id === "method-select") {
    state.method = Number(target.value);
    saveState();
    localStorage.removeItem(TIMES_KEY);
    state.times = null;
    loadPrayerTimes();
  }
  if (target.id === "school-select") {
    state.school = Number(target.value);
    saveState();
    localStorage.removeItem(TIMES_KEY);
    state.times = null;
    loadPrayerTimes();
  }
});

function setCharityDateFromFields() {
  const day = Number(($("#charity-day") || {}).value || 1);
  const month = Number(($("#charity-month") || {}).value || 1);
  const year = Number(($("#charity-year") || {}).value || new Date().getFullYear());
  const lastDay = new Date(year, month, 0).getDate();
  const safeDay = Math.min(day, lastDay);
  state.charity.draft.date = year + "-" + pad2(month) + "-" + pad2(safeDay);
  state.charity.draft.dateTouched = true;
  saveState();
}

document.addEventListener("input", function (event) {
  if (event.target.id === "user-name-input") {
    const value = String(event.target.value || "").trim().slice(0, 24);
    if (value) { state.userName = value; saveState(); }
    return;
  }
  if (event.target.id === "dua-search") {
    duaQuery = event.target.value;
    renderWorshipScreen();
    return;
  }
  if (event.target.id === "zakat-persons" || event.target.id === "zakat-price") {
    const persons = Number($("#zakat-persons").value || 0);
    const price = Number($("#zakat-price").value || 0);
    state.zakatPersons = persons;
    state.zakatPrice = price;
    saveState();
    const total = $("#zakat-total");
    if (total) {
      const has = price > 0 && persons > 0;
      total.textContent = has ? persons * price : "—";
      total.setAttribute("data-empty", has ? "0" : "1");
    }
  }
});

document.addEventListener("keydown", function (event) {
  if (event.key === "Enter" && event.target.id === "search-input") {
    searchQuran(event.target.value);
  }
  if ((event.key === "Enter" || event.key === " ") && event.target.dataset &&
      event.target.dataset.action === "city-select") {
    event.preventDefault();
    handleAction("city-select", event.target);
  }
});

const CITY_NODES = [
  { x: 70, y: 448 }, { x: 306, y: 374 }, { x: 98, y: 300 },
  { x: 250, y: 226 }, { x: 100, y: 154 }, { x: 246, y: 84 }
];

const CITY_STARS = [
  [40, 40, 1.3], [92, 72, 1], [150, 30, 1.5], [200, 62, 1.1], [242, 24, 1.2],
  [300, 112, 1], [352, 140, 1.3], [58, 112, 1], [120, 140, 1.2], [180, 104, 1],
  [280, 62, 1.2], [330, 22, 1.1], [20, 82, 1.2], [372, 82, 1]
];

const CITY_AREAS = [
  '<g class="city-area"><path d="M36 500v-24a32 32 0 0 1 64 0v24" fill="none" stroke="#8d6b28" stroke-width="4.5" stroke-linecap="round"/>' +
    '<rect x="26" y="496" width="14" height="28" rx="3" fill="#1b2340"/>' +
    '<rect x="96" y="496" width="14" height="28" rx="3" fill="#1b2340"/>' +
    '<circle cx="68" cy="470" r="3" fill="#e8c268" opacity=".85"/></g>',
  '<g class="city-area"><rect x="236" y="394" width="38" height="36" rx="3" fill="#161e3a"/>' +
    '<path d="M232 394l23-18 23 18z" fill="#1f2950"/>' +
    '<rect x="292" y="402" width="34" height="28" rx="3" fill="#131a33"/>' +
    '<path d="M288 402l21-15 21 15z" fill="#1b2344"/>' +
    '<rect x="338" y="388" width="30" height="42" rx="3" fill="#161e3a"/>' +
    '<path d="M334 388l19-14 19 14z" fill="#1f2950"/>' +
    '<rect x="252" y="406" width="7" height="9" rx="1" fill="#ffd98a" opacity=".55"/>' +
    '<rect x="304" y="412" width="6" height="8" rx="1" fill="#ffd98a" opacity=".45"/>' +
    '<rect x="350" y="400" width="6" height="8" rx="1" fill="#ffd98a" opacity=".5"/></g>',
  '<g class="city-area"><rect x="34" y="318" width="40" height="34" rx="3" fill="#161e3a"/>' +
    '<path d="M30 318l24-17 24 17z" fill="#1f2950"/>' +
    '<rect x="86" y="326" width="30" height="26" rx="3" fill="#131a33"/>' +
    '<path d="M82 326l19-14 19 14z" fill="#1b2344"/>' +
    '<rect x="42" y="330" width="7" height="9" rx="1" fill="#ffd98a" opacity=".45"/>' +
    '<path d="M146 358v-24" stroke="#6b5324" stroke-width="4" stroke-linecap="round"/>' +
    '<g fill="#2f5b3c"><ellipse cx="146" cy="330" rx="16" ry="5"/>' +
    '<ellipse cx="146" cy="330" rx="5" ry="13"/>' +
    '<ellipse cx="136" cy="336" rx="12" ry="4" transform="rotate(28 136 336)"/>' +
    '<ellipse cx="156" cy="336" rx="12" ry="4" transform="rotate(-28 156 336)"/></g></g>',
  '<g class="city-area"><rect x="204" y="262" width="92" height="42" rx="3" fill="#161e3a"/>' +
    '<path d="M224 262a26 26 0 0 1 52 0z" fill="#1f2950" stroke="#8d6b28" stroke-width="2"/>' +
    '<path d="M250 232v-9" stroke="#e8c268" stroke-width="2"/>' +
    '<circle cx="250" cy="221" r="3.2" fill="#e8c268"/>' +
    '<rect x="194" y="240" width="10" height="64" rx="3" fill="#1b2340"/>' +
    '<path d="M194 240a5 5 0 0 1 10 0z" fill="#c99f47"/>' +
    '<rect x="296" y="240" width="10" height="64" rx="3" fill="#1b2340"/>' +
    '<path d="M296 240a5 5 0 0 1 10 0z" fill="#c99f47"/>' +
    '<path d="M240 304v-20a10 10 0 0 1 20 0v20z" fill="#0b1124"/>' +
    '<path d="M244 304v-16a6 6 0 0 1 12 0v16z" fill="#ffd98a" opacity=".4"/></g>',
  '<g class="city-area"><circle cx="46" cy="200" r="17" fill="#1f4030"/>' +
    '<path d="M46 217v12" stroke="#5a4520" stroke-width="4"/>' +
    '<circle cx="92" cy="192" r="13" fill="#1b3a2b"/>' +
    '<path d="M92 205v24" stroke="#5a4520" stroke-width="4"/>' +
    '<circle cx="140" cy="202" r="15" fill="#1f4030"/>' +
    '<path d="M140 217v12" stroke="#5a4520" stroke-width="4"/>' +
    '<rect x="58" y="220" width="46" height="6" rx="3" fill="#3a2f18"/>' +
    '<rect x="62" y="226" width="4" height="8" fill="#3a2f18"/>' +
    '<rect x="96" y="226" width="4" height="8" fill="#3a2f18"/></g>',
  '<g class="city-area"><rect x="296" y="122" width="52" height="40" rx="4" fill="#1b2444"/>' +
    '<path d="M296 122a26 26 0 0 1 52 0z" fill="#232c52" stroke="#8d6b28" stroke-width="2"/>' +
    '<path d="M322 96v-8" stroke="#e8c268" stroke-width="2"/>' +
    '<circle cx="322" cy="85" r="3.2" fill="#e8c268"/>' +
    '<g stroke="#e8c268" stroke-width="1.3" opacity=".45"><path d="M290 108l-11-6"/>' +
    '<path d="M354 108l11-6"/><path d="M322 104v-9"/></g>' +
    '<rect x="308" y="140" width="10" height="14" rx="2" fill="#ffd98a" opacity=".5"/>' +
    '<rect x="326" y="140" width="10" height="14" rx="2" fill="#ffd98a" opacity=".35"/></g>'
];

let cityUnlocking = false;

function emptyCity() {
  return {
    pages: 0, deeds: 0, morning: 0, evening: 0, wird: 0, fajr: 0, challenges: 0,
    selected: 0, seen: 1, just: -1, noteSeen: false
  };
}

function cityStats() {
  const city = state.cityProgress || emptyCity();
  return {
    pages: Number(city.pages || 0),
    deeds: Number(city.deeds || 0),
    morning: Number(city.morning || 0),
    evening: Number(city.evening || 0),
    wird: Number(city.wird || 0),
    fajr: Math.max(Number(city.fajr || 0), (state.fajrDays || []).length),
    challenges: Number(city.challenges || 0)
  };
}

function bumpCity(key, amount) {
  if (!state.cityProgress) state.cityProgress = emptyCity();
  state.cityProgress[key] = Number(state.cityProgress[key] || 0) + (amount || 1);
}

function cityLevelDone(index) {
  const level = CONFIG.city.levels[index];
  if (!level) return false;
  if (index === 0) return true;
  if (!cityLevelDone(index - 1)) return false;
  const stats = cityStats();
  const need = level.need || {};
  return Object.keys(need).every(function (key) {
    return (stats[key] || 0) >= need[key];
  });
}

function cityUnlockedCount() {
  let count = 0;
  while (count < CONFIG.city.levels.length && cityLevelDone(count)) count++;
  return count;
}

function cityCurrentLevel() {
  return CONFIG.city.levels[Math.max(0, cityUnlockedCount() - 1)];
}

function checkCityUnlocks() {
  if (cityUnlocking) return cityUnlockedCount();
  cityUnlocking = true;
  try {
    if (!state.cityProgress) state.cityProgress = emptyCity();
    const unlocked = cityUnlockedCount();
    if (unlocked > Number(state.cityProgress.seen || 1)) {
      state.cityProgress.seen = unlocked;
      state.cityProgress.just = unlocked - 1;
      state.cityProgress.selected = unlocked - 1;
      showToast(fillTemplate(TXT.city.justUnlocked, { n: CONFIG.city.levels[unlocked - 1].name }));
      if (currentScreen === "city") renderCityScreen();
    }
    return unlocked;
  } finally {
    cityUnlocking = false;
  }
}

function cityNeedLabel(key) {
  const labels = {
    pages: TXT.city.statPages, deeds: TXT.city.statDeeds, morning: TXT.city.statMorning,
    evening: TXT.city.statEvening, wird: TXT.city.statWird, fajr: TXT.city.statFajr,
    challenges: TXT.city.statChallenges
  };
  return labels[key] || key;
}

function cityNeedRows(level) {
  const need = level.need || {};
  const keys = Object.keys(need);
  if (!keys.length) return '<div class="muted small">' + TXT.city.firstLevel + "</div>";
  const stats = cityStats();
  let html = "";
  keys.forEach(function (key) {
    const have = stats[key] || 0;
    const want = need[key];
    const percent = Math.min(100, Math.round(have / want * 100));
    html += '<div class="city-req"><div class="row"><span class="small">' + cityNeedLabel(key) + "</span>" +
      '<span class="muted tiny">' + Math.min(have, want) + " " + TXT.city.of + " " + want + "</span></div>" +
      progressBar(percent) + "</div>";
  });
  return html;
}

function cityMapSvg() {
  let stars = '<g class="city-stars" fill="#dfe8ff">';
  CITY_STARS.forEach(function (star, index) {
    stars += '<circle cx="' + star[0] + '" cy="' + star[1] + '" r="' + star[2] +
      '" opacity=".7" style="animation-delay:' + (index * 0.32).toFixed(2) + 's"/>';
  });
  stars += "</g>";

  let areas = "";
  CITY_AREAS.forEach(function (svg, index) {
    areas += svg.replace('class="city-area"', 'class="city-area' + (cityLevelDone(index) ? " on" : "") + '"');
  });

  let nodes = "";
  CONFIG.city.levels.forEach(function (level, index) {
    const node = CITY_NODES[index];
    const classes = "city-node" +
      (cityLevelDone(index) ? " on" : "") +
      (Number(state.cityProgress.selected) === index ? " sel" : "") +
      (Number(state.cityProgress.just) === index ? " just" : "");
    nodes += '<g class="' + classes + '" data-action="city-select" data-level="' + index +
      '" transform="translate(' + node.x + "," + node.y + ')" role="button" tabindex="0" aria-label="' +
      escapeHtml(level.name) + '">' +
      '<circle class="node-glow" cx="0" cy="-20" r="32" fill="url(#city-glow)"/>' +
      '<circle class="node-frame" cx="0" cy="-20" r="38"/>' +
      '<use class="node-lantern" href="#city-lantern" x="-16" y="-44" width="32" height="48"/>' +
      '<circle class="node-lock-bg" cx="15" cy="-33" r="9.5"/>' +
      '<g class="node-lock" transform="translate(15,-33) scale(.78)">' +
        '<rect x="-7" y="-2" width="14" height="11" rx="2.6"/>' +
        '<path d="M-3.5 -2v-3a3.5 3.5 0 0 1 7 0v3"/></g>' +
      '<rect class="node-plate" x="-43" y="18" width="86" height="15" rx="7.5"/>' +
      '<text class="node-label" y="29" text-anchor="middle">' + escapeHtml(level.name) + "</text>" +
      "</g>";
  });

  return '<svg class="city-map" viewBox="0 0 400 540" role="img" aria-label="' + TXT.city.mapAlt + '">' +
    "<defs>" +
      '<linearGradient id="city-sky" x1="0" y1="0" x2="0" y2="1">' +
        '<stop offset="0" stop-color="#101b3c"/><stop offset=".55" stop-color="#0a1024"/>' +
        '<stop offset="1" stop-color="#060a17"/></linearGradient>' +
      '<linearGradient id="city-gold" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0" stop-color="#f7e3ab"/><stop offset=".55" stop-color="#e8c268"/>' +
        '<stop offset="1" stop-color="#b98f3c"/></linearGradient>' +
      '<linearGradient id="city-glass" x1="0" y1="0" x2="0" y2="1">' +
        '<stop offset="0" stop-color="#ffe9a3" stop-opacity=".95"/>' +
        '<stop offset="1" stop-color="#e8a33c" stop-opacity=".55"/></linearGradient>' +
      '<radialGradient id="city-glow">' +
        '<stop offset="0" stop-color="#ffd98a" stop-opacity=".62"/>' +
        '<stop offset="1" stop-color="#ffd98a" stop-opacity="0"/></radialGradient>' +
      '<mask id="city-moon-cut">' +
        '<rect x="300" y="10" width="90" height="90" fill="#fff"/>' +
        '<circle cx="356" cy="45" r="15.5" fill="#000"/></mask>' +
      '<symbol id="city-lantern" viewBox="0 0 40 60">' +
        '<path d="M20 3v4" stroke="url(#city-gold)" stroke-width="1.5"/>' +
        '<circle cx="20" cy="3" r="1.8" fill="#e8c268"/>' +
        '<path d="M8 15Q20 4 32 15" fill="none" stroke="url(#city-gold)" stroke-width="2"/>' +
        '<rect x="9" y="14" width="22" height="3" rx="1.5" fill="#c99f47"/>' +
        '<polygon points="11,18 29,18 33,31 29,44 11,44 7,31" fill="url(#city-glass)" ' +
          'stroke="#e8c268" stroke-width="1.5" stroke-linejoin="round"/>' +
        '<path d="M20 25a4.6 4.6 0 1 0 0 8.6 6 6 0 0 1 0-8.6z" fill="#fff7e2"/>' +
        '<circle cx="24.5" cy="28" r="1.2" fill="#fff7e2"/>' +
        '<rect x="8" y="43" width="24" height="4" rx="2" fill="#c99f47"/>' +
        '<path d="M20 47v5" stroke="#e8c268" stroke-width="1.3"/>' +
        '<path d="M17 55h6l-3 4z" fill="#e8c268"/></symbol>' +
    "</defs>" +
    '<rect width="400" height="540" fill="url(#city-sky)"/>' +
    stars +
    '<circle cx="343" cy="52" r="22" fill="url(#city-gold)" mask="url(#city-moon-cut)"/>' +
    '<path d="M300 74l1.6 4 4 1.6-4 1.6-1.6 4-1.6-4-4-1.6 4-1.6z" fill="#f7e3ab" opacity=".8"/>' +
    '<path d="M0 468q90-30 180-10t220-6v88H0z" fill="#070c19"/>' +
    '<path d="M0 500q120-22 220-4t180-8v52H0z" fill="#050810"/>' +
    areas +
    '<path d="M70 448C130 424 240 402 306 374 210 354 150 332 98 300 170 284 206 260 250 226 180 204 140 182 100 154 160 134 202 110 246 84" ' +
      'fill="none" stroke="rgba(232,194,104,.22)" stroke-width="2.6" stroke-dasharray="6 9" stroke-linecap="round"/>' +
    nodes +
    "</svg>";
}

function cityDetailCard() {
  const levels = CONFIG.city.levels;
  const index = Math.min(Math.max(0, Number(state.cityProgress.selected) || 0), levels.length - 1);
  const level = levels[index];
  const open = cityLevelDone(index);
  return '<div class="card city-detail" id="city-detail">' +
    '<div class="row"><b>' + escapeHtml(level.name) + "</b>" +
      '<span class="pill' + (open ? " done" : "") + '">' + (open ? TXT.city.statusOpen : TXT.city.locked) + "</span></div>" +
    '<div class="muted small mt">' + escapeHtml(level.desc) + "</div>" +
    (open ? "" : cityUnlockAction(level)) +
    (open && Object.keys(level.need || {}).length
      ? '<div class="mt"><div class="muted tiny mb">' + TXT.city.doneTitle + "</div>" + cityNeedRows(level) + "</div>"
      : "") +
    '<div class="muted tiny mt">' + (open ? TXT.city.opened : TXT.city.lockedHint) + "</div>" +
    "</div>";
}

function cityNeedRoute(key) {
  const map = {
    pages: { screen: "quran", label: TXT.city.goQuran },
    deeds: { screen: "challenges", label: TXT.city.goDeeds },
    morning: { screen: "worship", label: TXT.city.goAdhkar },
    evening: { screen: "worship", label: TXT.city.goAdhkar },
    wird: { screen: "quran", label: TXT.city.goWird },
    fajr: { screen: "home", label: TXT.city.goFajr },
    challenges: { screen: "challenges", label: TXT.city.goChallenges }
  };
  return map[key] || { screen: "home", label: TXT.city.goQuran };
}

function cityUnlockAction(level) {
  const need = level.need || {};
  const stats = cityStats();
  const missing = Object.keys(need).filter(function (key) { return (stats[key] || 0) < need[key]; });
  if (!missing.length) return "";
  const first = missing[0];
  const route = cityNeedRoute(first);
  const line = missing.map(function (key) {
    return cityNeedLabel(key) + " " + (stats[key] || 0) + " " + TXT.city.of + " " + need[key];
  }).join(" · ");
  return '<div class="mt">' +
    '<div class="small">' + TXT.city.needOneLine + " " + escapeHtml(line) + "</div>" +
    '<button class="btn mt" data-action="go-screen" data-screen="' + route.screen + '">' +
      escapeHtml(route.label) + "</button></div>";
}

function cityHitLayer() {
  let html = '<div class="city-hits">';
  CONFIG.city.levels.forEach(function (level, index) {
    const node = CITY_NODES[index] || { x: 200, y: 100 };
    const open = cityLevelDone(index);
    const left = (node.x / 400 * 100).toFixed(2) + "%";
    const top = ((node.y - 20) / 540 * 100).toFixed(2) + "%";
    html += '<button type="button" class="city-hit' + (open ? " on" : "") + '"' +
      ' data-action="city-select" data-level="' + index + '"' +
      ' style="left:' + left + ";top:" + top + '"' +
      ' aria-label="' + escapeHtml(level.name + " — " + (open ? TXT.city.statusOpen : TXT.city.locked)) + '">' +
      "<span>" + escapeHtml(level.name) + "</span></button>";
  });
  return html + "</div>";
}

function openCityStageSheet(index) {
  const levels = CONFIG.city.levels || [];
  const level = levels[index];
  if (!level) return;
  const open = cityLevelDone(index);
  const need = level.need || {};
  const stats = cityStats();
  const missing = Object.keys(need).filter(function (key) { return (stats[key] || 0) < need[key]; });
  const line = missing.length
    ? "يتفتح لما تكمّل: " + missing.map(function (key) {
        return cityNeedLabel(key) + " " + (stats[key] || 0) + " " + TXT.city.of + " " + need[key];
      }).join(" · ")
    : (open ? "المرحلة دي مفتوحة." : TXT.city.lockedHint);
  const route = missing.length ? cityNeedRoute(missing[0]) : null;
  const old = document.getElementById("city-stage-sheet");
  if (old) old.remove();
  const scrim = document.createElement("div");
  scrim.className = "notif-scrim";
  scrim.setAttribute("data-action", "city-stage-close");
  document.body.appendChild(scrim);
  const sheet = document.createElement("div");
  sheet.id = "city-stage-sheet";
  sheet.className = "notif-sheet city-stage-sheet";
  sheet.innerHTML = '<div class="row"><b>' + escapeHtml(level.name) + "</b>" +
    '<button class="btn" data-action="city-stage-close" style="flex:0 0 auto">إغلاق</button></div>' +
    '<div class="muted small mt">' + escapeHtml(level.desc || "") + "</div>" +
    '<div class="mt"><span class="pill' + (open ? " done" : "") + '">' +
      (open ? TXT.city.statusOpen : TXT.city.locked) + "</span></div>" +
    '<div class="mt small">' + escapeHtml(line) + "</div>" +
    (route ? '<button class="btn gold mt" data-action="go-screen" data-screen="' + route.screen + '">' +
      escapeHtml(route.label) + "</button>" : "") ;
  sheet.__scrim = scrim;
  document.body.appendChild(sheet);
}

function renderCityScreen() {
  try { ensureToday(); } catch (e) {}
  try { updateMode(); } catch (e) {}
  if (!state.cityProgress || typeof state.cityProgress !== "object") state.cityProgress = emptyCity();
  const unlocked = cityUnlockedCount();
  const total = CONFIG.city.levels.length;

  let note = "";
  if (!state.cityProgress.noteSeen) {
    note = '<div class="card city-note">' +
      '<div class="row"><b>' + TXT.city.noteTitle + "</b>" +
        '<button class="pill compact" data-action="city-note-ok">' + TXT.city.noteOk + "</button></div>" +
      '<div class="muted small mt">' + TXT.city.noteBody + "</div></div>";
  }

  $("#screen-city").innerHTML =
    sectionTitle(TXT.city.title) +
    '<div class="card">' +
      '<div class="row">' +
        '<div><div class="muted small">' + TXT.city.stage + "</div>" +
          '<div class="small mt">' + escapeHtml(cityCurrentLevel().name) + "</div></div>" +
        '<div class="center"><div class="big-number">' + unlocked + "/" + total + "</div>" +
          '<div class="muted tiny">' + TXT.city.stages + "</div></div>" +
      "</div>" +
      '<div class="mt">' + progressBar(unlocked / total * 100) + "</div>" +
      '<div class="muted tiny mt">' + (state.mode === "ramadan" ? TXT.city.modeRamadan : TXT.city.modeYear) + "</div>" +
      '<div class="muted tiny mt">' + TXT.city.tapHint + "</div>" +
    "</div>" +
    '<div class="city-wrap">' +
      '<div class="city-flash' + (Number(state.cityProgress.just) >= 0 ? " on" : "") + '"></div>' +
      cityMapSvg() +
      cityHitLayer() +
    "</div>" +
    note +
    cityDetailCard() +
    '<div class="card"><b>' + TXT.city.legendTitle + "</b>" +
      '<div class="legend mt">' + TXT.city.legendBody + "</div>" +
      '<div class="muted tiny mt">' + TXT.city.disclaimer + "</div>" +
      '<button class="btn mt" data-action="city-reset">ابدأ المدينة من الأول</button>' + "</div>";

  const justNode = document.querySelector(".city-node.just");
  if (justNode) {
    setTimeout(function () { justNode.classList.remove("just"); }, 1800);
  }
  state.cityProgress.just = -1;
  saveState();
}

function cityIcon() {
  return '<svg class="city-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" ' +
    'stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
    '<path d="M12 2.5v2"/><path d="M7 7.5Q12 4 17 7.5"/><path d="M6.5 7.5h11"/>' +
    '<path d="M7.5 8.5l1 8h7l1-8"/><path d="M8.5 16.5h7"/><path d="M12 17v2.5"/></svg>';
}

function cityHomeCard() {
  const levels = CONFIG.city.levels;
  const unlocked = cityUnlockedCount();
  const stats = cityStats();
  let hint = TXT.city.homeDone;
  if (unlocked < levels.length) {
    const need = levels[unlocked].need || {};
    hint = Object.keys(need).map(function (key) {
      return cityNeedLabel(key) + " " + Math.min(stats[key] || 0, need[key]) + " " + TXT.city.of + " " + need[key];
    }).join(" · ");
  }
  return '<div class="card">' +
    '<div class="row"><b>' + cityIcon() + " " + TXT.city.title + "</b>" +
      '<span class="muted small">' + arabicDigits(unlocked) + "/" + arabicDigits(levels.length) + "</span></div>" +
    '<div class="mt">' + progressBar(unlocked / levels.length * 100) + "</div>" +
    '<div class="row mt"><span class="muted tiny" style="flex:1">' + escapeHtml(hint) + "</span>" +
      '<button class="btn" data-action="go-screen" data-screen="city">' + TXT.city.open + "</button></div>" +
    "</div>";
}

function modeBanner() {
  const info = modeInfo();
  /* سطر واحد بدل كارت كبير: العنوان + التفصيل في نفس السطر، والشرح الكامل
     لسه في ورقة الوضع اللي بتتفتح من الزرار. */
  /* سطر واحد: نفس معلومة الكارت القديم بلا تكرار — «بيفتح لوحده» هي لبّ
     السطر اللي كان تحته، مش محتاجة سطر كامل. */
  const oneLine = info.ramadan ? info.sub : (info.sub + " · بيفتح لوحده");
  return '<div class="card mode-line">' +
    '<div class="row"><div class="mode-line-txt"><b>' + (info.ramadan ? TXT.mode.ramadanTitle : TXT.mode.yearTitle) + "</b>" +
      '<span class="muted tiny">' + oneLine + "</span></div>" +
      '<button class="pill' + (info.ramadan ? " done" : "") + '" data-action="mode-open" aria-label="تغيير الوضع">' +
      (info.ramadan ? TXT.mode.on : TXT.mode.off) + "</button></div></div>";
}


function dayNumber() {
  const now = new Date();
  const start = new Date(now.getFullYear(), 0, 1);
  return Math.floor((now.getTime() - start.getTime()) / 86400000);
}

function monthKey(date) {
  const d = date || new Date();
  return d.getFullYear() + "-" + pad2(d.getMonth() + 1);
}

function weekKey() {
  const now = new Date();
  const start = new Date(now.getFullYear(), 0, 1);
  const dayOfYear = dayNumber() + start.getDay();
  return now.getFullYear() + "-W" + Math.floor(dayOfYear / 7);
}

function monthLabel(key) {
  const m = String(key || "").match(/^(\d{4})-(\d{2})$/);
  if (!m) return TXT.charity.noDate;
  const index = Number(m[2]) - 1;
  if (!(index >= 0 && index <= 11)) return TXT.charity.noDate;
  return AR_MONTHS[index] + " " + m[1];
}

function randomCode() {
  const chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
  let code = "";
  for (let i = 0; i < 4; i++) code += chars.charAt(Math.floor(Math.random() * chars.length));
  return code;
}

function arDateLabel(iso) {
  const text = String(iso || "");
  const m = text.match(/^(\d{4})-(\d{2})-(\d{2})$/);
  if (!m) return text && text !== "undefined" ? arabicDigits(text) : "";
  const month = AR_MONTHS[Number(m[2]) - 1] || "";
  return arabicDigits(Number(m[3])) + " " + month + " " + arabicDigits(m[1]);
}

function shortDate(value) {
  const parts = String(value || "").split("-");
  if (parts.length !== 3) return value;
  return parts[2] + "/" + parts[1] + "/" + parts[0];
}

function dailyEntry(offset) {
  const list = DATA.dailyMessages;
  const total = list.length;
  const index = ((dayNumber() + (offset || 0)) % total + total) % total;
  return { index: index, item: list[index] };
}

function dailyIsSaved(index) {
  return state.daily.saved.indexOf(index) >= 0;
}

function dailyShareText(entry) {
  return TXT.daily.shareTitle + "\n\n" +
    "﴿" + entry.verse.t + "﴾\n(" + entry.verse.ref + ")\n\n" +
    entry.hadith.t + "\n(" + entry.hadith.ref + ")";
}

function shareDailyMessage(entry) {
  const text = dailyShareText(entry);
  if (navigator.share) {
    navigator.share({ title: TXT.daily.shareTitle, text: text }).catch(function () {
      copyText(text).then(function (ok) {
        showToast(ok ? TXT.daily.copied : TXT.daily.shareFailed);
      });
    });
    return;
  }
  copyText(text).then(function (ok) {
    showToast(ok ? TXT.daily.copied : TXT.daily.shareFailed);
  });
}

function verseRefLabel(ref) {
  const text = String(ref || "").trim();
  const m = text.match(/^(.*?)[\s:]+([\u0660-\u0669\d]+)$/);
  if (!m) return escapeHtml(text);
  return "سورة " + escapeHtml(m[1].trim()) + " · آية " + m[2];
}

function dailyCardBox(entry, compact) {
  return '<div class="card">' +
      '<div class="row"><b>' + TXT.daily.hadith + "</b></div>" +
      '<p class="quote small mt">' + escapeHtml(entry.hadith.t) + "</p>" +
      '<div class="src">' + escapeHtml(entry.hadith.ref) + "</div>" +
    "</div>" +
    '<div class="card">' +
      '<div class="row"><b>' + TXT.daily.fact + "</b></div>" +
      '<p class="quote small mt">' + escapeHtml(entry.fact.t) + "</p>" +
      '<div class="src">' + escapeHtml(entry.fact.ref) + "</div>" +
      '<div class="note-box">' + escapeHtml(entry.note) + "</div>" +
    "</div>";
}

function renderDailyScreen() {
  const view = Number(state.daily.view || 0);
  const entry = dailyEntry(view).item;
  const index = dailyEntry(view).index;
  const saved = dailyIsSaved(index);

  let savedRows = "";
  if (state.daily.saved.length) {
    state.daily.saved.forEach(function (savedIndex) {
      const item = DATA.dailyMessages[savedIndex];
      if (!item) return;
      savedRows += '<div class="ios-row"><span class="ios-row-label" style="flex:1">﴿' +
        escapeHtml(item.verse.t.slice(0, 40)) + "…﴾ <span class=\"muted tiny\">" +
        escapeHtml(item.verse.ref) + "</span></span>" +
        '<button class="pill compact" data-action="daily-save" data-index="' + savedIndex + '">' +
        TXT.charity.delete + "</button></div>";
    });
  }

  const dayLabel = view === 0 ? TXT.daily.back : (view < 0 ? TXT.daily.prev : TXT.daily.next);
  const hijri = hijriLabel(view === 0 ? (state.hijri || hijriToday()) : hijriToday(new Date(Date.now() + view * 86400000)));
  const chev = '<svg class="ios-chev" viewBox="0 0 24 24"><path d="M15 5l-7 7 7 7"/></svg>';
  const rowBtn = function (action, dir, label, value, index) {
    return '<button class="ios-row" data-action="' + action + '"' +
      (dir === null ? "" : ' data-dir="' + dir + '"') +
      (index === null || index === undefined ? "" : ' data-index="' + Number(index) + '"') + '>' +
      '<span class="ios-row-label">' + label + "</span>" +
      (value ? '<span class="ios-row-value">' + value + "</span>" : "") + chev + "</button>";
  };

  $("#screen-daily").innerHTML =
    sectionTitle(TXT.daily.title) +
    '<div class="card daily-hero">' +
      '<div class="row"><span class="muted tiny">' + dayLabel + "</span>" +
        '<span class="muted tiny">' + escapeHtml(hijri) + "</span></div>" +
      '<p class="quote mt">﴿' + escapeHtml(entry.verse.t) + "﴾</p>" +
      '<div class="src">' + verseRefLabel(entry.verse.ref) + "</div>" +
    "</div>" +
    '<div class="card" style="padding:0">' +
      rowBtn("daily-browse", -1, TXT.daily.prev, "") +
      rowBtn("daily-browse", 1, TXT.daily.next, "") +
    "</div>" +
    '<div class="card" style="padding:0">' +
      rowBtn("daily-save", null, saved ? "★ " + TXT.daily.saved : "☆ " + TXT.daily.save, saved ? "محفوظة" : "مش محفوظة", index) +
      rowBtn("daily-share", null, TXT.daily.share, "", index) +
    "</div>" +
    dailyCardBox(entry, false) +
    '<div class="card" style="padding:0">' +
      '<div class="ios-group-title" style="margin:12px 12px 0">' + TXT.daily.savedList + "</div>" +
      (savedRows || '<div class="muted small" style="padding:12px">' + TXT.daily.noSaved + "</div>") +
    "</div>";

}

function dailyHomeCard() {
  const entry = dailyEntry(0).item;
  const today = todaySurprise();
  const verseText = today ? today.t : entry.verse.t;
  const verseRef = today
    ? (((typeof SURAH_NAMES !== "undefined" && SURAH_NAMES[today.s - 1]) ? SURAH_NAMES[today.s - 1] : "سورة " + today.s) + " · آية " + arabicDigits(today.a))
    : entry.verse.ref;
  const openAyah = today
    ? '<button class="btn gold" data-action="open-ayah" data-s="' + today.s + '" data-a="' + today.a + '">افتحها في المصحف</button>'
    : "";
  return '<div class="card">' +
    '<div class="row"><b>' + ico("book") + ' ' + TXT.daily.title + "</b>" +
      '<span class="muted tiny">' + escapeHtml(verseRef) + "</span></div>" +
    '<p class="quote small mt">﴿' + escapeHtml(verseText.slice(0, 140)) +
      (verseText.length > 140 ? "…" : "") + "﴾</p>" +
    '<div class="row mt">' + openAyah +
      '<button class="btn" data-action="go-screen" data-screen="daily">' + TXT.more.open + "</button></div>" +
    '<div class="muted tiny mt">' + TXT.daily.homeHint + "</div>" +
    "</div>";
}

function charityLog() {
  if (!Array.isArray(state.charity.log)) state.charity.log = [];
  return state.charity.log;
}

function charityTypeName(key) {
  let name = key;
  DATA.charityTypes.forEach(function (type) { if (type.k === key) name = type.n; });
  return name;
}

function charityTypeIcon(key) {
  let icon = "hands";
  DATA.charityTypes.forEach(function (type) { if (type.k === key) icon = type.i; });
  return ico(icon);
}

function charityCounts() {
  const counts = { total: 0, month: 0, byType: {}, byMonth: {} };
  const thisMonth = monthKey();
  charityLog().forEach(function (item) {
    counts.total += 1;
    counts.byType[item.type] = Number(counts.byType[item.type] || 0) + 1;
    const key = String(item.date || "").slice(0, 7);
    if (/^\d{4}-\d{2}$/.test(key)) {
      counts.byMonth[key] = Number(counts.byMonth[key] || 0) + 1;
      if (key === thisMonth) counts.month += 1;
    }
  });
  return counts;
}

function charityTypeChips() {
  let html = "";
  DATA.charityTypes.forEach(function (type) {
    const on = (state.charity.draft.type || "sadaqa") === type.k ? " done" : "";
    html += '<button class="pill' + on + '" data-action="charity-type" data-type="' + type.k + '">' +
      ico(type.i) + " " + type.n + "</button>";
  });
  return html;
}

function charityMonthCount() {
  return Object.keys(charityCounts().byMonth || {}).length;
}

function charityMonthRows() {
  const counts = charityCounts();
  const keys = Object.keys(counts.byMonth).sort().slice(-6);
  if (!keys.length) return '<div class="muted small mt">' + TXT.charity.empty + "</div>";
  const max = Math.max.apply(null, keys.map(function (key) { return counts.byMonth[key]; }));
  let html = "";
  keys.forEach(function (key) {
    const value = counts.byMonth[key];
    html += '<div class="month-row"><span style="min-width:78px">' + arabicDigits(escapeHtml(monthLabel(key))) + "</span>" +
      '<span class="bar"><i style="width:' + Math.round(value / max * 100) + '%"></i></span>' +
      '<span class="muted tiny">' + arabicDigits(value) + "</span></div>";
  });
  return html;
}

function charityLogList() {
  const items = charityLog().slice().sort(function (a, b) { return (b.at || 0) - (a.at || 0); });
  if (!items.length) return '<div class="muted small" style="padding:12px">' + TXT.charity.empty + "</div>";
  let html = "";
  items.slice(0, 30).forEach(function (item) {
    html += '<div class="ios-row">' +
      '<span class="ios-row-label" style="flex:1">' + charityTypeIcon(item.type) + " " + escapeHtml(charityTypeName(item.type)) +
        (item.note ? ' <span class="muted tiny">— ' + escapeHtml(item.note) + "</span>" : "") + "</span>" +
      '<span class="ios-row-value">' + escapeHtml(arDateLabel(item.date)) + "</span>" +
      '<button class="pill compact" data-action="charity-delete" data-id="' + escapeHtml(item.id) + '">' +
        TXT.charity.delete + "</button></div>";
  });
  return html;
}

const AR_MONTHS = ["يناير","فبراير","مارس","أبريل","مايو","يونيو","يوليو","أغسطس","سبتمبر","أكتوبر","نوفمبر","ديسمبر"];

function arDateField(iso) {
  const value = /^\d{4}-\d{2}-\d{2}$/.test(String(iso || "")) ? String(iso) : todayIso();
  const parts = value.split("-");
  const year = Number(parts[0]), month = Number(parts[1]), day = Number(parts[2]);
  let dayOpts = "", monthOpts = "", yearOpts = "";
  for (let d = 1; d <= 31; d++) {
    dayOpts += '<option value="' + d + '"' + (d === day ? " selected" : "") + ">" + arabicDigits(d) + "</option>";
  }
  AR_MONTHS.forEach(function (name, index) {
    monthOpts += '<option value="' + (index + 1) + '"' + (index + 1 === month ? " selected" : "") + ">" + name + "</option>";
  });
  const thisYear = new Date().getFullYear();
  for (let y = thisYear - 2; y <= thisYear + 1; y++) {
    yearOpts += '<option value="' + y + '"' + (y === year ? " selected" : "") + ">" + arabicDigits(y) + "</option>";
  }
  return '<div class="ar-date">' +
    '<select class="ios-select ar-date-part" id="charity-day" aria-label="اليوم">' + dayOpts + "</select>" +
    '<select class="ios-select ar-date-part" id="charity-month" aria-label="الشهر">' + monthOpts + "</select>" +
    '<select class="ios-select ar-date-part" id="charity-year" aria-label="السنة">' + yearOpts + "</select>" +
    "</div>";
}

function renderCharityScreen() {
  normalizeCharityDraftDate();
  ensureToday();
  const counts = charityCounts();
  const draft = state.charity.draft || {};

  let typeTotals = "";
  DATA.charityTypes.forEach(function (type) {
    const value = Number(counts.byType[type.k] || 0);
    typeTotals += '<span class="badge-chip">' + ico(type.i) + " " + type.n + ": " + arabicDigits(value) + "</span>";
  });

  $("#screen-charity").innerHTML =
    sectionTitle(TXT.charity.title) +
    '<div class="card">' +
      '<div class="row"><div><div class="big-number">' + counts.total + "</div>" +
        '<div class="muted tiny">' + TXT.charity.total + "</div></div>" +
        '<div class="center"><div class="big-number">' + counts.month + "</div>" +
        '<div class="muted tiny">' + TXT.charity.thisMonth + "</div></div></div>" +
      '<div class="mt">' + typeTotals + "</div>" +
      '<div class="muted tiny mt">' + TXT.charity.noMoney + "</div>" +
    "</div>" +
    '<div class="card" style="padding:10px">' +
      '<button class="btn gold" style="width:100%" data-action="charity-open-form">+ سجّل صدقة</button>' +
    "</div>" +
    (charityMonthCount() ? '<div class="ios-group-title">' + TXT.charity.monthly + "</div>" +
      '<div class="card">' + charityMonthRows() + "</div>" : "") +
    '<div class="ios-group-title">' + TXT.charity.log + "</div>" +
    '<div class="card" style="padding:0">' + charityLogList() + "</div>";
}

function todayIso() {
  const now = new Date();
  return now.getFullYear() + "-" + pad2(now.getMonth() + 1) + "-" + pad2(now.getDate());
}

function normalizeCharityDraftDate() {
  if (!state.charity || !state.charity.draft) return;
  const d = state.charity.draft;
  if (!d.dateTouched && String(d.date || "") < todayIso()) d.date = todayIso();
}

function saveCharityEntry() {
  const draft = state.charity.draft || {};
  const note = String(draft.note || "").trim().slice(0, 80);
  const draftDate = String(draft.date || "");
  const useDate = (!draft.dateTouched && draftDate < todayIso()) ? todayIso() : draftDate;
  const date = /^\d{4}-\d{2}-\d{2}$/.test(useDate) ? useDate : todayIso();
  const item = {
    id: "c" + Date.now() + Math.floor(Math.random() * 1000),
    type: draft.type || "sadaqa",
    note: note,
    date: date,
    at: Date.now()
  };
  state.charity.log = charityLog();
  state.charity.log.push(item);
  state.charity.draft = { type: item.type, note: "", date: todayIso(), dateTouched: false };
  saveState();
  bumpFamily("kind", 1);
  addPoints(CONFIG.points.dua, "باب الخير");
  showToast(TXT.charity.saved);
  renderCharityScreen();
}

function deleteCharityEntry(id) {
  state.charity.log = charityLog().filter(function (item) { return item.id !== id; });
  saveState();
  showToast(TXT.charity.deleted);
  renderCharityScreen();
}

function plannerState() {
  if (!state.planner || typeof state.planner !== "object") {
    state.planner = { goals: { quran: CONFIG.wrdGoal, adhkar: 2, deeds: 3 }, custom: [], done: {}, day: "" };
  }
  if (!state.planner.goals) state.planner.goals = { quran: CONFIG.wrdGoal, adhkar: 2, deeds: 3 };
  if (!Array.isArray(state.planner.custom)) state.planner.custom = [];
  if (!state.planner.done) state.planner.done = {};
  if (state.planner.day !== dateKey()) {
    state.planner.day = dateKey();
    state.planner.done = {};
  }
  return state.planner;
}

function plannerRemaining() {
  ensureToday();
  const goals = plannerState().goals;
  const pagesDone = Number(state.today.wrdPages || 0);
  const adhkarKeys = ["morning", "evening", "after"];
  let adhkarDone = 0;
  adhkarKeys.forEach(function (key) { if (state.today.adhkarDone[key]) adhkarDone += 1; });
  const deedsDone = completedDeeds();
  return {
    pagesDone: pagesDone, pagesLeft: Math.max(0, Number(goals.quran || 0) - pagesDone),
    adhkarDone: adhkarDone, adhkarLeft: Math.max(0, Number(goals.adhkar || 0) - adhkarDone),
    deedsDone: deedsDone, deedsLeft: Math.max(0, Number(goals.deeds || 0) - deedsDone)
  };
}

function requestLocationNow() {
  showToast("بحدد موقعك...");
  state.geoAsked = true;
  return getPosition().then(function (position) {
    state.location = {
      lat: position.coords.latitude,
      lng: position.coords.longitude,
      tz: deviceTimeZone(),
      at: Date.now()
    };
    state.city = "auto";
    state.citySource = "auto";
    saveState();
    const near = nearestCity(state.location.lat, state.location.lng);
    loadPrayerTimes();
    if (near && near.km <= 120) {
      showToast("موقعك أقرب لـ" + near.city.n + " — المواقيت اتحسبت على " + near.city.n);
    } else {
      showToast("المواقيت اتحسبت على موقعك بالظبط");
    }
  }).catch(function () {
    state.citySource = state.lastCity ? "manual" : "fallback";
    saveState();
    const place = useFallbackCity();
    try {
      if (!sessionStorage.getItem("rp-geo-fallback-told")) {
        sessionStorage.setItem("rp-geo-fallback-told", "1");
        showGeoNotice(place.n);
      }
    } catch (e) {}
  });
}

const GEO_NOTICE_KEY = "rp-geo-notice-dismissed";

function hideGeoNotice() {
  const el = document.getElementById("geo-notice");
  if (el) el.remove();
}

function syncTabbarHeight() {
  try {
    const bar = document.getElementById("nav") || document.querySelector(".tabbar");
    if (!bar) return;
    const h = Math.max(bar.offsetHeight || 0, Math.round(window.innerHeight - bar.getBoundingClientRect().top));
    if (h > 0) document.documentElement.style.setProperty("--tabbar-real", h + "px");
  } catch (e) {}
}

function showGeoNotice(placeNameText) {
  try { if (localStorage.getItem(GEO_NOTICE_KEY) === "1") return; } catch (e) {}
  hideGeoNotice();
  syncTabbarHeight();
  const bar = document.createElement("div");
  bar.id = "geo-notice";
  bar.className = "geo-notice";
  bar.innerHTML = '<span class="geo-notice-txt">مش قادر أجيب موقعك — بنحسب على ' + escapeHtml(placeNameText) +
    '. تقدر تختار مدينتك من «حسابي».</span>' +
    '<button class="geo-notice-x" data-action="geo-notice-close" aria-label="إغلاق التنبيه">×</button>';
  /* جوّه الشاشة النشطة في أولها — سطر في تدفق الصفحة، مش طبقة فوق المحتوى */
  const host = document.getElementById("screen-" + (typeof currentScreen !== "undefined" ? currentScreen : "home"));
  if (host) {
    /* تحت الهيدر مباشرة (بعد عنوان الشاشة) — ملحوظ من غير ما يغطي حاجة */
    /* بين الهيدر وأول محتوى — عرض كامل، مش جوه صف العنوان */
    const firstCard = host.querySelector(".card, .ios-group, .qz-modes, .h2-table");
    if (firstCard && firstCard.parentNode === host) host.insertBefore(bar, firstCard);
    else if (firstCard && firstCard.parentNode) firstCard.parentNode.insertBefore(bar, firstCard);
    else host.insertBefore(bar, host.firstChild);
  }
  else document.body.appendChild(bar);
}

function resetGeoNotice() {
  try { localStorage.removeItem(GEO_NOTICE_KEY); } catch (e) {}
  hideGeoNotice();
}

function plannerMaghrib() {
  if (state.times && state.times.at && state.times.at.Maghrib) {
    return new Date(state.times.at.Maghrib);
  }
  const fallback = new Date();
  fallback.setHours(18, 0, 0, 0);
  return fallback;
}

function clockLabel(date) {
  return pad2(date.getHours()) + ":" + pad2(date.getMinutes());
}

function plannerBoundary() {
  const now = new Date();
  let at = plannerMaghrib();
  let name = TXT.planner.maghrib;
  let passed = false;
  if (at.getTime() <= now.getTime()) {
    const next = (typeof nextPrayer === "function") ? nextPrayer() : null;
    if (next && next.at && next.at.getTime() > now.getTime()) {
      at = next.at;
      name = next.name || prayerName(next.key);
    } else {
      passed = true;
    }
  }
  return { at: at, name: name, passed: passed };
}

function plannerText(template, name) {
  return String(template || "").replace("%B", name || TXT.planner.maghrib);
}

function plannerSubText() {
  return plannerText(TXT.more.plannerSub, plannerBoundary().name);
}

var plannerPlanCache = { key: null, plan: null };

function plannerPlanKey() {
  const remaining = plannerRemaining();
  const custom = plannerState().custom || [];
  const now = new Date();
  const minuteBucket = Math.floor(now.getMinutes() / 5);
  return [remaining.pagesLeft, remaining.adhkarLeft, remaining.deedsLeft,
    custom.map(function (t) { return t.id + ":" + t.m; }).join(","),
    now.getHours() + ":" + minuteBucket,
    String(plannerMaghrib && plannerMaghrib().getTime ? plannerMaghrib().getTime() : "")].join("|");
}

function buildPlanBlocks() {
  const key = plannerPlanKey();
  if (plannerPlanCache.key === key && plannerPlanCache.plan) return plannerPlanCache.plan;
  const plan = buildPlanBlocksUncached();
  plannerPlanCache = { key: key, plan: plan };
  return plan;
}

const PACE = { page: 3, adhkar: 10, deed: 6 };
const PLAN_MIN_BLOCK = 5;

function countByKind(tasks) {
  const out = {};
  tasks.forEach(function (task) { out[task.k] = (out[task.k] || 0) + 1; });
  return out;
}

function buildPlanBlocksUncached() {
  const remaining = plannerRemaining();
  const tasks = [];
  let i;
  for (i = 0; i < remaining.pagesLeft; i++) tasks.push({ k: "page", n: TXT.planner.pageTask, cost: PACE.page });
  for (i = 0; i < remaining.adhkarLeft; i++) tasks.push({ k: "adhkar", n: TXT.planner.adhkarTask, cost: PACE.adhkar });
  for (i = 0; i < remaining.deedsLeft; i++) tasks.push({ k: "deed", n: TXT.planner.deedTask, cost: PACE.deed });
  plannerState().custom.forEach(function (task) {
    tasks.push({ k: "custom", n: task.n, cost: Math.max(1, Number(task.m || 10)), id: task.id });
  });

  const now = new Date();
  const boundary = plannerBoundary();
  const maghrib = boundary.at;
  const windowLabel = boundary.name;
  const passed = boundary.passed;
  const available = passed ? 0 : Math.floor((maghrib.getTime() - now.getTime()) / 60000);
  const extra = {
    boundaryName: windowLabel,
    dropName: windowLabel,
    title: plannerText(TXT.planner.plan, windowLabel),
    introCopy: plannerText(TXT.planner.intro, windowLabel),
    tightCopy: plannerText(TXT.planner.noTime, windowLabel)
  };
  if (!tasks.length) return { blocks: [], dropped: 0, budgetLeft: available, hidden: 0, available: available, maghrib: maghrib, tight: false, windowLabel: windowLabel, passed: passed, boundaryName: extra.boundaryName, dropName: extra.dropName, title: extra.title, introCopy: extra.introCopy, tightCopy: extra.tightCopy };
  if (available < PLAN_MIN_BLOCK) return { blocks: [], dropped: tasks.length, droppedByKind: countByKind(tasks), budgetLeft: 0, hidden: 0, available: available, maghrib: maghrib, tight: true, notEnough: true, windowLabel: windowLabel, passed: passed, boundaryName: extra.boundaryName, dropName: extra.dropName, title: extra.title, introCopy: extra.introCopy, tightCopy: extra.tightCopy };

  const cursor = new Date(now.getTime());
  let budget = available;

  const blocks = [];
  const droppedByKind = {};
  tasks.forEach(function (task) {
    if (task.cost <= budget) {
      const start = new Date(cursor.getTime());
      cursor.setMinutes(cursor.getMinutes() + task.cost);
      budget -= task.cost;
      blocks.push({ k: task.k, n: task.n, id: task.id, minutes: task.cost, start: start, end: new Date(cursor.getTime()) });
    } else {
      droppedByKind[task.k] = (droppedByKind[task.k] || 0) + 1;
    }
  });
  const dropped = Object.keys(droppedByKind).reduce(function (a, k) { return a + droppedByKind[k]; }, 0);

  return {
    blocks: blocks,
    dropped: dropped,
    droppedByKind: droppedByKind,
    budgetLeft: budget,
    hidden: 0,
    available: available,
    maghrib: maghrib,
    tight: dropped > 0,
    windowLabel: windowLabel,
    passed: passed,
    boundaryName: extra.boundaryName,
    dropName: extra.dropName,
    title: extra.title,
    introCopy: extra.introCopy,
    tightCopy: extra.tightCopy
  };
}

/* حقل رقم من نوع number بيعرض أرقام لاتينية مهما عملت — فبنستخدم قايمة بأرقام عربية.
   قيمة الخيار نفسها فضلت رقم لاتيني، فالكود اللي بيقرأ ما اتغيّرش. */
function arNumberOptions(min, max, current) {
  const cur = Math.max(min, Math.min(max, Number(current) || 0));
  let out = "";
  for (let i = min; i <= max; i++) {
    out += '<option value="' + i + '"' + (i === cur ? " selected" : "") + ">" + arabicDigits(i) + "</option>";
  }
  return out;
}

function plannerGoalRow(label, value, id) {
  return '<div class="ios-row">' +
    '<span class="ios-row-label">' + label + "</span>" +
    '<select class="field num-field ios-row-input" id="' + id + '">' + arNumberOptions(0, 60, value) + "</select>" +
  "</div>";
}

function renderPlannerScreen() {
  ensureToday();
  const goals = plannerState().goals;
  const remaining = plannerRemaining();
  const plan = buildPlanBlocks();
  const done = plannerState().done;

  const merged = [];
  plan.blocks.forEach(function (block, index) {
    const key = block.k + "-" + index;
    const last = merged[merged.length - 1];
    if (last && last.k === block.k && !block.id) {
      last.count += 1;
      last.minutes += block.minutes;
      last.end = block.end;
      last.keys.push(key);
    } else {
      merged.push({ k: block.k, n: block.n, id: block.id, count: 1, minutes: block.minutes, start: block.start, end: block.end, keys: [key] });
    }
  });
  const arCount = function (n, forms) {
    const v = Number(n) || 0;
    if (v === 1) return forms[0];
    if (v === 2) return forms[1];
    if (v >= 3 && v <= 10) return arabicDigits(v) + " " + forms[2];
    return arabicDigits(v) + " " + forms[3];
  };
  const UNIT_FORMS = {
    page: ["صفحة قرآن", "صفحتين قرآن", "صفحات قرآن", "صفحة قرآن"],
    adhkar: ["ذكر", "ذكرين", "أذكار", "ذكر"],
    deed: ["عمل صالح", "عملين صالحين", "أعمال صالحة", "عمل صالح"]
  };
  const leftoverLine = function (plan) {
    const parts = [];
    ["page", "adhkar", "deed"].forEach(function (k) {
      const n = (plan.droppedByKind || {})[k] || 0;
      if (n) parts.push(arCount(n, UNIT_FORMS[k]));
    });
    const custom = (plan.droppedByKind || {}).custom || 0;
    if (custom) parts.push(arCount(custom, ["مهمة", "مهمتين", "مهام", "مهمة"]));
    if (!parts.length) return "";
    return "الباقي " + parts.join(" و") + " مش هيدخلوا قبل " + (plan.windowLabel || TXT.planner.maghrib) + ".";
  };
  const mergedLabel = function (row) {
    const forms = UNIT_FORMS[row.k];
    if (!forms) return row.n;
    return arCount(row.count, forms);
  };

  let blocks = "";
  merged.forEach(function (row) {
    const isDone = row.keys.every(function (k) { return !!done[k]; });
    const when = clockLabel(row.start) + " – " + clockLabel(row.end);
    blocks += '<div class="ios-row plan-row' + (isDone ? " done" : "") + '">' +
      '<span class="ios-row-label plan-what">' + escapeHtml(mergedLabel(row)) +
        ' <span class="muted tiny">' + arabicDigits(row.minutes) + " " + TXT.common.minute + "</span></span>" +
      '<bdi class="ios-row-value plan-when" dir="ltr">' + when + "</bdi>" +
      '<button class="check plan-check' + (isDone ? " on" : "") + '" data-action="plan-check" data-key="' +
        escapeHtml(row.keys.join(",")) + '">' + (isDone ? "✓" : "") + "</button>" +
    "</div>";
  });
  if (plan.hidden) {
    blocks += '<div class="ios-row"><span class="ios-row-label muted">' +
      fillTemplate(TXT.planner.more, { n: arabicDigits(plan.hidden) }) + "</span></div>";
  }
  if (!plan.blocks.length) {
    blocks = '<div class="ios-row"><span class="ios-row-label">' + TXT.planner.doneAll + "</span></div>";
  }

  let custom = "";
  if (plannerState().custom.length) {
    plannerState().custom.forEach(function (task) {
      custom += '<div class="ios-row">' +
        '<span class="ios-row-label" style="flex:1">' + escapeHtml(task.n) +
          ' <span class="muted tiny">' + arabicDigits(task.m) + " " + TXT.common.minute + "</span></span>" +
        '<button class="pill compact" data-action="plan-remove" data-id="' + escapeHtml(task.id) + '">' +
        TXT.planner.remove + "</button></div>";
    });
  }

  const pct = function (doneCount, goal) { return goal ? doneCount / goal * 100 : 100; };
  const remRow = function (label, left, doneCount, goal) {
    return '<div class="ios-row ios-row-stack">' +
      '<div class="row" style="width:100%"><span class="ios-row-label">' + label + "</span>" +
      '<span class="ios-row-value">' + arabicDigits(doneCount) + " من " + arabicDigits(Number(goal || 0)) + "</span></div>" +
      '<div class="row" style="width:100%"><span class="muted tiny">' + arabicDigits(left) + " " + TXT.planner.left + "</span></div>" +
      progressBar(pct(doneCount, goal)) +
    "</div>";
  };

  const boundaryName = plan.boundaryName || plannerBoundary().name || TXT.planner.maghrib;
  const planTitle = plan.title || plannerText(TXT.planner.plan, boundaryName);
  $("#screen-planner").innerHTML =
    sectionTitle(TXT.planner.title) +
    '<div class="card"><div class="muted small">' + (plan.introCopy || plannerText(TXT.planner.intro, boundaryName)) + "</div>" +
      '<div class="muted tiny mt">' + TXT.planner.editHint + "</div></div>" +
    '<div class="ios-group-title">' + TXT.planner.goals + "</div>" +
    '<div class="card" style="padding:0">' +
      plannerGoalRow(TXT.planner.quran, goals.quran, "plan-quran") +
      plannerGoalRow(TXT.planner.adhkar, goals.adhkar, "plan-adhkar") +
      plannerGoalRow(TXT.planner.deeds, goals.deeds, "plan-deeds") +
    "</div>" +
    '<div class="ios-group-title">' + TXT.planner.remaining + "</div>" +
    '<div class="card" style="padding:0">' +
      remRow(TXT.planner.quran, remaining.pagesLeft, remaining.pagesDone, goals.quran) +
      remRow(TXT.planner.adhkar, remaining.adhkarLeft, remaining.adhkarDone, goals.adhkar) +
      remRow(TXT.planner.deeds, remaining.deedsLeft, remaining.deedsDone, goals.deeds) +
    "</div>" +
    '<div class="card" style="padding:0">' +
      '<div class="row" style="padding:12px 12px 6px"><b>' + planTitle + "</b>" +
        '<span class="muted tiny">' + (plan.passed ? "الوقت خلص" : TXT.planner.until + " " + clockLabel(plan.maghrib)) + "</span></div>" +
      (plan.passed ? '<div class="muted small" style="padding:0 12px 8px">الوقت ده عدّى — الخطة الجديدة بتتظبط على ' +
        escapeHtml(plan.windowLabel || TXT.planner.maghrib) + "، ومفيش مهام بتتحط في وقت فات.</div>" : "") +
      (plan.notEnough ? '<div class="muted small" style="padding:0 12px 8px">' + TXT.planner.notEnough + "</div>" : "") +
      (plan.tight && !plan.notEnough && !plan.passed ? '<div class="muted tiny" style="padding:0 12px 8px">' + (plan.tightCopy || plannerText(TXT.planner.noTime, boundaryName)) + "</div>" : "") +
      (plan.dropped && !plan.notEnough ? '<div class="muted small" style="padding:0 12px 8px">' + leftoverLine(plan) + "</div>" : "") +
      blocks +
      '<button class="ios-row" data-action="plan-rebuild"><span class="ios-row-label">' + TXT.planner.rebuild + "</span></button>" +
    "</div>" +
    '<div class="ios-group-title">' + TXT.planner.addTask + "</div>" +
    '<div class="card" style="padding:0">' +
      '<div class="row plan-add-row">' +
        '<input class="field plan-add-name" id="plan-task-name" maxlength="30" placeholder="' + TXT.planner.taskPh + '">' +
        '<label class="plan-add-min"><select class="field plan-add-num" id="plan-task-minutes">' + arNumberOptions(5, 120, 15) + '</select><span class="muted tiny">' + TXT.planner.minutes + "</span></label>" +
      "</div>" +
      '<button class="ios-row" data-action="plan-add"><span class="ios-row-label">' + TXT.planner.add + "</span></button>" +
      (custom || "") +
    "</div>" +
    '<div class="muted tiny center">' + TXT.planner.gentle + "</div>";
}

function familyState() {
  if (!state.family || typeof state.family !== "object") {
    state.family = { on: false, name: "", code: "", members: [], active: "", progress: null, achievements: [], cheers: [] };
  }
  if (!Array.isArray(state.family.members)) state.family.members = [];
  if (!Array.isArray(state.family.achievements)) state.family.achievements = [];
  if (!Array.isArray(state.family.cheers)) state.family.cheers = [];
  if (!state.family.progress || typeof state.family.progress !== "object") {
    state.family.progress = { day: "", week: "", daily: {}, weekly: {}, days: [] };
  }
  if (!Array.isArray(state.family.progress.days)) state.family.progress.days = [];
  return state.family;
}

function familyProgress() {
  const family = familyState();
  const progress = family.progress;
  if (progress.day !== dateKey()) {
    progress.day = dateKey();
    progress.daily = {};
  }
  if (progress.week !== weekKey()) {
    progress.week = weekKey();
    progress.weekly = {};
    progress.days = [];
  }
  return progress;
}

function familyGoalValue(kind, goal) {
  const progress = familyProgress();
  if (goal.k === "days") return progress.days.length;
  const bucket = kind === "weekly" ? progress.weekly : progress.daily;
  const cell = bucket[goal.k];
  if (!cell) return 0;
  if (typeof cell === "object") return Number(cell.total || 0);
  return Number(cell || 0);
}

function familyMemberById(id) {
  const family = familyState();
  for (let i = 0; i < family.members.length; i++) {
    if (family.members[i].id === id) return family.members[i];
  }
  return null;
}

function bumpFamily(key, amount) {
  const family = familyState();
  if (!family.on) return;
  const progress = familyProgress();
  const step = Number(amount || 1);
  const memberId = family.active || (family.members[0] && family.members[0].id) || "";
  function add(bucket, goalKey) {
    if (!bucket[goalKey] || typeof bucket[goalKey] !== "object") bucket[goalKey] = { total: 0, by: {} };
    bucket[goalKey].total = Number(bucket[goalKey].total || 0) + step;
    if (memberId) bucket[goalKey].by[memberId] = Number(bucket[goalKey].by[memberId] || 0) + step;
  }
  add(progress.daily, key);
  if (key === "pages" || key === "deeds" || key === "kind") add(progress.weekly, key);
  if (progress.days.indexOf(dateKey()) < 0) progress.days.push(dateKey());
  saveState();
  checkFamilyAchievements();
}

function familyGoalDone(kind, goal) {
  return familyGoalValue(kind, goal) >= Number(goal.t || 0);
}

function checkFamilyAchievements() {
  const family = familyState();
  if (!family.on) return;
  const has = function (key) {
    for (let i = 0; i < family.achievements.length; i++) {
      if (family.achievements[i].k === key) return true;
    }
    return false;
  };
  const give = function (key) {
    if (has(key)) return;
    for (let i = 0; i < DATA.familyAchievements.length; i++) {
      if (DATA.familyAchievements[i].k === key) {
        family.achievements.push({ k: key, at: Date.now() });
        showToast(DATA.familyAchievements[i].n);
      }
    }
  };
  const allDaily = DATA.familyGoals.daily.every(function (goal) { return familyGoalDone("daily", goal); });
  if (allDaily) give("first");
  if (familyProgress().days.length >= 7) give("week");
  if (familyGoalValue("weekly", { k: "pages" }) >= 100) give("pages100");
  if (familyGoalValue("weekly", { k: "kind" }) >= 20) give("kind20");
  if (family.members.length >= 3) give("three");
  saveState();
}

const GOAL_UNIT_FORMS = {
  "صفحة": { one: "صفحة واحدة", two: "صفحتين", few: "صفحات", many: "صفحة" },
  "عمل": { one: "عمل واحد", two: "عملين", few: "أعمال", many: "عمل" },
  "مجموعة": { one: "مجموعة واحدة", two: "مجموعتين", few: "مجموعات", many: "مجموعة" },
  "ورد": { one: "ورد واحد", two: "وردين", few: "أوراد", many: "ورد" },
  "يوم": { one: "يوم واحد", two: "يومين", few: "أيام", many: "يوم" }
};
function arUnitPhrase(n, unit) {
  const forms = GOAL_UNIT_FORMS[unit] || { one: unit || "", two: unit || "", few: unit || "", many: unit || "" };
  const v = Number(n) || 0;
  if (v === 0) return arabicDigits(0) + " " + forms.many;
  if (v === 1) return forms.one;
  if (v === 2) return forms.two;
  if (v >= 3 && v <= 10) return arabicDigits(v) + " " + forms.few;
  return arabicDigits(v) + " " + forms.many;
}

function familyGoalRows(kind, goals) {
  let html = "";
  goals.forEach(function (goal) {
    const value = Math.min(familyGoalValue(kind, goal), goal.t);
    html += '<div class="goal-row"><div class="row"><span class="small">' + escapeHtml(goal.n) + "</span>" +
      '<span class="muted tiny">' + arUnitPhrase(value, goal.u) + " من " + arabicDigits(goal.t) + "</span></div>" +
      progressBar(goal.t ? value / goal.t * 100 : 0) + "</div>";
  });
  return html;
}

function familyMembersList() {
  const family = familyState();
  let html = "";
  family.members.forEach(function (member) {
    const active = member.id === family.active;
    html += '<div class="ios-row">' +
      '<span class="avatar">' + escapeHtml(member.name.slice(0, 2)) + "</span>" +
      '<span class="ios-row-label" style="flex:1">' + escapeHtml(member.name) +
        (active ? ' <span class="tag">' + TXT.family.you + "</span>" : "") + "</span>" +
      '<button class="pill compact' + (active ? " done" : "") + '" data-action="family-active" data-id="' +
        escapeHtml(member.id) + '">' + TXT.family.credit + "</button>" +
      '<button class="pill compact" data-action="family-remove" data-id="' + escapeHtml(member.id) + '" aria-label="شيل فرد" title="شيل فرد">✕</button>' +
      "</div>";
  });
  return html;
}

function familyAchievementsBoard() {
  const family = familyState();
  if (!family.achievements.length) return '<div class="muted small mt">' + TXT.family.noAchievements + "</div>";
  let html = '<div class="mt">';
  family.achievements.forEach(function (item) {
    let def = null;
    DATA.familyAchievements.forEach(function (candidate) { if (candidate.k === item.k) def = candidate; });
    if (!def) return;
    html += '<span class="badge-chip">🏅 ' + escapeHtml(def.n) + "</span>";
  });
  return html + "</div>";
}

function familyCheerFeed() {
  const family = familyState();
  if (!family.cheers.length) return '<div class="muted small mt">' + TXT.family.noCheers + "</div>";
  let html = "";
  family.cheers.slice(0, 6).forEach(function (cheer) {
    const when = new Date(cheer.at);
    html += '<div class="cheer">' + escapeHtml(cheer.text) +
      ' <span class="tiny">· ' + arabicDigits(pad2(when.getHours()) + ":" + pad2(when.getMinutes())) + "</span></div>";
  });
  return html;
}

var familyAuth = { tried: false, error: "" };
function friendlyName(name) {
  const text = String(name || "").trim();
  if (!text) return "حساب الجهاز";
  if (/^(ضيف|عضو)(\s|$)/.test(text)) return "بدون اسم";
  return text;
}

function familyAuthState() {
  if (!familyAuth || typeof familyAuth !== "object") familyAuth = { tried: false, error: "" };
  return familyAuth;
}

function renderFamilyScreen() {
  ensureToday();
  const family = familyState();

  if (!backendConfigured()) {
    $("#screen-family").innerHTML = sectionTitle(TXT.family.title) +
      '<div class="card"><b>العيلة محتاجة السيرفر</b>' +
      '<div class="muted small mt">العيلة والأعضاء والرسايل بيمشوا على السيرفر. حط العنوان والرمز من «حسابي ← الاتصال والمساعد».</div>' +
      '<button class="btn gold mt" data-action="go-screen" data-screen="account">افتح حسابي</button></div>';
    return;
  }

  const signed = !!(window.RPServer && RPServer.isSignedIn());
  if (!signed) {
    if (window.RPServer && !familyAuthState().tried) {
      familyAuthState().tried = true;
      RPServer.ensureAccount().then(function (res) {
        if (res.ok) renderFamilyScreen();
        else { familyAuthState().error = "مفيش نت دلوقتي — العيلة محتاجة اتصال."; renderFamilyScreen(); }
      });
    }
    $("#screen-family").innerHTML =
      sectionTitle(TXT.family.title) +
      '<div class="card"><div class="muted small">بنجهّز حساب الجهاز…</div>' +
        '<div class="muted tiny mt">العيلة والرسايل بتشتغل على حساب الجهاز ده، من غير أي تسجيل.</div>' +
        (familyAuthState().error ? '<div class="muted small mt">' + escapeHtml(familyAuthState().error) + "</div>" : "") +
      "</div>" +
      '<div class="card"><div class="muted small">الدخول برقم الموبايل لسه مش متاح — التحقق من الرقم محتاج نبعت كود على الموبايل، وده لسه مش متوصل.</div></div>';
    return;
  }
  const account = RPServer.me() || {};
  if (!backendConfigured()) {
    $("#screen-family").innerHTML = sectionTitle(TXT.family.title) +
      '<div class="card"><b>العائلة محتاجة السيرفر</b>' +
      '<div class="muted small mt">العيلة والأعضاء والرسايل بيمشوا على السيرفر. حط العنوان والرمز من «حسابي ← الاتصال والمساعد».</div>' +
      '<button class="btn gold mt" data-action="go-screen" data-screen="account">افتح حسابي</button></div>';
    return;
  }
  const nameCard = RPServer.needsName()
    ? '<div class="card"><b>اسمك إيه؟</b>' +
        '<div class="muted small">الاسم ده هو اللي هيظهر لأهل البيت في الأعضاء والرسايل.</div>' +
        '<input class="field mt" id="family-display-name" maxlength="24" placeholder="مثال: أحمد" value="' + escapeHtml((account.display_name && !/^(عضو|ضيف)(\s|$)/.test(account.display_name)) ? account.display_name : "") + '">' +
        '<button class="btn gold mt" style="width:100%" data-action="family-save-name">احفظ الاسم</button>' +
      "</div>"
    : "";
  if (!family.on) {
    $("#screen-family").innerHTML =
      sectionTitle(TXT.family.title) +
      nameCard +
      '<div class="card"><div class="row"><b>' + escapeHtml(account.display_name && !/^(ضيف|عضو)(\s|$)/.test(account.display_name) ? account.display_name : "حساب الجهاز") + "</b>" +
        '<span class="muted tiny" dir="ltr">' + escapeHtml(account.phone || "") + "</span></div>" +
        '<div class="muted small mt">العائلة والرسايل بقت على السيرفر — بتوصل للأجهزة التانية.</div></div>' +
      '<div class="card" style="padding:0">' +
        '<button class="ios-row" data-action="family-open-groups"><span class="ios-row-label">العائلات والرسايل</span><span class="ios-row-value muted tiny">افتح</span></button>' +
      "</div>" +
      '<div class="muted tiny center">العيلة والرسايل على حساب الجهاز ده. الكود بيتولّد على السيرفر، وكل فرد بينضم بكوده من جهازه.</div>' +
      '<div class="muted tiny center" style="color:#e0b76a">متسمحش بيانات المتصفح — العيلة هتضيع.</div>' +
      '<div class="muted tiny center">الدخول برقم الموبايل لسه مش متاح — التحقق من الرقم محتاج إرسال كود للموبايل، وده لسه مش متوصل.</div>';
    return;
  }

  $("#screen-family").innerHTML =
    sectionTitle(TXT.family.title) +
    '<div class="card">' +
      '<div class="row"><b>' + escapeHtml(family.name) + "</b>" +
        '<span class="muted tiny">' + arUnit(family.members.length, "member") + "</span></div>" +
      '<div class="muted tiny mt">' + TXT.family.codeLabel + "</div>" +
      '<div class="code-box">' + escapeHtml(family.code) + "</div>" +
      '<button class="ios-row" data-action="family-copy-code"><span class="ios-row-label">انسخ الكود</span>' +
        '<span class="ios-row-value muted tiny">للمشاركة اليدوية</span></button>' +
      '<div class="muted tiny center">' + TXT.family.codeHint + "</div>" +
    "</div>" +
    '<div class="card"><b>' + TXT.family.members + "</b>" + familyMembersList() +
      '<div class="row plan-add-row"><input class="field plan-add-name" id="family-member-name" maxlength="20" placeholder="' +
        TXT.family.memberNamePh + '">' +
        '<button class="btn" data-action="family-add">ضيف فرد من البيت</button></div>' +
    "</div>" +
    '<div class="card"><b>' + TXT.family.dailyGoals + "</b>" + familyGoalRows("daily", DATA.familyGoals.daily) +
      '<div class="chips mt">' +
        '<button class="pill" data-action="family-bump" data-key="pages">+ ' + TXT.planner.pages + "</button>" +
        '<button class="pill" data-action="family-bump" data-key="deeds">+ ' + TXT.planner.deedTask + "</button>" +
        '<button class="pill" data-action="family-bump" data-key="adhkar">+ ' + TXT.planner.adhkarTask + "</button>" +
        '<button class="pill" data-action="family-bump" data-key="kind">+ ' + TXT.charity.types.sadaqa + "</button>" +
      "</div>" +
    "</div>" +
    '<div class="card"><b>' + TXT.family.weeklyGoals + "</b>" + familyGoalRows("weekly", DATA.familyGoals.weekly) + "</div>" +
    '<div class="card"><b>' + TXT.family.achievements + "</b>" + familyAchievementsBoard() + "</div>" +
    '<div class="card"><b>' + TXT.family.cheers + "</b>" + familyCheerFeed() +
      '<button class="btn mt" style="width:100%" data-action="family-cheer">' + ico("heart") + " " + TXT.family.cheer + "</button>" +
    "</div>" +
    '<div class="card"><div class="muted tiny">' + TXT.family.privacy + "</div>" +
      '<button class="btn mt" style="width:100%" data-action="family-leave">' + TXT.family.leave + "</button></div>";
}

function createFamilyGroup() {
  const input = $("#family-name");
  const name = input ? String(input.value || "").trim().slice(0, 30) : "";
  if (!name) {
    showToast(TXT.family.needName);
    return;
  }
  const family = familyState();
  family.on = true;
  family.name = name;
  family.code = randomCode();
  family.members = [{ id: "m" + Date.now(), name: CONFIG.userName, at: Date.now() }];
  family.active = family.members[0].id;
  family.progress = { day: dateKey(), week: weekKey(), daily: {}, weekly: {}, days: [] };
  family.achievements = [];
  family.cheers = [];
  saveState();
  showToast(TXT.family.created + " · " + family.code);
  renderFamilyScreen();
}

function joinFamilyGroup() {
  const codeInput = $("#family-code");
  const nameInput = $("#family-join-name") || $("#family-member-name");
  const code = codeInput ? String(codeInput.value || "").trim().toUpperCase() : "";
  const name = nameInput ? String(nameInput.value || "").trim().slice(0, 20) : "";
  const family = familyState();
  if (!family.on || !family.code) {
    showToast(TXT.family.wrongCode);
    return;
  }
  if (code !== String(family.code).toUpperCase()) {
    showToast(TXT.family.wrongCode);
    return;
  }
  if (!name) {
    showToast(TXT.family.needName);
    return;
  }
  family.members.push({ id: "m" + Date.now() + Math.floor(Math.random() * 100), name: name, at: Date.now() });
  saveState();
  checkFamilyAchievements();
  showToast(TXT.family.joined);
  renderFamilyScreen();
}

function addFamilyMember() {
  const input = $("#family-member-name");
  const name = input ? String(input.value || "").trim().slice(0, 20) : "";
  if (!name) {
    showToast(TXT.family.needName);
    return;
  }
  const family = familyState();
  family.members.push({ id: "m" + Date.now() + Math.floor(Math.random() * 100), name: name, at: Date.now() });
  saveState();
  checkFamilyAchievements();
  showToast(TXT.family.memberAdded);
  renderFamilyScreen();
}

const ICO = {
  target:'<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3"/>',
  family:'<circle cx="9" cy="8" r="3"/><path d="M3 20a6 6 0 0 1 12 0"/><circle cx="17.5" cy="9.5" r="2.2"/><path d="M15 20a5 5 0 0 1 6.5-3.2"/>',
  book:'<path d="M4 5a2 2 0 0 1 2-2h5v18H6a2 2 0 0 1-2-2z"/><path d="M20 5a2 2 0 0 0-2-2h-5v18h5a2 2 0 0 0 2-2z"/>',
  calendar:'<rect x="4" y="6" width="16" height="14" rx="3"/><path d="M8 3v4M16 3v4M4 11h16"/>',
  robot:'<rect x="4" y="8" width="16" height="11" rx="3"/><circle cx="9" cy="13" r="1"/><circle cx="15" cy="13" r="1"/><path d="M12 4v4"/>',
  users:'<circle cx="9" cy="8" r="3"/><path d="M2.5 20a6.5 6.5 0 0 1 13 0"/><circle cx="17" cy="9.5" r="2.2"/><path d="M15.5 20a4.5 4.5 0 0 1 6-2.6"/>',
  person:'<circle cx="12" cy="8" r="3.5"/><path d="M5 20a7 7 0 0 1 14 0"/>',
  hands:'<path d="M12 20s-7-4.3-7-9a4 4 0 0 1 7-2.6A4 4 0 0 1 19 11c0 4.7-7 9-7 9z"/><path d="M8.5 12.5l2.5 2.5 4.5-4.5"/>',
  trophy:'<path d="M8 4h8v4a4 4 0 0 1-8 0z"/><path d="M8 6H5v1.5a3 3 0 0 0 3 3"/><path d="M16 6h3v1.5a3 3 0 0 1-3 3"/><path d="M12 12v4M9 20h6"/>',
  heart:'<path d="M12 20s-7-4.3-7-9a4 4 0 0 1 7-2.6A4 4 0 0 1 19 11c0 4.7-7 9-7 9z"/>',
  pin:'<path d="M12 21s7-6 7-11a7 7 0 1 0-14 0c0 5 7 11 7 11z"/><circle cx="12" cy="10" r="2.5"/>',
  beads:'<circle cx="12" cy="4.5" r="1.6"/><circle cx="18" cy="8" r="1.6"/><circle cx="20" cy="14" r="1.6"/><circle cx="12" cy="19.5" r="1.6"/><circle cx="4" cy="14" r="1.6"/><circle cx="6" cy="8" r="1.6"/>',
  food:'<path d="M4 12h16a8 8 0 0 1-16 0z"/><path d="M3 20h18"/>',
  phone:'<path d="M6 3h3l2 5-2 1a10 10 0 0 0 5 5l1-2 5 2v3a2 2 0 0 1-2 2A16 16 0 0 1 4 5a2 2 0 0 1 2-2z"/>',
  leaf:'<path d="M20 4c-8 0-14 4-14 10a6 6 0 0 0 6 6c6 0 8-8 8-16z"/><path d="M6 20L20 4"/>',
  star:'<path d="M12 3.6l2.6 5.3 5.9.9-4.3 4.1 1 5.8-5.2-2.7-5.2 2.7 1-5.8L3.5 9.8l5.9-.9z"/>',
  bell:'<path d="M6 9a6 6 0 1 1 12 0c0 4 1.6 5.4 2.2 6H3.8C4.4 14.4 6 13 6 9z"/><path d="M9.5 19a2.5 2.5 0 0 0 5 0"/>'
};
function ico(name) {
  const path = ICO[name];
  if (!path) return "";
  return '<svg class="ico" viewBox="0 0 24 24" aria-hidden="true">' + path + "</svg>";
}

function moreCard(icon, title, sub, screen) {
  return '<button class="more-card" data-action="go-screen" data-screen="' + screen + '">' +
    '<span class="more-icon">' + (ICO[icon] ? ico(icon) : ico("target")) + "</span>" +
    '<span style="flex:1"><span class="more-title">' + title + "</span>" +
      '<span class="more-sub">' + sub + "</span></span>" +
    '<span class="more-arrow">‹</span></button>';
}

function moreGroup(title, rows) {
  return '<div class="ios-group"><div class="ios-group-title">' + title + "</div>" +
    '<div class="ios-list">' + rows.join("") + "</div></div>";
}

let placeQuery = "";
let geoBusy = false;
let geoError = "";
let geoDone = "";

function placeSourceLabel() {
  if (state.citySource === "auto" && state.location) return "المواقيت محسوبة على موقعك بالظبط";
  if (state.citySource === "manual") return "اخترتها بنفسك — " + placeName();
  if (state.citySource === "fallback") return "موقعك مش متاح، فبنحسب على " + placeName() + " مؤقتًا";
  return "المواقيت محسوبة على " + placeName();
}

function useMyLocationNow() {
  if (geoBusy) return;
  geoBusy = true;
  geoError = "";
  geoDone = "";
  renderPlaceScreen();
  showToast("بحدد موقعك...");
  getPosition().then(function (position) {
    state.location = {
      lat: position.coords.latitude,
      lng: position.coords.longitude,
      tz: deviceTimeZone(),
      at: Date.now()
    };
    state.city = "auto";
    state.citySource = "auto";
    state.geoAsked = true;
    saveState();
    localStorage.removeItem(TIMES_KEY);
    state.times = null;
    geoBusy = false;
    const near = nearestCity(state.location.lat, state.location.lng);
    geoDone = near && near.km <= 120
      ? "لقيناك قريب من " + near.city.n + " — والمواقيت اتحسبت على موقعك بالظبط."
      : "موقعك اتحدد والمواقيت اتحسبت عليه.";
    loadPrayerTimes();
    try { renderHomeScreen(); } catch (e) {}
    renderPlaceScreen();
    showToast("المواقيت اتحسبت على موقعك");
  }).catch(function (error) {
    geoBusy = false;
    const code = error && error.code;
    geoError = code === 1
      ? "المتصفح رفض إذن الموقع. افتح إذن الموقع للتطبيق من إعدادات المتصفح (أيقونة القفل جنب العنوان) وبعدها جرّب تاني — أو اختار مدينتك من القايمة تحت."
      : code === 3
        ? "خد وقت طويل وما لقيناش موقعك. جرّب تاني أو اختار مدينتك من القايمة تحت."
        : "معرفناش نجيب موقعك دلوقتي. جرّب تاني أو اختار مدينتك من القايمة تحت.";
    renderPlaceScreen();
  });
}

function renderPlaceScreen() {
  const host = document.getElementById("screen-place");
  if (!host) return;
  const q = placeQuery.trim();
  const cities = CITY_TABLE.filter(function (c) {
    return !q || c.n.indexOf(q) >= 0;
  });
  const current = state.citySource === "manual" ? state.city : "auto";

  const status = geoBusy
    ? '<div class="ob-card"><b>بندوّر على موقعك…</b><div class="ob-note">لازم تسمح للمتصفح بالموقع، وده بياخد ثانية أو اتنين.</div></div>'
    : geoError
      ? '<div class="ob-card warn"><b>موقعك مش متاح</b><div class="ob-note">' + escapeHtml(geoError) + "</div></div>"
      : geoDone
        ? '<div class="ob-card ok"><b>تم ✓</b><div class="ob-note">' + escapeHtml(geoDone) + "</div></div>"
        : "";

  host.innerHTML = sectionTitle("المدينة") +
    '<div class="card">' +
      '<div class="row"><b>' + escapeHtml(placeName()) + "</b>" +
        '<span class="muted small">' + (state.citySource === "auto" ? "من موقعك" : state.citySource === "manual" ? "اختيارك" : "افتراضي") + "</span></div>" +
      '<div class="muted small mt">' + escapeHtml(placeSourceLabel()) + "</div>" +
      '<button class="btn gold" data-action="place-gps" style="width:100%;margin-top:12px"' + (geoBusy ? " disabled" : "") + ">" +
        (geoBusy ? "بحدد موقعك…" : "استخدم موقعي دلوقتي") + "</button>" +
      status +
    "</div>" +
    '<div class="card">' +
      '<b>اختار مدينتك</b>' +
      '<input class="qz-search" id="place-q" placeholder="دوّر على مدينة" value="' + escapeHtml(placeQuery) + '" data-place-field="q" style="margin-top:10px">' +
      '<div class="ob-list" style="margin-top:10px">' +
        '<button class="ob-city' + (current === "auto" ? " on" : "") + '" data-action="place-pick" data-city="auto">' +
          "<span>تلقائي — استخدم موقعي</span>" + (current === "auto" ? tickSvg() : "") + "</button>" +
        cities.map(function (c) {
          return '<button class="ob-city' + (current === c.n ? " on" : "") + '" data-action="place-pick" data-city="' + escapeHtml(c.n) + '">' +
            "<span>" + escapeHtml(c.n) + "</span>" + (current === c.n ? tickSvg() : "") + "</button>";
        }).join("") +
        (cities.length ? "" : '<div class="qz-empty">مفيش مدينة بالاسم ده</div>') +
      "</div>" +
      '<div class="muted tiny mt">المدينة بتغيّر مواقيت الأذان والسحور والإفطار. الاختيار بيتحفظ على جهازك.</div>' +
    "</div>";
}

document.addEventListener("input", function (ev) {
  const el = ev.target;
  if (el && el.getAttribute && el.getAttribute("data-place-field") === "q") {
    placeQuery = el.value || "";
    const host = document.getElementById("screen-place");
    if (host && currentScreen === "place") {
      const pos = el.selectionStart;
      renderPlaceScreen();
      const again = document.getElementById("place-q");
      if (again) { try { again.focus(); again.setSelectionRange(pos, pos); } catch (e) {} }
    }
  }
});

function renderJourneyScreen() {
  const box = $("#screen-journey");
  const rows = [
    ["pin", "المدينة", "المراحل الستة وشروط كل مرحلة", "city"],
    ["trophy", "التحديات", "الأعمال اليومية وأوسمة الفجر", "challenges"],
    ["calendar", "مساعد التنظيم", plannerSubText(), "planner"],
    ["book", "الختمة", "صفحاتك من المصحف — على جهازك", "khatma"],
    ["bell", "رفيق الذكر", "أذكار الصباح والمساء والتذكير", "dhikr"]
  ];
  box.innerHTML = sectionTitle(TXT.tabs.journey || "رحلتي") +
    '<div class="ios-group"><div class="ios-group-title">رحلتك الرمضانية</div><div class="ios-list">' +
    rows.map(function (r) { return moreCard(r[0], r[1], r[2], r[3]); }).join("") +
    "</div></div>";
}

function groupsEnabled() {
  try { return !RP_BACKEND.isDemo(); } catch (e) { return false; }
}

function screenHidden(screen) {
  if (!CONFIG.features.social && (screen === "groups" || screen === "family")) return true;
  return screen === "groups" && !groupsEnabled();
}

function renderMoreScreen() {
  ensureToday();
  $("#screen-more").innerHTML =
    sectionTitle(TXT.more.title) +
    moreGroup("أقسامك اليومية", [
      moreCard("book", TXT.more.daily, TXT.more.dailySub, "daily"),
      moreCard("hands", TXT.more.charity, TXT.more.charitySub, "charity"),
      (CONFIG.features.social ? moreCard("family", TXT.more.family, TXT.more.familySub, "family") : "")
    ]) +
    moreGroup("القرآن والصوت", [
      moreCard('<svg class="ico" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12a8 8 0 0 1 16 0"/><path d="M7.5 12a4.5 4.5 0 0 1 9 0"/><circle cx="12" cy="12" r="1.6"/><path d="M12 13.6V20"/></svg>',
        "إذاعة القرآن", "بث مباشر — محطات قرآن شغالة ٢٤ ساعة", "radio")
      ,
      moreCard('<svg class="ico" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 9v6h3l4 4V5L8 9z"/><path d="M16 9a4 4 0 0 1 0 6"/></svg>',
        "اختيار المؤذن", "صوت الأذان اللي تسمعه", "adhan")
    ]) +
    moreGroup("المساعدة والتواصل", [
      moreCard("robot", "المساعد الذكي", "بيجاوب من بيانات التطبيق، والأسئلة العامة من مساعد ذكي", "assistant")
    ].concat(groupsEnabled()
      ? (CONFIG.features.social ? [moreCard("users", "محادثة العيلة", "اعمل عيلة بكود، وأعضاء ومحادثة", "groups")] : [])
      : [])) +
    moreGroup("التطبيق", [
      moreCard("person", TXT.account.title, "النقاط والشارات ومواقيت الصلاة وإعدادات التطبيق", "account")
    ]) +
    installCard() +
    '<div class="muted tiny center mt">' + TXT.more.note + "</div>";
}

function moreHomeCard() {
  return '<div class="card"><div class="chips">' +
    "" +
    (CONFIG.features.social ? '<button class="pill" data-action="go-screen" data-screen="family">' + ico("family") + " " + TXT.more.family + "</button>" : "") +
    '<button class="pill" data-action="go-screen" data-screen="charity">' + ico("hands") + " " + TXT.more.charity + "</button>" +
    '<button class="pill" data-action="go-screen" data-screen="planner">' + ico("calendar") + " " + TXT.more.planner + "</button>" +    '<button class="pill" data-action="go-screen" data-screen="assistant">' + ico("robot") + " المساعد</button>" +    (CONFIG.features.social && groupsEnabled() ? '<button class="pill" data-action="go-screen" data-screen="groups">' + ico("users") + " العائلة</button>" : "") +


    "</div></div>";
}

function ensureStage2() {
  if (!state.daily || typeof state.daily !== "object") state.daily = { view: 0, saved: [] };
  if (!Array.isArray(state.daily.saved)) state.daily.saved = [];
  if (!state.charity || typeof state.charity !== "object") state.charity = { log: [], draft: {} };
  if (!Array.isArray(state.charity.log)) state.charity.log = [];
  if (!state.charity.draft || typeof state.charity.draft !== "object") state.charity.draft = {};
  if (!state.charity.draft.type) state.charity.draft.type = "sadaqa";
  if (!state.charity.draft.date) state.charity.draft.date = todayIso();
  if (!state.charity.draft.dateTouched && String(state.charity.draft.date) < todayIso()) {
    state.charity.draft.date = todayIso();
  }
  familyState();
  plannerState();
}

document.addEventListener("input", function (event) {
  const target = event.target;
  if (target.id === "charity-note") {
    state.charity.draft.note = target.value;
    saveState();
  }
  if (target.id === "charity-day" || target.id === "charity-month" || target.id === "charity-year") {
    setCharityDateFromFields();
  }
});

document.addEventListener("change", function (event) {
  const target = event.target;
  const goalIds = { "plan-quran": "quran", "plan-adhkar": "adhkar", "plan-deeds": "deeds" };
  if (goalIds[target.id]) {
    const value = Math.max(0, Math.min(60, Number(target.value) || 0));
    plannerState().goals[goalIds[target.id]] = value;
    saveState();
    renderPlannerScreen();
  }
});


const ASSIST_TXT = {
  title: "المساعد الذكي",
  sub: "بيانات التطبيق من غير نت · والأسئلة العامة من مساعد ذكي",
  intro: "أهلاً يا " + (state.userName || CONFIG.userName) + ". أنا مساعد رمضان بلس. أسئلة بياناتك — المواقيت، الورد والختمة، الأذكار، أعمال اليوم، النقاط والأوسمة، والمدينة — بيجاوبها من التطبيق من غير نت، وأي سؤال عام بروح أسأل مساعد ذكي.\nاسألني أو اختار من تحت.",
  noAnswer: "مش عندي إجابة للسؤال ده جوه التطبيق، ومش هخترع واحدة. بيجاوب على: المواقيت · الورد والختمة · الأذكار · أعمال اليوم · النقاط والأوسمة · المدينة · الفجر · باب الخير · الخطة · العائلة.",
  fatwa: "أنا مش عالم ومش بفتي. أسئلة الحكم والفتوى تسأل فيها عالم متخصص أو دار الإفتاء. اللي أقدر أساعدك فيه: مواقيت، ورد، أذكار، أعمال، نقاط، ومدينة التطبيق.",
  online: "__assist_online__",
  introNote: "أسئلة بياناتك (ورد، نقاط، مواقيت، أذكار، أعمال، مدينة، عائلات) بيجاوبها من التطبيق من غير نت، وأي سؤال عام بروح أسأل مساعد أونلاين.",
  chips: ["مواقيت الصلاة", "باقي كام صفحة", "نقاطي", "المدينة", "أعمال اليوم"]
};

function assistMode() {
  const st = assistState();
  return st.mode === "deep" ? "deep" : "normal";
}

function assistSetMode(mode) {
  const st = assistState();
  st.mode = mode === "deep" ? "deep" : "normal";
  saveState();
  renderAssistantScreen();
}

function assistState() {
  if (!state.assistant || typeof state.assistant !== "object") state.assistant = { history: [] };
  if (!Array.isArray(state.assistant.history)) state.assistant.history = [];
  return state.assistant;
}

function normalizeAr(text) {
  return String(text || "")
    .replace(/[\u064B-\u0652\u0670\u0640]/g, "")
    .replace(/[أإآٱ]/g, "ا")
    .replace(/ى/g, "ي")
    .replace(/ؤ/g, "و")
    .replace(/ئ/g, "ي")
    .replace(/ة/g, "ه")
    .replace(/[^\u0621-\u064A0-9a-zA-Z\s]/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .toLowerCase();
}

function assistHas(t, words) {
  for (let i = 0; i < words.length; i++) if (t.indexOf(words[i]) >= 0) return true;
  return false;
}

function clockText(date) {
  return pad2(date.getHours()) + ":" + pad2(date.getMinutes());
}

function dayWord(n) {
  if (n === 1) return "يوم";
  if (n === 2) return "يومين";
  if (n >= 3 && n <= 10) return "أيام";
  return "يومًا";
}

function humanMinutes(mins) {
  const m = Math.max(0, Math.round(mins));
  if (m < 60) return m + " دقيقة";
  const h = Math.floor(m / 60);
  const rest = m % 60;
  return h + " ساعة" + (rest ? " و" + rest + " دقيقة" : "");
}

function timesLine() {
  const times = state.times && state.times.today;
  if (!times) return "";
  let parts = [];
  COUNTED_PRAYERS.forEach(function (key) {
    if (times[key]) parts.push(prayerName(key) + " " + cleanTime(times[key]));
  });
  return parts.join(" · ");
}

function adhkarDoneCount(listKey, items) {
  let done = 0;
  for (let i = 0; i < items.length; i++) {
    if ((state.today.adhkar[listKey + "-" + i] || 0) >= items[i].n) done += 1;
  }
  return done;
}

const ASSIST_LOCAL_EXACT = [
  "وردي", "الورد", "ختمتي", "الختمه", "نقاطي", "رصيدي", "مستواي", "المستوي",
  "مواقيت", "المواقيت", "الاذكار", "اذكار الصباح", "اذكار المساء",
  "اعمال اليوم", "المهام", "المدينه", "المراحل", "العائلة", "باب الخير",
  "الخطه", "خطه اليوم", "السلام عليكم", "شكرا", "متشكر", "مين انت", "انت مين"
];

const ASSIST_LOCAL_PHRASES = [
  "وردي", "ورد النهارده", "ورد اليوم", "وردك", "هدف الورد", "الورد بتاعي",
  "باقي كام صفحه", "فاضل كام صفحه", "كام صفحه باقي", "كام صفحه قريت",
  "قريت كام صفحه", "ختمتي", "الختمه", "وصلت في الختمه", "صفحات الورد",
  "كام نقطه", "نقطي", "كام نقطه معايا", "نقاطي كام", "المستوي بتاعي",
  "مواقيت", "مواقيت الصلاه", "مواعيد الصلاه", "وقت الاذان", "الاذان",
  "امتي الصلاه", "الصلاه الجايه", "الصلاه القادمه", "ميعاد الصلاه",
  "باقي كام علي الاذان", "باقي كام علي الصلاه", "باقي كام للفطار",
  "الفطار امتي", "السحور امتي", "وقت الفطار", "وقت السحور", "الشروق امتي",
  "الفجر امتي", "الظهر امتي", "العصر امتي", "المغرب امتي", "العشاء امتي",
  "امتي الفجر", "امتي الظهر", "امتي العصر", "امتي المغرب", "امتي العشاء",
  "امتي الشروق", "امتي الاذان", "امتي الفطار", "امتي السحور",
  "باقي كام علي", "فاضل كام علي",
  "اذكار الصباح", "اذكار المساء", "اذكار النهارده", "الاذكار بتاعتي",
  "خلصت الاذكار", "عداد التسبيح", "كام تسبيحه", "تسبيح النهارده", "السبحه",
  "اعمال اليوم", "اعمال النهارده", "مهام النهارده", "المهام بتاعتي",
  "خلصت كام عمل",
  "المدينه", "مراحل المدينه", "مرحله المدينه", "فتحت كام مرحله", "المراحل",
  "الفوانيس", "فوانيسي",
  "العائلة", "عائلات", "عائلةي", "كود العائلة", "اعمل عائلة", "انضم لعائلة",
  "سجل الفجر", "رجال الفجر", "سجلت فجر", "تسجيل فجر", "وسام فجر", "اوسمه الفجر", "اوسمة الفجر",
  "باب الخير", "زكاه الفطر", "حاسبه الزكاه", "مساعد التنظيم", "خطه اليوم",
  "وضع رمضان", "الوضع الليلي", "الوضع النهاري", "التقويم الهجري", "النسخه الاحتياطيه"
];

const ASSIST_HOWTO_WORDS = ["ازاي", "إزاي", "طريقه", "طريقة", "فين", "بستخدم"];
const ASSIST_APP_WORDS = ["التطبيق", "الفجر", "الورد", "المدينه", "العائلة", "العائلة",
  "النسخه الاحتياطيه", "تصفير", "الزكاه", "الاذكار", "النقاط", "المواقيت",
  "المساعد", "الخطه", "التقويم", "الاشعارات", "الاعدادات", "الوضع"];

function assistSeq(text, phrase) {
  return (" " + text + " ").indexOf(" " + phrase + " ") >= 0;
}

function assistAnySeq(text, list) {
  for (let i = 0; i < list.length; i++) if (assistSeq(text, list[i])) return true;
  return false;
}

function assistIsLocalQuestion(text) {
  const t = normalizeAr(text);
  if (!t) return true;
  if (settingsFind(t)) return true;
  if (/اذان الصلوات|أذان الصلوات/.test(t)) return true;
  if (settingsFind(t)) return true;
  if (ASSIST_LOCAL_EXACT.indexOf(t) >= 0) return true;
  if (assistAnySeq(t, ASSIST_LOCAL_PHRASES)) return true;
  /* أسئلة التطبيق عارف إجابتها من بياناته: العدّاد والتاريخ والصلاة الجاية والورد */
  if (assistAnySeq(t, ["رمضان", "باقي", "فاضل", "يوم", "النهارده", "تاريخ", "هجري", "الصلاة الجاية",
                       "الصلاة القادمة", "الاذان", "امتى", "ورد", "الورد", "ختمة", "الختمة", "ختمتي", "وضع"])) return true;
  if (assistAnySeq(t, ASSIST_HOWTO_WORDS) && assistAnySeq(t, ASSIST_APP_WORDS)) return true;
  return false;
}


function cmdFold(text) {
  let out = "";
  const src = String(text || "");
  for (let i = 0; i < src.length; i++) {
    const c = src.charAt(i), code = src.charCodeAt(i);
    if ((code >= 0x064B && code <= 0x0652) || code === 0x0670 || (code >= 0x06D6 && code <= 0x06ED) || code === 0x0640) continue;
    if (c === "أ" || c === "إ" || c === "آ" || c === "ٱ") out += "ا";
    else if (c === "ى") out += "ي";
    else if (c === "ة") out += "ه";
    else if (c === "ؤ") out += "و";
    else if (c === "ئ") out += "ي";
    else out += c;
  }
  return out.replace(/[^\u0621-\u064A0-9\s]/g, " ").replace(/\s+/g, " ").trim();
}

const CMD_SCREENS = [
  { screen: "city", words: ["لعبه المدينه", "المدينه", "مدينتي", "المدينه الرمضانيه", "الفوانيس", "المراحل"] },
  { screen: "quran", words: ["القران", "المصحف", "المصحف الشريف", "الختمه"] },
  { screen: "worship", words: ["العبادات", "الاذكار", "السبحه", "التسابيح", "الزكاه", "التقويم"] },
  { screen: "challenges", words: ["التحديات", "الاعمال", "اعمال اليوم", "الاوسمه", "الشارات"] },
  { screen: "account", words: ["حسابي", "الاعدادات", "اعداداتي", "الضبط"] },
  { screen: "planner", words: ["المنظم", "التنظيم", "الخطه", "خطط"] },
  { screen: "charity", words: ["باب الخير", "الصدقه", "التبرع", "الخير"] },
  { screen: "daily", words: ["رساله اليوم", "رساله النهارده", "الرساله اليوميه"] },
  { screen: "assistant", words: ["المساعد", "الشات", "المحادثه"] },
  { screen: "more", words: ["المزيد", "القائمه"] },
  { screen: "dhikr", words: ["رفيق الذكر", "الذكر", "جدولي", "التذكيرات"] },
  { screen: "home", words: ["الرئيسيه", "الرئيسية", "البدايه", "اول الشاشه"] }
];

const CMD_VERBS = ["دخلني", "وديني", "خدني", "روح", "افتح", "فتح", "يلا", "عايز", "عاوز", "ابدا", "شغل", "انتقل", "خش", "ادخل"];

function cmdMatchScreen(t) {
  let best = null, bestLen = 0;
  CMD_SCREENS.forEach(function (entry) {
    if (screenHidden(entry.screen)) return;
    entry.words.forEach(function (w) {
      const word = cmdFold(w);
      if (!word) return;
      if (t.indexOf(word) >= 0 && word.length > bestLen) { best = entry.screen; bestLen = word.length; }
    });
  });
  return best;
}

function cmdScreenLabel(screen) {
  const map = { city: "لعبة المدينة", quran: "القرآن", worship: "العبادات", challenges: "التحديات", account: "حسابي",
    groups: "العائلة", family: "العائلة", planner: "المنظم", charity: "باب الخير", daily: "رسالة اليوم",
    assistant: "المساعد", more: "المزيد", dhikr: "رفيق الذكر", home: "الرئيسية" };
  return map[screen] || screen;
}

function assistCommand(question) {
  const t = cmdFold(question);
  if (!t || t.length > 90) return null;
  const hasVerb = CMD_VERBS.some(function (v) { return t.indexOf(cmdFold(v)) >= 0; });

  if (/سوره|سورة/.test(t) && /(شغل|سمعني|شغلي|ابدا)/.test(t)) {
    const surah = SURAH_NAMES.findIndex(function (name) { return t.indexOf(cmdFold(name)) >= 0; }) + 1;
    if (surah > 0) {
      let reciterName = null, reciterId = null;
      (window.DK_RECITERS || []).forEach(function (r) {
        if (cmdFold(r.name).split(" ").some(function (part) { return part.length > 3 && t.indexOf(part) >= 0; })) {
          reciterName = r.name; reciterId = r.id;
        }
      });
      showScreen("quran");
      if (window.DKQuran) {
        if (DKQuran.setPos) DKQuran.setPos({ surah: surah, ayah: 1 });
        else { DKQuran.state.surah = surah; DKQuran.state.ayah = 1; }
        DKQuran.state.mode = "audio";
        if (reciterId) DKQuran.state.reciter = reciterId;
        DKQuran.render();
      }
      return "بشغل سورة " + SURAH_NAMES[surah - 1] + (reciterName ? " بصوت " + reciterName : "") + " — من تاب القرآن.";
    }
  }

  if (/اذكار|ذكر/.test(t) && /صباح|مساء/.test(t)) {
    const kind = /صباح/.test(t) ? "morning" : "evening";
    showScreen("dhikr");
    if (window.Dhikr && Dhikr.ui) { try { Dhikr.ui.go(kind); } catch (e) {} }
    return "فتحت أذكار " + (kind === "morning" ? "الصباح" : "المساء") + " في رفيق الذكر.";
  }

  if (/الختمه|ختمتي|ختمه/.test(t) && !/سوره/.test(t)) {
    showScreen("quran");
    if (window.DKQuran) { DKQuran.state.mode = "home"; DKQuran.render(); }
    return "دي الختمة في تاب القرآن — بتكمّل من آخر صفحة وقفت عندها.";
  }

  const screen = cmdMatchScreen(t);
  if (screen && (hasVerb || t.split(" ").length <= 4)) {
    showScreen(screen);
    return "فتحت " + cmdScreenLabel(screen) + ".";
  }
  return null;
}

function assistRoute(question) {
  return assistIsLocalQuestion(question) ? "local" : "online";
}

const SETTINGS_INDEX = [
  { id: "method", group: "المواقيت والأذان", label: "طريقة الحساب", aliases: ["الحساب", "الهيئة", "طريقة الحساب", "حساب المواقيت"], action: "method" },
  { id: "school", group: "المواقيت والأذان", label: "مذهب العصر", aliases: ["مذهب العصر", "العصر"], action: "school" },
  { id: "adhanSound", group: "المواقيت والأذان", label: "صوت الأذان", aliases: ["صوت الاذان", "صوت الأذان"], action: "adhanSound" },
  { id: "preAdhan", group: "المواقيت والأذان", label: "تذكير قبل الأذان", aliases: ["تذكير قبل الاذان", "قبل الأذان"], action: "preAdhan" },
  { id: "preAdhanVoice", group: "المواقيت والأذان", label: "صوت ما قبل الأذان", aliases: ["صوت ما قبل الاذان"], action: "preAdhanVoice" },
  { id: "iqamaClip", group: "المواقيت والأذان", label: "مقطع الإقامة", aliases: ["مقطع الاقامه", "مقطع الإقامة"], action: "iqamaClip" },
  { id: "adhanPrayer", group: "المواقيت والأذان", label: "أذان كل صلاة (٥ صفوف)", aliases: ["اذان الصلوات", "اذان كل صلاه"], action: "adhanPrayer" },
  { id: "iqamaPrayer", group: "المواقيت والأذان", label: "إقامة كل صلاة (٥ صفوف)", aliases: ["اقامه كل صلاه", "إقامة كل صلاة"], action: "iqamaPrayer" },
  { id: "suhoor", group: "المواقيت والأذان", label: "إشعار السحور", aliases: ["اشعار السحور", "السحور"], action: "suhoor" },
  { id: "iftar", group: "المواقيت والأذان", label: "إشعار الإفطار", aliases: ["اشعار الافطار", "الفطار"], action: "iftar" },
  { id: "notifCenter", group: "المواقيت والأذان", label: "مركز الإشعارات", aliases: ["مركز الاشعارات", "الاشعارات", "الإشعارات"], action: "notifCenter" },
  { id: "openDhikr", group: "رفيق الذكر", label: "افتح رفيق الذكر", aliases: ["افتح رفيق الذكر"], action: "openDhikr" },
  { id: "morningOn", group: "رفيق الذكر", label: "أذكار الصباح في وقتها", aliases: ["اذكار الصباح", "تنبيه اذكار الصباح"], action: "morningOn" },
  { id: "morningOffset", group: "رفيق الذكر", label: "وقت أذكار الصباح", aliases: ["وقت اذكار الصباح", "وقت الصباح"], action: "morningOffset" },
  { id: "eveningOn", group: "رفيق الذكر", label: "أذكار المساء في وقتها", aliases: ["اذكار المساء", "تنبيه اذكار المساء"], action: "eveningOn" },
  { id: "eveningOffset", group: "رفيق الذكر", label: "وقت أذكار المساء", aliases: ["وقت اذكار المساء", "وقت المساء"], action: "eveningOffset" },
  { id: "periodicOn", group: "رفيق الذكر", label: "تنبيهات الذكر الدورية", aliases: ["تنبيهات الذكر", "التذكير الدوري", "كل ٣٠ دقيقة"], action: "periodicOn" },
  { id: "quranSize", group: "القرآن", label: "حجم خط المصحف", aliases: ["حجم الخط", "خط المصحف", "حجم خط المصحف"], action: "quranSize" },
  { id: "quranMode", group: "القرآن", label: "الوضع اللي بيفتح عليه", aliases: ["وضع القران", "يفتح على ايه"], action: "quranMode" },
  { id: "reciter", group: "القرآن", label: "القارئ", aliases: ["القارئ", "صوت القارئ", "القراء"], action: "reciter" },
  { id: "wrdGoal", group: "القرآن", label: "هدف الورد اليومي", aliases: ["هدف الورد", "الورد اليومي", "هدف الصفحات"], action: "wrdGoal" },
  { id: "wirdAlarm", group: "القرآن", label: "منبّه الورد", aliases: ["منبه الورد", "تنبيه الورد"], action: "wirdAlarm" },
  { id: "theme", group: "المظهر", label: "الثيم", aliases: ["الثيم", "الوضع الليلي", "النهاري", "الشكل"], action: "theme" },
  { id: "themeLayer", group: "المظهر", label: "طبقة الزجاج", aliases: ["طبقة الزجاج", "الزجاج", "midnight glass"], action: "themeLayer" },
  { id: "prayerCardShape", group: "المظهر", label: "شكل كارت المواقيت", aliases: ["شكل الكارت", "شكل كارت المواقيت"], action: "prayerCardShape" },
  { id: "appMode", group: "المظهر", label: "وضع التطبيق", aliases: ["وضع التطبيق", "المشاور"], action: "appMode" },
  { id: "notifPerm", group: "الإشعارات", label: "إذن الإشعارات", aliases: ["اذن الاشعارات", "صلاحية الاشعارات"], action: "notifPerm" },
  { id: "refreshTimes", group: "البيانات", label: "تحديث المواقيت", aliases: ["تحديث المواقيت", "احدث المواقيت"], action: "refreshTimes" },
  { id: "useLocation", group: "البيانات", label: "استخدم موقعي", aliases: ["موقعي", "الموقع", "الـgps"], action: "useLocation" },
  { id: "backup", group: "البيانات", label: "نسخة احتياطية", aliases: ["نسخة احتياطية", "نسخه احتياطيه", "backup"], action: "backup" },
  { id: "restore", group: "البيانات", label: "استرجاع نسخة احتياطية", aliases: ["استرجاع", "ارجاع النسخة"], action: "restore" },
  { id: "restoreUndo", group: "البيانات", label: "رجّع اللي كان", aliases: ["رجوع بعد الاسترجاع"], action: "restoreUndo" },
  { id: "resetData", group: "البيانات", label: "مسح البيانات", aliases: ["مسح البيانات", "تصفير", "reset"], action: "resetData" },
  { id: "about", group: "عن التطبيق", label: "المصادر والتراخيص", aliases: ["المصادر", "التراخيص"], action: "about" },
  { id: "appIndex", group: "عن التطبيق", label: "فهرس التطبيق", aliases: ["فهرس التطبيق", "فهرس"], action: "appIndex" }];

function settingsFind(t) {
  if (!t) return null;
  const q = normalizeAr(String(t));
  let best = null, bestLen = 0;
  SETTINGS_INDEX.forEach(function (row) {
    const keys = [row.label].concat(row.aliases || []);
    keys.forEach(function (k) {
      const nk = normalizeAr(k);
      if (nk && q.indexOf(nk) >= 0 && nk.length > bestLen) { best = row; bestLen = nk.length; }
    });
  });
  return best;
}

function settingsWhere(row) {
  return "«" + row.label + "» في «حسابي ← " + row.group + "».";
}


var SETTINGS_INDEX_CACHE = null;

function settingsIndex() {
  if (SETTINGS_INDEX_CACHE) return SETTINGS_INDEX_CACHE;
  var P = "حسابي ← المواقيت والأذان";
  var K = "حسابي ← رفيق الذكر";
  var Q = "حسابي ← القرآن";
  var M = "حسابي ← المظهر";
  var N = "حسابي ← الإشعارات";
  var D = "حسابي ← البيانات";
  var A = "حسابي ← عن التطبيق";
  var rows = [
    { id: "place", places: [P], label: "المدينة", aliases: ["المدينة", "البلد"], action: "go-screen", control: "value", valueKey: "place" },
    { id: "method", places: [P], label: "طريقة الحساب", aliases: ["طريقة الحساب", "الحساب", "الهيئة"], action: "method-pick", control: "value", valueKey: "method" },
    { id: "school", places: [P], label: "مذهب العصر", aliases: ["مذهب العصر"], action: "school-pick", control: "value", valueKey: "school" },
    { id: "adhanSound", places: [P], label: "صوت الأذان", aliases: ["صوت الأذان"], action: "toggle-adhan", control: "switch", valueKey: "adhanSound" },
    { id: "preAdhan", places: [P], label: "تذكير قبل الأذان", aliases: ["تذكير قبل الأذان"], action: "pre-adhan-pick", control: "value", valueKey: "preAdhan" },
    { id: "preAdhanVoice", places: [P], label: "صوت ما قبل الأذان", aliases: ["صوت ما قبل الأذان"], action: "pre-adhan-voice", control: "value", valueKey: "preAdhanVoice" },
    { id: "iqamaClip", places: [P], label: "مقطع الإقامة", aliases: ["مقطع الإقامة"], action: "iqama-clip", control: "value", valueKey: "iqamaClip" },
    { id: "suhoor", places: [P], label: "إشعار السحور", aliases: ["إشعار السحور", "السحور"], action: "toggle-suhoor", control: "switch", valueKey: "suhoor" },
    { id: "iftar", places: [P], label: "إشعار الإفطار", aliases: ["إشعار الإفطار", "الإفطار"], action: "toggle-iftar", control: "switch", valueKey: "iftar" },
    { id: "notifCenter", places: [P, "حسابي ← الإشعارات"], label: "مركز الإشعارات", aliases: ["مركز الإشعارات", "الإشعارات"], action: "notif-center", control: "action" },
    { id: "openDhikr", places: [K], label: "افتح رفيق الذكر", aliases: ["رفيق الذكر"], action: "go-dhikr", control: "action" },
    { id: "morningOn", places: [K], label: "أذكار الصباح في وقتها", aliases: ["أذكار الصباح"], action: "companion-adhkar", control: "switch", valueKey: "morningOn" },
    { id: "morningOffset", places: [K], label: "وقت أذكار الصباح", aliases: ["وقت أذكار الصباح"], action: "adhkar-offset-morning", control: "value", valueKey: "morningOffset" },
    { id: "eveningOn", places: [K], label: "أذكار المساء في وقتها", aliases: ["أذكار المساء"], action: "companion-adhkar", control: "switch", valueKey: "eveningOn" },
    { id: "eveningOffset", places: [K], label: "وقت أذكار المساء", aliases: ["وقت أذكار المساء"], action: "adhkar-offset-evening", control: "value", valueKey: "eveningOffset" },
    { id: "periodicOn", places: [K], label: "تنبيهات الذكر الدورية", aliases: ["تنبيهات الذكر", "التذكير الدوري"], action: "companion-periodic", control: "switch", valueKey: "periodicOn" },
    { id: "quranSize", places: [Q], label: "حجم خط المصحف", aliases: ["حجم خط المصحف", "حجم الخط"], action: "quran-size", control: "value", valueKey: "quranSize" },
    { id: "quranMode", places: [Q], label: "الوضع اللي بيفتح عليه", aliases: ["الوضع اللي بيفتح عليه"], action: "quran-mode", control: "value", valueKey: "quranMode" },
    { id: "reciter", places: [Q], label: "القارئ", aliases: ["القارئ", "القراء"], action: "quran-reciter", control: "value", valueKey: "reciter" },
    { id: "wrdGoal", places: [Q], label: "هدف الورد اليومي", aliases: ["هدف الورد", "الورد اليومي"], action: "wird-goal", control: "value", valueKey: "wrdGoal" },
    { id: "wirdAlarm", places: [Q], label: "منبّه الورد", aliases: ["منبه الورد"], action: "open-wird-alarm", control: "action" },
    { id: "theme", places: [M], label: "الثيم", aliases: ["الثيم", "الوضع الليلي"], action: "theme-picker", control: "value", valueKey: "theme" },
    { id: "themeLayer", places: [M], label: "طبقة الزجاج", aliases: ["طبقة الزجاج", "الزجاج"], action: "toggle-theme-layer", control: "switch", valueKey: "themeLayer" },
    { id: "prayerCardShape", places: [M], label: "شكل كارت المواقيت", aliases: ["شكل كارت المواقيت", "شكل الكارت"], action: "prayer-card-select", control: "value", valueKey: "prayerCardShape" },
    { id: "appMode", places: [M], label: "وضع التطبيق", aliases: ["وضع التطبيق", "وضع رمضان"], action: "mode-select", control: "value", valueKey: "appMode" },
    { id: "notifPerm", places: [N], label: "إذن الإشعارات", aliases: ["إذن الإشعارات"], action: "notif-permission", control: "state", valueKey: "notifPerm" },
    { id: "refreshTimes", places: [D], label: "تحديث المواقيت", aliases: ["تحديث المواقيت"], action: "refresh-times", control: "action" },
    { id: "useLocation", places: [D], label: "استخدم موقعي", aliases: ["استخدم موقعي", "موقعي"], action: "use-my-location", control: "action" },
    { id: "backup", places: [D], label: "نسخة احتياطية", aliases: ["نسخة احتياطية"], action: "backup", control: "action" },
    { id: "restore", places: [D], label: "استرجاع نسخة احتياطية", aliases: ["استرجاع"], action: "restore", control: "action" },
    { id: "restoreUndo", places: [D], label: "رجّع اللي كان", aliases: ["رجّع اللي كان"], action: "restore-undo", control: "action" },
    { id: "resetData", places: [D], label: "مسح البيانات", aliases: ["مسح البيانات", "تصفير"], action: "reset-data", control: "action" },
    { id: "about", places: [A], label: "المصادر والتراخيص", aliases: ["المصادر", "التراخيص"], action: "about-app", control: "action" },
    { id: "appIndex", places: [A], label: "فهرس التطبيق", aliases: ["فهرس التطبيق"], action: "app-index", control: "action" }
  ];
  COUNTED_PRAYERS.forEach(function (key) {
    rows.push({ id: "adhan-" + key, places: [P], label: "أذان " + prayerName(key), aliases: ["أذان " + prayerName(key)],
      action: "toggle-adhan-prayer", control: "switch", valueKey: "adhanPrayer", prayer: key });
    rows.push({ id: "iqama-" + key, places: [P], label: "إقامة " + prayerName(key), aliases: ["إقامة " + prayerName(key)],
      action: "iqama-" + key, control: "value", valueKey: "iqamaPrayer", prayer: key });
  });
  SETTINGS_INDEX_CACHE = rows;
  return rows;
}

function settingsFind(t) {
  if (!t) return null;
  const q = normalizeAr(String(t));
  if (!q) return null;
  let best = null, bestLen = 0;
  settingsIndex().forEach(function (row) {
    const keys = [row.label].concat(row.aliases || []);
    keys.forEach(function (k) {
      const nk = normalizeAr(k);
      if (nk && q.indexOf(nk) >= 0 && nk.length > bestLen) { best = row; bestLen = nk.length; }
    });
  });
  return best;
}

function settingsValue(row) {
  if (!row || !row.valueKey) return "";
  try {
    const L = accLabels();
    switch (row.valueKey) {
      case "place": return placeName();
      case "method": return methodParams(state.method).n;
      case "school": return L.schoolLabel;
      case "adhanSound": return state.adhanSound ? "مفعّل" : "مقفول";
      case "preAdhan": return L.preAdhanLabel;
      case "preAdhanVoice": return L.voiceLabel;
      case "iqamaClip": return L.clipLabel;
      case "suhoor": return state.suhoorAlert ? "مفعّل" : "مقفول";
      case "iftar": return state.iftarAlert ? "مفعّل" : "مقفول";
      case "morningOn": return L.morningOn ? "مفعّل" : "مقفول";
      case "eveningOn": return L.eveningOn ? "مفعّل" : "مقفول";
      case "periodicOn": return L.periodicOn ? "مفعّل" : "مقفول";
      case "morningOffset": return L.offsetLabel("morning", "الفجر");
      case "eveningOffset": return L.offsetLabel("evening", "العصر");
      case "quranSize": return L.qSizeLabel;
      case "quranMode": return L.qModeLabel;
      case "reciter": return L.qRecLabel;
      case "wrdGoal": return arabicDigits(Number(state.wrdGoal) || 4) + " صفحة";
      case "theme": return THEME_NAMES[state.theme] || "ليلي";
      case "themeLayer": return state.themeLayer !== "classic" ? "مفعّل" : "مقفول";
      case "prayerCardShape": return L.shapeLabel[state.prayerCardShape || "full"] || "كامل";
      case "appMode": return L.modeLabel[L.modeKey];
      case "notifPerm": return L.notifPermLabel;
      case "adhanPrayer": return state.adhanPrayers && state.adhanPrayers[row.prayer] ? "مفعّل" : "مقفول";
      case "iqamaPrayer": return L.iqamaLabel(row.prayer);
      default: return "";
    }
  } catch (e) { return ""; }
}

function settingsWhere(row) {
  const places = row.places || [];
  if (!places.length) return "";
  return "في «" + places[0] + "»" + (places.length > 1 ? " (وكمان في «" + places[1] + "»)" : "") + ".";
}

function settingsAnswer(row) {
  const val = settingsValue(row);
  let out = "«" + row.label + "»: " + (val || "—") + "\n" + settingsWhere(row);
  if (row.control === "state") out += "\nده بيتغيّر من إعدادات المتصفح مش من التطبيق.";
  else if (row.control === "switch" || row.control === "value") out += "\nاضغط الصف في «حسابي» وبدّله من هناك.";
  return out;
}

function assistHowTo(t) {
  if (/اذان الصلوات|أذان الصلوات/.test(String(t))) {
    return COUNTED_PRAYERS.map(function (k) {
      return prayerName(k) + ": " + (state.adhanPrayers && state.adhanPrayers[k] ? "مفعّل" : "مقفول");
    }).join(" · ") + "\nفي «حسابي ← المواقيت والأذان».";
  }
  const sIdx = settingsFind(t);
  if (sIdx) {
    const extra = /فين|مكان|ازاي اوصل|أوصل|اوصل/.test(String(t))
      ? "\nافتح «حسابي» وانزل لمجموعة «" + sIdx.group + "» — الصف اسمه «" + sIdx.label + "»."
      : "";
    return settingsWhere(sIdx) + extra;
  }
  if (assistSeq(t, "الفجر") || assistSeq(t, "فجر"))
    return "تسجيل الفجر من «الرئيسية»: زرار «سجّل فجر النهاردة» تحت كارت الفجر. الوسام بيطلع لوحده مع عدد الأيام.\nالتسجيل بأمانتك، والتطبيق مش بيتحقق من الصلاة.";
  if (assistAnySeq(t, ["العائلة", "العائلة"]))
    return groupsEnabled()
      ? "العائلة من «المزيد ← العائلة»: «اعمل عيلة» وتاخد كود، وتضيف أفراد البيت بالاسم من نفس الجهاز. الكود للمشاركة اليدوية بس — مفيش انضمام ولا مزامنة بين أجهزة."
      : "العائلة محتاجة عنوان السيرفر. حطّه من «حسابي ← الاتصال والمساعد»، وبعدها الأعضاء والرسايل بتوصل للأجهزة التانية.";
  if (assistAnySeq(t, ["المدينه", "المراحل", "الفوانيس"]))
    return "المدينة من «الرئيسية ← المدينة»: كل مرحلة بتفتح لما تكمّل اللي قبلها (ورد، أذكار، أعمال).";
  if (assistAnySeq(t, ["النسخه الاحتياطيه", "نسخه احتياطيه", "نسخه"]))
    return "النسخة الاحتياطية من «حسابي ← نزّل نسخة احتياطية»: بتاخد ملف بالبيانات، وترجّعها من نفس المكان.";
  if (assistAnySeq(t, ["تصفير", "امسح البيانات"]))
    return "تصفير البيانات من «حسابي ← تصفير البيانات». خد نسخة احتياطية الأول.";
  if (assistSeq(t, "الزكاه") || assistSeq(t, "زكاة"))
    return "حاسبة زكاة الفطر في «العبادات ← التقويم والزكاة»: عدد الأفراد × سعر الفرد. السعر تحدده دار الإفتاء كل سنة.";
  if (assistAnySeq(t, ["الاذكار", "اذكار"]))
    return "الأذكار في تبويب «الأذكار»: صباح ومساء وبعد الصلاة، وكل ذكر ليه عدّاد وبيتحفظ لوحده.";
  if (assistAnySeq(t, ["الورد", "الختمه"]))
    return "الورد من تبويب «القرآن»: تحدد هدف الصفحات، وكل صفحة بتتحسب لما تعلّم عليها، والختمة بتزيد لوحدها.";
  if (assistAnySeq(t, ["المواقيت", "الاذان"]))
    return "المواقيت بتتحسب على الجهاز من إحداثيات مدينتك، وتقدر تحدّثها من «حسابي ← تحديث المواقيت».";
  if (assistAnySeq(t, ["النقاط", "المستوي"]))
    return "النقاط في «حسابي»: كل صفحة وذكر وعمل بيضيفوا نقاط، والمستوى بيطلع لوحده.";
  if (assistSeq(t, "المساعد"))
    return "المساعد من «المزيد ← المساعد الذكي»: بيجاوب من بيانات التطبيق من غير نت، والأسئلة العامة بروح أسأل مساعد ذكي.";
  return "";
}

function assistIntroText() {
  const name = (state && state.userName) || CONFIG.userName || "";
  return String(ASSIST_TXT.intro).replace(/^أهلاً يا [^.]+\.[ ]?/, "أهلاً يا " + name + ". ");
}

function assistAnswer(question) {
  ensureToday();
  const t = normalizeAr(question);
  if (!t) return assistIntroText();
  const has = function (words) { return assistHas(t, words); };

  if (!assistIsLocalQuestion(question) && !/سوره|سورة|قرآن|قران|مصحف|تفسير|آية/.test(t)) return ASSIST_TXT.online;

  /* حالة الصلاة: «هل سجلت الفجر النهارده؟» → «لأ، لسه» أو «أيوه سجلت» */
  if (/(سجل|صليت|صليت|خلصت)/.test(t) && /(فجر|ظهر|عصر|مغرب|عشاء)/.test(t)) {
    const map = [["فجر", "Fajr"], ["ظهر", "Dhuhr"], ["عصر", "Asr"], ["مغرب", "Maghrib"], ["عشاء", "Isha"]];
    for (let i = 0; i < map.length; i++) {
      if (t.indexOf(map[i][0]) === -1) continue;
      const key = map[i][1];
      const done = !!(state.today && state.today.prayers && state.today.prayers[key]);
      const nm = { Fajr: "الفجر", Dhuhr: "الظهر", Asr: "العصر", Maghrib: "المغرب", Isha: "العشاء" }[key];
      return done ? ("أيوه، " + nm + " النهاردة متسجل.") : ("لأ، " + nm + " النهاردة لسه مش متسجل.");
    }
  }

  if (has(["حكم", "فتوي", "حرام", "حلال", "يجوز", "كفاره", "مكروه", "بدعه", "صحه الصيام", "يفطر"])) {
    return ASSIST_TXT.fatwa;
  }

  if (has(["السلام عليكم", "سلام عليكم", "اهلا", "هلا", "ازيك", "اخبارك", "صباح الخير", "مساء الخير"])) {
    return "وعليكم السلام ورحمة الله. أسألني عن المواقيت أو وردك أو نقاطك، وأنا أجاوب من بيانات التطبيق.";
  }

  if (has(["مين انت", "انت مين", "بتعمل ايه", "بتعرف تعمل", "تقدر تعمل", "ساعدني", "مساعده", "مساعدة", "بتفهم", "شات بوت", "chatgpt", "جي بي تي"])) {
    return "أنا مساعد رمضان بلس. بياناتك في التطبيق (المواقيت والصلاة الجاية · الورد والختمة · أذكار الصباح والمساء · أعمال اليوم · النقاط والمستوى · أوسمة الفجر · مراحل المدينة · باب الخير · خطة اليوم · العائلة) بيجاوبها محليًا، وأي سؤال عام بروح أسأله لمساعد أونلاين.\nمش شات بوت عام ومفيش مفتاح API عندي.";
  }

  const sHit = settingsFind(t);
  if (sHit) return settingsAnswer(sHit);

  if (assistAnySeq(t, ASSIST_HOWTO_WORDS)) {
    const howto = assistHowTo(t);
    if (howto) return howto;
  }

  if (has(["سجل الفجر", "رجال الفجر", "سجلت فجر", "تسجيل فجر", "سجل فجر", "وسام فجر", "ايام الفجر"])) {
    const days = (state.fajrDays || []).length;
    let next = null;
    DATA.fajrBadges.forEach(function (b) { if (!next && days < b.days) next = b; });
    return "سجلت الفجر " + days + " يوم" +
      (fajrStats().recordedToday ? "، والنهاردة كمان مسجل" : "، والنهاردة لسه مش مسجل") +
      (next ? ".\nأقرب وسام: " + next.name + " — باقي " + arUnit(next.days - days, "day") + "." : ".\nخدت كل أوسمة الفجر 🏅") +
      "\nالتسجيل بأمانتك، والتطبيق مش بيتحقق من الصلاة.";
  }

  if (/اذان الصلوات|أذان الصلوات/.test(t)) {
    return COUNTED_PRAYERS.map(function (k) {
      return prayerName(k) + ": " + (state.adhanPrayers && state.adhanPrayers[k] ? "مفعّل" : "مقفول");
    }).join(" · ") + "\nفي «حسابي ← المواقيت والأذان».";
  }

  if (has(["مواقيت", "ميعاد", "امتي", "امتي", "وقت الاذان", "اذان", "الصلاة الجايه", "الصلاة القادمه", "صلاه", "صلاة", "الفجر", "الظهر", "العصر", "المغرب", "العشاء", "الشروق", "فطار", "افطار", "سحور"])) {
    const next = nextPrayer();
    if (!next) {
      return "المواقيت لسه ما وصلتش. جرّب «تحديث المواقيت» من تبويب حسابي، أو اختار مدينتك هناك لو الموقع مقفول.";
    }
    const line = timesLine();
    const meal = (function () {
      const times = state.times && state.times.today;
      if (!times) return "";
      const maghrib = timeOnDate(times.Maghrib, 0);
      if (new Date() < maghrib) return "المغرب النهاردة " + cleanTime(times.Maghrib) + "، يعني فاضل " + humanMinutes((maghrib - Date.now()) / 60000) + " للإفطار.";
      return "الفجر بكرة " + cleanTime(state.times.tomorrowFajr) + "، والسحور قبله بـ" + CONFIG.suhoorMinutesBeforeFajr + " دقيقة.";
    })();
    return "الصلاة الجاية " + next.name + " الساعة " + clockText(next.at) +
      (next.tomorrow ? " (بكرة)" : "") + "، باقي " + humanMinutes((next.at - Date.now()) / 60000) + "." +
      (line ? "\nمواقيت النهاردة: " + line + "." : "") +
      (meal ? "\n" + meal : "") +
      "\nالمدينة: " + placeLabel() + ".";
  }

  if (has(["قران", "القران", "ورد", "صفحه", "صفحات", "ختمه", "ختمة", "جزء", "اجزاء", "سوره", "تلاوه"])) {
    const goal = Number(state.wrdGoal || CONFIG.wrdGoal);
    const pages = Number(state.today.wrdPages || 0);
    const left = Math.max(0, goal - pages);
    const khatma = Number(state.khatmaPages || 0);
    let out = "وردك النهاردة " + pages + " من " + goal + " صفحة";
    out += left > 0 ? "، باقي " + left + " صفحة." : " — خلصت ورد اليوم ✅";
    out += "\nالختمة: " + khatma + " من " + CONFIG.khatmaPages + " صفحة (باقي " +
      Math.max(0, CONFIG.khatmaPages - khatma) + ").";
    if (left > 0) out += "\nكل صفحة = " + CONFIG.points.quranPage + " نقاط. افتح تبويب القرآن وابدأ.";
    return out;
  }

  if (has(["اذكار", "ذكر", "السبحه", "سبحه", "تسبيح", "استغفار", "الصباح", "المساء"])) {
    const m = adhkarDoneCount("morning", DATA.morning);
    const e = adhkarDoneCount("evening", DATA.evening);
    const a = adhkarDoneCount("after", DATA.after);
    return "أذكار الصباح: " + arabicDigits(m) + " من " + arabicDigits(DATA.morning.length) + (state.today.adhkarDone.morning ? " ✅" : "") +
      ".\nأذكار المساء: " + arabicDigits(e) + " من " + arabicDigits(DATA.evening.length) + (state.today.adhkarDone.evening ? " ✅" : "") +
      ".\nأذكار بعد الصلاة: " + arabicDigits(a) + " من " + arabicDigits(DATA.after.length) + (state.today.adhkarDone.after ? " ✅" : "") + "." +
      "\nالسبحة النهاردة: " + state.today.tasbihToday + " تسبيحة.";
  }

  if (has(["اعمال", "عمل اليوم", "مهام", "تحدي", "تحديات", "المهام"])) {
    drawDailyDeeds();
    const total = state.today.deeds.length;
    const done = completedDeeds();
    let out = "أعمال النهاردة: " + done + " من " + total + ".";
    if (done >= total && total > 0) out += " خلصتهم كلهم ✅";
    else {
      const nextDeed = state.today.deeds.filter(function (idx) { return !state.today.deedsDone[idx]; })[0];
      if (nextDeed !== undefined) out += "\nاللي جاي: " + DATA.deeds[nextDeed] + ".";
    }
    return out;
  }

  /* أسئلة التطبيق عارف إجابتها — مفيش «مش عارف» فيها */
  if (has(["كام يوم", "كم يوم", "باقي على رمضان", "فاضل على رمضان", "رمضان بعد", "قد ايه على رمضان", "امتى رمضان"])) {
    const days = daysToRamadan();
    return days > 0
      ? "باقي " + arUnit(days, "day") + " على رمضان — يبدأ " + arabicDigits(ramadanStartLabel()) + "."
      : "إحنا في رمضان دلوقتي — " + (modeInfo().ramadan ? "ووضع رمضان شغال." : "");
  }

  if (has(["تاريخ النهارده", "النهارده كام", "تاريخ اليوم", "كام النهارده", "نهارده ايه", "هجري", "التاريخ الهجري"])) {
    const t = state.times || {};
    const g = new Date();
    const greg = arabicDigits(g.getDate()) + " " + (AR_MONTHS[g.getMonth()] || "") + " " + arabicDigits(g.getFullYear());
    return "النهاردة " + greg + (t.hijri ? "\nهجريًا: " + t.hijri : "") + ".";
  }

  if (has(["الصلاة الجاية", "الصلاة القادمة", "الاذان الجاي", "امتى الاذان", "باقي على الاذان", "الصلاة اللي جايه"])) {
    const np = nextPrayer();
    if (!np) return "لسه مفيش مواقيت محسوبة — افتح الشاشة الرئيسية وبعد لحظة اسألني تاني.";
    const mins = Math.max(0, Math.round((np.at.getTime() - Date.now()) / 60000));
    return "الصلاة الجاية " + np.name + (np.tomorrow ? " بكرة" : "") + " الساعة " + pcClock(np.at) +
      " — باقي " + arabicDigits(humanMinutes(mins)) + ".";
  }

  if (has(["وضع رمضان", "ورد", "الورد", "ختمة", "الختمة", "ختمتي", "وردي"])) {
    const mi = modeInfo();
    const done = Number(state.today && state.today.wrdPages) || 0;
    const goal = Number(state.wrdGoal) || 0;
    return (mi.ramadan ? "وضع رمضان شغال." : "وضع رمضان مقفول دلوقتي.") +
      "\nورد النهاردة: " + arabicDigits(done) + " من " + arabicDigits(goal) + " صفحة." +
      "\nالختمة: " + arabicDigits(Number(state.khatmaPages) || 0) + " من ٦٠٤ صفحة.";
  }

  if (has(["نقاط", "نقط", "رصيد", "مستوي", "مستوى", "درجه", "درجة"])) {
    const level = computeLevel();
    return "نقاطك " + arabicDigits(state.points) + " — مستوى «" + level.name + "»." +
      (level.remaining > 0 ? "\nباقي " + level.remaining + " نقطة للمستوى اللي بعده." : "\nأنت في أعلى مستوى") +
      "\nسلسلة الأيام: " + currentStreak() + ".";
  }

  if (has(["وسام", "اوسمه", "اوسمة", "شاره", "شارة", "انجاز", "انجازات"])) {
    const days = (state.fajrDays || []).length;
    let got = 0;
    DATA.fajrBadges.forEach(function (b) { if (days >= b.days) got += 1; });
    const level = computeLevel();
    return "أوسمة الفجر: " + arabicDigits(got) + " من " + arabicDigits(DATA.fajrBadges.length) + " (سجلت " + arUnit(days, "day") + ")." +
      "\nأوسمة المستويات: مستوى «" + level.name + "» من " + arabicDigits(DATA.levels.length) + "." +
      "\nشوفهم كلهم في تبويب التحديات وحسابي.";
  }

  if (has(["مدينه", "مدينة", "مرحله", "مرحلة", "مراحل", "فانوس", "فوانيس", "الخريطه", "خريطة"])) {
    const levels = CONFIG.city.levels;
    const unlocked = cityUnlockedCount();
    const stats = cityStats();
    let out = "المدينة: فتحت " + arabicDigits(unlocked) + " من " + arabicDigits(levels.length) + " مراحل.\nمرحلتك الحالية: «" +
      cityCurrentLevel().name + "».";
    if (unlocked < levels.length) {
      const need = levels[unlocked].need || {};
      const rows = Object.keys(need).map(function (key) {
        return cityNeedLabel(key) + " " + Math.min(stats[key] || 0, need[key]) + " من " + need[key];
      });
      out += "\nعشان تفتح «" + levels[unlocked].name + "»: " + rows.join(" · ") + ".";
    } else {
      out += "\nفتحت كل المراحل — ربنا يتقبل.";
    }
    return out + "\nالمراحل للتشجيع بس، مش مقياس للتقوى.";
  }

  if (has(["صدقه", "صدقة", "باب الخير", "خير", "تطوع", "اطعام"])) {
    const counts = charityCounts();
    return "سجلت " + counts.total + " عمل في باب الخير، منهم " + counts.month + " الشهر ده." +
      (counts.total ? "" : "\nلسه فاضي — تقدر تسجل أول عمل من «المزيد ← باب الخير».");
  }

  if (has(["تنظيم", "خطه", "خطة", "جدول", "ارتب", "انظم", "وقت فراغ"])) {
    const remaining = plannerRemaining();
    const maghrib = plannerMaghrib();
    const leftToMaghrib = (maghrib - Date.now()) / 60000;
    const maghribLine = leftToMaghrib > 0
      ? "المغرب " + clockText(maghrib) + "، وفاضل " + humanMinutes(leftToMaghrib) + " على الإفطار."
      : "المغرب عدّى النهاردة (" + clockText(maghrib) + ") — الباقي ده تقدر تعمله في أي وقت.";
    return "الباقي عليك النهاردة: " + remaining.pagesLeft + " صفحة قرآن · " +
      remaining.adhkarLeft + " أذكار · " + remaining.deedsLeft + " أعمال." +
      "\n" + maghribLine +
      "\nمساعد التنظيم بيرتّب الباقي في خطة — من «المزيد ← مساعد التنظيم».";
  }

  if (has(["عائلة", "عائلات", "مجموعه", "مجموعة", "شات", "رسايل", "رسائل", "كود"])) {
    if (RP_BACKEND.isDemo()) {
      return "العائلة بقت على السيرفر: بتعمل عيلة بكود، وتنضم بكود، والرسايل بتوصل للأعضاء على أجهزتهم.\nتلاقيها في «المزيد ← العائلة».";
    }
    return "العائلة متصلة بالسيرفر: اعمل عائلة وابعت الكود لأصحابك، والرسايل بتوصل بينكم.\nتلاقيها في «المزيد ← العائلة».";
  }

  if (has(["زكاه", "زكاة", "الفطره", "فطره"])) {
    return "حاسبة زكاة الفطر في «العبادات ← التقويم والزكاة»: تكتب عدد الأفراد وسعر الفرد، وهي تحسب الإجمالي.\nالسعر تحدده دار الإفتاء كل سنة، والتطبيق مش بيفترضه.";
  }

  if (has(["هجري", "التاريخ", "كام رمضان", "انهارده كام", "الشهر", "رمضان كام", "باقي كام يوم"])) {
    const hijri = state.hijri || hijriToday();
    const info = modeInfo();
    return "النهاردة " + hijriLabel(hijri) + ".\n" + (info.ramadan ? "وضع رمضان مفعّل." : info.sub) +
      "\nالتقويم الهجري بيتحسب على الجهاز (أم القرى).";
  }

  if (has(["وضع رمضان", "وضع التطبيق", "نهاري", "ليلي", "الوان", "الوضع"])) {
    const info = modeInfo();
    return (info.ramadan ? "وضع رمضان شغال: " : "وضع باقي السنة: ") + info.sub +
      "\nتقدر تثبّته يدوي من «حسابي ← وضع التطبيق»، وتغيّر الوضع النهاري من نفس الشاشة.";
  }

  if (has(["شكرا", "متشكر", "تسلم", "جزاك الله"])) {
    return "وإياك يا " + (state.userName || CONFIG.userName) + ". ربنا يتقبل منك. تحت أمرك في أي حاجة جوه التطبيق.";
  }

  return ASSIST_TXT.noAnswer;
}

function arabicDigitsInText(text) {
  return String(text == null ? "" : text).replace(/(\d+)/g, function (m) { return arabicDigits(m); });
}

function assistBubble(role, text, when, go) {
  const stamp = when ? new Date(when) : new Date();
  const goBtn = (go && go.label && role !== "me")
    ? '<button class="assist-go" data-action="assist-go" data-label="' + escapeHtml(go.label) + '">افتح «حسابي»</button>'
    : "";
  return '<div class="bubble ' + (role === "me" ? "me" : "bot") + '">' +
    escapeHtml(arabicDigitsInText(text)) + goBtn +
    '<small class="b-time">' + arabicDigits(pad2(stamp.getHours()) + ":" + pad2(stamp.getMinutes())) + "</small></div>";
}

function renderAssistantScreen() {
  ensureToday();
  const history = assistState().history;
  let feed = "";
  const freshIntro = assistIntroText();
  if (!history.length) {
    feed = assistBubble("bot", freshIntro, Date.now());
  } else {
    if (history[0] && history[0].role === "bot" && /أنا مساعد رمضان بلس/.test(history[0].text || "") &&
        history[0].text !== freshIntro) {
      history[0].text = freshIntro;
      saveState();
    }
    history.forEach(function (message) {
      feed += assistBubble(message.role, message.text, message.at, message.go);
    });
  }

  if (assistBusy) feed += assistBubble("bot", "بفكر... بجيب إجابة ومصادر لو موجودة.", Date.now());

  const mode = assistMode();
  const modeBar = '<div class="card" style="margin-top:10px"><div class="row"><b>وضع المساعد</b>' +
    '<span class="muted tiny">' + (mode === "deep" ? "بيدور ويستشهد" : "رد سريع") + "</span></div>" +
    '<div class="chips mt">' +
      '<button class="pill' + (mode === "normal" ? " done" : "") + '" data-action="assist-mode" data-mode="normal">وضع عادي</button>' +
      '<button class="pill' + (mode === "deep" ? " done" : "") + '" data-action="assist-mode" data-mode="deep">وضع تفكير عميق</button>' +
    "</div></div>";

  let chips = "";
  ASSIST_TXT.chips.forEach(function (chip) {
    chips += '<button class="pill" data-action="assist-ask" data-q="' + escapeHtml(chip) + '">' + escapeHtml(chip) + "</button>";
  });

  $("#screen-assistant").innerHTML =
    sectionTitle(ASSIST_TXT.title) +
    modeBar +
    '<div class="card assist-intro">' +
      '<div class="row"><div><div class="muted small">' + ASSIST_TXT.sub + "</div>" +
        '</div>' +
        '<span class="assist-badge">محلي · أونلاين</span></div>' +
      '<div class="muted tiny mt">' + (window.DKFIQH ? ("بيجاوب أسئلة الأحكام من مصادرها (صيام وصلاة وزكاة وطهارة)، واللي براها بيقولك تسأل عالم — مابيفتيش من نفسه.") : "بيجاوب من مصادر، ومش بيفتي — أسئلة الأحكام بيرفضها ويقولك تسأل عالم.") + '</div>' +
    "</div>" +
    '<div class="card chat-card"><div class="chat chat-scroll" id="assist-chat">' + feed + "</div>" +
      '<div class="chips mt">' + chips + "</div>" +
      '<div class="row mt"><span class="muted tiny">بيانات التطبيق محلية. الأسئلة العامة بتروح لمساعد ذكي، وإجابته مش فتوى.</span>' +
        '<button class="pill compact" data-action="assist-clear">مسح</button></div>' +
      '<div class="chat-bar">' +
        '<input class="field" id="assist-input" maxlength="160" placeholder="اكتب سؤالك..." value="' + escapeHtml((function(){ try { return localStorage.getItem("rp-assist-draft") || ""; } catch (e) { return ""; } })()) + '" ' +
          'enterkeyhint="send" autocomplete="off">' +
        '<button class="btn voice" id="assist-mic" data-action="assist-mic" aria-label="اسأل بصوتك" hidden>' +
          '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 4a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V7a3 3 0 0 1 3-3z"/><path d="M6 11a6 6 0 0 0 12 0"/><path d="M12 17v3"/></svg></button>' +
        '<button class="btn voice" id="assist-speak" data-action="assist-speak" aria-label="اسمع الرد" hidden>' +
          '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 10v4h3l4 4V6L7 10z"/><path d="M15 9a4 4 0 0 1 0 6"/><path d="M17.5 6.5a7.5 7.5 0 0 1 0 11"/></svg></button>' +
        '<button class="btn gold" data-action="assist-send">إرسال</button>' +
      "</div>" +
    "</div>";

  const box = $("#assist-chat");
  if (box) box.scrollTop = box.scrollHeight;
  fitAssistantScreen();
}

function fitAssistantScreen() {
  const screen = document.getElementById("screen-assistant");
  const nav = document.getElementById("nav");
  if (!screen || !nav) return;
  const top = screen.getBoundingClientRect().top;
  const bottom = nav.getBoundingClientRect().top;
  const height = Math.max(380, Math.round(bottom - top));
  screen.style.height = height + "px";
}

window.addEventListener("resize", function () {
  if (currentScreen === "assistant") fitAssistantScreen();
});

const ASSIST_PROXY = "/api/assist";

async function assistProxy(question, sources) {
  if (!ASSIST_PROXY) return null;
  const t0 = Date.now();
  try {
    const res = await fetch(ASSIST_PROXY, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        q: question + assistSourcesText(sources),
        sys: assistSystemPrompt(sources.length > 0)
      }),
      signal: AbortSignal.timeout(6000)   /* الموديل بياخد 1.1–1.5 ثانية عادةً؛ 6 ثواني سقف مش مذبحة */
    });
    const ms = Date.now() - t0;
    if (res.status === 429) { assistDiag.push({ path: "gemini", status: 429, ms }); return { busy: true }; }
    if (!res.ok) {
      let body = "";
      try { body = (await res.text()).slice(0, 200); } catch (e) {}
      assistDiag.push({ path: "gemini", status: res.status, ms, body });
      return null;
    }
    const data = await res.json();
    assistDiag.push({ path: "gemini", status: res.status, ms, model: data && data.model });
    if (data && data.text) return { text: String(data.text) };
  } catch (error) {
    assistDiag.push({ path: "gemini", status: 0, ms: Date.now() - t0, body: String(error).slice(0, 120) });
  }
  return null;
}

window.assistDiag = [];

const ASSIST_REMOTE = {
  post: "https://text.pollinations.ai/openai",
  get: "https://text.pollinations.ai/",
  model: "openai-fast",
  quran: "https://api.alquran.cloud/v1",
  cooldownMs: 45000,
  maxSources: 3
};

let assistBusy = false;
let assistNextAt = 0;

function assistNeedsOnline(answer) {
  return answer === ASSIST_TXT.online;
}

function assistSystemPrompt(hasSources) {
  if (assistMode() === "normal" && !hasSources) {
    return "مساعد «رمضان بلس». رد بالمصري في سطرين أو تلاتة، بسرعة، من غير مصادر ومن غير تأليف آيات أو أحاديث.";
  }
  let prompt = "مساعد «رمضان بلس». جاوب بالمصري، إجابة قصيرة في سطور، واختم بسطر «الخلاصة:». " +
    "ممنوع تأليف نص آية أو حديث.";
  if (hasSources) {
    prompt += " استخدم المصادر المرفقة لو ليها علاقة بالسؤال، وانسب كل نص لمصدره. " +
      "لو السؤال مش موجود فيها جاوب من معرفتك العامة من غير أي وسوم، ومتألّفش نص آية ولا حديث.";
  } else {
    prompt += " لو استشهدت بآية أو حديث اكتب بعده «(مش متحقق)».";
  }
  return prompt;
}

const ASSIST_STOP = ("ايه إيه يعني عن في من على اللي هو هي انا أنا انت إنت ازاي إزاي ليه امتى إمتى كام هل او أو ده دي دا يا " +
  "قولي قول افضل أفضل احسن أحسن حكم يجوز فضل معنى تفسير سورة سوره اية آية ايات آيات ربنا الله").split(" ");

function assistKeywords(question) {
  const clean = String(question || "")
    .replace(/[\u064B-\u0652\u0670]/g, "")
    .replace(/[^\u0621-\u064A\s]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
  const seen = {};
  return clean.split(" ").filter(function (word) {
    if (word.length < 4) return false;
    if (ASSIST_STOP.indexOf(word) !== -1) return false;
    if (seen[word]) return false;
    seen[word] = 1;
    return true;
  });
}

/* كلمات بتخلي السؤال «قرآني» فعلًا. «ايه» و«صفحة» و«جزء» اتشالوا:
   «ايه أهم أحداث غزوة بدر؟» كان بيتحوّل بحث آيات بسبب «ايه». */
const ASSIST_QURAN_WORDS = ["قرآن", "قران", "سورة", "سوره", "آية قرآنية", "تفسير", "مصحف", "آية رقم"];

function assistLooksQuran(question) {
  const t = String(question || "");
  return ASSIST_QURAN_WORDS.some(function (w) { return t.indexOf(w) !== -1; });
}

async function assistFetchSources(question) {
  if (!assistLooksQuran(question)) return [];
  const words = assistKeywords(question).slice(0, 2);
  if (!words.length) return [];
  const budget = 2000;

  function fetchWord(word) {
    const url = ASSIST_REMOTE.quran + "/search/" + encodeURIComponent(word) + "/all/quran-simple";
    return fetch(url, { signal: AbortSignal.timeout(budget) })
      .then(function (response) { return response.ok ? response.json() : null; })
      .then(function (data) {
        const matches = (data && data.data && data.data.matches) || [];
        return matches.slice(0, 4);
      })
      .catch(function () { return []; });
  }

  let timer = null;
  const budgetHit = new Promise(function (resolve) {
    timer = setTimeout(function () { resolve([]); }, budget);
  });
  const all = await Promise.race([Promise.all(words.map(fetchWord)), budgetHit]);
  clearTimeout(timer);

  const picked = [];
  (Array.isArray(all) ? all : []).forEach(function (matches) {
    matches.forEach(function (item) {
      if (picked.length >= ASSIST_REMOTE.maxSources) return;
      if (!item || !item.text || !item.surah || !item.numberInSurah) return;
      const ref = String(item.surah.name || "").replace(/^سُورَةُ\s*/, "") + " · " + item.numberInSurah;
      if (picked.some(function (p) { return p.ref === ref; })) return;
      picked.push({ kind: "quran", ref: ref, text: String(item.text) });
    });
  });
  return picked;
}

function assistSourcesText(sources) {
  if (!sources.length) return "";
  const lines = sources.map(function (source) {
    return "[" + (source.kind === "quran" ? "قرآن" : "حديث") + "] " + source.ref + "\n" + source.text;
  });
  return "\n\nالمصادر المتاحة (استخدمها واستشهد بيها):\n" + lines.join("\n\n");
}

function assistSourcesFooter(sources, answer) {
  if (!sources.length) return "";
  const body = String(answer || "");
  const ar2en = function (s) { return String(s).replace(/[٠-٩]/g, function (d) { return String("٠١٢٣٤٥٦٧٨٩".indexOf(d)); }); };
  /* أسماء المصادر جاية من الـAPI بالتشكيل («البَقَرَةِ») والرد بيكتبها من غير تشكيل —
     لازم نقارن من غير تشكيل، وإلا المصدر ما بيتنسّبش أبدًا */
  const bare = function (s) {
    return ar2en(String(s))
      .replace(/[\u064B-\u0652\u0670\u0640\u06D6-\u06ED]/g, "")
      .replace(/[أإآٱ]/g, "ا").replace(/ى/g, "ي").replace(/ة/g, "ه")
      .replace(/\s+/g, " ").trim();
  };
  const bodyB = bare(body);
  /* رقم لوحده مش استشهاد: لازم اسم المصدر، والرقم يبقى جنبه (أو المرجع كامل) */
  const used = sources.filter(function (source) {
    const parts = String(source.ref).split("·");
    const name = (parts[0] || "").trim();
    const number = (parts[1] || "").trim();
    if (!name) return false;
    const nameB = bare(name);
    const numB = number ? bare(number) : "";
    /* بنلف على كل مواضع اسم المصدر، والرقم لازم يبقى بحدود أرقام (٥ ما يطابقش ٢٥٥) */
    let from = 0, hit = false;
    while (true) {
      const at = bodyB.indexOf(nameB, from);
      if (at === -1) break;
      if (!numB) { hit = true; break; }
      const near = bodyB.slice(Math.max(0, at - 40), at + nameB.length + 40);
      const re = new RegExp("(^|[^0-9])" + numB.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + "([^0-9]|$)");
      if (re.test(near)) { hit = true; break; }
      from = at + nameB.length;
    }
    if (hit) return true;
    return bodyB.indexOf(bare(source.ref)) !== -1;
  });
  if (!used.length) return "";
  const refs = used.map(function (source) { return source.ref; });
  return "\n\nالمصادر: " + refs.join(" · ");
}

function assistClean(text) {
  return String(text || "")
    .replace(/^\s*\(مش من المصادر\)\s*/gm, "")
    .replace(/\*\*/g, "")
    .replace(/^#{1,6}\s*/gm, "")
    .replace(/^\s*[-*]\s+/gm, "• ")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

function arDigits(value) {
  return String(value).replace(/[0-9]/g, function (d) { return "٠١٢٣٤٥٦٧٨٩"[Number(d)]; });
}

function assistLimitMessage(remainMs) {
  return "الأسئلة العامة مسموح بيها سؤال واحد كل ٤٥ ثانية. استنى " +
    arDigits(Math.max(1, Math.ceil(remainMs / 1000))) + " ثانية وجرّب تاني — أسئلة التطبيق شغالة عادي في الوقت ده.";
}

function assistCooldownLeft() {
  return Math.max(0, Number(assistNextAt || 0) - Date.now());
}

async function assistRemote(question) {
  if (typeof navigator !== "undefined" && navigator.onLine === false) {
    return { error: "مفيش نت دلوقتي. أسئلة بيانات التطبيق شغالة بدون نت زي العادي، لكن الأسئلة العامة محتاجة اتصال." };
  }
  const now = Date.now();
  if (now < assistNextAt) {
    return { error: assistLimitMessage(assistNextAt - now) };
  }

  if (window.RPServer) {
    const viaServer = await RPServer.ask(question);
    if (viaServer && viaServer.ok && viaServer.data && viaServer.data.answer) {
      assistNextAt = Date.now() + ASSIST_REMOTE.cooldownMs;
      return { text: String(viaServer.data.answer) };
    }
    assistDiag.push({ path: "server", status: (viaServer && viaServer.error && viaServer.error.code) || "fail", ms: 0 });
  }

  const mode = assistMode();
  const sources = mode === "deep" ? await assistFetchSources(question) : [];

  const viaProxy = await assistProxy(question, sources);
  if (viaProxy && viaProxy.text) {
    assistNextAt = Date.now() + ASSIST_REMOTE.cooldownMs;   /* نفس القاعدة */
    return { text: assistClean(viaProxy.text) + assistSourcesFooter(sources, viaProxy.text) };
  }
  if (viaProxy && viaProxy.busy) {
    assistDiag.push({ path: "proxy", status: 429, ms: 0, note: "provider busy" });
  }

  const userContent = question + assistSourcesText(sources);

  const systemPrompt = assistSystemPrompt(sources.length > 0);
  let answer = "";
  let lastStatus = 0;
  let retryAfter = 0;
  let reachedServer = false;

  function noteWait(response) {
    const header = Number(response.headers.get("Retry-After") || 0);
    if (header > 0) retryAfter = Math.max(retryAfter, header * 1000);
  }

  async function tryPost(userText, withModel) {
    const body = {
      messages: [
        { role: "system", content: systemPrompt },
        { role: "user", content: userText }
      ],
      max_tokens: 700
    };
    if (withModel) body.model = ASSIST_REMOTE.model;
    let response = null;
    try {
      response = await fetch(ASSIST_REMOTE.post, {
        method: "POST",
        signal: AbortSignal.timeout(12000),
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(3000)
      });
    } catch (error) { return { status: 0, text: "" }; }
    reachedServer = true;
    if (response.status === 402 || response.status === 429) noteWait(response);
    if (!response.ok) return { status: response.status, text: "" };
    let data = null;
    try { data = await response.json(); } catch (error) { data = null; }
    const text = data && data.choices && data.choices[0] && data.choices[0].message
      ? String(data.choices[0].message.content || "").trim()
      : "";
    return { status: response.status, text: text };
  }

  const plan = [
    { text: userContent, model: true },
    { text: question, model: false }
  ];
  for (let i = 0; i < plan.length && !answer; i++) {
    if (lastStatus === 402 || lastStatus === 429) break;
    const attempt = await tryPost(plan[i].text, plan[i].model);
    answer = attempt.text;
    if (!answer && attempt.status) lastStatus = attempt.status;
  }

  for (let g = 0; g < 2 && !answer; g++) {
    if (lastStatus === 402 || lastStatus === 429) break;
    try {
      const getUrl = ASSIST_REMOTE.get + encodeURIComponent(String(question).slice(0, 120)) +
        "?model=" + encodeURIComponent(ASSIST_REMOTE.model);
      const fallback = await fetch(getUrl, { signal: AbortSignal.timeout(3000) });
      if (fallback.ok) {
        const text = String(await fallback.text() || "").trim();
        if (text && text.charAt(0) !== "{") answer = text;
      } else {
        lastStatus = fallback.status;
        noteWait(fallback);
      }
    } catch (error) { /* جرّب تاني */ }
  }

  if (!answer && (lastStatus === 402 || lastStatus === 429)) {
    if (sources.length) {
      let text = "المساعد الأونلاين مشغول دلوقتي، بس دي الآيات اللي ليها علاقة بسؤالك من نص القرآن:\n";
      text += sources.map(function (item) { return "• " + item.ref + "\n" + item.text; }).join("\n\n");
      return { text: text };
    }
    return { error: "المساعد الأونلاين مشغول دلوقتي (الخدمة المجانية بترفض الطلبات). أسئلة التطبيق شغالة عادي — جرّب سؤالك تاني بعد شوية." };
  }

  if (!answer) {
    if (sources.length) {
      let text = "المساعد الأونلاين مش رادّ دلوقتي، بس دي الآيات اللي ليها علاقة بسؤالك من نص القرآن:\n";
      text += sources.map(function (item) { return "• " + item.ref + "\n" + item.text; }).join("\n\n");
      text += "\n\n(النص منقول من المصدر، ومش تفسير.)";
      return { text: text };
    }
    if (!reachedServer) return { error: "الأسئلة العامة مش متاحة دلوقتي (مفيش اتصال بالخدمة)، بس أقدر أساعدك في التطبيق: المواقيت، الأذكار، القرآن، الختمة، والأذان." };
    return { error: "الأسئلة العامة مش متاحة دلوقتي، بس أقدر أساعدك في التطبيق: المواقيت، الأذكار، القرآن، الختمة، والأذان." };
  }

  assistNextAt = Date.now() + ASSIST_REMOTE.cooldownMs;
  return { text: assistClean(answer) + assistSourcesFooter(sources, answer) };
}

const SURAH_NAMES = "الفاتحة|البقرة|آل عمران|النساء|المائدة|الأنعام|الأعراف|الأنفال|التوبة|يونس|هود|يوسف|الرعد|إبراهيم|الحجر|النحل|الإسراء|الكهف|مريم|طه|الأنبياء|الحج|المؤمنون|النور|الفرقان|الشعراء|النمل|القصص|العنكبوت|الروم|لقمان|السجدة|الأحزاب|سبأ|فاطر|يس|الصافات|ص|الزمر|غافر|فصلت|الشورى|الزخرف|الدخان|الجاثية|الأحقاف|محمد|الفتح|الحجرات|ق|الذاريات|الطور|النجم|القمر|الرحمن|الواقعة|الحديد|المجادلة|الحشر|الممتحنة|الصف|الجمعة|المنافقون|التغابن|الطلاق|التحريم|الملك|القلم|الحاقة|المعارج|نوح|الجن|المزمل|المدثر|القيامة|الإنسان|المرسلات|النبأ|النازعات|عبس|التكوير|الانفطار|المطففين|الانشقاق|البروج|الطارق|الأعلى|الغاشية|الفجر|البلد|الشمس|الليل|الضحى|الشرح|التين|العلق|القدر|البينة|الزلزلة|العاديات|القارعة|التكاثر|العصر|الهمزة|الفيل|قريش|الماعون|الكوثر|الكافرون|النصر|المسد|الإخلاص|الفلق|الناس".split("|");

function arNormalize(text) {
  return String(text || "")
    .replace(/[\u064B-\u0652\u0670\u0640]/g, "")
    .replace(/[أإآٱ]/g, "ا")
    .replace(/ى/g, "ي")
    .replace(/ة/g, "ه")
    .replace(/\s+/g, " ")
    .trim();
}

function findSurahNumber(text) {
  const clean = arNormalize(text);
  /* مطابقة كلمة كاملة — «افتح» كانت بتحتوي «فتح» فبتفتح سورة الفتح */
  const exact = function (word) {
    if (!word) return 0;
    for (let i = 0; i < SURAH_NAMES.length; i++) {
      const full = arNormalize(SURAH_NAMES[i]);
      const bare = full.replace(/^ال/, "");
      if (word === full || word === bare) return i + 1;
    }
    return 0;
  };
  const after = clean.match(/(?:سوره|سورة)\s+(?:رقم\s*)?([\u0621-\u064A]+)/);
  if (after) { const n = exact(after[1]); if (n) return n; }
  const words = clean.split(/\s+/);
  for (let w = 0; w < words.length; w++) { const n = exact(words[w]); if (n) return n; }
  const digits = clean.match(/(?:سوره|سورة)\s*(?:رقم\s*)?(\d{1,3})/);
  if (digits) {
    const n = Number(digits[1]);
    if (n >= 1 && n <= 114) return n;
  }
  return 0;
}

const ASSIST_SCREENS = [
  { keys: ["الرئيسيه", "الرئيسية", "هوم"], screen: "home", label: "الرئيسية" },
  { keys: ["القرآن", "القران", "المصحف", "الورد"], screen: "quran", label: "القرآن" },
  { keys: ["العبادات", "الاذكار", "الأذكار", "السبحه", "السبحة"], screen: "worship", label: "العبادات" },
  { keys: ["المدينه", "المدينة"], screen: "city", label: "المدينة" },
  { keys: ["المزيد"], screen: "more", label: "المزيد" },
  { keys: ["التحديات", "التحدي"], screen: "challenges", label: "التحديات" },
  { keys: ["حسابي", "الاعدادات", "الإعدادات"], screen: "account", label: "حسابي" },
  { keys: ["باب الخير", "الصدقات", "الصدقه"], screen: "charity", label: "باب الخير" },
  { keys: ["المساعد"], screen: "assistant", label: "المساعد" },
  { keys: ["رساله اليوم", "رسالة اليوم"], screen: "daily", label: "رسالة اليوم" },
  { keys: ["المنظم", "مساعد التنظيم", "الخطه", "الخطة"], screen: "planner", label: "مساعد التنظيم" }
];

function highlightAyah(number) {
  const target = document.getElementById("ayah-" + number);
  if (!target) return false;
  target.classList.add("hl");
  target.scrollIntoView({ block: "center" });
  setTimeout(function () { target.classList.remove("hl"); }, 9000);
  return true;
}

function assistRunCommand(text) {
  const raw = String(text || "").trim();
  const clean = arNormalize(raw);
  if (!clean) return null;

  if (/سوره|سورة/.test(clean) && (/افتح|روح|اذهب|وديني|اعرض|عرض|اقرا|اقرأ|اقرالي/.test(clean) || clean.split(/\s+/).length <= 4)) {
    const number = findSurahNumber(clean);
    if (number) {
      const ayahMatch = clean.match(/(?:الايه|آيه|ايه)\s*(\d{1,3})/);
      const ayah = ayahMatch ? Number(ayahMatch[1]) : 0;
      showScreen("quran");
      /* نفس الشاشة اللي التطبيق بيسّميه «المصحف» — مش محرّك تاني */
      if (window.DKQuran && typeof DKQuran.openSurah === "function") {
        DKQuran.openSurah(number, ayah || 1);
      } else {
        openSurah(number, ayah || undefined);
      }
      const name = SURAH_NAMES[number - 1];
      if (ayah) setTimeout(function () { highlightAyah(ayah); }, 1200);
      return { reply: "فتحت سورة " + name + (ayah ? " وعلّمت الآية " + ayah + " بخط أصفر." : ".") };
    }
    /* الرد ده جوه فرع السورة بس — أي كلام تاني يكمّل عادي */
    return { reply: "مش لاقي سورة بالاسم ده. اكتب الاسم كامل، مثال: «افتح سورة الكوثر»." };
  }

  if (/الثيم|المظهر|الوضع/.test(clean) && /ليل|نهار|هادئ|هادي|غير|غيّر|بدل|خلي/.test(clean)) {
    let theme = "";
    if (/هادئ|هادي/.test(clean)) theme = "calm";
    else if (/نهار/.test(clean)) theme = "light";
    else if (/ليل/.test(clean)) theme = "dark";
    if (theme) {
      state.theme = theme;
      applyTheme();
      saveState();
      renderCurrentScreen();
      return { reply: "غيّرت الثيم لـ«" + THEME_NAMES[theme] + "»." };
    }
  }

  if (/ضيف|اضف|أضف|زود/.test(clean) && /مهمه|مهمة|مهام/.test(clean)) {
    const nameMatch = raw.match(/(?:ضيف|اضف|أضف|زود)\s*(?:مهمه|مهمة|مهام)\s*(.+)$/);
    const taskName = nameMatch ? nameMatch[1].replace(/\s*لمدة.*$/, "").trim().slice(0, 30) : "";
    if (taskName) {
      const minutesMatch = clean.match(/لمده\s*(\d{1,3})/);
      const minutes = minutesMatch ? Math.max(5, Math.min(120, Number(minutesMatch[1]))) : 15;
      const plan = plannerState();
      plan.custom.push({ id: "t" + Date.now(), n: taskName, m: minutes });
      saveState();
      if (currentScreen === "planner") renderPlannerScreen();
      return { reply: "ضفت «" + taskName + "» للخطة (" + minutes + " دقيقة). تلاقيها في «مساعد التنظيم»." };
    }
  }

  if (/سجلت الفجر|سجل الفجر|اسجل الفجر/.test(clean)) {
    if (state.today.prayers && state.today.prayers.fajr) return { reply: "فجر النهاردة مسجل بالفعل." };
    handleAction("record-fajr", document.body);
    return { reply: "سجلت فجر النهاردة. ربنا يتقبل." };
  }

  if (/الاشعارات|إشعارات/.test(clean) && /فعل|شغل|اطلب|طلب/.test(clean)) {
    askNotificationPermission();
    return { reply: "بطلب إذن الإشعارات من المتصفح — اقبل لو عايز التنبيهات." };
  }

  if (/نسخه احتياطيه|نسخة احتياطية|باكلب|backup/.test(clean)) {
    handleAction("backup", document.body);
    return { reply: "عملت نسخة احتياطية ونزّلتها على جهازك." };
  }

  if (/افتح|روح|وديني|انتقل/.test(clean)) {
    for (let i = 0; i < ASSIST_SCREENS.length; i++) {
      const item = ASSIST_SCREENS[i];
      if (screenHidden(item.screen)) continue;
      for (let k = 0; k < item.keys.length; k++) {
        if (clean.indexOf(arNormalize(item.keys[k])) !== -1) {
          showScreen(item.screen);
          return { reply: "فتحت «" + item.label + "»." };
        }
      }
    }
  }

  if (/سوره|سورة/.test(cmdFold(raw)) && /شغل|سمعني|شغلي|ابدا|ابدأ|بدا/.test(cmdFold(raw))) {
    const foldedS = cmdFold(raw);
    const surahIndex = SURAH_NAMES.findIndex(function (name) { return foldedS.indexOf(cmdFold(name)) >= 0; });
    if (surahIndex >= 0) {
      let reciterId = null, reciterName = null;
      (window.DK_RECITERS || []).forEach(function (r) {
        const parts = cmdFold(r.name).split(" ").filter(function (x) { return x.length > 3; });
        if (parts.some(function (part) { return foldedS.indexOf(part) >= 0; })) { reciterId = r.id; reciterName = r.name; }
      });
      const surahNo = surahIndex + 1;
      const surahLabel = SURAH_NAMES[surahIndex] + (reciterName ? " بصوت " + reciterName : "");
      showScreen("quran");
      let started = false;
      if (window.DKQuran) {
        try {
          if (DKQuran.setPos) DKQuran.setPos({ surah: surahNo, ayah: 1 });
          else { DKQuran.state.surah = surahNo; DKQuran.state.ayah = 1; }
          DKQuran.state.mode = "audio";
          DKQuran.state.audioImage = DKQuran.state.audioImage || "none";
          if (reciterId) DKQuran.state.reciter = reciterId;
          DKQuran.render();
          const el = DKQuran.audioEl ? DKQuran.audioEl() : null;
          if (el && !el.isConnected) { el.setAttribute("data-role", "quran-audio"); document.body.appendChild(el); }
          started = !!DKQuran.playAyah(surahNo, 1);
        } catch (e) { started = false; }
      }
      const verifySurah = function () {
        const el0 = (window.DKQuran && DKQuran.audioEl) ? DKQuran.audioEl() : null;
        let settled = false;
        const finish = function (ok) {
          if (settled) return;
          settled = true;
          if (ok) { showQuranNowPlaying(surahIndex); return; }
          {
            const hist = assistState().history;
            hist.push({ role: "bot", text: "مقدرتش أشغّل صوت سورة " + SURAH_NAMES[surahIndex] +
              " — يمكن النت أو مصدر التلاوة مش رادّ. افتح السورة من تاب القرآن وجرّب تاني.", at: Date.now() });
            saveState();
            renderAssistantEverywhere();
            showToast("الصوت مشتغلش");
          }
        };
        if (!el0) { finish(false); return; }
        if (el0.paused === false) { finish(true); return; }
        el0.addEventListener("playing", function () { finish(true); }, { once: true });
        el0.addEventListener("error", function () { finish(false); }, { once: true });
        setTimeout(function () {
          if (el0 && (el0.currentTime > 0 || el0.readyState > 2)) { finish(true); return; }
          if (el0 && el0.readyState === 0 && el0.networkState === 3) { finish(false); return; }
          showToast("بنجهّز الصوت…");
        }, 12000);
      };
      if (!started) return { reply: "مقدرتش أشغّل سورة " + SURAH_NAMES[surahIndex] + " — جرّب من تاب القرآن." };
      return { reply: "بشغل سورة " + surahLabel + ".", verify: verifySurah };
    }
  }

  /* حالة الصلاة: «هل سجلت الفجر؟» → رد مباشر، مش مواقيت */
  if (/سجل|صليت|صليت/.test(clean) && /فجر|ظهر|عصر|مغرب|عشاء/.test(clean)) {
    const map = { "فجر": "Fajr", "ظهر": "Dhuhr", "عصر": "Asr", "مغرب": "Maghrib", "عشاء": "Isha" };
    let key = "";
    Object.keys(map).forEach(function (k) { if (clean.indexOf(k) !== -1) key = map[k]; });
    if (key) {
      const done = !!(state.today && state.today.prayers && state.today.prayers[key]);
      const nm = { Fajr: "الفجر", Dhuhr: "الظهر", Asr: "العصر", Maghrib: "المغرب", Isha: "العشاء" }[key];
      return { reply: done ? ("أيوه، " + nm + " النهاردة متسجل.") : ("لأ، " + nm + " النهاردة لسه مش متسجل.") };
    }
  }

  if (/اذكار|ذكر/.test(cmdFold(raw)) && /صباح|مساء/.test(cmdFold(raw)) && /افتح|وديني|دخلني|يلا|عايز|عاوز|شغل|روح/.test(cmdFold(raw))) {
    const kind = /صباح/.test(cmdFold(raw)) ? "morning" : "evening";
    showScreen("dhikr");
    if (window.Dhikr && Dhikr.ui) { try { Dhikr.ui.go(kind); } catch (e) {} }
    return { reply: "فتحت أذكار " + (kind === "morning" ? "الصباح" : "المساء") + "." };
  }

  const folded = cmdFold(raw);
  const navScreen = cmdMatchScreen(folded);
  const navVerb = /دخلني|وديني|خدني|روح|افتح|فتح|يلا|انتقل|خش|ادخل|عايز|عاوز|شوف/.test(folded);
  if (navScreen && (navVerb || folded.split(" ").filter(Boolean).length <= 4)) {
    showScreen(navScreen);
    return { reply: "فتحت " + cmdScreenLabel(navScreen) + "." };
  }

  return null;
}

function renderAssistantEverywhere() {
  try { if (currentScreen === "assistant") renderAssistantScreen(); } catch (error) {}
  /* ردود المساعد بتتحقن كنص جاهز — فالفورماتر لازم يعدي عليها كمان */
  try { arDigitsDom(document.getElementById("screen-assistant") || document.body); } catch (error) {}
  try { if (document.getElementById("assist-sheet")) renderAssistantScreen(); } catch (error) {}
  try {
    if (document.getElementById("assist-chat")) renderAssistantScreen();
  } catch (error) {}
}

document.addEventListener("input", function (ev) {
  const el = ev.target;
  if (!el || el.id !== "assist-input") return;
  try {
    const prev = localStorage.getItem("rp-assist-draft") || "";
    const now = el.value || "";
    /* لو فيه مسودة قديمة والجديد اتكتب فوقها: نحفظ القديمة في خانة تانية بدل ما تضيع */
    if (prev && now && now !== prev && prev.indexOf(now) !== 0 && now.indexOf(prev) !== 0) {
      localStorage.setItem("rp-assist-draft-prev", prev);
    }
    localStorage.setItem("rp-assist-draft", now);
  } catch (e) {}
}, true);

function assistSend(text) {
  const question = String(text || "").trim().slice(0, 160);
  if (!question || assistBusy) return;
  const box = $("#assist-input");
  if (box) box.value = "";
  try { localStorage.removeItem("rp-assist-draft"); } catch (e) {}
  const history = assistState().history;
  history.push({ role: "me", text: question, at: Date.now() });

  /* سؤال ≠ أمر: «هل سجلت الفجر؟» ما تسجلش فجر، و«ازاي أعمل نسخة؟» ما تنزّلش ملف.
     الأمر بيتنفّذ بس لو الصيغة صيغة أمر (فعل في الأول) والسؤال مش سؤال. */
  /* \b في JS مبني على \w الإنجليزي، فمفيش حدّ كلمة بين حرف عربي ومسافة —
     الشرط القديم ما كانش بيطابق أبدًا. بنستخدم مسافة/نهاية سطر بدله. */
  const qNorm = arNormalize(question);
  const isQuestion = /^(هل|ازاي|إزاي|كيف|ايه|إيه|متى|امتى|امتي|ليه|لماذا|مين|فين|كام|كم)(\s|$)/.test(qNorm) ||
    /[?؟]\s*$/.test(question);
  /* الأمر بس لو الجملة بتبدأ بفعل أمر — غير كده الجملة الاسمية تروح مسار الإجابة */
  const startsWithImperative = /^(افتح|اقرا|اقرأ|اقرألي|اقرالي|شغل|سجل|اعرض|روح|ابدا|ابدأ|اقفل|نزل|نزّل|غير|غيّر|ضيف|زوّد|وديني|دخلني|عرض)(\s|$)/.test(qNorm);
  /* «سورة الكوثر» لوحدها أمر مفهوم — مش جملة اسمية عامة */
  const bareSurah = /(^|\s)(سوره|سورة)\s+[\u0621-\u064A]{2,}/.test(qNorm);
  const command = (isQuestion || (!startsWithImperative && !bareSurah)) ? null : assistRunCommand(question);
  if (command && command.reply) {
    history.push({ role: "bot", text: command.reply, at: Date.now() });
    if (history.length > 60) history.splice(0, history.length - 60);
    saveState();
    renderAssistantEverywhere();
    if (typeof command.verify === "function") { try { command.verify(); } catch (e) {} }
    return;
  }

  const appOwnedQ = /(مواقيت|وقت الصلاه|وقت الصلاة|الاذان|الأذان|الورد|الختمه|الختمة|الاذكار|الأذكار|نقاطي|النقاط|الودجت|الاشعارات|الإشعارات)/.test(String(question || ""));
  /* مساعد الأحكام: مجموعة صغيرة متحقَّق منها، كل مسألة بمصدرها، وبتشتغل من غير نت
     (نفس الكود جوه التطبيق وفي المتصفح). اللي برا المجموعة مابيروحش للموديل عشان
     مفيش حكم مخترع — بيرجع لرد آمن يقول «محتاجة شيخ». */
  if (window.DKFIQH && !appOwnedQ) {
    const fiqh = DKFIQH.ask(question);
    if (fiqh) {
      history.push({ role: "bot", text: fiqh.text, at: Date.now() });
      if (history.length > 60) history.splice(0, history.length - 60);
      saveState();
      renderAssistantEverywhere();
      return;
    }
    if (DKFIQH.looksRuling(question)) {
      history.push({ role: "bot", text: DKFIQH.fallback, at: Date.now() });
      if (history.length > 60) history.splice(0, history.length - 60);
      saveState();
      renderAssistantEverywhere();
      return;
    }
  }

  const appOwned = /(مواقيت|وقت الصلاه|وقت الصلاة|الاذان|الأذان|الورد|الختمه|الختمة|الاذكار|الأذكار|نقاطي|النقاط|الودجت|الاشعارات|الإشعارات)/.test(String(question || ""));
  if (window.FaithAsk && FaithAsk.looksReligious(question) && !appOwned) {
    history.push({ role: "bot", text: "بدوّر في المصادر…", at: Date.now(), busy: true });
    saveState();
    renderAssistantEverywhere();
    FaithAsk.ask(question).then(function (answer) {
      const h = assistState().history;
      for (let i = h.length - 1; i >= 0; i--) { if (h[i].busy) { h.splice(i, 1); break; } }
      h.push({ role: "bot", text: answer, at: Date.now() });
      if (h.length > 60) h.splice(0, h.length - 60);
      saveState();
      renderAssistantEverywhere();
    }).catch(function () {
      /* لو الطلب فشل: الفقاعة «بدوّر…» لازم تتشال، وإلا تفضل للأبد ومتتحفظش */
      const h = assistState().history;
      for (let i = h.length - 1; i >= 0; i--) { if (h[i].busy) { h.splice(i, 1); break; } }
      h.push({ role: "bot", text: "مش قادر أوصل للمصادر دلوقتي — جرّب تاني بعد شوية.", at: Date.now() });
      saveState();
      renderAssistantEverywhere();
    });
    return;
  }

  const local = assistRoute(question) === "local" ? assistAnswer(question) : ASSIST_TXT.online;
  if (!assistNeedsOnline(local)) {
    const goRow = assistRoute(question) === "local" ? settingsFind(normalizeAr(question)) : null;
    history.push({ role: "bot", text: local, at: Date.now(), go: goRow ? { label: goRow.label } : null });
    if (history.length > 60) history.splice(0, history.length - 60);
    saveState();
    renderAssistantEverywhere();
    return;
  }

  assistBusy = true;
  if (history.length > 60) history.splice(0, history.length - 60);
  saveState();
  if (currentScreen === "assistant") renderAssistantScreen();

  assistRemote(question).then(function (result) {
    assistBusy = false;
    history.push({ role: "bot", text: (result && (result.text || result.error)) || "مش قادر أجيب إجابة دلوقتي.", at: Date.now() });
    if (history.length > 60) history.splice(0, history.length - 60);
    saveState();
    renderAssistantEverywhere();
  }).catch(function (error) {
    /* تحصين: أي فشل بيقول للمستخدم ويصفّر assistBusy (مش عطل مُثبت، بس مش هنسيبه معلّق) */
    assistBusy = false;
    history.push({ role: "bot", text: "حصلت مشكلة في الاتصال. جرّب تاني.", at: Date.now() });
    saveState();
    renderAssistantEverywhere();
  });
}



let assistSheetHost = null;
function openAssistSheet() {
  if (document.getElementById("assist-sheet")) return;
  const screen = document.getElementById("screen-assistant");
  if (!screen) return;
  const scrim = document.createElement("div");
  scrim.className = "notif-scrim";
  scrim.setAttribute("data-action", "assist-sheet-close");
  scrim.id = "assist-sheet-scrim";
  const sheet = document.createElement("div");
  sheet.className = "assist-sheet";
  sheet.id = "assist-sheet";
  sheet.innerHTML = '<div class="assist-sheet-grab"></div>' +
    '<div class="assist-sheet-head"><b>المساعد</b>' +
    '<span style="display:flex;gap:8px"><button class="btn" data-action="assist-clear">مسح</button>' +
    '<button class="btn" data-action="assist-sheet-close">إغلاق</button></span></div>' +
    '<div class="assist-sheet-body" id="assist-sheet-body"></div>';
  document.body.appendChild(scrim);
  document.body.appendChild(sheet);
  const body = sheet.querySelector("#assist-sheet-body");
  assistSheetHost = { parent: screen.parentNode, next: screen.nextSibling };
  body.appendChild(screen);
  screen.classList.add("active");
  try { renderAssistantScreen(); } catch (e) {}
  requestAnimationFrame(function () { sheet.classList.add("open"); });
  const fab = document.getElementById("assist-fab");
  if (fab) fab.hidden = true;
  setTimeout(function () { const i = document.getElementById("assist-input"); if (i) { try { i.focus(); } catch (e) {} } }, 260);
}
function closeAssistSheet() {
  const sheet = document.getElementById("assist-sheet");
  const scrim = document.getElementById("assist-sheet-scrim");
  const screen = document.getElementById("screen-assistant");
  if (sheet) sheet.classList.remove("open");
  if (screen && assistSheetHost && assistSheetHost.parent) {
    try { assistSheetHost.parent.insertBefore(screen, assistSheetHost.next); } catch (e) { assistSheetHost.parent.appendChild(screen); }
    screen.classList.remove("active");
  }
  assistSheetHost = null;
  setTimeout(function () {
    if (sheet && sheet.parentNode) sheet.remove();
    if (scrim && scrim.parentNode) scrim.remove();
  }, 240);
  const fab = document.getElementById("assist-fab");
  if (fab) fab.hidden = (currentScreen === "assistant");
}
document.addEventListener("click", function (event) {
  if (event.target.closest('[data-qz="mode"],[data-view],[data-ql],[data-action="assist-sheet-close"]')) {
    setTimeout(function () { try { syncAssistFab(); } catch (e) {} }, 60);
  }
  if (event.target.closest("#assist-fab")) { event.preventDefault(); openAssistSheet(); return; }
  if (event.target.closest('[data-action="assist-sheet-close"]')) { event.preventDefault(); closeAssistSheet(); return; }
}, true);

(function () {
  let lastY = 0, ticking = false;
  window.addEventListener("scroll", function () {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(function () {
      const fab = document.getElementById("assist-fab");
      const y = window.scrollY || 0;
      if (fab) {
        if (y > lastY + 6 && y > 40) fab.classList.add("scrolled");
        else if (y < lastY - 6 || y <= 40) fab.classList.remove("scrolled");
      }
      lastY = y;
      ticking = false;
    });
  }, { passive: true });
})();

function isReadingSurface() {
  if (currentScreen === "quran" && window.DKQuran && DKQuran.state) {
    const m = DKQuran.state.mode;
    if (m === "read" || m === "learn" || m === "adultpage" || m === "kidsmap" || m === "page") return true;
  }
  if (currentScreen === "dhikr") {
    const player = document.getElementById("dk-player");
    if (player && !player.hidden) return true;                 /* جلسة ذكر شغالة */
  }
  if (currentScreen === "more" || currentScreen === "city" || currentScreen === "worship") return true;
  const overlays = document.querySelectorAll(".dk-overlay");
  for (let i = 0; i < overlays.length; i++) {
    const o = overlays[i];
    if (o.getClientRects().length && getComputedStyle(o).visibility !== "hidden") return true;
  }
  return false;
}


(function () {
  let queued = false;
  new MutationObserver(function () {
    if (queued) return;
    queued = true;
    requestAnimationFrame(function () { queued = false; try { syncAssistFab(); } catch (e) {} });
  }).observe(document.body, { childList: true, subtree: true });
})();

(function () {
  function watch() {
    const player = document.getElementById("dk-player");
    if (!player) { setTimeout(watch, 600); return; }
    new MutationObserver(function () { try { syncAssistFab(); } catch (e) {} })
      .observe(player, { attributes: true, attributeFilter: ["hidden", "class"] });
  }
  watch();
})();

function syncAssistFab() {
  const fab = document.getElementById("assist-fab");
  if (!fab) return;
  syncTabbarHeight();
  fab.hidden = (currentScreen === "assistant") || currentScreen === "dhikr-repeat" ||
    currentScreen === "account" || currentScreen === "family" || currentScreen === "groups" || currentScreen === "challenges" ||
    currentScreen === "quran" ||
    !!document.getElementById("assist-sheet") || isReadingSurface();
  fab.classList.remove("scrolled");
  document.body.classList.toggle("has-fab", !fab.hidden);
}

function closeSheet(el) {
  if (!el) return;
  const scrim = el.__scrim || document.querySelector(".notif-scrim");
  if (scrim && scrim.parentNode) scrim.remove();
  el.__scrim = null;
  if (el.parentNode) el.remove();
}
document.addEventListener("click", function (event) {
  const sheet = document.getElementById("theme-sheet") || document.getElementById("notif-sheet") ||
    document.getElementById("choice-sheet");
  if (!sheet) return;
  if (sheet.contains(event.target)) return;
  if (event.target.closest && event.target.closest('[data-action="theme-picker"],[data-action="notif-center"],[data-action="choice-open"]')) return;
  closeSheet(sheet);   /* الشيت وسكريمه مع بعض، مش الشيت لوحده */
}, true);

document.addEventListener("keydown", function (event) {
  if (event.target.id === "assist-input" && event.key === "Enter") {
    event.preventDefault();
    assistSend(event.target.value);
  }
});

const GROUP_TXT = {
  title: "العائلة",
  previewTitle: "عائلات على الجهاز — مش بتوصل لحد",
  previewBody: "الرسايل هنا بتتخزن على جهازك بس، ومحدش بيستقبلها. جربها عشان تشوف الشكل، لكن ما تعتمدهاش كوسيلة تواصل حقيقية.",
  createTitle: "اعمل عائلة", namePh: "اسم العائلة (مثال: أصحاب المسجد)",
  create: "إنشاء", joinTitle: "انضم بكود", codePh: "الكود (٦ حروف/أرقام)",
  joinNamePh: "اسمك في العائلة", join: "انضم",
  members: "الأعضاء", chat: "المحادثة", send: "إرسال",
  msgPh: "اكتب رسالة...", empty: "لسه مفيش رسايل — اكتب أول واحدة.",
  noGroups: "لسه مفيش عائلات. اعمل عيلة أو انضم بكود.",
  created: "تم إنشاء العائلة", joined: "انضميت للعائلة",
  needName: "اكتب اسم العائلة الأول", needCode: "اكتب الكود",
  badCode: "مفيش عائلة بالكود ده على الجهاز", alreadyIn: "أنت عضو في العائلة ده بالفعل",
  left: "خرجت من العائلة", deleted: "اتحذف العائلة", addMember: "أضف عضو تجريبي",
  memberNamePh: "اسم العضو", writeAs: "بتكتب باسم", you: "أنت",
  leave: "خروج", leaveConfirm: "تخرج من العائلة؟", delete: "حذف العائلة", deleteConfirm: "يتحذف العائلة وكل رسايله؟",
  demoHint: "في المعاينة دي تقدر تكتب باسم أي عضو، عشان تشوف شكل الرسايل من الاتجاهين.",
  copyCode: "نسخ الكود", codeCopied: "اتنسخ الكود",
  msgTooLong: "الرسالة طويلة — ٥٠٠ حرف كفاية", sendFailed: "الرسالة ما اتبعتتش",
  needText: "اكتب رسالة الأول"
};

function groupsState() {
  if (!state.groups || typeof state.groups !== "object") state.groups = { list: [], active: "" };
  if (!Array.isArray(state.groups.list)) state.groups.list = [];
  state.groups.list.forEach(function (group) {
    if (!Array.isArray(group.members)) group.members = [];
    if (!Array.isArray(group.messages)) group.messages = [];
    if (!group.code) group.code = "";
    if (!group.name) group.name = "عائلة";
  });
  return state.groups;
}

function findGroup(id) {
  const list = groupsState().list;
  for (let i = 0; i < list.length; i++) if (list[i].id === id) return list[i];
  return null;
}

function groupCode() {
  const chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
  let code = "";
  for (let i = 0; i < 6; i++) code += chars.charAt(Math.floor(Math.random() * chars.length));
  return code;
}

function newLocalId(prefix) {
  return prefix + Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
}

window.RP_BACKEND = (function () {
  const settings = { baseUrl: "", token: "", mode: "demo" };
  function apiBase() {
    const s = configured();
    if (!s.baseUrl) throw new Error("مفيش عنوان سيرفر محفوظ — حطّه في «حسابي ← السيرفر»");
    return s.baseUrl;
  }

  function apiErrorText(code, data) {
    const table = {
      unauthorized: "التوكن مش صالح — حدّثه من حسابي",
      token_expired: "التوكن انتهى — جدّده من حسابي",
      forbidden: "مش مسموح بالعملية دي",
      not_found: "العائلة مش موجود",
      conflict: "العملية متعارضة — يمكن أنت عضو بالفعل",
      rate_limited: "بعّتت طلبات كتير — استنى شوية",
      validation_failed: "البيانات ناقصة أو مش صحيحة",
      payload_too_large: "الملف أكبر من المسموح",
      internal: "مشكلة عند السيرفر — جرّب بعدين"
    };
    if (table[code]) return table[code];
    const message = data && data.error && data.error.message;
    return message || "السيرفر رفض الطلب";
  }

  async function api(path, options) {
    const s = configured();
    const opts = options || {};
    const headers = { "Content-Type": "application/json" };
    if (s.token) headers.Authorization = "Bearer " + s.token;
    let response;
    try {
      response = await fetch(apiBase() + path, {
        method: opts.method || "GET",
        signal: AbortSignal.timeout(15000),
        headers: headers,
        body: opts.body ? JSON.stringify(opts.body) : undefined
      });
    } catch (error) {
      throw new Error("مش قادر أوصل للسيرفر — اتأكد من العنوان والنت");
    }
    if (response.status === 204) return {};
    let data = null;
    try { data = await response.json(); } catch (error) { data = null; }
    if (!response.ok) {
      const err = new Error(apiErrorText(data && data.error ? data.error.code : "", data));
      err.status = response.status;
      err.code = data && data.error ? data.error.code : "";
      throw err;
    }
    return data || {};
  }

  function cacheGroup(apiGroup) {
    if (!apiGroup || !apiGroup.id) return null;
    const list = groupsState().list;
    let group = null;
    for (let i = 0; i < list.length; i++) if (list[i].id === apiGroup.id) group = list[i];
    if (!group) {
      group = { id: apiGroup.id, name: "", code: "", role: "member", created_at: Date.now(),
                me: "", writingAs: "", members: [], messages: [] };
      list.unshift(group);
    }
    if (apiGroup.name) group.name = apiGroup.name;
    if (apiGroup.join_code) group.code = apiGroup.join_code;
    if (apiGroup.conversation_id) group.conversationId = apiGroup.conversation_id;
    if (apiGroup.my_role) group.role = apiGroup.my_role;
    return group;
  }

  function cacheMembers(group, items, myId, memberCount) {
    const seen = {};
    items = (items || []).filter(function (member) {
      const key = member && member.user_id;
      if (!key || seen[key]) return false;
      seen[key] = true;
      return true;
    });
    group.members = items.map(function (member) {
      return {
        id: member.user_id,
        name: member.display_name || "عضو",
        role: member.role || "member",
        at: member.joined_at,
        points: Number(member.points || 0),
        level: Number(member.level || 0),
        levelName: member.level_name_ar || "",
        defaultName: member.display_name_is_default === true
      };
    });
    group.memberCount = Number(memberCount || group.members.length) || group.members.length;
    const mine = group.members.filter(function (member) { return member.id === myId; })[0];
    if (mine) {
      group.me = mine.id;
      if (!group.writingAs) group.writingAs = mine.id;
    }
  }

  function cacheMessages(group, items) {
    group.messages = (items || []).map(function (message) {
      return {
        id: message.id, seq: Number(message.seq || 0),
        from: message.sender ? message.sender.user_id : "",
        name: message.sender ? (message.sender.display_name || "") : "",
        text: message.body || "", at: Date.parse(message.created_at) || Date.now()
      };
    }).sort(function (a, b) { return a.seq - b.seq; });
  }

  async function myUserId() {
    if (state.backend && state.backend.userId) return state.backend.userId;
    const me = await api("/me");
    if (state.backend && me && me.id) { state.backend.userId = me.id; saveState(); }
    return (me && me.id) || "";
  }

  async function conversationFor(groupId) {
    const known = findGroup(groupId);
    if (known && known.conversationId) return known.conversationId;
    const data = await api("/conversations?limit=100");
    const items = data.items || [];
    for (let i = 0; i < items.length; i++) {
      const item = items[i];
      const itemGroupId = item.group_id || (item.group && item.group.id);
      if (item.type === "group" && itemGroupId === groupId) {
        if (known) { known.conversationId = item.id; saveState(); }
        return item.id;
      }
    }
    const created = await api("/conversations/group", { method: "POST", body: { group_id: groupId } });
    if (known && created && created.id) { known.conversationId = created.id; saveState(); }
    return created.id;
  }

  const liveImpl = {
    isDemo: function () { return false; },

    createGroup: async function (input) {
      const name = String((input && input.name) || "").trim().slice(0, 40);
      if (!name) throw new Error(GROUP_TXT.needName);
      const group = await api("/groups", { method: "POST", body: { name: name, visibility: "private" } });
      cacheGroup(group);
      groupsState().active = group.id;
      saveState();
      return { group: group };
    },

    joinGroup: async function (input) {
      const joinCode = String((input && input.joinCode) || "").trim().toUpperCase();
      if (!joinCode) throw new Error(GROUP_TXT.needCode);
      const group = await api("/groups/join", { method: "POST", body: { join_code: joinCode } });
      cacheGroup(group);
      const status = (group && group.status) || "member";
      if (status !== "pending") groupsState().active = group.id;
      saveState();
      return { group: group, status: status };
    },

    listGroups: async function () {
      const data = await api("/groups");
      const items = data.items || [];
      items.forEach(cacheGroup);
      saveState();
      return { items: items, next_cursor: data.next_cursor || null };
    },

    getGroup: async function (id) {
      const group = await api("/groups/" + encodeURIComponent(id));
      cacheGroup(group);
      saveState();
      return { group: group };
    },

    listMembers: async function (id) {
      const data = await api("/groups/" + encodeURIComponent(id) + "/members");
      const group = findGroup(id);
      const myId = await myUserId();
      if (group) { cacheMembers(group, data.items || [], myId, data.member_count); saveState(); }
      return { items: data.items || [], next_cursor: data.next_cursor || null };
    },

    listMessages: async function (id) {
      const conversationId = await conversationFor(id);
      const data = await api("/conversations/" + encodeURIComponent(conversationId) + "/messages?limit=50");
      const group = findGroup(id);
      if (group) { cacheMessages(group, (data.items || []).slice().reverse()); saveState(); }
      return { items: data.items || [], next_cursor: data.next_cursor || null };
    },

    sendMessage: async function (id, input) {
      const text = String((input && input.text) || "").trim().slice(0, 500);
      if (!text) throw new Error(GROUP_TXT.needText);
      const conversationId = await conversationFor(id);
      const message = await api("/conversations/" + encodeURIComponent(conversationId) + "/messages", {
        method: "POST",
        body: { client_id: (input && input.clientId) || "", type: "text", body: text }
      });
      const group = findGroup(id);
      if (group) {
        group.messages.push({
          id: message.id, seq: Number(message.seq || 0),
          from: message.sender ? message.sender.user_id : (group.writingAs || group.me),
          name: message.sender ? (message.sender.display_name || "") : "",
          text: message.body || text, at: Date.parse(message.created_at) || Date.now()
        });
        saveState();
      }
      return { message: message };
    },

    khatmaGet: async function (id) {
      try {
        const data = await api("/groups/" + encodeURIComponent(id) + "/khatma");
        return { ok: true, plan: data };
      } catch (error) {
        if (error && (error.status === 404 || error.code === "not_found")) return { ok: false, plan: null };
        throw error;
      }
    },

    khatmaPlan: async function (id) {
      const data = await api("/groups/" + encodeURIComponent(id) + "/khatma", { method: "PUT" });
      return { plan: data };
    },

    khatmaRead: async function (id, pages, clientId) {
      const data = await api("/groups/" + encodeURIComponent(id) + "/khatma/read", {
        method: "POST",
        body: { pages: Number(pages) || 0, client_id: String(clientId || "") }
      });
      return { plan: data };
    },

    leaveGroup: async function (id, transferTo) {
      const leavePath = "/groups/" + encodeURIComponent(id) + "/leave" + (transferTo ? "?transfer_to=" + encodeURIComponent(transferTo) : "");
      await api(leavePath, { method: "POST" });
      const group = findGroup(id);
      if (group) {
        group.members = group.members.filter(function (member) { return member.id !== group.me; });
        group.me = "";
        group.writingAs = "";
        group.role = "member";
      }
      groupsState().active = "";
      saveState();
      return {};
    },

    deleteGroup: async function (id) {
      await api("/groups/" + encodeURIComponent(id), { method: "DELETE" });
      const groups = groupsState();
      groups.list = groups.list.filter(function (item) { return item.id !== id; });
      if (groups.active === id) groups.active = "";
      saveState();
      return {};
    },

    health: async function () {
      const data = await api("/health");
      return { ok: data.status === "ok", demo: false, version: data.version || "" };
    }
  };

  let live = liveImpl; /* التنفيذ الحقيقي — بيتفعّل لما الوضع يبقى live */

  function configured() {
    if (state.backend && typeof state.backend === "object") {
      settings.baseUrl = String(state.backend.baseUrl || "").trim().replace(/\/+$/, "");
      settings.token = String(state.backend.token || "").trim();
      settings.mode = state.backend.mode === "live" ? "live" : "demo";
    }
    return settings;
  }

  function toApiGroup(group) {
    const last = group.messages.length ? group.messages[group.messages.length - 1] : null;
    return {
      id: group.id, name: group.name, join_code: group.code,
      member_count: group.members.length, my_role: group.role,
      created_at: group.created_at,
      last_message_at: last ? last.at : group.created_at,
      last_message: last ? last.text : ""
    };
  }

  function toApiMessage(group, message) {
    return {
      id: message.id, conversation_id: group.id, seq: message.seq,
      sender: { user_id: message.from, display_name: message.name },
      type: "text", body: message.text, created_at: message.at
    };
  }

  const demo = {
    isDemo: function () { return true; },

    createGroup: async function (input) {
      const name = String((input && input.name) || "").trim().slice(0, 40);
      if (!name) throw new Error(GROUP_TXT.needName);
      const me = { id: newLocalId("u"), name: CONFIG.userName, role: "owner", at: Date.now() };
      const group = {
        id: newLocalId("g"), name: name, code: groupCode(), role: "owner",
        created_at: Date.now(), me: me.id, writingAs: me.id, members: [me], messages: []
      };
      groupsState().list.unshift(group);
      groupsState().active = group.id;
      saveState();
      return { group: toApiGroup(group) };
    },

    joinGroup: async function (input) {
      const code = String((input && input.joinCode) || "").trim().toUpperCase();
      const displayName = String((input && input.displayName) || CONFIG.userName).trim().slice(0, 20);
      if (!code) throw new Error(GROUP_TXT.needCode);
      const list = groupsState().list;
      let group = null;
      for (let i = 0; i < list.length; i++) if (String(list[i].code).toUpperCase() === code) group = list[i];
      if (!group) throw new Error(GROUP_TXT.badCode);
      if (group.me && group.members.some(function (m) { return m.id === group.me; })) {
        throw new Error(GROUP_TXT.alreadyIn);
      }
      const me = { id: newLocalId("u"), name: displayName || CONFIG.userName, role: "member", at: Date.now() };
      group.members.push(me);
      group.me = me.id;
      group.writingAs = me.id;
      groupsState().active = group.id;
      saveState();
      return { group: toApiGroup(group) };
    },

    listGroups: async function () {
      return { items: groupsState().list.map(toApiGroup), next_cursor: null };
    },

    getGroup: async function (id) {
      const group = findGroup(id);
      if (!group) throw new Error("العائلة مش موجود");
      return { group: toApiGroup(group) };
    },

    listMembers: async function (id) {
      const group = findGroup(id);
      if (!group) throw new Error("العائلة مش موجود");
      return {
        items: group.members.map(function (m) {
          return { user_id: m.id, display_name: m.name, role: m.role, joined_at: m.at };
        }), next_cursor: null
      };
    },

    listMessages: async function (id) {
      const group = findGroup(id);
      if (!group) throw new Error("العائلة مش موجود");
      return {
        items: group.messages.map(function (m) { return toApiMessage(group, m); }),
        next_cursor: null
      };
    },

    sendMessage: async function (id, input) {
      const group = findGroup(id);
      if (!group) throw new Error("العائلة مش موجود");
      const text = String((input && input.text) || "").trim().slice(0, 500);
      if (!text) throw new Error(GROUP_TXT.needText);
      const wanted = group.writingAs || group.me;
      const sender = group.members.filter(function (m) { return m.id === wanted; })[0] || group.members[0];
      const message = {
        id: (input && input.clientId) || newLocalId("m"),
        seq: (group.messages.length ? group.messages[group.messages.length - 1].seq : 0) + 1,
        from: sender ? sender.id : "", name: sender ? sender.name : CONFIG.userName,
        text: text, at: Date.now()
      };
      group.messages.push(message);
      if (group.messages.length > 200) group.messages.splice(0, group.messages.length - 200);
      saveState();
      return { message: toApiMessage(group, message) };
    },

    leaveGroup: async function (id) {
      const group = findGroup(id);
      if (!group) throw new Error("العائلة مش موجود");
      group.members = group.members.filter(function (m) { return m.id !== group.me; });
      group.me = "";
      group.writingAs = "";
      group.role = "member";
      groupsState().active = "";
      saveState();
      return {};
    },

    deleteGroup: async function (id) {
      const g = groupsState();
      g.list = g.list.filter(function (item) { return item.id !== id; });
      if (g.active === id) g.active = "";
      saveState();
      return {};
    },

    health: async function () {
      return { ok: true, demo: true, version: "demo" };
    }
  };

  function impl() {
    const s = configured();
    if (s.mode === "live" && s.baseUrl && live) return live;
    return demo;
  }

  return {
    getConfig: function () { const s = configured(); return { baseUrl: s.baseUrl, token: s.token, mode: s.mode, demo: impl() === demo }; },
    isDemo: function () { return impl() === demo; },
    createGroup: function (input) { return impl().createGroup(input); },
    joinGroup: function (input) { return impl().joinGroup(input); },
    listGroups: function () { return impl().listGroups(); },
    getGroup: function (id) { return impl().getGroup(id); },
    listMembers: function (id) { return impl().listMembers(id); },
    listMessages: function (id) { return impl().listMessages(id); },
    sendMessage: function (id, input) { return impl().sendMessage(id, input); },
    khatmaGet: function (id) { return impl().khatmaGet(id); },
    khatmaPlan: function (id) { return impl().khatmaPlan(id); },
    khatmaRead: function (id, pages, clientId) { return impl().khatmaRead(id, pages, clientId); },

    leaveGroup: function (id, transferTo) { return impl().leaveGroup(id, transferTo); },
    deleteGroup: function (id) { return impl().deleteGroup(id); },
    health: function () { return impl().health(); }
  };
})();

function groupPreviewBanner(compact) {
  try { if (!RP_BACKEND.isDemo()) return ""; } catch (e) {}
  return '<div class="card preview-banner">' +
    '<div class="row"><b>' + GROUP_TXT.previewTitle + "</b>" +
      '<span class="assist-badge">على جهازك</span></div>' +
    '<div class="muted small mt">' + GROUP_TXT.previewBody + "</div>" +
    (compact ? "" : '<div class="muted tiny mt">الشكل كامل، لكن مفيش سيرفر بيربط الأجهزة: الرسالة بتتخزن هنا ومش بتوصل لحد تاني.</div>') +
    "</div>";
}

function groupRow(group) {
  const last = group.messages.length ? group.messages[group.messages.length - 1] : null;
  const amMember = group.members.some(function (m) { return m.id === group.me; });
  return '<button class="more-card" data-action="group-open" data-id="' + escapeHtml(group.id) + '">' +
    '<span class="more-icon">' + ico("users") + "</span>" +
    '<span style="flex:1"><span class="more-title">' + escapeHtml(group.name) +
      (amMember ? "" : ' <span class="muted tiny">(مش عضو)</span>') + "</span>" +
      '<span class="more-sub">' + arabicDigits(group.members.length) + " عضو · كود " + escapeHtml(group.code) +
        (last ? " · " + escapeHtml(last.text.slice(0, 28)) : "") + "</span></span>" +
    '<span class="more-arrow">‹</span></button>';
}

function renderGroupsHome() {
  const list = groupsState().list;
  let rows = "";
  list.forEach(function (group) { rows += groupRow(group); });
  if (!rows) rows = '<div class="muted small mt">' + GROUP_TXT.noGroups + "</div>";

  $("#screen-groups").innerHTML =
    sectionTitle(GROUP_TXT.title) +
    groupPreviewBanner(false) +
    '<div class="card"><b>' + GROUP_TXT.createTitle + "</b>" +
      '<input class="field mt" id="group-name" maxlength="40" placeholder="' + GROUP_TXT.namePh + '">' +
      '<button class="btn gold mt" style="width:100%" data-action="group-create">' + GROUP_TXT.create + "</button>" +
    "</div>" +
    '<div class="card"><b>' + GROUP_TXT.joinTitle + "</b>" +
      '<input class="field mt" id="group-code" maxlength="6" placeholder="' + GROUP_TXT.codePh +
        '" style="direction:ltr;text-align:center;letter-spacing:4px;font-weight:700;text-transform:uppercase">' +
      '<input class="field mt" id="group-join-name" maxlength="20" placeholder="' + GROUP_TXT.joinNamePh + '">' +
      '<button class="btn mt" style="width:100%" data-action="group-join">' + GROUP_TXT.join + "</button>" +
      '<div class="muted tiny mt">الكود بيشتغل على السيرفر — اللي عنده الكود ينضم من أي جهاز.</div>' +
    "</div>" +
    '<div class="card"><b>عائلاتي</b>' + rows + "</div>";
}

function groupBubble(group, message) {
  const mine = message.from && message.from === group.me;
  const when = new Date(message.at);
  return '<div class="bubble ' + (mine ? "me" : "other") + '">' +
    (mine ? "" : '<span class="b-name">' + escapeHtml(message.name) + "</span>") +
    escapeHtml(message.text) +
    '<small class="b-time">' + pad2(when.getHours()) + ":" + pad2(when.getMinutes()) + "</small></div>";
}

function memberWord(n) {
  const count = Number(n) || 0;
  if (count === 1) return "عضو";
  if (count === 2) return "عضوين";
  if (count >= 3 && count <= 10) return "أعضاء";
  return "عضو";
}

function renderGroupView(group) {
  const amMember = group.members.some(function (m) { return m.id === group.me; });
  const writingAs = group.writingAs || group.me;
  let live = false;
  try { live = !RP_BACKEND.isDemo(); } catch (e) { live = false; }

  let members = "";
  group.members.forEach(function (member) {
    const isMe = member.id === group.me;
    members += '<div class="member-row">' +
      '<span class="avatar">' + escapeHtml(String(member.name).slice(0, 2)) + "</span>" +
      '<span class="small" style="flex:1">' + escapeHtml(friendlyName(member.name)) +
        (isMe ? ' <span class="tag">' + GROUP_TXT.you + "</span>" : "") + "</span>" +
      '<span class="muted tiny">' + (member.role === "owner" ? "مالك" : "عضو") + "</span>" +
      (amMember && !live ? '<button class="pill compact' + (writingAs === member.id ? " done" : "") +
        '" data-action="group-as" data-id="' + escapeHtml(member.id) + '">' + GROUP_TXT.writeAs + "</button>" : "") +
      "</div>";
  });
  if (!members) members = '<div class="muted small mt">مفيش أعضاء.</div>';

  let feed = "";
  group.messages.forEach(function (message) { feed += groupBubble(group, message); });
  if (!feed) feed = '<div class="muted small center">' + GROUP_TXT.empty + "</div>";

  const header =
    '<div class="row mb">' +
      '<button class="btn" data-action="groups-home">' + TXT.common.back + "</button>" +
      '<b>' + escapeHtml(group.name) + "</b>" +
    "</div>" +
    '<div class="card">' +
      '<div class="row"><div><div class="muted tiny">كود العائلة</div>' +
        '<div class="group-code">' + escapeHtml(group.code) + "</div></div>" +
        '<div class="center"><div class="big-number">' + arabicDigits(group.memberCount || group.members.length) + "</div>" +
        '<div class="muted tiny">' + memberWord(group.memberCount || group.members.length) + "</div></div></div>" +
      '<div class="row mt"><span class="muted tiny">شارك الكود مع اللي تحب يبقى معاك</span>' +
        '<button class="pill compact" data-action="group-copy" data-code="' + escapeHtml(group.code) + '">' +
        GROUP_TXT.copyCode + "</button></div>" +
      '<div class="muted tiny mt" style="color:#e0b76a">متسمحش بيانات المتصفح — العيلة هتضيع.</div>' +
    "</div>" +
    '<div class="card" style="padding:0">' +
      '<button class="ios-row" data-action="go-screen" data-screen="khatma">' +
        '<span class="ios-row-label">رفيق الختمة</span><span class="ios-row-value">٦٠٤ صفحة على العيلة</span></button>' +
      '<button class="ios-row" data-action="go-screen" data-screen="achievements">' +
        '<span class="ios-row-label">لوحة الإنجازات</span><span class="ios-row-value">ترتيب النقاط</span></button>' +
    "</div>";

  const writer = group.members.filter(function (m) { return m.id === writingAs; })[0];
  const writerName = writer ? writer.name : CONFIG.userName;

  const chatCard =
    '<div class="card"><div class="chat chat-scroll" id="group-chat">' + feed + "</div>" +
      '<div class="chat-bar">' +
        '<input class="field" id="group-msg" maxlength="500" placeholder="' + GROUP_TXT.msgPh +
          '" enterkeyhint="send" autocomplete="off">' +
        '<button class="btn gold" data-action="group-send">' + GROUP_TXT.send + "</button>" +
      "</div>" +
      '<div class="muted tiny mt">بتكتب باسم: ' + escapeHtml(writerName) + "</div>" +
    "</div>";

  const membersCard =
    '<div class="card"><b>' + GROUP_TXT.members + "</b>" + members +
      (live
        ? '<div class="muted tiny mt">الأعضاء بيظهروا هنا لما ينضموا بكود العائلة.</div>'
        : '<div class="row mt"><input class="field" id="group-member-name" maxlength="20" placeholder="' +
          GROUP_TXT.memberNamePh + '" style="flex:1">' +
          '<button class="btn" data-action="group-add-member">' + GROUP_TXT.addMember + "</button></div>" +
          '<div class="muted tiny mt">' + GROUP_TXT.demoHint + "</div>") +
    "</div>";

  const footer =
    '<div class="card"><div class="row">' +
      (amMember ? '<button class="btn" data-action="group-leave">' + GROUP_TXT.leave + "</button>" : "") +
      (group.role === "owner" ? '<button class="btn" data-action="group-delete">' + GROUP_TXT.delete + "</button>" : "") +
    "</div></div>";

  $("#screen-groups").innerHTML = header + groupPreviewBanner(true) + chatCard + membersCard + footer;

  const box = $("#group-chat");
  if (box) box.scrollTop = box.scrollHeight;
}

var groupsListFetched = false;
async function refreshGroupsList() {
  if (groupsListFetched) return;
  try { if (RP_BACKEND.isDemo()) return; } catch (e) { return; }
  groupsListFetched = true;
  try { await RP_BACKEND.listGroups(); } catch (e) { groupsListFetched = false; return; }
  renderGroupsScreen();
}

async function loadGroupLive(id) {
  if (!id) return;
  try { if (RP_BACKEND.isDemo()) return; } catch (e) { return; }
  try { await RP_BACKEND.listMembers(id); } catch (e) {}
  try { await RP_BACKEND.listMessages(id); } catch (e) {}
  if (groupsState().active === id) renderGroupsScreen();
}

function renderGroupsScreen() {
  if (!groupsEnabled()) {
    const box = $("#screen-groups");
    if (box) box.innerHTML = sectionTitle(GROUP_TXT.title) +
      '<div class="card"><b>العائلة محتاجة سيرفر</b>' +
      '<div class="muted small mt">المحادثة اللي كانت على الجهاز كانت معاينة بس — مفيش حد بيستقبل الرسايل. عشان العائلة تشتغل، حط عنوان السيرفر والرمز من «حسابي ← الاتصال والمساعد».</div>' +
      '<div class="muted tiny mt">بياناتك القديمة محفوظة على الجهاز ومش اتشالت.</div></div>';
    return;
  }
  ensureToday();
  const groups = groupsState();
  const group = groups.active ? findGroup(groups.active) : null;
  if (group) renderGroupView(group);
  else { renderGroupsHome(); refreshGroupsList(); }
}

function groupFail(error) {
  showToast((error && error.message) ? error.message : "حصلت مشكلة — جرّب تاني");
}

function clientId() {
  try {
    if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
  } catch (error) { /* بنكمل بالبديل */ }
  return newLocalId("c") + "-" + Date.now().toString(36);
}

async function createGroupFlow() {
  const input = $("#group-name");
  const name = input ? String(input.value || "").trim() : "";
  if (!name) { showToast(GROUP_TXT.needName); return; }
  try {
    await RP_BACKEND.createGroup({ name: name });
    showToast(GROUP_TXT.created);
    renderGroupsScreen();
    loadGroupLive(groupsState().active);
  } catch (error) { groupFail(error); }
}

async function joinGroupFlow() {
  const codeInput = $("#group-code");
  const nameInput = $("#group-join-name");
  const joinCode = codeInput ? String(codeInput.value || "").trim().toUpperCase() : "";
  const displayName = nameInput ? String(nameInput.value || "").trim() : "";
  if (!joinCode) { showToast(GROUP_TXT.needCode); return; }
  try {
    const joined = await RP_BACKEND.joinGroup({ joinCode: joinCode, displayName: displayName });
    const status = (joined && joined.status) || "member";
    if (status === "pending") showToast("طلبك وصل — صاحب العائلة لازم يوافق");
    else if (status === "conflict") showToast("أنت عضو في العائلة ده بالفعل");
    else showToast(GROUP_TXT.joined);
    renderGroupsScreen();
    loadGroupLive(groupsState().active);
  } catch (error) {
    const text = String((error && error.message) || "");
    if (/مش موجود|not_found/.test(text)) showToast("مفيش جروب بالكود ده");
    else if (/بالفعل|conflict/.test(text)) { showToast("أنت عضو بالفعل — فتحناه"); renderGroupsScreen(); }
    else groupFail(error);
  }
}

async function sendGroupFlow() {
  const groups = groupsState();
  const group = groups.active ? findGroup(groups.active) : null;
  if (!group) return;
  const input = $("#group-msg");
  const text = input ? String(input.value || "").trim() : "";
  if (!text) return;
  if (!group.members.some(function (m) { return m.id === group.me; })) {
    showToast("أنت مش عضو في العائلة — انضم بكود الأول");
    return;
  }
  try {
    await RP_BACKEND.sendMessage(group.id, { text: text, clientId: clientId() });
    if (input) input.value = "";
    renderGroupsScreen();
    const again = $("#group-msg");
    if (again) again.focus();
  } catch (error) { groupFail(error); }
}

async function leaveGroupFlow() {
  const groups = groupsState();
  const group = groups.active ? findGroup(groups.active) : null;
  if (!group) return;
  if (!confirm(GROUP_TXT.leaveConfirm)) return;
  try {
    await RP_BACKEND.leaveGroup(group.id);
    showToast(GROUP_TXT.left);
    renderGroupsScreen();
  } catch (error) { groupFail(error); }
}

async function deleteGroupFlow() {
  const groups = groupsState();
  const group = groups.active ? findGroup(groups.active) : null;
  if (!group) return;
  if (!confirm(GROUP_TXT.deleteConfirm)) return;
  try {
    await RP_BACKEND.deleteGroup(group.id);
    showToast(GROUP_TXT.deleted);
    renderGroupsScreen();
  } catch (error) { groupFail(error); }
}

function addGroupMemberDemo() {
  if (!RP_BACKEND.isDemo()) {
    showToast("على السيرفر، الأعضاء بينضموا بدعوة أصدقاء");
    return;
  }
  const groups = groupsState();
  const group = groups.active ? findGroup(groups.active) : null;
  if (!group) return;
  const input = $("#group-member-name");
  const name = input ? String(input.value || "").trim().slice(0, 20) : "";
  if (!name) { showToast(GROUP_TXT.memberNamePh); return; }
  group.members.push({ id: newLocalId("u"), name: name, role: "member", at: Date.now() });
  saveState();
  renderGroupsScreen();
}

function setGroupWriter(memberId) {
  if (!RP_BACKEND.isDemo()) return;
  const groups = groupsState();
  const group = groups.active ? findGroup(groups.active) : null;
  if (!group) return;
  if (!group.members.some(function (m) { return m.id === memberId; })) return;
  group.writingAs = memberId;
  saveState();
  renderGroupsScreen();
}

document.addEventListener("keydown", function (event) {
  if (event.target.id === "group-msg" && event.key === "Enter") {
    event.preventDefault();
    sendGroupFlow();
  }
});
function applyColors() {}

const THEMES = ["dark", "light", "calm"];
const THEME_NAMES = { dark: "ليلي", light: "نهاري", calm: "هادئ" };

function applyTheme() {
  if (THEMES.indexOf(state.theme) === -1) state.theme = "dark";
  document.body.classList.toggle("theme-midnight", state.themeLayer !== "classic");
  document.body.classList.toggle("theme-day", state.theme === "light" || state.theme === "calm");
  document.documentElement.setAttribute("data-theme", state.theme);
  document.body.classList.remove("light");
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) {
    const bg = getComputedStyle(document.documentElement).getPropertyValue("--bg").trim();
    if (bg) meta.setAttribute("content", bg);
  }
}

function themeChoiceGroup() {
  let buttons = "";
  THEMES.forEach(function (name) {
    buttons += '<button data-action="set-theme" data-theme="' + name + '" aria-pressed="' +
      (state.theme === name ? "true" : "false") + '">' + THEME_NAMES[name] + "</button>";
  });
  return '<div class="theme-choice">' + buttons + "</div>";
}

let installPrompt = null;

function isIOS() {
  return /iPad|iPhone|iPod/.test(navigator.userAgent) ||
    (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
}

function isStandalone() {
  return (window.matchMedia && window.matchMedia("(display-mode: standalone)").matches) ||
    window.navigator.standalone === true;
}

function isInsideApp() {
  try {
    if (/RamadanPlusApp/i.test(navigator.userAgent || "")) return true;
    if (String(document.referrer || "").indexOf("android-app://") === 0) return true;
    var app = window.RamadanApp;
    if (app && app.isApp) return true;
  } catch (error) {}
  return false;
}

function hideInstallBar() {
  const bar = document.getElementById("install-bar");
  if (bar) bar.classList.remove("show");
  document.body.classList.remove("install-open");
}

const SITE_PUBLIC = false;

function showInstallBar() {
  if (!SITE_PUBLIC) return;
  if (document.getElementById("rp-update-bar")) return;   /* شريط واحد بس في نفس الوقت */
  if (isStandalone() || currentScreen !== "home") return;
  try { if (localStorage.getItem("rp-install-dismissed") === "1") return; } catch (error) {}
  const bar = document.getElementById("install-bar");
  if (bar) { bar.classList.add("show"); document.body.classList.add("install-open"); }
}

async function askInstall() {
  if (isStandalone()) { showToast("التطبيق مفتوح كتطبيق متثبت ✅"); return; }
  if (!installPrompt) {
    showToast(isIOS() ? "من Safari: زرار المشاركة ← «إضافة إلى الشاشة الرئيسية»" : "من Chrome: زرار ⋮ ← «تثبيت التطبيق» أو «إضافة إلى الشاشة الرئيسية»");
    return;
  }
  installPrompt.prompt();
  let choice = null;
  try { choice = await installPrompt.userChoice; } catch (error) {}
  installPrompt = null;
  hideInstallBar();
  if (choice && choice.outcome === "accepted") showToast("اتثبت — افتحه من الشاشة الرئيسية");
}

function installCard() {
  if (isInsideApp()) return "";
  if (isStandalone()) {
    return '<div class="card"><div class="row"><div><b>التطبيق متثبت ✅</b>' +
      '<div class="muted tiny mt">بيعمل كتطبيق من غير شريط المتصفح، وبيفتح من غير نت</div></div></div></div>';
  }
  return '<div class="card"><div class="row"><div><b>ثبّت التطبيق على شاشتك</b>' +
    '<div class="muted tiny mt">يفتح كتطبيق من غير شريط المتصفح، وبيفتح من غير نت</div></div>' +
    '<button class="btn gold" data-action="install-app">تثبيت</button></div></div>';
}

function initInstall() {
  window.addEventListener("beforeinstallprompt", function (event) {
    event.preventDefault();
    installPrompt = event;
    setTimeout(showInstallBar, 9000);
    setTimeout(function () { if (typeof maybeOnboard === "function") maybeOnboard(); }, 2500);
  });
  window.addEventListener("appinstalled", function () {
    installPrompt = null;
    hideInstallBar();
    try { localStorage.setItem("rp-installed", "1"); } catch (error) {}
    showToast("اتثبت — افتح رمضان+ من الشاشة الرئيسية");
  });
  if (isStandalone()) hideInstallBar();
  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("sw.js").then(function (reg) {
      function checkWaiting() {
        if (reg.waiting && navigator.serviceWorker.controller) showUpdateBanner();
      }
      checkWaiting();
      reg.addEventListener("updatefound", function () {
        const fresh = reg.installing;
        if (!fresh) return;
        fresh.addEventListener("statechange", function () {
          if (fresh.state === "installed" && navigator.serviceWorker.controller) showUpdateBanner();
        });
      });
      try { reg.update(); } catch (error) {}
      setInterval(function () { try { reg.update(); checkWaiting(); } catch (error) {} }, 10 * 60 * 1000);
      let lastVisibleCheck = 0;
      document.addEventListener("visibilitychange", function () {
        if (document.visibilityState !== "visible") return;
        const now = Date.now();
        if (now - lastVisibleCheck < 2 * 60 * 1000) return;
        lastVisibleCheck = now;
        try { reg.update(); } catch (error) {}
        for (let n = 0; n < 12; n++) setTimeout(checkWaiting, 800 + n * 1000);
      });
    }).catch(function () {});
    const hadController = !!navigator.serviceWorker.controller;
    window.__rpHadController = hadController;
    navigator.serviceWorker.addEventListener("controllerchange", function () {
      if (!hadController || !navigator.serviceWorker.controller) return;
      window.__rpUpdatePending = true;
      showUpdateBanner();
      /* تحديث واحد تلقائي: البناء الجديد بياخد الكنترول، فبنعيد التحميل مرة
         واحدة بس — ومن غير ما نقطع كتابة جارية (app-bridge بيأجلها). */
      try {
        if (window.__rpAutoReloaded) return;
        const el = document.activeElement;
        const typing = !!(el && (el.tagName === "INPUT" || el.tagName === "TEXTAREA" || el.isContentEditable));
        /* الكتابة الجارية بس هي اللي بتأجل التحديث؛ التاب المخفي يتحدّث عادي. */
        if (typing) return;
        window.__rpAutoReloaded = true;
        setTimeout(function () { try { location.reload(); } catch (e) {} }, 700);
      } catch (e) {}
    });
navigator.serviceWorker.addEventListener("message", function (event) {
  if (event.data && event.data.type === "rp-updated" && !window.__rpReloaded && window.__rpHadController) {
    window.__rpReloaded = true;
    window.__rpUpdatePending = true;
    showUpdateBanner();
  }
});

  }
}

/* البانر مبيختفيش للأبد: بعد ما المستخدم يقفله بنسيبه ١٥ دقيقة هادية
   وبعدها بيرجع لو البناء الجديد لسه مستني. */
const UPDATE_SNOOZE_MS = 15 * 60 * 1000;
function updateBannerSnoozeLeft() {
  try {
    const until = Number(localStorage.getItem("rp-update-snooze") || 0);
    return Math.max(0, until - Date.now());
  } catch (error) { return 0; }
}
function updateBannerSeen() { return updateBannerSnoozeLeft() > 0; }
function clearUpdateBarClass() {
  try {
    if (!document.getElementById("rp-update-bar")) document.body.classList.remove("has-update-bar");
  } catch (e) {}
}
window.clearUpdateBarClass = clearUpdateBarClass;

function markUpdateSeen() {
  try { localStorage.setItem("rp-update-snooze", String(Date.now() + UPDATE_SNOOZE_MS)); } catch (error) {}
  clearUpdateBarClass();
}

function showUpdateBanner() {
  if (document.getElementById("rp-update-bar")) return;
  try { hideInstallBar(); } catch (e) {}   /* شريط واحد بس في نفس الوقت */
  if (updateBannerSeen()) return;
  var bar = document.createElement("div");
  bar.id = "rp-update-bar";
  bar.className = "rp-update-bar";
  document.body.classList.add("has-update-bar");
  /* ارتفاع الهيدر بيتقاس وقت العرض عشان البانر يلزق تحته بالظبط */
  try {
    const head = document.querySelector('#screen-' + currentScreen + ' .app-bar') || document.querySelector('.app-bar');
    const hh = head ? Math.round(head.getBoundingClientRect().height) : 60;
    bar.style.setProperty("--rp-bar-top", hh + "px");
  } catch (error) {}
  bar.innerHTML = '<span class="rp-up-text">فيه تحديث جاهز — الكتابة اللي في إيدك مش هتضيع</span>' +
    '<button class="rp-up-btn" data-action="apply-update">حدّث</button>' +
    '<button class="rp-up-x" data-action="dismiss-update" aria-label="بعدين">×</button>';
  /* جوّه الشاشة النشطة تحت الهيدر مباشرة — مش في آخر الصفحة ولا فوق المحتوى */
  const host = document.getElementById("screen-" + (typeof currentScreen !== "undefined" ? currentScreen : "home"));
  if (host) {
    /* بين الهيدر وأول محتوى — عرض كامل، مش جوه صف العنوان */
    const firstCard = host.querySelector(".card, .ios-group, .qz-modes, .h2-table");
    if (firstCard && firstCard.parentNode === host) host.insertBefore(bar, firstCard);
    else if (firstCard && firstCard.parentNode) firstCard.parentNode.insertBefore(bar, firstCard);
    else host.insertBefore(bar, host.firstChild);
  } else {
    document.body.appendChild(bar);
  }
}

  if (!window.__kbWired) {
    window.__kbWired = true;
    document.addEventListener("focusin", function (ev) {
      if (ev.target && ev.target.id === "assist-input") document.body.classList.add("kb-open");
    }, true);
    document.addEventListener("focusout", function (ev) {
      if (ev.target && ev.target.id === "assist-input") document.body.classList.remove("kb-open");
    }, true);
  }

function startApp() {
  applyColors();
  applyTheme();
  ensureToday();
  ensureStage2();
  buildNavigation();
  /* بعد تحديث/ريلود: نرجّع المستخدم على نفس الشاشة اللي كان عليها */
  let bootScreen = "home";
  try {
    const last = localStorage.getItem("rp-last-screen");
    if (last && document.getElementById("screen-" + last)) bootScreen = last;
  } catch (e) {}
  showScreen(bootScreen);
  loadSurahList();
  loadPrayerTimes();
  loadHijriDate();
  updateMode();
  checkCityUnlocks();
  initInstall();
  setInterval(tick, 1000);
  setTimeout(function () { try { maybeOnboard(); } catch (e) {} }, 1200);
}

document.addEventListener("DOMContentLoaded", startApp);
