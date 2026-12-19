(function () {
  "use strict";

  var KEY = "rp-learn-v1";             /* إعدادات وضع التعلم بس */
  var TIMING_API = "https://api.quran.com/api/v4/verses/by_key/";

  var L = {
    big: 1,          /* الخط الكبير */
    auto: 1,         /* بعد آخر تكرار: الآية اللي بعدها ولا نقف */
    repeat: 2,       /* كام مرة تتكرر الآية قبل ما نكمّل */
    pick: "",        /* "" | "reciter" | "surah" */
    recSearch: "",
    surahSearch: "",
    err: ""
  };
  try {
    var raw = JSON.parse(localStorage.getItem(KEY) || "null");
    if (raw && typeof raw === "object") {
      if (raw.big === 0 || raw.big === 1) L.big = raw.big;
      if (raw.auto === 0 || raw.auto === 1) L.auto = raw.auto;
      if (Number(raw.repeat) >= 1 && Number(raw.repeat) <= 10) L.repeat = Number(raw.repeat);
    }
  } catch (e) {}
  function saveL() {
    try { localStorage.setItem(KEY, JSON.stringify({ big: L.big, auto: L.auto, repeat: L.repeat })); } catch (e) {}
  }

  function Q() { return window.DKQuran || null; }
  function S() { var q = Q(); return q ? q.state : { surah: 1, ayah: 1, reciter: "alafasy" }; }
  function H() { var q = Q(); return q ? q.H : null; }
  function recs() { var q = Q(); return (q && q.reciters) || []; }
  function esc(t) { var h = H(); return h && h.esc ? h.esc(t) : String(t); }
  function surahName(n) { var h = H(); return h ? h.surahName(n) : "سورة " + n; }
  function surahInfo(n) { var h = H(); return h ? h.surahInfo(n) : null; }
  function ayahsOf(n) { var h = H(); return h ? h.ayahsOf(n) : []; }
  function ayahText(s, a) { var h = H(); return h ? h.ayahText(s, a) : ""; }
  function reciter(id) {
    var list = recs();
    for (var i = 0; i < list.length; i++) if (list[i].id === id) return list[i];
    return list[0] || null;
  }
  function timingId(id) { var r = reciter(id); return (r && r.timing) ? r.timing : null; }
  function toast(msg) {
    if (typeof window.showToast === "function") { try { window.showToast(msg); return; } catch (e) {} }
    if (typeof window.toast === "function") { try { window.toast(msg); } catch (e) {} }
  }

  var MARKS = null;
  try { MARKS = new RegExp("\\p{M}", "gu"); } catch (e) { MARKS = null; }
  function fold(t) {
    t = String(t || "");
    if (MARKS) t = t.replace(MARKS, "");
    else t = t.replace(/[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]/g, "");
    t = t.replace(/\u0640/g, "");
    var out = "";
    for (var i = 0; i < t.length; i++) {
      var c = t.charAt(i);
      if (c === "أ" || c === "إ" || c === "آ" || c === "ٱ") out += "ا";
      else if (c === "ى") out += "ي";
      else if (c === "ة") out += "ه";
      else if (c === "ؤ") out += "و";
      else if (c === "ئ") out += "ي";
      else out += c;
    }
    return out.trim();
  }

  var BASMALA = null;
  function basmalaTokens() {
    if (BASMALA) return BASMALA;
    var t = ayahText(1, 1).split(/\s+/);
    BASMALA = t.map(fold);
    return BASMALA;
  }
  function tokensOf(s, a) {
    var words = String(ayahText(s, a) || "").split(/\s+/).filter(function (x) { return x; });
    var bas = basmalaTokens();
    if (Number(s) !== 1 && words.length > bas.length) {
      var head = words.slice(0, bas.length).map(fold);
      var same = true;
      for (var i = 0; i < bas.length; i++) if (head[i] !== bas[i]) { same = false; break; }
      if (same) return { basmala: words.slice(0, bas.length).join(" "), words: words.slice(bas.length) };
    }
    return { basmala: "", words: words };
  }

  var tcache = {};
  function loadTiming(id, s, a) {
    var tid = timingId(id);
    if (!tid) return Promise.resolve(null);
    var key = tid + ":" + s + ":" + a;
    if (tcache[key] !== undefined) return Promise.resolve(tcache[key]);
    var url = TIMING_API + s + ":" + a + "?audio=" + tid + "&words=true&word_fields=text_uthmani";
    return fetch(url, { cache: "force-cache", signal: AbortSignal.timeout(12000) })
      .then(function (r) { if (!r.ok) throw new Error("HTTP " + r.status); return r.json(); })
      .then(function (body) {
        var verse = body && body.verse;
        var segs = verse && verse.audio && verse.audio.segments;
        var qwords = [];
        if (verse && Array.isArray(verse.words)) {
          verse.words.forEach(function (w) {
            if (w && w.char_type_name !== "end") qwords.push(String(w.text_uthmani || ""));
          });
        }
        var out = { segments: [], qwords: qwords };
        if (Array.isArray(segs)) {
          segs.forEach(function (seg) {
            if (!Array.isArray(seg) || seg.length < 4) return;
            var from = Number(seg[0]), to = Number(seg[1]), start = Number(seg[2]), end = Number(seg[3]);
            if (!(from >= 0) || !(to > from) || !(start >= 0) || !(end > start)) return;
            out.segments.push({ from: from, to: to, start: start, end: end });
          });
        }
        if (!out.segments.length) out = null;
        tcache[key] = out;
        return out;
      })
      .catch(function (e) { /* فشل التوقيت مش فشل صوت: بنكمل بلا تقسيم */ tcache[key] = null; return null; });
  }

  function align(words, qwords) {
    if (!words.length || !qwords.length) return null;
    var LW = words.map(fold), QW = qwords.map(fold);
    var map = [], i = 0, j = 0;
    while (i < LW.length) {
      if (j >= QW.length) return null;
      if (LW[i] === QW[j]) { map[i] = [j, j]; i++; j++; continue; }
      if (!QW[j]) {                        /* علامة وقف واقفة لوحدها عند quran.com */
        if (i > 0) map[i - 1][1] = j;
        j++; continue;
      }
      if (QW[j].indexOf(LW[i]) === 0 || LW[i].indexOf(QW[j]) === 0) { map[i] = [j, j]; i++; j++; continue; }
      return null;
    }
    return map;
  }

  var A = null;
  var P = {
    s: 0, a: 0, left: 0,       /* left = فاضل كام تكرار للآية الحالية */
    words: [], map: null, segs: null, cur: -1,
    started: false, gap: null, raf: 0, src: "", failed: false
  };

  function audioEl() {
    if (A) return A;
    A = new Audio();
    A.preload = "metadata";
    A.addEventListener("timeupdate", onTime);
    A.addEventListener("ended", onEnded);
    A.addEventListener("loadedmetadata", function () { paintTimes(); });
    A.addEventListener("error", function () {
      if (!A || !A.getAttribute("src")) return;
      fail("التلاوة مش راضية تشتغل — يمكن النت واقف. جرّب قارئ تاني.");
    });
    A.addEventListener("play", function () { updatePlayBtn(); });
    A.addEventListener("pause", function () { updatePlayBtn(); });
    return A;
  }

  function quietOthers() {
    try { if (window.DKQuran && window.DKQuran.stop) window.DKQuran.stop(); } catch (e) {}
    try { if (typeof window.stopSurahAudio === "function") window.stopSurahAudio(); } catch (e) {}
    try {
      if (window.Dhikr && window.Dhikr.AudioManager && window.Dhikr.AudioManager.stop) window.Dhikr.AudioManager.stop();
    } catch (e) {}
    try {
      if (window.Dhikr && window.Dhikr.QuranAudio && window.Dhikr.QuranAudio.stop) window.Dhikr.QuranAudio.stop();
    } catch (e) {}
    try {
      if (typeof window.adhanAudio !== "undefined" && window.adhanAudio && window.adhanAudio.pause) window.adhanAudio.pause();
    } catch (e) {}
  }

  function urlOf(s, a) {
    var q = Q();
    if (!q || !q.url) return "";
    return q.url(S().reciter, s, a);
  }

  function isPlaying() { return !!(A && !A.paused && !A.ended && A.src && !P.failed); }

  var watchTimer = null;
  function otherSoundPlaying() {
    var list = [];
    try { if (window.DKQuran && window.DKQuran.audioEl) list.push(window.DKQuran.audioEl()); } catch (e) {}
    try { var l = document.getElementById("surah-audio"); if (l) list.push(l); } catch (e) {}
    try { if (window.Dhikr && window.Dhikr.AudioManager && window.Dhikr.AudioManager.el) list.push(window.Dhikr.AudioManager.el); } catch (e) {}
    try { if (typeof window.adhanAudio !== "undefined" && window.adhanAudio) list.push(window.adhanAudio); } catch (e) {}
    var dom = document.querySelectorAll("audio,video");
    for (var i = 0; i < dom.length; i++) list.push(dom[i]);
    for (var j = 0; j < list.length; j++) {
      var el = list[j];
      if (el && el !== A && !el.paused && !el.ended) return true;
    }
    return false;
  }
  function startWatch() {
    if (watchTimer) return;
    watchTimer = setInterval(function () {
      if (!A || A.paused) { stopWatch(); return; }
      if (otherSoundPlaying()) {
        stop();
        toast("وقفت وضع التعلم — صوت تاني شغال في التطبيق");
      }
    }, 500);
  }
  function stopWatch() { if (watchTimer) { clearInterval(watchTimer); watchTimer = null; } }

  function setAyah(s, a) {
    var st = S();
    st.surah = Number(s);
    st.ayah = Number(a);
    var h = H();
    if (h && h.save) { try { h.save(); } catch (e) {} }
  }

  function startAyah(s, a, opts) {
    opts = opts || {};
    var st = S();
    var total = ayahsOf(s).length;
    if (!total) return false;
    a = Math.max(1, Math.min(total, Number(a) || 1));
    setAyah(s, a);
    P.s = Number(s); P.a = Number(a);
    P.left = Math.max(0, (Number(L.repeat) || 1) - 1);
    P.cur = -1;
    P.segs = null; P.map = null; P.words = [];
    L.err = "";
    quietOthers();
    var el = audioEl();
    var src = urlOf(P.s, P.a);
    if (!src) { L.err = "مفيش تسجيل للقارئ ده"; updateErr(); return false; }
    el.src = src;
    P.src = src;
    el.currentTime = 0;
    P.failed = false;
    var p = el.play();
    if (p && p.catch) p.catch(function () { fail("المتصفح منع التشغيل — دوس شغّل تاني"); });
    P.started = true;
    startWatch();

    var wantS = P.s, wantA = P.a, wantR = st.reciter;
    loadTiming(wantR, wantS, wantA).then(function (data) {
      if (!data || P.s !== wantS || P.a !== wantA || S().reciter !== wantR) return;
      var tk = tokensOf(wantS, wantA);
      var map = align(tk.words, data.qwords);
      if (!map) return;                    /* مش بنخترع توقيت: مفيش تظليل كلمة بكلمة */
      P.segs = data.segments;
      P.map = map;
      P.words = tk.words;
      paint();
    });
    return true;
  }

  function fail(msg) {
    P.failed = true;
    stopWatch();
    if (P.gap) { clearTimeout(P.gap); P.gap = null; }
    if (A) {
      try { A.pause(); } catch (e) {}
      try { A.removeAttribute("src"); } catch (e) {}
    }
    P.src = "";
    P.started = false;
    P.cur = -1;
    L.err = msg;
    updateErr();
    paint();
    paintTimes();
    updatePlayBtn();
    toast(msg);
  }

  function stop() {
    P.failed = false;
    stopWatch();
    if (P.gap) { clearTimeout(P.gap); P.gap = null; }
    if (A) { try { A.pause(); A.removeAttribute("src"); A.load(); } catch (e) {} }
    P.src = "";
    P.started = false; P.cur = -1;
    paint(); paintTimes(); updatePlayBtn();
  }

  function toggle() {
    var want = urlOf(S().surah, S().ayah);
    if (!A || !P.started || !want || P.src !== want) { startAyah(S().surah, S().ayah); afterStart(); return; }
    if (A.paused) { quietOthers(); A.play().catch(function () {}); startWatch(); }
    else { A.pause(); stopWatch(); }
    setTimeout(updatePlayBtn, 60);
  }

  function afterStart() { setTimeout(function () { updatePlayBtn(); }, 120); }

  function onEnded() {
    if (P.failed) return;
    updatePlayBtn();
    if (P.left > 0) {
      P.left--;
      P.gap = setTimeout(function () {
        P.gap = null;
        if (!A || !P.started) return;
        try { A.currentTime = 0; } catch (e) {}
        P.cur = -1; paint();
        A.play().catch(function () {});
        startWatch();
      }, 380);
      return;
    }
    if (L.auto) { nextAyah(true); return; }
    P.started = true;          /* خلص من غير ما نكمّل: الزرار يبقى «شغّل» */
    paint();
  }

  function nextAyah(auto) {
    if (P.failed) return;
    var total = ayahsOf(P.s || S().surah).length;
    var s = P.s || S().surah, a = P.a || S().ayah;
    if (a >= total) {
      stop();
      toast("خلصت " + surahName(s));
      draw();
      return;
    }
    startAyah(s, a + 1);
    draw();
  }

  function prevAyah() {
    var s = P.s || S().surah, a = P.a || S().ayah;
    if (a <= 1) { startAyah(s, 1); draw(); return; }
    startAyah(s, a - 1);
    draw();
  }

  function again() { startAyah(P.s || S().surah, P.a || S().ayah); draw(); }

  function wordAt(ms) {
    if (!P.segs || !P.map) return -1;
    for (var i = 0; i < P.segs.length; i++) {
      var g = P.segs[i];
      if (ms >= g.start && ms < g.end) {
        for (var k = 0; k < P.map.length; k++) {
          var mm = P.map[k];
          if (mm && mm[0] >= g.from && mm[0] < g.to) return k;
        }
        return -1;
      }
    }
    return -1;
  }

  function paint() {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var nodes = host.querySelectorAll(".ql-ayah .ql-w");
    for (var i = 0; i < nodes.length; i++) {
      var on = Number(nodes[i].getAttribute("data-i")) === P.cur;
      if (nodes[i].classList.contains("on") !== on) nodes[i].classList.toggle("on", on);
    }
  }

  function paintTimes() {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var bar = host.querySelector(".ql-seek i");
    var cur = host.querySelector(".ql-tcur");
    var dur = host.querySelector(".ql-tdur");
    var t = (A && A.currentTime) || 0;
    var d = (A && isFinite(A.duration) && A.duration > 0) ? A.duration : 0;
    if (bar) bar.style.width = (d ? Math.min(100, t / d * 100) : 0) + "%";
    if (cur) cur.textContent = clock(t);
    if (dur) dur.textContent = d ? clock(d) : "—";
  }

  function clock(sec) {
    sec = Math.max(0, Math.round(Number(sec) || 0));
    var m = Math.floor(sec / 60), s = sec % 60;
    return m + ":" + (s < 10 ? "0" + s : s);
  }

  function onTime() {
    if (!A) return;
    paintTimes();
    var idx = wordAt(A.currentTime * 1000);
    if (idx !== P.cur) { P.cur = idx; paint(); }
  }

  function updatePlayBtn() {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var btn = host.querySelector('[data-ql="play"]');
    if (!btn) return;
    var playing = isPlaying();
    btn.innerHTML = playing ? "❚❚" : "▶";
    btn.setAttribute("aria-label", playing ? "إيقاف مؤقت" : "شغّل الآية");
    btn.setAttribute("data-state", playing ? "playing" : "paused");
  }

  function updateErr() {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var box = host.querySelector(".ql-errbox");
    if (!box) return;
    box.innerHTML = L.err ? '<div class="qz-note warn">' + esc(L.err) + "</div>" : "";
  }

  function title(t) {
    if (typeof window.sectionTitle === "function") { try { return window.sectionTitle(t); } catch (e) {} }
    return '<h2 class="screen-title">' + esc(t) + "</h2>";
  }

  function modeBarHtml() {
    var h = H();
    if (h && typeof h.modeBar === "function") { try { return h.modeBar(); } catch (e) {} }
    var modes = [["read", "قراءة"], ["adultpage", "صوت وصورة"], ["kidsmap", "أطفال"], ["audio", "صوت فقط"], ["learn", "تعلّم"]];
    return '<div class="qz-modes">' + modes.map(function (m) {
      return '<button class="qz-mode' + (S().mode === m[0] ? " on" : "") + '" data-qz="mode" data-v="' + m[0] + '">' + m[1] + "</button>";
    }).join("") + "</div>";
  }

  function headHtml() {
    var st = S();
    var info = surahInfo(st.surah) || { n: st.surah, name: surahName(st.surah), ayahs: ayahsOf(st.surah).length, type: "Meccan" };
    var total = ayahsOf(st.surah).length || info.ayahs || 0;
    var at = Math.max(1, Math.min(total || 1, Number(st.ayah) || 1));
    var pct = total ? Math.round(at / total * 100) : 0;
    var r = reciter(st.reciter);
    return '<div class="card ql-head">' +
      '<div class="row">' +
        "<div><div class=\"muted small\">" + (info.type === "Meccan" ? "مكية" : "مدنية") + " · " + total + " آية · " + esc(r ? r.name : "") + "</div>" +
        "<b>سورة " + esc(info.name) + "</b></div>" +
        '<div class="row" style="gap:6px">' +
          '<button class="qz-chip" data-ql="pick-surah">السور</button>' +
          '<button class="qz-chip" data-ql="pick-reciter">القارئ</button>' +
        "</div>" +
      "</div>" +
      '<div class="ql-line" role="progressbar" aria-label="تقدمك في السورة" aria-valuemin="1" aria-valuemax="' + total + '" aria-valuenow="' + at + '">' +
        '<i style="width:' + pct + '%"></i></div>' +
      '<div class="ql-meta"><span>آية <b>' + at + "</b> من " + total + "</span>" +
        "<span>التكرار: <b>" + L.repeat + "×</b></span>" +
        "<span>" + (timingId(st.reciter) ? "<b>تظليل كلمة بكلمة</b>" : "من غير توقيتات كلمة بكلمة") + "</span></div>" +
    "</div>";
  }

  function ayahCardHtml() {
    var st = S();
    var tk = tokensOf(st.surah, st.ayah);
    var total = ayahsOf(st.surah).length;
    var body = tk.words.map(function (w, i) {
      return '<span class="ql-w" data-i="' + i + '">' + esc(w) + "</span>";
    }).join(" ");
    var bas = tk.basmala ? '<div class="ql-basmala">﴿ ' + esc(tk.basmala) + " ﴾</div>" : "";
    return '<div class="card ql-ayahcard">' +
      '<div class="ql-count muted small"><span>آية ' + st.ayah + " من " + total + "</span>" +
        '<span class="qz-spacer"></span>' +
        "<span>" + esc((reciter(st.reciter) || {}).name || "") + "</span></div>" +
      bas +
      '<div class="ql-ayah' + (L.big ? " ql-type-big" : "") + '" lang="ar">' + body +
        '<span class="ql-num">' + st.ayah + "</span></div>" +
      '<div class="ql-audio">' +
        '<div class="ql-seek" data-ql="seek" role="slider" aria-label="موضع التلاوة في الآية"><i></i></div>' +
        '<div class="ql-times"><span class="ql-tcur">0:00</span><span class="ql-tdur">—</span></div>' +
      "</div>" +
      '<div class="ql-errbox"></div>' +
    "</div>";
  }

  function controlsHtml() {
    return '<div class="card ql-ctrl">' +
      '<div class="ql-big">' +
        '<button class="ql-round" data-ql="prev" aria-label="الآية السابقة">›</button>' +
        '<button class="ql-play" data-ql="play" aria-label="شغّل الآية">▶</button>' +
        '<button class="ql-round" data-ql="next" aria-label="الآية التالية">‹</button>' +
      "</div>" +
      '<div class="ql-row">' +
        '<button class="qz-chip" data-ql="again">أعد الآية</button>' +
        '<button class="qz-chip' + (L.auto ? " on" : "") + '" data-ql="auto" aria-pressed="' + (L.auto ? "true" : "false") + '">' +
          (L.auto ? "بعد التكرار: الآية التالية" : "بعد التكرار: وقوف") + "</button>" +
        '<button class="qz-chip" data-ql="bookmark">حفظ الموضع</button>' +
      "</div>" +
    "</div>";
  }

  function settingsHtml() {
    var st = S();
    var r = reciter(st.reciter) || { name: "" };
    var hasTiming = !!timingId(st.reciter);
    var repeats = [1, 2, 3, 4, 5, 7, 10].map(function (n) {
      return '<button class="qz-chip' + (Number(L.repeat) === n ? " on" : "") + '" data-ql="repeat" data-v="' + n + '">' + n + "×</button>";
    }).join("");
    return '<div class="card">' +
      '<div class="row" style="margin-bottom:6px"><b>إعدادات وضع التعلم</b>' +
        '<span class="muted small">بتتذكر لوحدها</span></div>' +
      '<button class="qz-arow" data-ql="pick-reciter">' +
        '<span class="qz-alabel">القارئ</span><span class="qz-aval">' + esc(r.name) + "</span><span class=\"qz-achev\">›</span></button>" +
      '<div class="qz-arow" style="cursor:default">' +
        '<span class="qz-alabel">التكرار</span><span class="qz-aval">' + L.repeat + " مرة لكل آية</span></div>" +
      '<div class="qz-bar" style="margin:8px 0 2px">' + repeats + "</div>" +
      '<button class="qz-arow" data-ql="big" aria-pressed="' + (L.big ? "true" : "false") + '">' +
        '<span class="qz-alabel">الخط الكبير</span><span class="qz-spacer"></span>' +
        '<span class="ql-switch' + (L.big ? " on" : "") + '"></span></button>' +
      '<button class="qz-arow" data-ql="pick-surah">' +
        '<span class="qz-alabel">السورة</span><span class="qz-aval">' + esc(surahName(st.surah)) + "</span><span class=\"qz-achev\">›</span></button>" +
      '<div class="qz-note' + (hasTiming ? "" : " warn") + '">' +
        (hasTiming
          ? "التظليل كلمة بكلمة من توقيتات القارئ نفسه (" + esc(r.name) + "). لما توقف أو تغيّر الآية، التظليل بيرجع من الأول."
          : "القارئ " + esc(r.name) + " مالوش توقيتات كلمة بكلمة في بيانات التطبيق، فالتظليل الكلمة بكلمة مقفول هنا — بنعلّم الآية الشغالة بس. " +
            "اختار قارئ عليه «كلمة بكلمة» لو عايز التظليل.") +
      "</div>" +
    "</div>";
  }

  function reciterPickerHtml() {
    var q = fold(L.recSearch || "");
    var list = recs().filter(function (r) {
      return !q || fold(r.name).indexOf(q) >= 0 || (r.country && fold(r.country).indexOf(q) >= 0);
    });
    var st = S();
    return '<div class="card ql-pickcard">' +
      '<div class="row" style="margin-bottom:8px"><b>القارئ (' + (q ? list.length + " من " + recs().length : recs().length) + ")</b>" +
        '<button class="qz-chip" data-ql="pick-close">اقفل</button></div>' +
      '<input class="qz-search" placeholder="ابحث باسم القارئ أو بلده" value="' + esc(L.recSearch || "") + '" data-ql-field="recSearch">' +
      '<div class="qz-surahs">' + (list.map(function (r) {
        return '<button class="qz-rec' + (st.reciter === r.id ? " on" : "") + '" data-ql="reciter" data-v="' + r.id + '">' +
          "<span>" + esc(r.name) + "</span>" +
          (r.timing ? '<span class="ql-badge">كلمة بكلمة</span>' : "") +
          (r.country ? '<span class="c">' + esc(r.country) + "</span>" : "") + "</button>";
      }).join("") || '<div class="ql-empty">مفيش قارئ بالاسم ده</div>') + "</div></div>";
  }

  function surahPickerHtml() {
    var q = fold(L.surahSearch || "");
    var list = (Q() && Q().data && Q().data.surahs) || [];
    var rows = list.filter(function (s) {
      return !q || fold(s.name).indexOf(q) >= 0 || String(s.n) === q;
    }).map(function (s) {
      return '<button class="qz-srow' + (Number(S().surah) === s.n ? " on" : "") + '" data-ql="surah" data-v="' + s.n + '">' +
        '<span class="n">' + s.n + "</span><span><b>" + esc(s.name) + "</b><i>" +
        (s.type === "Meccan" ? "مكية" : "مدنية") + " · " + s.ayahs + " آية</i></span></button>";
    }).join("");
    return '<div class="card ql-pickcard">' +
      '<div class="row" style="margin-bottom:8px"><b>السور</b>' +
        '<button class="qz-chip" data-ql="pick-close">اقفل</button></div>' +
      '<input class="qz-search" placeholder="ابحث باسم السورة أو رقمها" value="' + esc(L.surahSearch || "") + '" data-ql-field="surahSearch">' +
      '<div class="qz-surahs">' + (rows || '<div class="ql-empty">مفيش سورة بالاسم ده</div>') + "</div></div>";
  }

  function draw() {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var q = Q();
    if (!q) return;
    if (!q.isReady()) {
      host.innerHTML = title("وضع التعلم") + modeBarHtml() +
        '<div class="card"><div class="qz-loading"><span class="ql-spin"></span> بنجهّز النص الكامل…</div></div>';
      if (!draw.__tries) draw.__tries = 0;
      if (draw.__tries >= 2) {
        host.innerHTML = title("وضع التعلم") + modeBarHtml() +
          '<div class="card"><b>مش قادر أحمّل النص</b>' +
          '<div class="muted small" style="margin-top:8px">يمكن النت واقف. جرّب تاني.</div>' +
          '<button class="btn" data-ql="retry" style="margin-top:10px">إعادة المحاولة</button></div>';
        return;
      }
      if (draw.__busy) return;
      draw.__busy = true;
      setTimeout(function () {
        q.load().then(function () { draw.__busy = false; draw.__tries = 0; draw(); })
          .catch(function () { draw.__busy = false; draw.__tries = (draw.__tries || 0) + 1; draw(); });
      }, 3000);
      return;
    }
    if (L.pick === "reciter" && !recs().length) L.pick = "";
    var picker = L.pick === "reciter" ? reciterPickerHtml() : L.pick === "surah" ? surahPickerHtml() : "";
    host.innerHTML = title("وضع التعلم") + modeBarHtml() + headHtml() + picker + ayahCardHtml() + controlsHtml() + settingsHtml();
    paintTimes();
    paint();
    updatePlayBtn();
    updateErr();
  }

  function onScreen() {
    var host = document.getElementById("screen-quran");
    return !!(host && host.classList.contains("active"));
  }

  document.addEventListener("click", function (ev) {
    var t = ev.target;
    if (!t || !t.closest) return;

    var modeBtn = t.closest('[data-qz="mode"]');
    if (modeBtn && modeBtn.getAttribute("data-v") !== "learn") { stop(); return; }
    var navBtn = t.closest("[data-screen]");
    if (navBtn && navBtn.getAttribute("data-screen") !== "quran") { stop(); return; }
    if (t.closest('[data-qz="kids-open"]')) { stop(); return; }

    if (!onScreen()) return;
    var el = t.closest("[data-ql]");
    if (!el) return;
    var act = el.getAttribute("data-ql"), v = el.getAttribute("data-v");
    var st = S();

    if (act === "play") { toggle(); return; }
    if (act === "next") { nextAyah(); return; }
    if (act === "prev") { prevAyah(); return; }
    if (act === "again") { again(); return; }
    if (act === "auto") { L.auto = L.auto ? 0 : 1; saveL(); draw(); return; }
    if (act === "big") { L.big = L.big ? 0 : 1; saveL(); draw(); return; }
    if (act === "repeat") {
      var n = Number(v) || 1;
      L.repeat = Math.max(1, Math.min(10, n));
      saveL();
      if (P.started) startAyah(P.s || st.surah, P.a || st.ayah);
      draw();
      return;
    }
    if (act === "bookmark") {
      try {
        if (typeof state === "object" && state) {
          state.bookmark = { surah: Number(st.surah), ayah: Number(st.ayah), name: surahName(st.surah) };
          if (typeof saveState === "function") saveState();
          toast("اتحفظ الموضع: " + surahName(st.surah) + " · آية " + st.ayah);
        }
      } catch (e) {}
      return;
    }
    if (act === "pick-reciter") { L.pick = L.pick === "reciter" ? "" : "reciter"; L.recSearch = ""; draw(); return; }
    if (act === "pick-surah") { L.pick = L.pick === "surah" ? "" : "surah"; L.surahSearch = ""; draw(); return; }
    if (act === "pick-close") { L.pick = ""; draw(); return; }
    if (act === "reciter") {
      st.reciter = v;
      var h = H();
      if (h && h.save) { try { h.save(); } catch (e) {} }
      L.pick = "";
      if (P.started) startAyah(P.s || st.surah, P.a || st.ayah);
      draw();
      return;
    }
    if (act === "surah") {
      var sn = Number(v) || 1;
      L.pick = "";
      stop();
      setAyah(sn, 1);
      P.s = sn; P.a = 1;
      draw();
      return;
    }
    if (act === "retry") { draw.__tries = 0; draw.__busy = false; draw(); return; }
    if (act === "seek") {
      if (!A || !P.started || !isFinite(A.duration) || !A.duration) return;
      var rect = el.getBoundingClientRect();
      var x = (rect.right - ev.clientX) / Math.max(1, rect.width);
      x = Math.max(0, Math.min(1, x));
      try { A.currentTime = x * A.duration; } catch (e) {}
      onTime();
      return;
    }
  }, false);

  document.addEventListener("input", function (ev) {
    var el = ev.target;
    if (!el || !el.getAttribute || !onScreen()) return;
    var field = el.getAttribute("data-ql-field");
    if (!field) return;
    if (field === "recSearch") { L.recSearch = el.value; redrawPicker("reciter"); return; }
    if (field === "surahSearch") { L.surahSearch = el.value; redrawPicker("surah"); return; }
  });

  function redrawPicker(kind) {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var old = host.querySelector(".ql-pickcard");
    if (!old) return;
    var box = document.createElement("div");
    box.innerHTML = kind === "reciter" ? reciterPickerHtml() : surahPickerHtml();
    var fresh = box.firstChild;
    old.parentNode.replaceChild(fresh, old);
    var input = fresh.querySelector("input");
    if (input) { input.focus(); try { input.setSelectionRange(input.value.length, input.value.length); } catch (e) {} }
  }

  document.addEventListener("play", function (ev) {
    var el = ev.target;
    if (!el || el === A) return;
    if (el.tagName !== "AUDIO" && el.tagName !== "VIDEO") return;
    if (A && !A.paused) stop();
  }, true);

  /* تسجيل وضع التعلم: الموديول ممكن يتحمّل قبل quran-mushaf، فالتسجيل المباشر
     كان بيفشل في صمت ووضع التعلم يفتح الرئيسية كأنه ميت. بنسجّله معلّق وبنعيد
     المحاولة، وquran-mushaf بيسحب المعلّق لما يجهز. */
  window.DK_PENDING_VIEWS = window.DK_PENDING_VIEWS || {};
  window.DK_PENDING_VIEWS.learn = draw;
  function tryRegisterLearn() {
    try {
      if (window.DKQuran && typeof window.DKQuran.registerView === "function") {
        window.DKQuran.registerView("learn", draw);
        return true;
      }
    } catch (e) {}
    return false;
  }
  if (!tryRegisterLearn()) {
    setTimeout(tryRegisterLearn, 400);
    setTimeout(tryRegisterLearn, 1500);
    document.addEventListener("dkquran-ready", tryRegisterLearn);
  }

  window.DK_LEARN = {
    draw: draw,
    stop: stop,
    state: L,
    play: P,
    hasTiming: function () { return !!timingId(S().reciter); },
    seek: function (sec) { if (A && isFinite(A.duration)) { A.currentTime = Math.max(0, Math.min(A.duration, Number(sec) || 0)); onTime(); } },
    debug: function () {
      var st = S();
      var on = [];
      var nodes = document.querySelectorAll("#screen-quran .ql-w.on");
      for (var i = 0; i < nodes.length; i++) on.push(Number(nodes[i].getAttribute("data-i")));
      return {
        mode: st.mode, surah: st.surah, ayah: st.ayah, reciter: st.reciter,
        timingId: timingId(st.reciter),
        src: A ? A.src : "", paused: A ? A.paused : true,
        t: A ? Number(A.currentTime.toFixed(2)) : 0,
        dur: (A && isFinite(A.duration)) ? Number(A.duration.toFixed(2)) : 0,
        wordIdx: P.cur, onWords: on,
        wordsMapped: P.map ? P.map.length : 0,
        segments: P.segs ? P.segs.length : 0,
        repeat: L.repeat, left: P.left, auto: L.auto, big: L.big,
        playing: isPlaying()
      };
    }
  };
})();
