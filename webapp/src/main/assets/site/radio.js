/* ============================================================
   إذاعة القرآن — بث مباشر
   المحطات دي كلها بث عام اتأكدنا منه وقت البناء: كل رابط رجّع
   200 + audio/mpeg من غير 403. مفيش ملف صوت محفوظ عندنا —
   المشغّل بيفتح رابط المحطة على طول، فالحقوق تفضل لأصحابها.
   ============================================================ */
(function () {
  "use strict";

  var KEY = "rp-radio-station";

  var STATIONS = [
    { id: "cairo", name: "إذاعة القرآن الكريم من القاهرة", sub: "بث عام · الهيئة الوطنية للإعلام", url: "https://stream.radiojar.com/8s5u5tpdtwzuv" },
    { id: "tarateel", name: "تراتيل", sub: "تلاوات متتابعة", url: "https://backup.qurango.net/radio/tarateel" },
    { id: "minshawi", name: "الشيخ محمد صديق المنشاوي", sub: "مرتل", url: "https://backup.qurango.net/radio/mohammed_siddiq_alminshawi" },
    { id: "hussary", name: "الشيخ محمود خليل الحصري", sub: "مرتل", url: "https://backup.qurango.net/radio/mahmoud_khalil_alhussary" },
    { id: "maher", name: "الشيخ ماهر المعيقلي", sub: "مرتل", url: "https://backup.qurango.net/radio/maher" },
    { id: "sudais", name: "الشيخ عبدالرحمن السديس", sub: "مرتل", url: "https://backup.qurango.net/radio/abdulrahman_alsudaes" },
    { id: "shuraim", name: "الشيخ سعود الشريم", sub: "مرتل", url: "https://backup.qurango.net/radio/saud_alshuraim" },
    { id: "dosari", name: "الشيخ ياسر الدوسري", sub: "مرتل", url: "https://backup.qurango.net/radio/yasser_aldosari" },
    { id: "ajamy", name: "الشيخ أحمد العجمي", sub: "مرتل", url: "https://backup.qurango.net/radio/ahmad_alajmy" }
  ];

  var audio = null;
  var watchdog = null;
  var state = { id: "", status: "idle", error: "" }; /* idle | loading | playing | error */

  function byId(id) {
    for (var i = 0; i < STATIONS.length; i++) if (STATIONS[i].id === id) return STATIONS[i];
    return null;
  }
  function savedId() { try { return localStorage.getItem(KEY) || ""; } catch (e) { return ""; } }
  function remember(id) { try { localStorage.setItem(KEY, id); } catch (e) {} }

  function ensureAudio() {
    if (audio) return audio;
    audio = new Audio();
    audio.preload = "none";
    audio.addEventListener("playing", function () {
      clearTimeout(watchdog);
      state.status = "playing";
      state.error = "";
      paint();
    });
    audio.addEventListener("waiting", function () {
      if (state.status !== "playing") { state.status = "loading"; paint(); }
    });
    audio.addEventListener("pause", function () {
      if (state.status === "playing") { state.status = "idle"; paint(); }
    });
    audio.addEventListener("error", function () {
      if (state.status === "idle") return;
      fail("المحطة مش راجعة دلوقتي — جرّب محطة تانية");
    });
    return audio;
  }

  function fail(msg) {
    clearTimeout(watchdog);
    state.status = "error";
    state.error = msg;
    try { if (audio) { audio.pause(); } } catch (e) {}
    paint();
  }

  function play(id) {
    var st = byId(id);
    if (!st) return;
    var a = ensureAudio();
    state.id = id;
    state.status = "loading";
    state.error = "";
    remember(id);
    paint();
    try {
      a.src = st.url;
      a.load();
      var p = a.play();
      if (p && p.catch) p.catch(function () { fail("التشغيل ما بدأش — دوس «تشغيل» تاني"); });
    } catch (e) {
      fail("المحطة مش راجعة دلوقتي — جرّب محطة تانية");
    }
    clearTimeout(watchdog);
    watchdog = setTimeout(function () {
      if (state.status !== "playing") fail("المحطة مش راجعة دلوقتي — جرّب محطة تانية");
    }, 15000);
  }

  function stop() {
    clearTimeout(watchdog);
    state.status = "idle";
    state.error = "";
    try { if (audio) audio.pause(); } catch (e) {}
    paint();
  }

  /* ---------- الرسم ---------- */
  function heroHtml() {
    var st = byId(state.id) || byId(savedId());
    var name = st ? st.name : "اختار محطة من تحت";
    var sub = st ? st.sub : "بث مباشر — محتاج نت";
    var playing = state.status === "playing";
    var line = "";
    if (state.status === "loading") line = '<div class="muted small mt">بيوصل للمحطة…</div>';
    else if (state.status === "playing") line = '<div class="rd-live mt">شغالة دلوقتي — بث مباشر</div>';
    else if (state.status === "error") line = '<div class="rd-err mt">' + st_esc(state.error) + "</div>";
    else line = '<div class="muted small mt">اختار محطة ودوس تشغيل.</div>';
    line += '<div class="muted tiny mt">الصوت بيقف لو خرجت من التطبيق أو قفلت الشاشة — ده قيد الغلاف، مش عطل في المحطة.</div>';
    return '<div class="card rd-hero">' +
      '<div class="row"><div style="flex:1">' +
        '<div class="rd-badge">بث مباشر</div>' +
        '<b class="rd-name">' + st_esc(name) + "</b>" +
        '<div class="muted tiny">' + st_esc(sub) + "</div>" +
      "</div>" +
      '<button class="rd-play' + (playing ? " on" : "") + '" data-rd="toggle" aria-label="' + (playing ? "إيقاف" : "تشغيل") + '">' +
        (playing ? "&#10074;&#10074;" : "&#9654;") + "</button>" +
      "</div>" + line + "</div>";
  }

  function listHtml() {
    var cur = state.status === "playing" || state.status === "loading" ? state.id : "";
    var rows = STATIONS.map(function (s) {
      return '<button class="rd-station' + (s.id === cur ? " on" : "") + '" data-rd="station" data-id="' + s.id + '">' +
        '<span class="rd-st-name">' + st_esc(s.name) + "</span>" +
        '<span class="rd-st-sub">' + st_esc(s.sub) + "</span>" +
        (s.id === cur && state.status === "playing" ? '<span class="rd-eq" aria-hidden="true"><i></i><i></i><i></i></span>' : "") +
        "</button>";
    }).join("");
    return '<div class="rd-list">' + rows + "</div>";
  }

  function creditsHtml() {
    return '<div class="card rd-credits">' +
      '<b>الحقوق والمصادر</b>' +
      '<div class="muted small mt">إذاعة القرآن الكريم من القاهرة: بث عام من الهيئة الوطنية للإعلام (مصر) — بنفتح رابط البث زي ما هو.</div>' +
      '<div class="muted small mt">محطات القرّاء: شبكة <span dir="ltr">mp3quran.net</span> (<span dir="ltr">qurango.net</span>)، اللي بتنشر روابط البث دي للتطبيقات.</div>' +
      '<div class="muted small mt">مفيش أي تسجيل محفوظ عندنا ولا على السيرفر — كل حاجة بث مباشر من المصدر.</div>' +
      '<div class="muted small mt">نص القرآن في التطبيق: مشروع تنزيل <span dir="ltr">Tanzil.net</span> (CC-BY).</div>' +
      "</div>";
  }

  function st_esc(t) {
    return String(t == null ? "" : t).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
  }

  function render() {
    var host = document.getElementById("screen-radio");
    if (!host) return;
    host.innerHTML =
      (typeof sectionTitle === "function" ? sectionTitle("إذاعة القرآن") : '<div class="section-title">إذاعة القرآن</div>') +
      heroHtml() + listHtml() + creditsHtml();
    paintBar();
  }

  function paint() { render(); }

  /* شريط صغير بره الشاشة، عشان الصوت يفضل باين وإيقافه في متناول اليد */
  function paintBar() {
    var bar = document.getElementById("rp-radio-bar");
    var onRadio = (typeof currentScreen === "string") && currentScreen === "radio";
    var playing = state.status === "playing" || state.status === "loading";
    if (!playing || onRadio) {
      if (bar) bar.remove();
      document.body.classList.remove("rd-bar-on");
      return;
    }
    if (!bar) {
      bar = document.createElement("div");
      bar.id = "rp-radio-bar";
      bar.className = "rp-now-playing rd-bar";
      document.body.appendChild(bar);
    }
    var st = byId(state.id);
    bar.innerHTML = '<span class="rp-np-text">إذاعة القرآن · ' + st_esc(st ? st.name : "") + "</span>" +
      '<button class="rp-np-stop" data-rd="toggle">إيقاف</button>';
    /* الشريط عائم فوق المحتوى — بنسيب مساحة تحته عشان ما يغطيش آخر صف */
    document.body.classList.add("rd-bar-on");
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest("[data-rd]") : null;
    if (!el) return;
    var act = el.getAttribute("data-rd");
    if (act === "toggle") {
      ev.preventDefault();
      if (state.status === "playing" || state.status === "loading") stop();
      else play(state.id || savedId() || STATIONS[0].id);
      return;
    }
    if (act === "station") {
      ev.preventDefault();
      play(el.getAttribute("data-id"));
      return;
    }
  }, true);

  /* أي تغيير شاشة بيظبّط الشريط (الصوت بيفضل شغال لوحده) */
  if (window.RP && typeof window.RP.onScreenChange === "function") {
    try { window.RP.onScreenChange(function () { paintBar(); }); } catch (e) {}
  }

  function boot() {
    if (window.RP) window.RP.register("radio", render);
    else if (window.SCREEN_RENDERERS) window.SCREEN_RENDERERS.radio = render;
    var last = savedId();
    if (last) state.id = last;
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();

  window.DKRadio = {
    render: render,
    play: play,
    stop: stop,
    stations: STATIONS,
    isPlaying: function () { return state.status === "playing"; }
  };
})();
