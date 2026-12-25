# إصلاحين الرمش — مكتوبين من الكود الحيّ (بناء 1798085000)

## ١. العدّاد على الرئيسية

**المقاس:** ٢٩ تغيير في ٣٠ ثانية كلهم في صندوق ٢٠×٢٦ بكسل، والنص بيتزحزح ١٤ بكسل أفقيًا.

**السبب في الكود:** `updateCountdowns()` بتكتب النص بأرقام عربية:

```js
const text = arabicDigits(pad2(hours) + ":" + pad2(minutes) + ":" + pad2(rest));
document.querySelectorAll("[data-pc-count]").forEach(function (el) { el.textContent = text; });
```

و`.pc-count` فيها `font-variant-numeric: tabular-nums` — ودي مش بتتطبق على أرقام
٠١٢٣ في معظم الخطوط، فكل رقم عرضه مختلف والنص المتوسّط بيتوسّط كل ثانية.

**الإصلاح:** عرض ثابت + توسيط داخلي:

```css
.pc-count{ width: 5.6em; text-align: center; margin-inline: auto; contain: layout paint; }
.h2-digits{ width: 6.2em; text-align: center; margin-inline: auto; }
```

(بديل: كتابة العدّاد بأرقام لاتينية — بس ده بيغيّر شكل الواجهة، فالأول أ safer.)

## ٢. كارت شاشة الاستماع بيترسم مرتين في ٣٠ ثانية

**المقاس:** الكارت (٤٢٧×١٨٢) بيترسم مرتين في ٣٠ ثانية، في نفس لحظة رجوع شريط التقدم للأول.

**السبب في الكود:** `<audio id="surah-audio">` جزء من HTML الشاشة اللي بترجّعه
`audioPlayer()`. أي إعادة رسم بتشيل العنصر وتعمل واحد جديد، فالصوت يرجع للصفر
والشريط يرجع معه. المُشغِّلات المحتملة: `screensNeedRender`/`stateGen`،
و`app-bridge.js` اللي بيبعت دفعة كل ٥ ثواني (`pushSchedule(false)`).

**الإصلاح:** عنصر صوت واحد، بيتخلق مرة واحدة، والشاشة تتحكم فيه بس:

```js
function surahAudioEl() {
  let el = document.getElementById("surah-audio");
  if (!el) {
    el = document.createElement("audio");
    el.id = "surah-audio";
    el.preload = "none";
    el.addEventListener("error", surahAudioError);
    document.body.appendChild(el);
  }
  return el;
}
```

و`audioPlayer()` تشيل سطر `<audio ...>` من نص HTML.

## ٣. مدة المقطع «١٣ ثانية» مش مدة الملف

اتأكدت من ملفات الفاتحة (001.mp3) على الـCDN اللي الموقع بيستخدمه:

| القارئ | المدة |
|---|---|
| ياسر الدوسري | 48.0 ثانية |
| مصطفى إسماعيل | 41.6 ثانية |
| عبدالباسط عبدالصمد | 47.1 ثانية |
| محمد صديق المنشاوي | 52.0 ثانية |
| محمود خليل الحصري | 56.8 ثانية |
| محمد رفعت | 219.4 ثانية |
| مشاري العفاسي | 51.9 ثانية |

مفيش ملف ١٣ ثانية. فالـ١٣ على الأغلب مش طول المقطع، لكن الفترة اللي بين كل
إعادة تشغيل والتانية — وده بالظبط أثر المشكلة رقم ٢ (إعادة الرسم بترجّع الصوت).
