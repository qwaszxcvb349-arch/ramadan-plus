# شاشة المصحف — اللي فوق النص بيتشال، و«وقفت هنا»

كل الكلام هنا مقروء من الملف الحيّ: `quran-mushaf.js` (١٢٧٬٣٨٥ بايت، بيتبني جوه
`sw.js` precache). **مش في app.js** — أول مرة أدوّر فيه كان في المكان الغلط.

## ١. اللي فوق النص دلوقتي (اللي أحمد شافه)

في `viewRead()` الترتيب:

```
title("وضع القراءة") + backToQuran() + surahHead() + playBar + sizes + <نص السورة> + nav
```

- `title("وضع القراءة")` — عنوان الشاشة.
- `backToQuran()` — رجوع.
- `surahHead()` — كارت السورة + زر **«كل السور»**.
- `playBar` — زر **«القارئ: … ‹»** + **«▶ تشغيل»**.
- `sizes` — شريط فيه **حجم الخط (صغير/وسط/كبير)** + **☆ علامة** + **«اقفل المزيد»**.
- `moreSheet("read")` — اللوحة اللي بتفتح بـ«المزيد» وفيها: **«أوضاع تانية»**،
  **«القراءة»** (تظليل الكلمة بكلمة / تظليل الآية بس)، **«الاستماع»** (القارئ والسرعة والتكرار ومؤقت النوم)،
  وسطر شرح طويل.
- `nav` — السورة السابقة / التالية.
- وفي `quickRow()` (شاشة اختيار الوضع) شرايح: المصحف · الاستماع · وضع التعلم · الأطفال · **«المزيد ‹»**.

## ٢. المطلوب (كلام أحمد)

«شيل الحاجات اللي من فوق دي كلها، المفروض تبقى القراءة فقط، وحاجات عشان أعلم بيها أنا وقفت هنا وكذا، بس.»

يعني شاشة المصحف = **نص المصحف + علامة «وقفت هنا»**. يتشال من شاشة المصحف:
`quickRow()` و`moreSheet()` وشريط `sizes` و`playBar` و`title("وضع القراءة")` — والإعدادات
العامة (حجم الخط، الوضع اللي بيفتح عليه، القارئ) مكانها «حسابي ← القرآن» في الإعدادات
(موجودة أصلًا هناك: `iosValueRow("حجم خط المصحف", …)` في app.js).

**الشكل النهائي لسه مستني تحديد ChatGPT** — اللي فوق ده الجرد، مش تصميم مني.

## ٣. «وقفت هنا» — البنية موجودة، الناقص العلامة بس

`quran-marks.js` فيه أصلًا:

```js
function lastPos() {
  var st = rpSvc("quran","DKQuran") && DKQuran.state;
  if (st && st.surah) return { s: Number(st.surah), a: Number(st.ayah) || 1, page: Number(st.page) || 1 };
  return null;
}
```

يعني آخر موضع محفوظ فعلًا (المصحف بيحفظه لوحده)، ومفيش أي مكان في الموقع فيه
نص «وقفت هنا» (بحثت في ٣٢ ملف JS — صفر نتيجة).

### الإضافة المقترحة (٣ حاجات صغيرة)

**أ) وقفة صريحة، مش بس آخر موضع** — في `quran-marks.js` جنب `LS_KEY`:

```js
var LS_STOP = "rp-quran-stop";

function stop() {
  try { return JSON.parse(localStorage.getItem(LS_STOP) || "null"); } catch (e) { return null; }
}
function setStop(s, a, page) {
  var v = { s: Number(s), a: Number(a) || 1, page: Number(page) || 1, at: Date.now() };
  try { localStorage.setItem(LS_STOP, JSON.stringify(v)); } catch (e) {}
  if (typeof showToast === "function") showToast("علّمنا وقفتك عند " + ar(v.a) + " في " + surName(v.s));
  return v;
}
```

**ب) العلامة على الآية** — في `quran-mushaf.js`، `ayahHtml()` بتبني كل آية. بعد ما
`RPQuranMarks.has(s, a)` بتضيف «★»، نضيف نفس الأسلوب:

```js
var stop = window.RPQuranMarks && RPQuranMarks.stop && RPQuranMarks.stop();
var isStop = !!(stop && Number(stop.s) === Number(s) && Number(stop.a) === Number(a));
/* … جوه HTML الآية، جنب رقم الآية: */
(isStop ? '<span class="qz-stop">وقفت هنا</span>' : "")
```

**ج) زر واحد على الشاشة** — في `viewRead()` بدل شريط `sizes` كله:

```js
var stopBar = '<div class="qz-bar">' +
  '<button class="qz-chip" data-qz="stop-here">وقفت هنا</button>' +
  (window.RPQuranMarks && RPQuranMarks.stop && RPQuranMarks.stop()
    ? '<button class="qz-chip" data-qz="stop-clear">شيل الوقفة</button>' : "") +
  "</div>";
```

وفي معالج `data-qz`:

```js
if (q === "stop-here") {
  var lp = window.RPQuranMarks && RPQuranMarks.lastPos && RPQuranMarks.lastPos();
  if (lp) { RPQuranMarks.setStop(lp.s, lp.a, lp.page); render(); }
  return;
}
if (q === "stop-clear") { RPQuranMarks.clearStop(); render(); return; }
```

**د) CSS** (`quran-mushaf.css`):

```css
.qz-stop{display:inline-block;margin-inline-start:6px;padding:2px 8px;border-radius:8px;
  font-size:11px;background:var(--gold);color:#1a1a1a;vertical-align:middle}
```

### القياس بعد التنفيذ

١. افتح المصحف على سورة، اقف عند آية، اقفل الصفحة وارجع: العلامة «وقفت هنا» على نفس الآية.
٢. من شاشة تانية (الاستماع) ارجع للمصحف: العلامة لسه مكانها.
٣. امسح الستوريدج: مفيش علامة، ومفيش خطأ في الكونسول.
٤. على شاشة المصحف مفيش أي شريحة أوضاع ولا «اقفل المزيد» ولا «أوضاع تانية» — بالعدّ
   (`document.querySelectorAll('#screen-quran [data-qz="more"], #screen-quran .qz-bar .qz-chip[data-qz="mode"]').length === 0`).
