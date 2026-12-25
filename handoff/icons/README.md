# طقم أيقونات الشاشة الرئيسية — Phosphor (MIT)

`home-icons.js` فيه **٢٤ أيقونة، ٢٤ شكل مختلف** (مفيش اتنين متطابقين — العدّ في الأسكربت
اللي بنى الملف بيرفض التكرار). كلها SVG **مضمّن جوه الملف**، مفيش CDN ولا طلب شبكة،
فبتشتغل أوفلاين جوه التطبيق.

الترخيص: Phosphor Icons — MIT (`Copyright (c) 2023 Phosphor Icons`).
مصدر الملفات: `raw.githubusercontent.com/phosphor-icons/core/main/assets/regular/<name>.svg`
(النسخة `regular`، خط ١.٥px، viewBox 0 0 256 256).

## الشكل اللي بيفضل

```js
window.RP_HOME_ICONS.home        // '<svg viewBox="0 0 256 256" …>…</svg>' جاهزة
window.RP_HOME_ICON_MAP.quran    // 'quran'
```

القيمة كاملة `<svg>` مش مسار جوه `<svg>` موجود، لأن أكواد الموقع بتحط
`viewBox="0 0 24 24"` ثابت والطقم ده 256 — لازم الوصفة تتغيّر معاه.

## الخريطة: عناصر الرئيسية → الأيقونة

| العنصر في الرئيسية | المفتاح في الموقع | الأيقونة |
|---|---|---|
| الرئيسية (شريط سفلي) | `home` | house |
| قرآن | `quran` | book-open |
| عبادات | `worship` | hands-praying |
| التحديات | `challenges` | trophy |
| رحلتي | `journey` | map-trifold |
| المزيد | `more` | dots-three |
| حسابي | `account` | user-circle |
| الفجر | `Fajr` | cloud-sun |
| الشروق | `Sunrise` | sun-horizon |
| الظهر | `Dhuhr` | sun |
| العصر | `Asr` | sun-dim |
| المغرب | `Maghrib` | moon |
| العشاء | `Isha` | moon-stars |
| الأذكار | `adhkar` | sparkle |
| السبحة / رفيق الذكر | `dhikr` | circles-four |
| الختمة | `khatma` | bookmark-simple |
| الورد | `wird` | calendar-check |
| المستوى | `level` | medal |
| الإفطار | `iftar` | bowl-food |
| المدينة | `city` | map-pin |
| القبلة | `qibla` | compass |
| الوضع (ليلي/نهاري) | `theme` | circle-half |
| المساعد | `assistant` | robot |
| التذكيرات | `reminder` | bell |

## حاجة لازم تتحسم قبل التركيب

**الظهر والعصر شكلهم قريب من بعض** (`sun` و`sun-dim`). في قايمة صلوات تحت بعض،
الاتنين هيبانوا شبه بعض. البدائل: العصر يبقى `cloud` (متاح في نفس الطقم) أو
`sun-horizon` بتاع الشروق يتبدّل بحاجة تانية عشان يفضل الشروق مميز.
ده قرار شكل — مش هقرره لوحدي.

## التركيب والقياس

1. `window.RP_HOME_ICONS` و`RP_HOME_ICON_MAP` يتحمّلوا قبل `renderHomeScreen`.
2. أي مكان بيرسم `<svg viewBox="0 0 24 24">` + مسار، يتغيّر لـ`RP_HOME_ICONS[slot]`.
3. القياس: عدّ الأيقونات الظاهرة على الرئيسية بـ`getClientRects()` وقارن الأشكال
   بـ`innerHTML` — المطلوب **٢٠ ظاهرة، ٢٠ شكل مختلف** (دلوقتي ٢٠ ظاهرة، ١٨ شكل،
   وفيهم شكل متكرر ٣ مرات).
