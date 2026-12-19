/* ============================================================
   اختيار المؤذن: القايمة بتتقرا من sounds/adhan-voices.json،
   فالملفات الجديدة بتتضاف من غير أي تعديل في الكود.
   الاختيار بيتحفظ على الجهاز، وبيتبعت للغلاف بـ
   RamadanApp.setAdhanVoice(name) -> true|false، وgetAdhanVoice().
   ============================================================ */
(function () {
  "use strict";

  var KEY = "rp-adhan-voice";
  var MANIFEST = "sounds/adhan-voices.json";
  var voices = null;
  var loading = false;
  var failed = false;
  var preview = null;

  function app() { return window.RamadanApp || null; }
  function bridgeFn(name) {
    var a = app();
    if (a && typeof a[name] === "function") return a[name].bind(a);
    return null;
  }
  function insideApp() {
    try { if (typeof window.isInsideApp === "function") return window.isInsideApp(); } catch (e) {}
    return /RamadanPlusApp/i.test(navigator.userAgent || "");
  }
  function toast(msg) { if (typeof window.showToast === "function") window.showToast(msg); }
  function esc(t) {
    return String(t == null ? "" : t).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
  }
  function soundUrl(path) {
    try { if (typeof window.soundUrl === "function") return window.soundUrl(path); } catch (e) {}
    return path;
  }
  function savedFile() { try { return localStorage.getItem(KEY) || ""; } catch (e) { return ""; } }
  function saveFile(name) { try { localStorage.setItem(KEY, name); } catch (e) {} }

  function currentName() {
    var get = bridgeFn("getAdhanVoice");
    if (get) {
      try {
        var fromApp = get();
        if (fromApp && fromApp.name) return fromApp.name;
      } catch (e) {}
    }
    return savedFile();
  }

  function loadVoices() {
    if (voices || loading) return;
    loading = true;
    fetch(MANIFEST, { cache: "force-cache", signal: AbortSignal.timeout(10000) })
      .then(function (r) { if (!r.ok) throw new Error("manifest " + r.status); return r.json(); })
      .then(function (list) {
        voices = (Array.isArray(list) ? list : []).filter(function (v) { return v && v.file; });
        loading = false;
        if (typeof currentScreen === "string" && currentScreen === "adhan") render();
      })
      .catch(function () {
        failed = true; loading = false;
        /* مفيش قائمة نغمات: لازم تبان رسالة مش شاشة فاضية */
        try {
          if (typeof currentScreen === "string" && currentScreen === "adhan") render();
          if (typeof showToast === "function") showToast("مش قادر أجيب نغمات الأذان — جرّب تاني لما النت يرجع");
        } catch (e) { /* صامت-مقصود: فشل عرض التنبيه نفسه — مفيش حاجة تانية تتعمل */ }
      });
  }

  function stopPreview() {
    previewFile = null;
    if (preview) { try { preview.pause(); } catch (e) {} preview = null; }
  }

  var previewFile = null;
  function playPreview(file) {
    if (previewFile === file) { stopPreview(); render(); return; }   /* نفس الزر = إيقاف */
    stopPreview();
    previewFile = file;
    render();
    try {
      var audio = new Audio(soundUrl("sounds/" + file));
      preview = audio;
      audio.play().then(function () {
        setTimeout(function () { if (preview === audio) stopPreview(); }, 8000);
      }).catch(function () { toast("مقدرتش أشغّل الصوت — اتأكد من النت"); stopPreview(); });
    } catch (e) { toast("مش قادر أشغّل الصوت هنا"); }
  }

  function choose(file) {
    var setFn = bridgeFn("setAdhanVoice");
    if (!setFn) {
      saveFile(file);
      toast(insideApp()
        ? "الاختيار اتحفظ هنا، والغلاف ده لسه مش بياخده — نزّل نسخة أحدث"
        : "الاختيار اتحفظ هنا. الأذان جوه التطبيق هو اللي بيستخدمه.");
      render();
      return;
    }
    var accepted = false;
    try { accepted = (setFn(file) !== false); } catch (e) { accepted = false; }
    if (!accepted) {
      /* العقد: false معناها التنزيل فشل والأذان الافتراضي لسه شغال */
      toast("التنزيل فشل — الأذان الافتراضي لسه شغال. جرّب تاني والنت مفتوح");
      render();
      return;
    }
    saveFile(file);
    toast("المؤذن اتغيّر — هيشتغل من الأذان الجاي");
    render();
  }

  function rowsHtml() {
    if (failed) {
      return '<div class="card"><b>مش قادر أجيب قايمة الأصوات</b>' +
        '<div class="muted small mt">القايمة محتاجة نت. جرّب تاني.</div>' +
        '<button class="btn mt" data-av="retry">حاول تاني</button></div>';
    }
    if (!voices) return '<div class="card"><div class="muted small">بجيب الأصوات…</div></div>';
    if (!voices.length) return '<div class="card"><div class="muted small">مفيش أصوات متسجلة على السيرفر لسه.</div></div>';
    var current = currentName();
    return '<div class="rd-list">' + voices.map(function (v) {
      var on = v.file === current;
      return '<div class="av-row' + (on ? " on" : "") + '">' +
        '<button class="av-pick" data-av="pick" data-file="' + esc(v.file) + '">' +
          '<span class="av-name">' + esc(v.title || v.file) + "</span>" +
          '<span class="av-sub" data-latin>' + esc(v.sub || "") + "</span>" +
        "</button>" +
        '<button class="av-play' + (previewFile === v.file ? " on" : "") + '" data-av="preview" data-file="' + esc(v.file) + '" aria-label="' + (previewFile === v.file ? "وقّف" : "اسمع") + '">' + (previewFile === v.file ? "❚❚" : "▶") + "</button>" +
        (on ? '<span class="av-on">مختار</span>' : "") +
      "</div>";
    }).join("") + "</div>";
  }

  function statusHtml() {
    var name = currentName();
    var title = name;
    (voices || []).forEach(function (v) { if (v.file === name) title = v.title || v.file; });
    /* اسم الملف الخام ما يتعرضش للمستخدم — ولو مفيش عنوان معروف نقول «التسجيل المختار» */
    if (/\.(mp3|ogg|m4a|wav)$/i.test(String(title))) title = "التسجيل المختار";
    var line;
    if (!name) line = "لسه على الأذان الافتراضي.";
    else if (bridgeFn("getAdhanVoice")) line = "المؤذن المختار: " + title + " — والغلاف شايفه.";
    else if (insideApp()) line = "محفوظ هنا (" + title + ")، والغلاف ده لسه مش بياخده — نزّل نسخة أحدث.";
    else line = "محفوظ هنا (" + title + "). الأذان في المتصفح بس، والتنبيهات جوه التطبيق.";
    return '<div class="card"><div class="row"><b>المؤذن الحالي</b></div>' +
      '<div class="muted small mt" data-latin>' + esc(line) + "</div></div>";
  }

  function render() {
    var host = document.getElementById("screen-adhan");
    if (!host) return;
    loadVoices();
    host.innerHTML =
      (typeof sectionTitle === "function" ? sectionTitle("اختيار المؤذن") : '<div class="section-title">اختيار المؤذن</div>') +
      statusHtml() + rowsHtml() +
      '<div class="card rd-credits" data-latin><b>عن الأصوات</b>' +
        '<div class="muted small mt">الأصوات بتتنزّل من السيرفر عند الاختيار، وبتفضل على الجهاز عشان تشتغل من غير نت.</div>' +
      "</div>" +
      '<div class="card rd-credits" data-latin><b>الحقوق</b>' +
        '<div class="muted small mt">أذان المغرب بالمسجد الحرام (٢٥ فبراير ٢٠١٢) — تصوير 3omar Faruq — CC BY 3.0</div>' +
        '<div class="muted small mt">أذان المسجد الحرام (٢١ يناير ٢٠١٣) — تصوير Seyfula Islam — CC BY 3.0</div>' +
        '<div class="muted small mt">«Beautiful adhan» — Adam-synagda — CC0 1.0</div>' +
        '<div class="muted small mt"><b>مقطع الإقامة:</b> «Iqama during Ramadan» — المؤلف <b>daSupremo</b> — ' +
          'المصدر: <span data-latin>commons.wikimedia.org/wiki/File:Iqama_during_Ramadan.wav</span> — ' +
          'الترخيص: <span data-latin>CC BY-SA 4.0</span> (<span data-latin>creativecommons.org/licenses/by-sa/4.0/</span>). ' +
          'الملف معدّل: تحويل لمونو MP3 وتعديل مستوى الصوت.</div>' +
        '<div class="muted tiny mt">التسجيلات من ويكيميديا كومنز. رخصة CC BY بتشترط ذكر المصوّر، والاسم اللي في الرخصة هو مصوّر التسجيل مش المؤذّن.</div>' +
      "</div>";
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest("[data-av]") : null;
    if (!el) return;
    var act = el.getAttribute("data-av");
    if (act === "pick") { ev.preventDefault(); choose(el.getAttribute("data-file")); return; }
    if (act === "preview") { ev.preventDefault(); playPreview(el.getAttribute("data-file")); return; }
    if (act === "retry") { ev.preventDefault(); failed = false; voices = null; loading = false; render(); return; }
  }, true);

  if (window.RP && typeof window.RP.onScreenChange === "function") {
    try { window.RP.onScreenChange(function (name) { if (name === "adhan") render(); else stopPreview(); }); } catch (e) {}
  }

  function boot() {
    if (window.RP) window.RP.register("adhan", render);
    else if (window.SCREEN_RENDERERS) window.SCREEN_RENDERERS.adhan = render;
    loadVoices();
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();

  window.DKAdhan = { render: render, choose: choose, voices: function () { return voices; }, currentName: currentName };
})();
