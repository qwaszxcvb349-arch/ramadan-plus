# طقم أيقونات الشاشة الرئيسية — Phosphor (MIT)

`home-icons.js` فيه **٢٤ أيقونة، ٢٤ شكل مختلف** (الأسكربت بيرفض أي تكرار، فلو طلع أقل من ٢٤ يبقى فيه شكل مكرر) (مفيش اتنين متطابقين — العدّ في الأسكربت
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
| الفجر | `Fajr` | cloud-moon |
| الشروق | `Sunrise` | sun-horizon |
| الظهر | `Dhuhr` | sun |
| العصر | `Asr` | cloud-sun |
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

## قرار الصلوات الستة (من main، ٢:٤٩ص)

الفجر cloud-moon · الشروق sun-horizon · الظهر sun · العصر cloud-sun · المغرب moon · العشاء moon-stars.
الستة مختلفين فعلًا ومفيش اتنين قريبين من بعض في قايمة تحت بعض.

## التركيب والقياس

1. `window.RP_HOME_ICONS` و`RP_HOME_ICON_MAP` يتحمّلوا قبل `renderHomeScreen`.
2. أي مكان بيرسم `<svg viewBox="0 0 24 24">` + مسار، يتغيّر لـ`RP_HOME_ICONS[slot]`.
3. القياس: عدّ الأيقونات الظاهرة على الرئيسية بـ`getClientRects()` وقارن الأشكال
   بـ`innerHTML` — المطلوب **٢٠ ظاهرة، ٢٠ شكل مختلف** (دلوقتي ٢٠ ظاهرة، ١٨ شكل،
   وفيهم شكل متكرر ٣ مرات).
