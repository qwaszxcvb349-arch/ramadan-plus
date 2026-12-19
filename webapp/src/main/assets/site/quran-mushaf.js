(function () {
  "use strict";

  var KEY = "rp-quran-v2";
  var D = { ready: false, error: null, surahs: [], bySurah: {}, ayahs: [null], pages: [], juzs: [], starts: [] };

  var S = {
    mode: "home",       // home | read | page | audio | kids
    surah: 1,
    ayah: 1,
    page: 1,
    reciter: "alafasy",
    repeat: 1,
    size: 1,
    kidsRepeat: true,
    shuffle: false,
    sleep: 0,
    search: "",
    recSearch: "",
    tab: "surahs",      // surahs | juzs | pages
    audioImage: "none", // none | page — وضع الصوت بس: الصورة اختيارية
    audioPick: false,   // فهرس السور جوه وضع الصوت
    audioMore: false,   // «المزيد» في وضع الصوت: كل الخيارات المتقدمة
    q: ""               // بحث في نص القرآن
  };
  try {
    var saved = JSON.parse(localStorage.getItem(KEY) || "null");
    if (saved && typeof saved === "object") for (var k in saved) if (k in S && k !== "recSearch" && k !== "search" && k !== "q") S[k] = saved[k];
  } catch (e) {}
  function save() { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) {} }

  var RECS = window.DK_RECITERS || [];
  var TIMING = window.DK_TIMING_BASE || {};

  function rec(id) { for (var i = 0; i < RECS.length; i++) if (RECS[i].id === id) return RECS[i]; return RECS[0] || null; }
  function recName(id) { var r = rec(id); return r ? r.name : ""; }
  function pad3(n) { n = String(n); while (n.length < 3) n = "0" + n; return n; }

  function fold(t) {
    var out = "";
    for (var i = 0; i < t.length; i++) {
      var c = t.charAt(i), code = t.charCodeAt(i);
      if ((code >= 0x064B && code <= 0x0652) || code === 0x0670 || (code >= 0x06D6 && code <= 0x06ED) || code === 0x0640) continue;
      if (c === "أ" || c === "إ" || c === "آ" || c === "ٱ") out += "ا";
      else if (c === "ى") out += "ي";
      else if (c === "ة") out += "ه";
      else if (c === "ؤ") out += "و";
      else if (c === "ئ") out += "ي";
      else out += c;
    }
    return out.trim();
  }

  /* عدّاد التحميل: بيتحسب من الملفات اللي خلصت فعلًا (مجموعة مفاتيح) — مش عدّ
     كل محاولة، عشان ما يطلعش «٦ من ٤» لما ملف يفشل ويتعاد. */
  var LOAD = { total: 4, done: 0, startedAt: 0, files: {}, retrying: 0, lastError: "" };
  /* نص المصحف كملفات محلية. التطبيق يقدر يسأل عن حالته وينزّله من غير ما يفتح شاشة القرآن. */
  var MTEXT_FILES = ["./quran/quran_index.tsv", "./quran/quran_uthmani.txt", "./quran/pages.txt", "./quran/juzs.txt"];
  function mtextStatus() {
    return caches.open("ramadan-plus-shell").catch(function () { return null; }).then(function (c) {
      if (!c) return { ready: false, count: 0, total: MTEXT_FILES.length };
      return Promise.all(MTEXT_FILES.map(function (f) {
        return c.match(f).then(function (hit) { return hit && hit.ok ? 1 : 0; }).catch(function () { return 0; });
      })).then(function (rows) {
        var have = rows.reduce(function (a, b) { return a + b; }, 0);
        return { ready: have === MTEXT_FILES.length, count: have, total: MTEXT_FILES.length };
      });
    });
  }
  function mtextDownload() {
    return caches.open("ramadan-plus-shell").catch(function () { return null; }).then(function (c) {
      if (!c) return { ready: false, count: 0, total: MTEXT_FILES.length };
      var chain = Promise.resolve();
      MTEXT_FILES.forEach(function (f) {
        chain = chain.then(function () {
          return c.match(f).then(function (hit) {
            if (hit && hit.ok) return null;
            return fetch(f, { cache: "reload", signal: AbortSignal.timeout(30000) })
              .then(function (r) { if (r && r.ok) return c.put(f, r.clone()); }).catch(function () { /* صامت-مقصود: ملف واحد فشل في تنزيل النص — الحالة بتتحسب في status وتتعرض للمستخدم */ return null; });
          });
        });
      });
      return chain.then(mtextStatus);
    }).then(function (st) {
      try { console.log("mushaf text: " + st.count + "/" + st.total + " ready"); } catch (e) {}
      return st;
    });
  }
  window.RP_mushafText = {
    status: function () { return mtextStatus(); },
    download: function () { return mtextDownload(); }
  };
  /* أول زيارة والنت موجود: نزّل النص في الخلفية مرة واحدة */
  if (typeof navigator === "undefined" || navigator.onLine !== false) {
    setTimeout(function () { mtextStatus().then(function (st) {
      if (st.ready) { try { console.log("mushaf text: " + st.count + "/" + st.total + " ready"); } catch (e) {} return; }
      mtextDownload();
    }); }, 1200);
  }

  function loadNote() {
    var el = document.getElementById("qz-load-note");
    if (!el && !D.ready) {
      var host = document.getElementById("screen-quran");
      if (host && host.classList.contains("active")) {
        el = document.createElement("div");
        el.id = "qz-load-note";
        el.className = "qz-load-bar";
        host.insertBefore(el, host.firstChild);
      }
    }
    if (!el) return;
    /* أوفلاين ومفيش نص على الجهاز: مفيش عدّاد ولا ثواني — رسالة صريحة وزرار */
    if (typeof navigator !== "undefined" && navigator.onLine === false && !D.ready) {
      el.innerHTML = "محتاج نت مرة واحدة عشان ينزّل نص المصحف" +
        '<div style="margin-top:8px"><button class="btn gold" data-qz="text-download">نزّل لما النت يرجع</button></div>';
      return;
    }
    var secs = LOAD.startedAt ? Math.round((Date.now() - LOAD.startedAt) / 1000) : 0;
    LOAD.done = Math.min(LOAD.total, Object.keys(LOAD.files).length);
    el.textContent = "بنجهّز النص الكامل — " + LOAD.done + " من " + LOAD.total + " ملف" +
      (LOAD.retrying ? " · بنعيد المحاولة…" : "") +
      (secs >= 3 ? " · " + secs + " ثانية" : "") +
      (LOAD.lastError && LOAD.retrying ? " · " + LOAD.lastError : "");
  }
  var loadTicker = null;
  function startLoadTicker() {
    if (loadTicker) return;
    loadTicker = setInterval(function () {
      if (D.ready) { clearInterval(loadTicker); loadTicker = null; return; }
      loadNote();
    }, 700);
  }

  /* إعادة محاولة تلقائية: ٣ محاولات بتباعد متزايد، والعدّاد بيتحسب من الملفات
     اللي خلصت مش من عدد المحاولات. آخر خطأ بيظهر للمستخدم بنصه. */
  function get(path, attempt) {
    var tries = Number(attempt) || 0;
    const opts = tries ? { cache: "reload" } : { cache: "force-cache" };
    const url = tries ? path + (path.indexOf("?") >= 0 ? "&" : "?") + "r=" + tries + Date.now() : path;
    return fetch(url, opts).then(function (r) {
      if (!r.ok) {
        /* ٥٠٤ = الملف مش على الجهاز والنت مقفول (رد الـservice worker) */
        if (r.status === 504) throw new Error("نص المصحف مش متحمّل على جهازك — افتح النت مرة واحدة عشان ينزل");
        throw new Error(r.status === 404 ? "الملف مش موجود" : "السيرفر رفض (" + r.status + ")");
      }
      return r.text();
    }).then(function (txt) {
      LOAD.files[path] = 1;
      LOAD.done = Math.min(LOAD.total, Object.keys(LOAD.files).length);
      LOAD.retrying = 0;
      loadNote();
      return txt;
    }).catch(function (err) {
      LOAD.lastError = String(err && err.message ? err.message : err);
      if (tries < 3) {
        LOAD.retrying = tries + 1;
        loadNote();
        return new Promise(function (res) { setTimeout(res, 500 * (tries + 1)); })
          .then(function () { return get(path, tries + 1); });
      }
      LOAD.retrying = 0;
      loadNote();
      throw err;
    });
  }

  function parseIndex(tsv) {
    var list = [];
    tsv.split("\n").forEach(function (line) {
      line = line.replace(/\r$/, "");
      if (!line || line.charAt(0) === "#") return;
      var p = line.split("\t");
      if (p.length < 6) return;
      list.push({ n: Number(p[0]), name: p[1], latin: p[2], ayahs: Number(p[3]), type: p[4] });
    });
    return list;
  }

  function bareLetters(str) {
    /* «ٱ» ألف الوصل (U+0671) بتتطبّع لألف عادية قبل الفلترة — من غير كده بتتشال
       فالبسملة في النص مش بتتطابق مع المرجع، وده اللي كان بيسيب البسملة في أول آية. */
    return String(str || "").replace(/\u0671/g, "\u0627")
      .replace(/[\u064B-\u065F\u0670\u06D6-\u06ED\u0640\s]/g, "")
      .replace(/[^\u0621-\u064A]/g, "");
  }

  function stripBasmala(text, basmala) {
    var want = bareLetters(basmala);
    if (!want || !text) return text;
    var src = text.replace(/\u0671/g, "\u0627");
    var got = "", cut = -1;
    for (var i = 0; i < src.length; i++) {
      var ch = src.charAt(i);
      if (/[\u064B-\u065F\u0670\u06D6-\u06ED\u0640\s]/.test(ch)) continue;
      if (!/[\u0621-\u064A]/.test(ch)) { if (got.length) break; continue; }
      got += ch;
      if (got.length >= want.length) { cut = i + 1; break; }
    }
    if (cut < 0) return text;
    if (got !== want.slice(0, got.length)) return text;
    return text.slice(cut).replace(/^[\s\u064B-\u065F\u0670\u06D6-\u06ED]+/, "");
  }

  /* أول آية في أي سورة غير الفاتحة: البسملة بتتعرض كعنوان فوق، فبنشيلها من نص الآية
     عشان ما تتكررش. الفاتحة بس هي اللي البسملة فيها آية ١ فعلاً. */
  /* «ٱ» (ألف الوصل U+0671) مش في نطاق الحروف اللي bareLetters بتسيبها، فبتتشال
     من النص ومن البسملة المرجعية — لازم نطبّعها لألف عادية في الطرفين قبل المقارنة. */
  function letters(str) { return bareLetters(String(str || "").replace(/\u0671/g, "\u0627")); }

  function stripLeadBasmala(text) {
    if (!text) return text;
    var want = letters(D.basmala || "بسم الله الرحمن الرحيم");
    if (!want) return text;
    var got = "", cut = -1;
    for (var i = 0; i < text.length; i++) {
      var ch = text.charAt(i);
      if (/[\u064B-\u065F\u0670\u06D6-\u06ED\u0640\s]/.test(ch)) continue;
      if (!/[\u0621-\u064A]/.test(ch)) { if (got.length) break; continue; }
      got += ch;
      if (got.length >= want.length) { cut = i + 1; break; }
    }
    if (cut < 0) return text;
    if (got !== want.slice(0, got.length)) return text;
    return text.slice(cut).replace(/^[\s\u06D6-\u06ED]+/, "");
  }

  function parseText(txt) {
    var bySurah = {}, ayahs = [null];
    var basmala = "";
    txt.split("\n").forEach(function (line) {
      line = line.replace(/\r$/, "");
      if (!line || line.charAt(0) === "#") return;
      var i = line.indexOf("|"); if (i < 1) return;
      var j = line.indexOf("|", i + 1); if (j < i) return;
      var s = Number(line.slice(0, i)), a = Number(line.slice(i + 1, j)), t = line.slice(j + 1);
      if (!s || !a || !t) return;
      if (s === 1 && a === 1) basmala = t;
      else if (a === 1 && basmala) t = stripBasmala(t, basmala);
      (bySurah[s] = bySurah[s] || []).push({ s: s, a: a, t: t });
      ayahs.push({ s: s, a: a, t: t });
    });
    return { bySurah: bySurah, ayahs: ayahs, basmala: basmala };
  }

  function buildStarts(surahs) {
    var starts = [0], total = 0;
    for (var i = 0; i < surahs.length; i++) { starts[surahs[i].n] = total + 1; total += surahs[i].ayahs; }
    return starts;
  }

  function parsePages(txt, starts) {
    var out = [];
    txt.split("\n").forEach(function (line) {
      line = line.replace(/\r$/, "").trim();
      if (!line || line.charAt(0) === "#") return;
      var p = line.split(/\s+/);
      if (p.length !== 2) return;
      out.push(starts[Number(p[0])] + Number(p[1]) - 1);
    });
    return out;
  }
  function parseJuzs(txt, starts) {
    var out = [];
    txt.split("\n").forEach(function (line) {
      line = line.replace(/\r$/, "").trim();
      if (!line || line.charAt(0) === "#") return;
      var p = line.split(/\s+/);
      if (p.length !== 2) return;
      out.push(starts[Number(p[0])] + Number(p[1]) - 1);
    });
    return out;
  }

  var loading = null;
  function load() {
    if (D.ready) return Promise.resolve(D);
    if (loading) return loading;
    LOAD.done = 0; LOAD.startedAt = Date.now();
    startLoadTicker();
    const files = ["./quran/quran_index.tsv", "./quran/quran_uthmani.txt", "./quran/pages.txt", "./quran/juzs.txt"];
    const attemptLoad = function (attempt) {
      return Promise.all(files.map(function (f) { return get(f, attempt); })).catch(function (error) {
        if (attempt >= 3) throw error;
        const wait = [400, 1200, 2600][attempt] || 2600;
        return new Promise(function (resolve) { setTimeout(resolve, wait); }).then(function () { return attemptLoad(attempt + 1); });
      });
    };
    loading = attemptLoad(0).then(function (res) {
      D.surahs = parseIndex(res[0]);
      var t = parseText(res[1]);
      D.bySurah = t.bySurah;
      D.ayahs = t.ayahs;
      D.basmala = t.basmala || "";
      D.starts = buildStarts(D.surahs);
      D.pages = parsePages(res[2], D.starts);
      D.juzs = parseJuzs(res[3], D.starts);
      if (D.pages.length !== 604) throw new Error("صفحات المصحف " + D.pages.length + " بدل 604");
      D.ready = true;
      var bar = document.getElementById("qz-load-note");
      if (bar && bar.classList.contains("qz-load-bar")) bar.remove();
      try { S.page = pageOf(S.surah || 1, S.ayah || 1); save(); } catch (e) {}
      D.error = null;
      return D;
    }).catch(function (err) {
      D.error = String(err && err.message || err);
      loading = null;
      throw err;
    });
    return loading;
  }

  function surahInfo(n) { for (var i = 0; i < D.surahs.length; i++) if (D.surahs[i].n === Number(n)) return D.surahs[i]; return null; }
  function surahName(n) { var s = surahInfo(n); return s ? s.name : "سورة " + n; }
  function ayahsOf(n) { return D.bySurah[Number(n)] || []; }
  function globalOf(s, a) { return D.starts[Number(s)] + Number(a) - 1; }
  function surahAyahOf(g) {
    for (var s = 114; s >= 1; s--) if (D.starts[s] && D.starts[s] <= g) return { s: s, a: g - D.starts[s] + 1 };
    return { s: 1, a: 1 };
  }
  function setPos(p) {
    p = p || {};
    if (p.page != null) {
      var pr = pageRange(Math.min(604, Math.max(1, Number(p.page) || 1)));
      S.surah = pr.from.s; S.ayah = pr.from.a;
    } else {
      if (p.surah != null) S.surah = Math.max(1, Math.min(114, Number(p.surah) || 1));
      if (p.ayah != null) S.ayah = Math.max(1, Number(p.ayah) || 1);
    }
    S.page = pageOf(S.surah, S.ayah || 1);
    save();
    return { surah: S.surah, ayah: S.ayah, page: S.page };
  }

  function pageOf(s, a) {
    var g = globalOf(s, a), page = 1;
    for (var i = 0; i < D.pages.length; i++) { if (D.pages[i] <= g) page = i + 1; else break; }
    return page;
  }
  function pageRange(p) {
    var i = Math.max(0, Math.min(D.pages.length - 1, p - 1));
    var from = D.pages[i], to = (i + 1 < D.pages.length ? D.pages[i + 1] : 6237) - 1;
    return { from: surahAyahOf(from), to: surahAyahOf(to), fromG: from, toG: to };
  }

  var audio = null;
  var play = { s: null, a: null, repeatLeft: 0, mode: "audio", timings: null, words: [], wordIdx: -1, sleepTimer: null };

  function ensureAudio() {
    if (audio) return audio;
    audio = new Audio();
    audio.preload = "metadata";
    audio.addEventListener("ended", onEnded);
    audio.addEventListener("timeupdate", onTime);
    audio.addEventListener("error", function () { failPlayback("التلاوة مش راضية تشتغل — جرّب قارئ تاني"); });
    return audio;
  }

  function ayahUrl(id, s, a) {
    var r = rec(id);
    if (!r) return "";
    if (r.timing && TIMING[r.timing]) return TIMING[r.timing] + "/" + pad3(s) + pad3(a) + ".mp3";
    if (r.source === "CDN") return "https://cdn.islamic.network/quran/audio/" + r.bitrate + "/" + r.folder + "/" + globalOf(s, a) + ".mp3";
    return "https://everyayah.com/data/" + r.folder + "/" + pad3(s) + pad3(a) + ".mp3";
  }

  var timingCache = {};
  function loadTimings(id, s, a) {
    var r = rec(id);
    if (!r || !r.timing) return Promise.resolve([]);
    var key = r.timing + ":" + s + ":" + a;
    if (timingCache[key]) return Promise.resolve(timingCache[key]);
    return fetch("https://api.quran.com/api/v4/verses/by_key/" + s + ":" + a + "?audio=" + r.timing, { signal: AbortSignal.timeout(10000) })
      .then(function (res) { return res.ok ? res.json() : null; })
      .then(function (body) {
        var segs = body && body.verse && body.verse.audio && body.verse.audio.segments;
        var out = [];
        if (Array.isArray(segs)) {
          segs.forEach(function (seg) {
            if (!Array.isArray(seg) || seg.length < 4) return;
            var from = seg[0], to = seg[1], start = seg[2], end = seg[3];
            if (from < 0 || to <= from || start < 0 || end <= start) return;
            for (var w = from; w < to; w++) out.push({ i: w, start: start, end: end });
          });
        }
        timingCache[key] = out;
        return out;
      })
      .catch(function () { timingCache[key] = []; return []; });
  }

  function paintWord(idx) {
    play.wordIdx = (idx === undefined || idx === null) ? -1 : Number(idx);
    var parts = (play.s && play.a)
      ? document.querySelectorAll('#screen-quran .qz-ayah[data-s="' + play.s + '"][data-a="' + play.a + '"]')
      : [];
    var words = document.querySelectorAll("#screen-quran .qz-word");
    for (var j = 0; j < words.length; j++) {
      var el = words[j];
      var inside = false;
      for (var k = 0; k < parts.length; k++) { if (parts[k].contains(el)) { inside = true; break; } }
      var on = inside && play.wordIdx >= 0 && Number(el.getAttribute("data-w")) === play.wordIdx;
      el.classList.toggle("on", on);
    }
  }
  function clearWords() { paintWord(-1); }

  function wordHighlightOn() {
    var st = (typeof window.state === "object" && window.state) ? window.state : null;
    return !st || st.wordHighlight !== false;
  }

  function onTime() {
    var st = (typeof window.state === "object" && window.state) ? window.state : null;
    if (st && st.wordHighlight === false) { if (play.wordIdx !== -1) clearWords(); return; }
    if (!audio || !play.words.length) { if (play.wordIdx !== -1) clearWords(); return; }
    var ms = audio.currentTime * 1000, hit = null;
    for (var i = 0; i < play.words.length; i++) if (ms >= play.words[i].start && ms < play.words[i].end) { hit = play.words[i].i; break; }
    paintWord(hit === null ? -1 : hit);
  }

  function scrollIntoViewCentered(el) {
    if (!el) return;
    var node = el.parentNode;
    var scroller = null;
    while (node && node !== document.body) {
      if (node.scrollHeight - node.clientHeight > 8 && /(auto|scroll)/.test(getComputedStyle(node).overflowY)) { scroller = node; break; }
      node = node.parentNode;
    }
    try {
      if (scroller) {
        var er = el.getBoundingClientRect(), sr = scroller.getBoundingClientRect();
        var top = scroller.scrollTop + (er.top - sr.top) - (scroller.clientHeight / 2) + (er.height / 2);
        scroller.scrollTop = Math.max(0, top);
      } else {
        el.scrollIntoView({ block: "center" });
      }
    } catch (e) {
      try { el.scrollIntoView({ block: "center" }); } catch (e2) {}
    }
  }

  function markAyah() {
    var nodes = document.querySelectorAll("#screen-quran .qz-ayah");
    for (var i = 0; i < nodes.length; i++) {
      var on = Number(nodes[i].getAttribute("data-s")) === play.s && Number(nodes[i].getAttribute("data-a")) === play.a;
      nodes[i].classList.toggle("on", on);
    }
  }

  function failPlayback(msg) {
    play.failed = true;
    clearWords();
    clearSleep();
    if (audio) {
      try { audio.pause(); } catch (e) {}
      try { audio.removeAttribute("src"); } catch (e) {}
    }
    play.words = [];
    play.repeatLeft = 0;
    say(msg || "التلاوة مش راضية تشتغل — جرّب قارئ تاني");
    paintNow();
    var host = document.getElementById("screen-quran");
    if (host) { try { render(); } catch (e) {} }
  }

  function startAyah(s, a, repeat) {
    var el = ensureAudio();
    play.failed = false;
    play.s = Number(s); play.a = Number(a);
    play.repeatLeft = Math.max(0, (repeat === undefined ? S.repeat : repeat) - 1);
    var url = ayahUrl(S.reciter, s, a);
    if (!url) { failPlayback("مفيش تسجيل للقارئ ده — جرّب قارئ تاني"); return false; }
    el.src = url;
    play.words = [];
    clearWords();
    el.play().catch(function () { failPlayback("المتصفح منع التشغيل — دوس شغّل تاني"); });
    loadTimings(S.reciter, s, a).then(function (segs) { if (play.s === Number(s) && play.a === Number(a)) play.words = segs; });
    S.ayah = Number(a);
    S.surah = Number(s);
    save();
    markAyah();
    paintNow();
    return true;
  }

  function onEnded() {
    if (play.failed) return;
    if (play.mode === "kids") {
      if (play.repeatLeft > 0) { play.repeatLeft--; audio.currentTime = 0; clearWords(); audio.play().catch(function () {}); paintNow(); return; }
      if (S.kidsRepeat) {
        var gap = Math.max(1200, (audio.duration || 3) * 1000);
        play.repeatLeft = Math.max(0, (S.repeat || 1) - 1);
        setTimeout(function () {
          if (play.mode !== "kids") return;
          audio.currentTime = 0;
          audio.play().catch(function () {});
        }, gap);
        return;
      }
      nextAyah();
      return;
    }
    if (play.repeatLeft > 0) { play.repeatLeft--; audio.currentTime = 0; audio.play().catch(function () {}); paintNow(); return; }
    nextAyah();
  }

  function nextAyah() {
    if (play.failed) return;
    var total = ayahsOf(play.s).length;
    if (!total) return stop();
    if (S.shuffle) {
      var pick = 1 + Math.floor(Math.random() * total);
      return startAyah(play.s, pick, 1);
    }
    if (play.a >= total) { stop(); say("خلصت " + surahName(play.s)); try { render(); } catch (e) {} return; }
    startAyah(play.s, play.a + 1, S.repeat);
  }

  function prevAyah() { if (play.s && play.a > 1) startAyah(play.s, play.a - 1, S.repeat); }

  function stop() {
    play.failed = false;
    clearWords();
    if (play.viaBridge && bridgeHas("quranStop")) { try { bridgeApp().quranStop(); } catch (e) {} }
    play.viaBridge = false;
    if (audio) { audio.pause(); audio.removeAttribute("src"); }
    play.words = [];
    clearSleep();
    paintNow();
  }

  function clearSleep() {
    if (play.sleepTimer) { clearTimeout(play.sleepTimer); play.sleepTimer = null; }
  }
  function setSleep(minutes) {
    clearSleep();
    S.sleep = Number(minutes) || 0;
    save();
    if (S.sleep) play.sleepTimer = setTimeout(function () {
      var atS = play.s, atA = play.a;
      stop();
      S.sleep = 0;
      save();
      say("انتهى مؤقت الإيقاف" + (atS ? " — اتوقف التشغيل عند " + surahName(atS) + " آية " + atA : ""), 5000);
      render();
    }, S.sleep * 60000);
    render();
  }


  function bridgeApp() { return (window.RamadanApp && window.RamadanApp.isApp) ? window.RamadanApp : null; }
  function bridgeHas(name) { var a = bridgeApp(); return !!(a && typeof a[name] === "function"); }

  function queueItems(surah, fromAyah) {
    var list = ayahsOf(surah), items = [];
    for (var i = Math.max(0, Number(fromAyah || 1) - 1); i < list.length; i++) {
      items.push({
        title: surahName(surah) + " · آية " + list[i].a,
        subtitle: recName(S.reciter),
        audio: ayahUrl(S.reciter, surah, list[i].a),
        image: ""
      });
    }
    return items;
  }

  function startWithBridge(surah, ayah) {
    var a = bridgeApp();
    if (!a || typeof a.quranStart !== "function") return false;
    var items = queueItems(surah, ayah);
    if (!items.length) return false;
    try { a.quranStart({ items: items, index: 0 }); } catch (e) { return false; }
    play.viaBridge = true;
    play.s = Number(surah); play.a = Number(ayah);
    if (audio) { try { audio.pause(); } catch (e) {} }
    return true;
  }

  function syncFromBridge(state) {
    if (!state) return;
    var title = String(state.title || "");
    var m = title.match(/آية\s*(\d+)/);
    if (m) play.a = Number(m[1]);
    var subtitle = String(state.subtitle || "");
    if (subtitle) { S.reciter = S.reciter || S.reciter; }
    paintNow();
    markAyah();
  }

  if (typeof window !== "undefined") {
    window.addEventListener("ramadan-player", function (event) {
      var detail = event && event.detail;
      if (!detail) return;
      play.viaBridge = true;
      syncFromBridge(detail);
      if (!detail.playing) paintNow();
    });
  }

  function say(msg, ms) {
    if (typeof window.showToast === "function") { window.showToast(msg, ms); return; }
    if (window.Dhikr && typeof Dhikr.toast === "function") { Dhikr.toast(msg); }
  }
  function esc(t) {
    if (typeof window.escapeHtml === "function") return window.escapeHtml(String(t));
    return String(t).replace(/[&<>"]/g, function (c) { return ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]; });
  }
  function title(t) { return typeof window.sectionTitle === "function" ? window.sectionTitle(t) : '<h2 class="screen-title">' + esc(t) + "</h2>"; }

  var box = null;
  function baseRender() {
    box = document.getElementById("screen-quran");
    if (!box) return;
    if (!(audio && !audio.paused)) clearWords();   /* مفيش تشغيل = مفيش كلمة منوّرة */
    if (!D.ready) {
      box.innerHTML = '<div class="card" style="margin-top:14px"><b>القرآن الكريم</b>' +
        (D.error
          ? '<div class="muted small" style="margin-top:10px">تعذّر تحميل النص: ' + esc(D.error) + '</div>' +
            '<div style="margin-top:12px"><button class="btn gold" data-qz="retry">حاول تاني</button>' +
            (/مش متحمّل/.test(String(D.error)) ? ' <button class="btn" data-qz="text-download">نزّل نص المصحف</button>' : '') + '</div>'
          : '<div class="qz-loading" style="margin-top:12px"><span class="qz-spin"></span> بنجهّز النص الكامل — أول مرة بس، بعد كده بيتحفظ على جهازك</div>' +
            '<div class="muted tiny" id="qz-load-note" style="margin-top:6px">بنبدأ التحميل…</div>' +
            '<div class="qz-skel"></div><div class="qz-skel"></div><div class="qz-skel short"></div>' +
            '<div id="qz-load-retry" style="margin-top:12px;display:none"><button class="btn gold" data-qz="retry">حاول تاني</button></div>') + "</div>";
      if (!D.error) {
        load().then(render).catch(render);
        setTimeout(function () {
          if (D.ready) return;
          var rt = document.getElementById("qz-load-retry");
          if (rt) rt.style.display = "block";
          var note = document.getElementById("qz-load-note");
          if (note) note.textContent = "التحميل بياخد وقت أطول من المعتاد — النت بطيء. جرّب تاني أو استنى شوية.";
        }, 12000);
      }
      return;
    }
    var html = S.mode === "search" ? viewSearch() : S.mode === "read" ? viewRead()
      : S.mode === "page" ? viewPage()
      : S.mode === "audio" ? viewAudio()
      : S.mode === "kids" ? viewKids()
      : viewHome();
    box.innerHTML = html;
    if (S.mode === "page") ensurePage();
    if (S.mode === "audio" && S.audioImage === "page") {
      var cur = play.s ? pageOf(play.s, play.a) : pageOf(S.surah, S.ayah || 1);
      if (Number(S.page) !== cur) { S.page = cur; }
      ensurePage();
    }
    markAyah();
    if (S.mode === "read") scrollToPlaying();
  }

  var VIEWS = {
    kidsmap: function () { if (window.DK_KIDS) window.DK_KIDS.draw(); },
    kidspage: function () { if (window.DK_KIDS) window.DK_KIDS.draw(); },
    adultpage: function () { if (window.DK_KIDS) window.DK_KIDS.draw(); }
  };

  function registerView(mode, fn) {
    if (!mode || typeof fn !== "function") return;
    VIEWS[mode] = fn;
  }

  /* موديولات بتتحمّل قبلنا (زي وضع التعلم) بتسيب فنكشناتها في DK_PENDING_VIEWS،
     وهنا بنسحبها. قبل كده كانت بتضيع والتسجيل بيفشل في صمت. */
  function adoptPendingViews() {
    try {
      var pending = window.DK_PENDING_VIEWS || {};
      Object.keys(pending).forEach(function (mode) {
        if (!VIEWS[mode] && typeof pending[mode] === "function") VIEWS[mode] = pending[mode];
      });
    } catch (e) {}
  }
  adoptPendingViews();
  setTimeout(adoptPendingViews, 600);
  setTimeout(adoptPendingViews, 2000);
  try { document.dispatchEvent(new Event("dkquran-ready")); } catch (e) {}

  function render() {
    adoptPendingViews();
    if (S.mode !== "home" && S.mode !== "read" && S.mode !== "page" && S.mode !== "audio" &&
        S.mode !== "search" && !VIEWS[S.mode]) {
      /* وضع مش متسجل: منرجّعش للرئيسية في صمت — بنقولها في الكونسول ونفتح الرئيسية
         مع تنبيه، عشان مايبقاش فيه زرار بيفتح نفس الشاشة من غير سبب. */
      try { console.warn("[DKQuran] no view registered for mode: " + S.mode); } catch (e) {}
      if (typeof window.showToast === "function") window.showToast("الوضع ده لسه مش جاهز");
      S.mode = "home";
    }
    var view = VIEWS[S.mode];
    if (view) { view(); notifyChrome(); return; }
    setTimeout(function () { readAfterRender(0); }, 60);
    document.body.classList.remove("kids-mode");
    baseRender();
    try {
      var host = document.getElementById("screen-quran");
      var st3 = window.state || {};
      var done = Math.max(0, Math.min(604, Number(st3.khatmaPages) || 0));
      if (host && S.mode === "read" && done < 604) {
        var top = document.createElement("div");
        top.className = "card qz-continue";
        top.innerHTML = '<button class="btn gold wide" data-qz="khatma-open">كمّل من صفحة ' +
          ad(done + 1) + "</button>";
        host.insertBefore(top, host.firstChild);
      }
    } catch (error) {}
    notifyChrome();
  }

  function notifyChrome() {
    try { if (typeof window.syncAssistFab === "function") window.syncAssistFab(); } catch (e) {}
  }

  function backToQuran() {
    return '<div class="qz-backrow"><button class="qz-back" data-qz="mode" data-v="home">‹ القرآن</button></div>';
  }

  function modeBar() {
    var ICON = {
      read: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round"><path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H19v15H6.5A2.5 2.5 0 0 0 4 20.5z"/><path d="M8 7.5h7M8 10.5h5"/></svg>',
      kids: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"><circle cx="12" cy="8" r="3.2"/><path d="M5 21c0-3.8 3.1-6 7-6s7 2.2 7 6"/></svg>',
      audio: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"><path d="M4 14v-2a8 8 0 0 1 16 0v2"/><rect x="2.6" y="13.5" width="4" height="6.4" rx="2"/><rect x="17.4" y="13.5" width="4" height="6.4" rx="2"/></svg>',
      learn: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M12 6.5 3.5 4v13.5L12 20l8.5-2.5V4z"/><path d="M12 6.5V20"/></svg>'
    };
    /* الأساسي الأول: قراءة · صوت فقط · تعلّم — والباقي في نفس الشريط تحته (مفيش حاجة مخبية) */
    var modes = [["read", "قراءة", ICON.read], ["audio", "صوت فقط", ICON.audio], ["learn", "تعلّم", ICON.learn],
                 ["adultpage", "صوت وصورة", ICON.read], ["kidsmap", "أطفال", ICON.kids],
                 ["search", "بحث في القرآن", ICON.read]];
    return '<div class="qz-modes">' + modes.map(function (m) {
      return '<button class="qz-mode' + (S.mode === m[0] ? " on" : "") + '" data-qz="mode" data-v="' + m[0] + '">' +
        "<i>" + m[2] + "</i>" + m[1] + "</button>";
    }).join("") + "</div>";
  }

  /* صف صغير تحت زر «اقرأ»: أربع وجهات اللي بتتفتح كل يوم، والباقي في «المزيد».
     مفيش وضع اتشال — «صوت وصورة» و«بحث في القرآن» بيتفتحوا من الشيت. */
  function quickRow() {
    var quick = [["read", "المصحف"], ["audio", "الاستماع"], ["learn", "وضع التعلم"], ["kidsmap", "الأطفال"]];
    return '<div class="qz-bar">' + quick.map(function (m) {
      return '<button class="qz-chip" data-qz="mode" data-v="' + m[0] + '">' + m[1] + "</button>";
    }).join("") +
      '<button class="qz-chip' + (S.more ? " on" : "") + '" data-qz="more">' + (S.more ? "اقفل المزيد" : "المزيد ›") + "</button></div>";
  }

  function moreSheet(scope) {
    if (!S.more) return "";
    var rows = "";
    if (scope === "home") {
      rows += '<div class="qz-line">أوضاع تانية</div><div class="qz-bar">' +
        '<button class="qz-chip" data-qz="mode" data-v="adultpage">صوت وصورة</button>' +
        '<button class="qz-chip" data-qz="mode" data-v="search">بحث في القرآن</button></div>';
    }
    rows += '<div class="qz-line" style="margin-top:10px">القراءة</div><div class="qz-bar">' +
      '<button class="qz-chip' + (wordHighlightOn() ? " on" : "") + '" data-qz="word-highlight" data-v="1">تظليل الكلمة بكلمة</button>' +
      '<button class="qz-chip' + (wordHighlightOn() ? "" : " on") + '" data-qz="word-highlight" data-v="0">تظليل الآية بس</button>' +
      '<button class="qz-chip" data-qz="bookmark">حفظ الموضع</button></div>' +
      '<div class="qz-line" style="margin-top:10px">الاستماع</div><div class="qz-bar">' +
      '<button class="qz-chip" data-qz="mode" data-v="audio">القارئ والسرعة والتكرار ومؤقت النوم ›</button></div>' +
      '<div class="qz-note" style="margin-top:8px">كل الإعدادات المتقدمة (القرّاء، السرعة، التكرار، مؤقت النوم، الخط والحجم) جوه وضع الاستماع ووضع القراءة — بتوصلها بضغطة من هنا.</div>';
    return '<div class="card">' + rows + "</div>";
  }

  function ad(v) {
    var f = (typeof window !== "undefined") ? window.arabicDigits : null;
    return (typeof f === "function") ? f(v) : String(v);
  }

  function progressCard() {
    var st = (typeof state === "object" && state) ? state : {};
    var khatma = Number(st.khatmaPages || 0);
    var total = (typeof CONFIG === "object" && CONFIG && CONFIG.khatmaPages) ? CONFIG.khatmaPages : 604;
    var wrd = st.today ? Number(st.today.wrdPages || 0) : 0;
    var goal = (typeof CONFIG === "object" && CONFIG && CONFIG.wrdGoal) ? CONFIG.wrdGoal : 4;
    var pct = Math.max(0, Math.min(100, Math.round(khatma / total * 100)));
    return '<div class="card"><div class="row"><div>' +
      '<div class="muted small">الختمة</div>' +
      '<b>' + ad(khatma) + " من " + ad(total) + " صفحة · " + "⁦" + ad(pct) + "⁩" + "٪</b>" +
      '<div class="muted tiny" style="margin-top:4px">ورد اليوم ' + ad(wrd) + " من " + ad(goal) + " صفحة</div>" +
      '<div class="qz-note" style="margin:6px 0 0">الورد هدفك اليومي، والختمة مجموع الصفحات اللي قريتها من أول المصحف — الصفحة الواحدة بتتحسب في الاتنين.</div>' +
      "</div></div></div>";
  }


  function juzOfPage(page) {
    var r = pageRange(page);
    var juz = 1;
    for (var i = 0; i < D.juzs.length; i++) if (D.juzs[i] <= r.fromG) juz = i + 1;
    return juz;
  }
  function khatmaPages() {
    var st = (typeof window.state === "object" && window.state) ? window.state : null;
    return st ? Math.max(0, Math.min(604, Number(st.khatmaPages || 0))) : 0;
  }

  function homeCard() {
    var bm = (typeof state === "object" && state && state.bookmark) ? state.bookmark : null;
    var done = khatmaPages();
    var pct = Math.round(done / 604 * 100);
    var st2 = (typeof window.state === "object" && window.state) ? window.state : null;
    var goal = Number((st2 && st2.wrdGoal) || 20);
    var today = Number((st2 && st2.today && st2.today.wrdPages) || 0);
    var nextPage = Math.min(604, done + 1);
    /* زر ذهبي واحد بس: «كمّل» لو فيه موضع محفوظ، وإلا «ابدأ من صفحة ١» */
    var hasProgress = !!bm || done > 0;
    var line = bm
      ? '<div class="muted small">كمّل من حيث وقفت</div><b>' + esc(bm.name) + " · آية " + ad(bm.ayah) + "</b>"
      : '<div class="muted small">' + (done > 0 ? "كمّل من حيث وقفت" : "ابدأ من الأول") + "</div><b>من صفحة " + ad(nextPage) + "</b>";
    /* الظاهر: تقدّم النهاردة + زر واحد. أرقام الختمة (اللي كانت سطر تاني)
       اتنقلت جوّه «التفاصيل» بنفس أرقامها — مفيش معلومة اتشالت. */
    var wrdPct = goal ? Math.round(Math.min(1, today / goal) * 100) : 0;
    /* الشاشة الأولى: عنوان + آخر موضع + زر واحد كبير «اقرأ». أرقام الورد والختمة
       كلها موجودة زي ما هي جوه «التفاصيل» — اتنقلت مش اتشالت. */
    var summary = '<div class="qz-line" style="margin-top:8px">ورد النهاردة ' + ad(today) + " من " + ad(goal) + " صفحة</div>" +
      '<div class="qz-progress" style="margin-top:8px"><i style="width:' + wrdPct + '%"></i></div>';
    var khatmaLine = '<div class="qz-line">الختمة ' + ad(done) + " من " + ad(604) + " صفحة · " + "\u2066" + ad(pct) + "\u2069" + "٪</div>";
    var details = S.homeDetails ? '<div class="qz-inner-cards" style="margin-top:12px">' + summary + khatmaLine + khatmaCard() + "</div>" : "";
    return '<div class="card">' +
        '<div class="qz-line">' + (hasProgress ? "آخر موضع وقفت عنده" : "لسه ما بدأتش") + "</div>" +
        '<div style="margin:4px 0 10px"><b>' + (bm ? esc(bm.name) + " · آية " + ad(bm.ayah) : "من صفحة " + ad(nextPage)) + "</b></div>" +
        '<button class="btn gold wide" data-qz="resume">اقرأ' + (hasProgress ? " — كمّل من حيث وقفت" : " — ابدأ من صفحة " + ad(nextPage)) + "</button>" +
      '<div class="qz-bar" style="margin-top:10px">' +
        '<button class="qz-chip' + (S.homeDetails ? " on" : "") + '" data-qz="home-details">' +
          (S.homeDetails ? "اقفل التفاصيل" : "الختمة والورد ›") + "</button></div>" +
      details +
      "</div>";
  }

  function khatmaCard() {
    var done = khatmaPages();
    var pct = Math.round(done / 604 * 100);
    var juz = juzOfPage(Math.min(604, Math.max(1, done || 1)));
    var st2 = (typeof window.state === "object" && window.state) ? window.state : null;
    var head = done > 0 ? (ad(done) + " من " + ad(604) + " صفحة · الجزء " + ad(juz) + " من " + ad(30)) : "لسه ما بدأتش (" + ad(0) + " من " + ad(604) + " صفحة)";
    var khatma = '<div class="card"><div class="row"><div><b>الختمة</b>' +
        '<div class="muted small" style="margin-top:4px">' + head + "</div></div>" +
        '<span class="muted small">' + "⁦" + ad(pct) + "⁩" + "٪</span></div>" +
      '<div class="qz-progress" style="margin-top:10px"><i style="width:' + pct + '%"></i></div>' +
      '<div class="qz-line">الختمة = كل الصفحات اللي قريتها من أول المصحف لآخره، وبتفضل تتجمّع مهما طال الوقت.</div>' +
      '<div class="qz-bar" style="margin-top:10px">' +
        (st2 && st2.khatmaDone
          ? '<button class="btn gold" data-qz="khatma-new">ابدأ ختمة جديدة</button>'
          : '<button class="btn gold" data-qz="khatma-open">كمّل من صفحة ' + ad(Math.min(604, done + 1)) + "</button>") +
        '<button class="btn" data-qz="khatma-juz">' + (S.tab === "juzs" ? "السور" : "الأجزاء") + "</button>" +
      "</div></div>";

    var wrd = st2 && st2.today ? Number(st2.today.wrdPages || 0) : 0;
    var goal = (st2 && Number(st2.wrdGoal)) || 4;
    var wPct = Math.max(0, Math.min(100, Math.round(wrd / goal * 100)));
    var left = Math.max(0, goal - wrd);
    var wrdCard = '<div class="card"><div class="row"><div><b>ورد اليوم</b>' +
        '<div class="muted small" style="margin-top:4px">' + ad(wrd) + " من " + ad(goal) + " صفحة" +
          (left > 0 ? " · باقي " + ad(left) + " صفحة" : " · خلصته ✓") + "</div></div>" +
        '<span class="muted small">' + "⁦" + ad(wPct) + "⁩" + "٪</span></div>" +
      '<div class="qz-progress" style="margin-top:10px"><i style="width:' + wPct + '%"></i></div>' +
      '<div class="qz-line">الورد = عدد الصفحات اللي تحب تقراه كل يوم. بيبدأ من جديد كل يوم، والصفحة بتتحسب في الختمة كمان.</div>' +
      '<div class="qz-bar" style="margin-top:10px">' +
        '<button class="btn gold" data-action="wrd-add">+ صفحة النهاردة</button>' +
        '<button class="btn" data-qz="wird-alarm">منبّه الورد</button>' +
      "</div>" +
      wrdGoalControl() +
    "</div>";

    return khatma + wrdCard;
  }

  function wrdGoalControl() {
    var st = (typeof window.state === "object" && window.state) ? window.state : null;
    if (!st) return "";
    var current = Number(st.wrdGoal) || 20;
    var pending = Number(st.wrdGoalPending) || 0;
    var shown = pending > 0 ? pending : current;
    var opts = [5, 10, 15, 20, 30, 40, 60].map(function (n) {
      return '<option value="' + n + '"' + (n === shown ? " selected" : "") + ">" + ad(n) + " صفحة</option>";
    }).join("");
    return '<div class="row" style="margin-top:10px;align-items:center;gap:8px">' +
      '<span class="muted small" style="flex:1">هدف الورد اليومي</span>' +
      '<select id="wrd-goal" class="pill compact" aria-label="هدف الورد اليومي">' + opts + "</select></div>" +
      '<div class="muted tiny" style="margin-top:6px">' +
        (pending && pending !== current
          ? "النهاردة " + ad(current) + " صفحة · من بكرة " + ad(pending) + " صفحة."
          : "التغيير بيسري من بكرة، مش على النهاردة.") + "</div>";
  }

  function foldSearch(text) {
    return String(text || "")
      .replace(/([^وا])\u0670/g, "$1ا")
      .replace(/[\u0670]/g, "")
      .replace(/[\u064B-\u0652\u06D6-\u06ED\u0640\u06E7]/g, "")
      .replace(/[أإآٱ]/g, "ا")
      .replace(/ى/g, "ي")
      .replace(/ئ/g, "ي")
      .replace(/ؤ/g, "و")
      .replace(/ة/g, "ه")
      .replace(/و/g, "ا");
  }

  function searchAyahs(query, limit) {
    var q = foldSearch(query || "");
    var qLoose = q.replace(/ا/g, "");
    if (q.length < 2) return [];
    var out = [];
    for (var g = 1; g < D.ayahs.length; g++) {
      var a = D.ayahs[g];
      if (!a) continue;
      var t = foldSearch(a.t);
      if (t.indexOf(q) >= 0 || (qLoose.length >= 2 && t.replace(/ا/g, "").indexOf(qLoose) >= 0)) {
        out.push({ s: a.s, a: a.a, t: a.t });
        if (out.length >= (limit || 40)) break;
      }
    }
    return out;
  }

  function viewSearch() {
    if (!D.ready && !viewSearch.__loading) {
      viewSearch.__loading = true;
      load().then(function () { viewSearch.__loading = false; render(); })
        .catch(function () { viewSearch.__loading = false; });
    }
    var results = D.ready ? searchAyahs(S.q, 40) : [];
    var rows = results.map(function (r) {
      return '<button class="qz-srow" data-qz="open-at" data-s="' + r.s + '" data-a="' + r.a + '">' +
        '<span class="n">' + ad(r.a) + "</span><span><b>" + esc(surahName(r.s)) + " · آية " + ad(r.a) + "</b>" +
        '<i style="line-height:1.9">' + esc(r.t.slice(0, 90)) + "…</i></span></button>";
    }).join("");
    return title("بحث في القرآن") + backToQuran() +
      '<div class="card"><input class="qz-search" id="qz-q" placeholder="اكتب كلمة من القرآن" value="' + esc(S.q) + '" data-qz-field="q">' +
      '<div class="muted tiny" style="margin-top:8px">' +
      (S.q ? (results.length ? ad(results.length) + " نتيجة" : "مفيش نتائج") : "البحث بيسيب التشكيل وبيتجاهل فروق الهمزة والياء والتاء المربوطة.") +
      "</div></div>" + '<div class="qz-surahs">' + rows + "</div>";
  }

  function viewHome() {
    var q = fold(S.search || "");
    var list;
    if (S.tab === "pages") {
      list = '<div class="qz-pages">' + D.pages.map(function (_, i) {
        return '<button class="qz-pnum" data-qz="goto-page" data-v="' + (i + 1) + '">' + ad(i + 1) + "</button>";
      }).join("") + "</div>";
    } else if (S.tab === "juzs") {
      list = '<div class="qz-surahs">' + D.juzs.map(function (g, i) {
        var sa = surahAyahOf(g);
        var gEnd = (i + 1 < D.juzs.length ? D.juzs[i + 1] - 1 : 6236);
        var saEnd = surahAyahOf(gEnd);
        var endPage = pageOf(saEnd.s, saEnd.a);
        var startPage = 1;
        if (i > 0) {
          var saPrev = surahAyahOf(D.juzs[i] - 1);
          startPage = (pageOf(saPrev.s, saPrev.a) || 0) + 1;
        }
        var span = Math.max(1, endPage - startPage + 1);
        var read = Math.max(0, Math.min(span, khatmaPages() - (startPage - 1)));
        var done = read >= span;
        var status = done ? "خلص" : (read > 0 ? ad(read) + " من " + ad(span) + " صفحة" : "لسه");
        return '<button class="qz-srow" data-qz="goto-juz" data-v="' + (i + 1) + '"><span class="n">' + ad(i + 1) + "</span>" +
          "<span><b>الجزء " + ad(i + 1) + (done ? " ✓" : "") + "</b><i>" + status + " · يبدأ من " + surahName(sa.s) + " · آية " + ad(sa.a) + "</i></span></button>";
      }).join("") + "</div>";
    } else {
      list = '<div class="qz-surahs">' + D.surahs.filter(function (s) {
        return !q || fold(s.name).indexOf(q) >= 0 || String(s.n) === q;
      }).map(function (s) {
        return '<button class="qz-srow" data-qz="open" data-v="' + s.n + '"><span class="n">' + ad(s.n) + "</span>" +
          "<span><b>" + esc(s.name) + "</b><i>" + (s.type === "Meccan" ? "مكية" : "مدنية") + " · " + ad(s.ayahs) + " آية</i></span></button>";
      }).join("") + "</div>";
    }
    /* كارت واحد فوق شريط الأوضاع: «كمّل من حيث وقفت»، وجوّاه ملخّص الختمة والورد.
       التفاصيل كلها موجودة — بتتفتح بمربّط واحد، مفيش حاجة اتشالت. */
    return title("القرآن") + homeCard() + quickRow() + moreSheet("home") +
      '<div class="qz-bar sticky"><input class="qz-search" placeholder="ابحث عن سورة" value="' + esc(S.search || "") + '" data-qz-field="search"></div>' +
      '<div class="qz-bar sticky">' +
        '<button class="qz-chip' + (S.tab === "surahs" ? " on" : "") + '" data-qz="tab" data-v="surahs">السور</button>' +
        '<button class="qz-chip' + (S.tab === "juzs" ? " on" : "") + '" data-qz="tab" data-v="juzs">الأجزاء</button>' +
        '<button class="qz-chip' + (S.tab === "pages" ? " on" : "") + '" data-qz="tab" data-v="pages">الصفحات</button>' +
      "</div>" + list;
  }

  function surahHead(extra) {
    var s = surahInfo(S.surah) || { n: S.surah, name: surahName(S.surah), ayahs: 0, type: "Meccan" };
    return '<div class="card"><div class="row"><div>' +
      '<div class="muted small">' + (s.type === "Meccan" ? "مكية" : "مدنية") + " · " + ad(s.ayahs) + " آية</div>" +
      "<b>سورة " + esc(s.name) + "</b></div>" +
      '<button class="btn" data-qz="mode" data-v="home">كل السور</button></div>' + (extra || "") + "</div>";
  }

  function ayahHtml(s, a, text, words) {
    /* الآية الأولى من سورة غير الفاتحة: العنوان فوق بيحمل البسملة، فمش بنكررها جوه الآية */
    if (Number(a) === 1 && Number(s) !== 1 && Number(s) !== 9) {   /* التوبة مالهاش بسملة */
      if (words && words.length) {
        var wantN = letters(D.basmala || "بسم الله الرحمن الرحيم").length;
        var acc = "", k = 0;
        while (k < words.length && acc.length < wantN) { acc += letters(words[k]); k++; }
        if (acc.slice(0, wantN) === letters(D.basmala || "بسم الله الرحمن الرحيم")) words = words.slice(k);
        if (!words.length) return "";
      }
      text = stripLeadBasmala(text);
      if (!String(text || "").trim() && !(words && words.length)) return "";
    }
    if (words && words.length) {
      return '<span class="qz-ayah" data-s="' + s + '" data-a="' + a + '">' + words.map(function (w, i) {
        return '<span class="qz-word" data-w="' + i + '">' + esc(w) + "</span>";
      }).join(" ") + '<span class="num">' + ad(a) + "</span> </span>";
    }
    return '<span class="qz-ayah" data-s="' + s + '" data-a="' + a + '">' + esc(text) +
      '<span class="num">' + ad(a) + "</span> </span>";
  }

  function viewRead() {
    var list = ayahsOf(S.surah);
    var body = (S.surah > 1 && Number(S.surah) !== 9 && D.basmala ? '<div class="qz-basmala">' + esc(D.basmala) + "</div>" : "") +
      list.map(function (x) { return ayahHtml(x.s, x.a, x.t); }).join(" ");
    var nav = '<div class="qz-bar">' +
      (S.surah > 1 ? '<button class="btn" data-qz="surah-step" data-v="-1">السورة السابقة</button>' : "") +
      '<span class="qz-spacer"></span>' +
      (S.surah < 114 ? '<button class="btn" data-qz="surah-step" data-v="1">السورة التالية</button>' : "") + "</div>";
    var hl = wordHighlightOn();
    /* اللي بيتستخدم كل دقيقة بس: حجم الخط. التظليل وحفظ الموضع في «المزيد». */
    var sizes = '<div class="qz-bar"><span class="muted small">حجم الخط</span>' +
      [0, 1, 2].map(function (v) {
        return '<button class="qz-chip' + (S.size === v ? " on" : "") + '" data-qz="size" data-v="' + v + '">' + ["صغير", "وسط", "كبير"][v] + "</button>";
      }).join("") +
      '<span class="qz-spacer"></span>' +
      '<button class="qz-chip' + (S.more ? " on" : "") + '" data-qz="more">' + (S.more ? "اقفل المزيد" : "المزيد ›") + "</button></div>" +
      moreSheet("read");
    var playBar = '<div class="card qz-readbar"><button class="btn" data-qz="mode" data-v="audio">القارئ: ' +
      esc(recName(S.reciter)) + " ‹</button>" +
      '<button class="btn gold" data-qz="play" data-on="❚❚ إيقاف" data-off="▶ تشغيل">▶ تشغيل</button></div>';
    return title("وضع القراءة") + backToQuran() + surahHead() + playBar + sizes +
      '<div class="card"><div class="qz-text size-' + S.size + '">' + body + "</div></div>" + nav;
  }

  function readAfterRender(tries) {
    if (S.mode !== "read") return;
    tries = tries || 0;
    var target = document.querySelector('#screen-quran .qz-ayah[data-s="' + S.surah + '"][data-a="' + S.ayah + '"]');
    if (!target) {
      if (tries < 8) setTimeout(function () { readAfterRender(tries + 1); }, 150);
      return;
    }
    play.s = Number(S.surah); play.a = Number(S.ayah);
    markAyah();
    target.classList.add("on");
    scrollIntoViewCentered(target);
  }

  var pageCache = {};
  var pageBusy = null;

  var PAGE_CACHE = "rp-mushaf-pages-v1";
  function pageUrl(p) {
    return "https://api.quran.com/api/v4/verses/by_page/" + p + "?mushaf=5&words=true&word_fields=text_qpc_hafs,line_number";
  }
  function pageStore() {
    if (!window.caches || !caches.open) return Promise.resolve(null);
    return caches.open(PAGE_CACHE).catch(function () { return null; });
  }
  function fetchPageData(p) {
    var url = pageUrl(p);
    return pageStore().then(function (cache) {
      if (!cache) return fetch(url, { signal: AbortSignal.timeout(10000) }).then(function (r) { if (!r.ok) throw new Error("HTTP " + r.status); return r.json(); });
      return cache.match(url).then(function (hit) {
        if (hit) {
          if (!navigator.onLine) return hit.json();
          /* تحديث خلفية للصفحة من الشبكة: فشله مش مؤثر — الصفحة معروضة من الكاش.
             صامت-مقصود: مفيش حاجة تتعرض للمستخدم، والتحديث بيتكرر لوحده بعدين. */
          fetch(url, { signal: AbortSignal.timeout(10000) }).then(function (r) {
            if (r && r.ok) cache.put(url, r.clone()).catch(function () {});
          }).catch(function () {});
          return hit.json();
        }
        return fetch(url, { signal: AbortSignal.timeout(10000) }).then(function (r) {
          if (!r.ok) throw new Error("HTTP " + r.status);
          /* صامت-مقصود: كتابة الكاش للاستخدام أوفلاين — فشلها ما بيمنعش عرض الصفحة */
          try { cache.put(url, r.clone()).catch(function () {}); } catch (e) {}
          return r.json();
        }).catch(function (err) {
          return new Promise(function (res) { setTimeout(res, 700); }).then(function () {
            return fetch(url, { signal: AbortSignal.timeout(10000) }).then(function (r) {
              if (!r.ok) throw new Error("HTTP " + r.status);
              /* صامت-مقصود: كتابة الكاش بعد إعادة المحاولة */
              try { cache.put(url, r.clone()).catch(function () {}); } catch (e) {}
              return r.json();
            });
          }).catch(function () { throw err; });
        });
      });
    });
  }

  /* الصفحة اللي المستخدم واقف عليها + اللي حواليها بيتخزنوا تلقائيًا
     عشان التنقل أوفلاين يبقى سلس من غير تحميل كامل. */
  function prefetchNeighbours(p) {
    try {
      if (!navigator.onLine) return;
      [p - 1, p + 1].forEach(function (n) {
        if (n < 1 || n > 604) return;
        var url = pageUrl(n);
        pageStore().then(function (cache) {
          if (!cache) return;
          cache.match(url).then(function (hit) {
            if (hit) return;
            fetch(url, { signal: AbortSignal.timeout(10000) }).then(function (r) { if (r && r.ok) cache.put(url, r.clone()).catch(function () {}); }).catch(function () {});
          });
        });
      });
    } catch (e) {}
  }

  function ensurePage() {
    var p = Number(S.page);
    var host = document.getElementById("qz-page");
    if (pageCache[p] && pageCache[p].fallback && !D.ready) { delete pageCache[p]; }
    if (pageCache[p]) { paintPage(pageCache[p]); return; }
    if (!D.ready) {
      if (host) host.innerHTML = '<div class="qz-loading"><span class="qz-spin"></span> بنجهّز نص الصفحة…</div>' +
        '<div class="muted tiny" id="qz-load-note" style="margin-top:6px">بنجهّز النص الكامل</div>';
      load().then(function () { delete pageCache[p]; if (Number(S.page) === p) { paintPage({ fallback: true }); } })
        .catch(function () { if (Number(S.page) === p) paintPage({ failed: true }); });
      return;
    }
    if (pageBusy === p) return;
    pageBusy = p;
    if (host) host.innerHTML = '<div class="qz-loading"><span class="qz-spin"></span> بنجيب صفحة ' + p + " من المصحف…</div>";
    var done = false;
    var slow = setTimeout(function () {
      if (done || pageCache[p]) return;
      if (Number(S.page) === p) paintPage({ failed: true });
    }, 9000);
    fetchPageData(p)
      .then(function (body) {
        var page = parsePrintedPage(p, body);
        if (page.fallback) throw new Error("شكل الرد مش مفهوم");
        done = true; clearTimeout(slow);
        pageCache[p] = page;
        if (Number(S.page) === p) paintPage(page);
      })
      .catch(function () {
        done = true; clearTimeout(slow);
        pageCache[p] = { fallback: true };
        if (Number(S.page) === p) paintPage(pageCache[p]);
      })
      .then(function () { if (pageBusy === p) pageBusy = null; });
  }

  function parsePrintedPage(p, body) {
    var verses = body && body.verses;
    if (!Array.isArray(verses) || !verses.length) return { fallback: true };
    var lines = {};
    for (var v = 0; v < verses.length; v++) {
      var verse = verses[v], key = String(verse.verse_key || "").split(":");
      var s = Number(key[0]), a = Number(key[1]);
      var words = verse.words;
      if (!s || !a || !Array.isArray(words)) return { fallback: true };
      for (var w = 0; w < words.length; w++) {
        var word = words[w];
        var line = Number(word.line_number);
        var text = word.text_qpc_hafs;
        if (!(line >= 1 && line <= 15) || !text) return { fallback: true };
        (lines[line] = lines[line] || []).push({ text: text, s: s, a: a, end: word.char_type_name === "end" });
      }
    }
    if (!Object.keys(lines).length) return { fallback: true };
    return { page: p, lines: lines };
  }

  function basmalaAt(s, a) {
    if (Number(a) !== 1 || Number(s) === 1 || !D.basmala) return "";
    return '<span class="qz-basmala qz-basmala-inline">' + esc(D.basmala) + "</span>";
  }

  function pageHtml(page) {
    if (!page || page.fallback) {
      var r = pageRange(Number(S.page));
      var out = "", g;
      for (g = r.fromG; g <= r.toG; g++) {
        var x = D.ayahs[g];
        if (!x) continue;
        out += ayahHtml(x.s, x.a, x.t);
      }
      if (!out) {
        if (!D.ready) {
          return '<div class="qz-loading"><span class="qz-spin"></span> بنجهّز نص الصفحة…</div>' +
            '<div class="muted tiny" id="qz-load-note" style="margin-top:6px">بنجهّز النص الكامل</div>';
        }
        return '<div class="qz-err"><b>الصفحة مش ظاهرة</b>' +
          '<div class="muted small">بيانات الصفحة دي مش موجودة على الجهاز، والنص الكامل مش جاهز.</div>' +
          '<div class="qz-bar"><button class="btn gold" data-qz="retry-page">حاول تاني</button>' +
          '<button class="btn" data-qz="retry">إعادة تحميل النص</button></div></div>';
      }
      return '<div class="qz-text">' + (r.from.a === 1 ? basmalaAt(r.from.s, 1) : "") + out + "</div>" +
        '<div class="qz-note">الصفحة دي مقسومة على آيات تنزيل، مش على سطور المصحف المطبوع — سطور الصفحة المطبوعة بتيجي من بيانات Quran Foundation ولما النت يقطع بنعرض التقسيم الصحيح بالآيات. تقسيم الصفحات نفسه هو تقسيم مصحف المدينة (604 صفحة).</div>';
    }
    var html = "";
    var wordNo = {};
    for (var line = 1; line <= 15; line++) {
      var words = page.lines[line];
      if (!words) { html += '<span class="qz-line">&nbsp;</span>'; continue; }
      var inner = "", i = 0;
      while (i < words.length) {
        var s = words[i].s, a = words[i].a, group = [];
        while (i < words.length && words[i].s === s && words[i].a === a) { group.push(words[i]); i++; }
        /* أول آية في سورة غير الفاتحة: البسملة بتيجي كسطر عنوان فوق، وبيانات الصفحة
           نفسها بتحتوي كلماتها في أول الآية — فبنشيلها من الكلمات عشان ما تتكررش. */
        if (Number(a) === 1 && Number(s) !== 1) {
          var wantB = letters(D.basmala || "بسم الله الرحمن الرحيم");
          var accB = "", kk = 0;
          while (kk < group.length && accB.length < wantB.length) { accB += letters(group[kk].text); kk++; }
          if (wantB && accB.slice(0, wantB.length) === wantB) group = group.slice(kk);
        }
        var key = s + ":" + a;
        var base = wordNo[key] || 0;
        var groupHtml = group.map(function (w, wi) {
          return '<span class="qz-word" data-w="' + (base + wi) + '">' + esc(w.text) + "</span>";
        }).join(" ");
        wordNo[key] = base + group.length;
        var bsm = basmalaAt(s, a);
        if (bsm) {
          html += '<span class="qz-line qz-basmala-line">' + bsm + "</span>";
        }
        inner += '<span class="qz-ayah" data-s="' + s + '" data-a="' + a + '">' + groupHtml + "</span> ";
      }
      html += '<span class="qz-line">' + inner + "</span>";
    }
    return html;
  }

  function paintPage(page) {
    var host = document.getElementById("qz-page");
    if (!host) return;
    if (page && page.failed) {
      host.innerHTML = '<div class="qz-err"><b>الصفحة مش راضية تيجي</b>' +
        '<div class="muted small">النت قطع أو الخدمة بطّلت. جرّب تاني، أو اقرا الصفحة بتقسيم الآيات.</div>' +
        '<div class="qz-bar"><button class="btn gold" data-qz="retry-page">حاول تاني</button>' +
        '<button class="btn" data-qz="retry-page" data-v="fallback">اقراها بتقسيم الآيات</button></div></div>';
      return;
    }
    /* لو الصفحة دي جاية نص آيات (مش نسخة المصحف) نقول للمستخدم بصراحة
       ونوديه على التحميل بدل ما يفتكر إن المصحف باظ. */
    var note = (page && page.fallback)
      ? '<div class="card"><div class="muted small">دي مش نسخة المصحف — الصفحة دي مش متخزنة على جهازك.</div>' +
        '<button class="btn mt" data-action="go-screen" data-screen="account">نزّل الصفحات من الإعدادات</button></div>'
      : "";
    host.innerHTML = note + pageHtml(page);
    markAyah();
    clearWords();
    if (!(page && page.fallback)) prefetchNeighbours(Number(S.page));
    if (window.DK_KIDS && window.DK_KIDS.afterPage) { try { window.DK_KIDS.afterPage(); } catch (e) {} }
  }

  function viewPage() {
    var r = pageRange(Number(S.page));
    return title("المصحف") + backToQuran() +
      '<div class="card"><div class="row"><div><div class="muted small">صفحة ' + S.page + " من 604</div>" +
      '<b class="qz-pagehead">' + surahName(r.from.s) + " " + r.from.a + " — " + surahName(r.to.s) + " " + r.to.a + "</b></div>" +
      '<button class="btn" data-qz="mode" data-v="home">فهرس</button></div>' +
      '<div class="qz-bar"><button class="btn" data-qz="page-step" data-v="-1">السابقة</button>' +
      '<input class="qz-search" style="width:88px;text-align:center" inputmode="numeric" value="' + ad(S.page) + '" data-qz-field="page">' +
      '<button class="btn" data-qz="page-step" data-v="1">التالية</button>' +
      '<span class="qz-spacer"></span><button class="qz-chip" data-qz="page-done">علّمت الصفحة دي</button>' +
      '<button class="qz-chip" data-qz="play-here">استمع</button></div></div>' +
      '<div class="qz-page" id="qz-page"></div>';
  }

  function nowBar() {
    var playing = audio && !audio.paused && play.s && !play.failed;
    return '<div class="qz-now"><b>' + (playing ? "بيتلا دلوقتي" : "جاهز") + "</b>" +
      "<span>" + (play.s ? surahName(play.s) + " · آية " + play.a : "اختار سورة وابدأ") + "</span>" +
      "<span class=\"qz-spacer\"></span><span>" + esc(recName(S.reciter)) + "</span></div>";
  }

  function viewAudio() {
    var q = fold(S.recSearch || "");
    var recs = RECS.filter(function (r) { return !q || fold(r.name).indexOf(q) >= 0 || (r.country && fold(r.country).indexOf(q) >= 0); });
    var list = recs.map(function (r) {
      return '<button class="qz-rec' + (S.reciter === r.id ? " on" : "") + '" data-qz="reciter" data-v="' + r.id + '">' +
        "<span>" + esc(r.name) + "</span>" + (r.country ? '<span class="c">' + esc(r.country) + "</span>" : "") +
        (r.timing ? '<span class="c">كلمة بكلمة</span>' : "") + "</button>";
    }).join("");
    var surahChips = [1, 18, 36, 55, 56, 67, 112, 113, 114].map(function (n) {
      return '<button class="qz-chip' + (Number(S.surah) === n ? " on" : "") + '" data-qz="pick-surah" data-v="' + n + '">' + surahName(n) + "</button>";
    }).join("");
    var repeats = [1, 2, 3, 4, 5].map(function (n) {
      return '<button class="qz-chip' + (Number(S.repeat) === n ? " on" : "") + '" data-qz="repeat" data-v="' + n + '">' + n + "×</button>";
    }).join("");
    /* ٣ اختيارات ظاهرة + «المزيد» — الباقي موجود كله، مش متشال. */
    var allSleeps = [0, 5, 10, 15, 20, 30, 45];
    var shownSleeps = S.sleepMore ? allSleeps : allSleeps.slice(0, 3);
    var sleeps = shownSleeps.map(function (m) {
      return '<button class="qz-chip' + (Number(S.sleep) === m ? " on" : "") + '" data-qz="sleep" data-v="' + m + '">' + (m ? ad(m) + " دقيقة" : "بدون") + "</button>";
    }).join("") +
      '<button class="qz-chip' + (S.sleepMore ? " on" : "") + '" data-qz="sleep-more">' + (S.sleepMore ? "أقل" : "وقت تاني") + "</button>";
    var playing = audio && !audio.paused && play.s && !play.failed;

    var essentials =
      '<div class="card qz-audio-main">' +
        '<button class="qz-bigplay' + (playing ? " on" : "") + '" data-qz="play" data-on="إيقاف مؤقت" data-off="شغّل" aria-label="تشغيل">' +
          '<svg viewBox="0 0 24 24" fill="currentColor">' + (playing
            ? '<rect x="7" y="5" width="4" height="14" rx="1.4"/><rect x="13" y="5" width="4" height="14" rx="1.4"/>'
            : '<path d="M8 5.5v13l11-6.5z"/>') + "</svg>" +
          "<span>" + (playing ? "إيقاف مؤقت" : "تشغيل") + "</span></button>" +
        '<div class="qz-audio-now"><b>' + (play.s ? surahName(play.s) : surahName(S.surah)) + "</b>" +
          '<span class="muted small">' + (play.s ? "آية " + ad(play.a) : "من أول السورة") + "</span>" +
          "</div>" +
        '<button class="btn wide qz-rec-open" data-qz="rec-open">القارئ: ' + esc(recName(S.reciter)) + " ‹</button>" +
      "</div>" +
      (S.recOpen ? '<div class="card"><div class="muted small">اختار القارئ</div><div class="qz-surahs">' + list + "</div></div>" : "") +
      '<div class="card"><div class="muted small">مؤقت الإيقاف (بيوقف التشغيل مش بيسكّت)</div>' +
        '<div class="qz-bar">' + sleeps + "</div></div>";

    var more = "";
    if (S.audioMore) {
      more =
        '<div class="card"><div class="qz-bar">' +
          '<button class="btn" data-qz="prev">الآية السابقة</button>' +
          '<button class="btn" data-qz="next">الآية التالية</button>' +
        "</div>" +
        '<div class="muted small" style="margin-top:10px">تكرار الآية (كل آية ' + S.repeat + " مرة بعدين اللي بعدها)</div>" +
        '<div class="qz-bar">' + repeats + "</div>" +
        '<div class="qz-bar"><span class="muted small">الاستمرار</span>' +
          '<button class="qz-chip' + (S.shuffle ? " on" : "") + '" data-qz="shuffle">عشوائي داخل ' + surahName(S.surah) + "</button></div>" +
        '<div class="muted small" style="margin-top:10px">الصورة (تقدر تسمع من غيرها)</div>' +
        '<div class="qz-bar">' +
          '<button class="qz-chip' + (S.audioImage === "none" ? " on" : "") + '" data-qz="audio-image" data-v="none">بدون صورة</button>' +
          '<button class="qz-chip' + (S.audioImage === "page" ? " on" : "") + '" data-qz="audio-image" data-v="page">صفحة المصحف</button>' +
        "</div></div>" +
        (S.audioImage === "page" ? '<div class="qz-page" id="qz-page"></div>' : "") +
        '<div class="card"><div class="row"><div class="muted small">السور السريعة</div>' +
        '<button class="qz-chip' + (S.audioPick ? " on" : "") + '" data-qz="audio-pick">' + (S.audioPick ? "اقفل الفهرس" : "كل السور") + "</button></div>" +
        '<div class="qz-bar">' + surahChips + "</div>" +
        (S.audioPick ? '<div class="qz-surahs">' + D.surahs.map(function (s2) {
          return '<button class="qz-srow" data-qz="audio-surah" data-v="' + s2.n + '"><span class="n">' + s2.n + "</span>" +
            "<span><b>" + esc(s2.name) + "</b><i>" + (s2.type === "Meccan" ? "مكية" : "مدنية") + " · " + ad(s2.ayahs) + " آية</i></span></button>";
        }).join("") + "</div>" : "") + "</div>" +
        '<div class="card"><div class="muted small">القارئ (' + (q ? recs.length + " من " + RECS.length : RECS.length) + ')</div>' +
        '<input class="qz-search" placeholder="ابحث باسم القارئ أو بلده" value="' + esc(S.recSearch || "") + '" data-qz-field="recSearch">' +
        '<div class="qz-surahs">' + (list || '<div class="qz-empty">مفيش قارئ بالاسم ده. <button class="qz-chip" data-qz="rec-clear">امسح البحث</button></div>') + "</div></div>";
    }

    return title("صوت فقط") + backToQuran() +
      essentials +
      '<button class="btn wide qz-more-toggle" data-qz="audio-more">' + (S.audioMore ? "أقل ‹" : "المزيد ›") + "</button>" +
      more;
  }

  function viewKids() {
    var list = ayahsOf(S.surah);
    var current = null;
    for (var i = 0; i < list.length; i++) if (list[i].a === Number(S.ayah)) current = list[i];
    if (!current) current = list[0] || { s: S.surah, a: 1, t: "" };
    var kidsRec = rec(S.reciter);
    return title("وضع الأطفال") + backToQuran() +
      '<div class="qz-kids">' +
        '<div class="muted small">سورة ' + surahName(S.surah) + " · آية " + current.a + " من " + list.length + "</div>" +
        '<div class="qz-text" style="margin-top:10px">' + ayahHtml(current.s, current.a, current.t) + "</div>" +
        '<div class="qz-big">' +
          '<button class="btn gold" data-qz="play" data-on="❚❚ إيقاف" data-off="▶ تشغيل">' + (audio && !audio.paused ? "❚❚ إيقاف" : "▶ تشغيل") + "</button>" +
          '<button class="btn" data-qz="next">اللي بعدها</button>' +
          '<button class="btn" data-qz="prev">اللي قبلها</button>' +
          '<button class="btn" data-qz="kids-repeat">' + (S.kidsRepeat ? "ردّد ورايا: شغال" : "ردّد ورايا: مقفول") + "</button>" +
        "</div>" +
        '<div class="qz-note">' + esc(kidsRec ? kidsRec.name : "") + " — بيتكرر الآية وبعدها بيسكت قدها عشان الطفل يردّد، وبعدين يكمّل.</div>" +
      "</div>" +
      '<div class="card"><div class="muted small">غيّر السورة</div><div class="qz-bar">' +
        '<button class="btn" data-qz="surah-step" data-v="-1">السابقة</button>' +
        '<span class="qz-spacer"></span>' +
        '<button class="btn" data-qz="surah-step" data-v="1">التالية</button></div></div>';
  }

  function paintNow() {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var playing = audio && !audio.paused && play.s && !play.failed;
    var btns = host.querySelectorAll('[data-qz="play"][data-on]');
    for (var bi = 0; bi < btns.length; bi++) {
      var label = playing ? btns[bi].getAttribute("data-on") : btns[bi].getAttribute("data-off");
      if (btns[bi].textContent !== label) btns[bi].textContent = label;
    }
    var now = host.querySelector(".qz-now");
    if (!now) return;
    now.innerHTML = "<b>" + (playing ? "بيتلا دلوقتي" : "جاهز") + "</b>" +
      "<span>" + (play.s ? surahName(play.s) + " · آية " + play.a : "اختار سورة وابدأ") + "</span>" +
      '<span class="qz-spacer"></span><span>' + esc(recName(S.reciter)) + "</span>";
  }

  function scrollToPlaying() {
    var el = document.querySelector('#screen-quran .qz-ayah.on');
    if (el && el.scrollIntoView) el.scrollIntoView({ block: "center" });
  }

  function setMode(m) {
    /* دخول القراءة/الصفحة بيتسجل في التاريخ — الرجوع يرجّع للقرآن مش لشاشة قديمة */
    try {
      if ((m === "read" || m === "adultpage" || m === "page") && S.mode !== m && window.history && history.pushState) {
        history.pushState({ rpScreen: "quran", rpQuran: m }, "", location.href);
      }
    } catch (e) {}
    S.mode = m; save();
    /* «أطفال» بيستخدم نفس القارئ والتكرار — والمود بتاعه kids، مش audio */
    if (m !== "audio" && m !== "kids" && m !== "kidsmap") stop();
    play.mode = (m === "kids" || m === "kidsmap") ? "kids" : "audio";
    render();
  }

  function openSurah(n, ayah) {
    setPos({ surah: Number(n), ayah: Number(ayah || 1) });
    if (S.mode === "home") { S.mode = "read"; save(); }
    render();
  }

  function bookmark() {
    if (typeof state !== "object" || !state) return;
    state.bookmark = { surah: Number(S.surah), ayah: Number(S.ayah), name: surahName(S.surah) };
    if (typeof saveState === "function") saveState();
    say("تم حفظ الموضع");   /* كل كتابة المستخدم بيعملها بتأكد نفسها */
  }

  function playPause() {
    if (bridgeHas("quranToggle") && play.viaBridge) {
      try { bridgeApp().quranToggle(); } catch (e) {}
      setTimeout(function () { render(); }, 200);
      return;
    }
    if (bridgeHas("quranStart") && !play.viaBridge && (S.mode === "audio" || S.mode === "kids" || S.mode === "kidspage")) {
      if (startWithBridge(S.surah, S.ayah || 1)) { setTimeout(function () { render(); }, 200); return; }
    }
    var el = ensureAudio();
    if (el.paused) {
      if (typeof window.stopSurahAudio === "function") { try { window.stopSurahAudio(); } catch (e) {} }
      if (window.Dhikr && Dhikr.AudioManager && Dhikr.AudioManager.el && !Dhikr.AudioManager.el.paused) { try { Dhikr.AudioManager.stop(); } catch (e) {} }
      if (play.s && el.src) { el.play().catch(function () {}); play.mode = (S.mode === "kids" || S.mode === "kidspage") ? "kids" : "audio"; }
      else startAyah(S.surah, S.ayah, S.repeat);
    } else {
      el.pause();
      clearWords();
    }
    setTimeout(function () { render(); }, 120);
  }

  document.addEventListener("change", function (ev) {
    var el = ev.target;
    if (!el || el.id !== "wrd-goal") return;
    var st = (typeof window.state === "object" && window.state) ? window.state : null;
    if (!st) return;
    var value = Number(el.value) || 0;
    if (value > 0) {
      st.wrdGoalPending = value;
      if (window.saveState) window.saveState();
      if (window.showToast) window.showToast("هدف الورد " + value + " صفحة — بيبدأ من بكرة");
      render();
    }
  }, true);

  document.addEventListener("click", function (ev) {
    var host = document.getElementById("screen-quran");
    if (!host || !host.classList.contains("active")) return;
    var target = ev.target;
    var ayahEl = target.closest ? target.closest(".qz-ayah") : null;
    var actEl = target.closest ? target.closest("[data-qz]") : null;
    if (actEl) {
      var act = actEl.getAttribute("data-qz"), v = actEl.getAttribute("data-v");
      if (act === "retry") { D.error = null; loading = null; render(); return; }
      if (act === "text-download") {
        var go = function () {
          say("بننزّل نص المصحف…");
          mtextDownload().then(function (st) {
            if (st.ready) { D.error = null; loading = null; render(); say("نص المصحف اتنزّل — القراءة شغالة أوفلاين"); }
            else { say("التنزيل ماخلصش — جرّب تاني والنت شغال"); loadNote(); }
          });
        };
        if (typeof navigator !== "undefined" && navigator.onLine === false) {
          say("هننزّله أول ما النت يرجع");
          window.addEventListener("online", function once() { window.removeEventListener("online", once); go(); });
        } else go();
        return;
      }
      if (act === "retry-page") {
        var pn = Number(S.page);
        pageBusy = null;
        if (v === "fallback") { pageCache[pn] = { fallback: true }; paintPage(pageCache[pn]); }
        else { delete pageCache[pn]; ensurePage(); }
        return;
      }
      if (act === "mode") { setMode(v); return; }
      if (act === "tab") { S.tab = v; save(); render(); return; }
      if (act === "open") { openSurah(v, 1); return; }
      if (act === "resume") {
        var bm = state && state.bookmark;
        if (bm) { openSurah(bm.surah, bm.ayah); return; }
        /* مفيش موضع محفوظ: «اقرأ» بيفتح أول صفحة لسه ما قريتهاش من المصحف */
        setPos({ page: Math.min(604, khatmaPages() + 1) });
        setMode("page");
        return;
      }
      if (act === "home-details") {
        S.homeDetails = !S.homeDetails; save(); render(); return;
      }
      if (act === "more") {
        S.more = !S.more; save(); render(); return;
      }
      if (act === "play-here") {
        /* في وضع الصفحة ممكن ما يكونش فيه آية محددة — نشغّل أول آية في الصفحة */
        /* أول آية في الصفحة المعروضة — مش آخر موضع محفوظ */
        var pr = null;
        try { pr = pageRange(S.page || pageOf(S.surah || 1, S.ayah || 1)); } catch (e) { pr = null; }
        var playSurah = (pr && pr.from && pr.from.s) || S.surah || 1;
        var playAyah = (pr && pr.from && pr.from.a) || Number(S.ayah) || 1;
        var ok = false;
        try {
          /* playAyah على DKQuran نفسه — مش على H. النداء القديم كان بيفشل في صمت. */
          if (window.DKQuran && typeof DKQuran.playAyah === "function") { DKQuran.playAyah(playSurah, playAyah); ok = true; }
        } catch (e) { ok = false; }
        say(ok ? ("بيشغّل من الآية " + ad(playAyah)) : "مش قادر أشغّل الصوت دلوقتي");
        return;
      }
      if (act === "goto-page") { setPos({ page: Number(v) }); setMode("page"); return; }
      if (act === "goto-juz") { var g = D.juzs[Number(v) - 1]; var sa = surahAyahOf(g); setPos({ surah: sa.s, ayah: sa.a }); setMode("page"); return; }
      if (act === "surah-step") { var n = Number(S.surah) + Number(v); if (n >= 1 && n <= 114) { setPos({ surah: n, ayah: 1 }); render(); } return; }
      if (act === "size") { S.size = Number(v); save(); render(); return; }
      if (act === "word-highlight") {
        var stw = (typeof window.state === "object" && window.state) ? window.state : null;
        if (stw) {
          stw.wordHighlight = v === "1";
          try { if (typeof window.saveState === "function") window.saveState(); } catch (e) {}
        }
        render(); return;
      }
      if (act === "bookmark") { bookmark(); return; }
      if (act === "audio-image") { S.audioImage = v; save(); render(); return; }
      if (act === "audio-pick") { S.audioPick = !S.audioPick; save(); render(); return; }
      if (act === "audio-more") { S.audioMore = !S.audioMore; save(); render(); return; }
      if (act === "open-at") {
        S.surah = Number(actEl.getAttribute("data-s"));
        S.ayah = Number(actEl.getAttribute("data-a"));
        S.mode = "read"; save(); render();
        setTimeout(function () {
          var target = document.querySelector('#qz-page [data-ayah="' + S.ayah + '"]') ||
                       document.querySelector('#qz-page .qz-ayah[data-a="' + S.ayah + '"]');
          scrollIntoViewCentered(target);
          document.querySelectorAll("#qz-page .qz-ayah.on").forEach(function (x) { x.classList.remove("on"); });
          if (target) target.classList.add("on");
          if (window.showToast && target) window.showToast("الآية " + S.ayah);
        }, 250);
        return;
      }
      if (act === "audio-surah") {
        setPos({ surah: Number(v), ayah: 1 }); S.audioPick = false;
        render();
        try { startAyah(S.surah, 1, S.repeat); } catch (e) {}
        return;
      }
      if (act === "khatma-open") {
        var st = (typeof window.state === "object" && window.state) ? window.state : null;
        var done = st ? Number(st.khatmaPages || 0) : 0;
        setPos({ page: Math.min(604, Math.max(1, done + 1)) }); S.mode = "page"; render(); return;
      }
      if (act === "khatma-juz") { S.tab = (S.tab === "juzs") ? "surahs" : "juzs"; S.mode = "home"; save(); render(); return; }
      if (act === "wrd-goal-set") {
        var stt2 = (typeof window.state === "object" && window.state) ? window.state : null;
        if (stt2) { stt2.wrdGoalPending = Number(document.getElementById("wrd-goal") && document.getElementById("wrd-goal").value) || 0;
          if (window.saveState) window.saveState(); render(); }
        return;
      }
      if (act === "wird-alarm") {
        if (window.Dhikr && Dhikr.DailySchedule) {
          var list = Dhikr.DailySchedule.list();
          var exists = list.some(function (x) { return x.title === "ورد القرآن"; });
          if (!exists) {
            Dhikr.DailySchedule.add({ title: "ورد القرآن", at: "21:00", kind: "quran", ref: { surah: S.surah, ayah: 1 } });
            if (window.toast) say("اتضاف منبّه ورد القرآن 21:00 في جدولي");
          }
          try {
            if (window.showScreen) window.showScreen("dhikr");
            if (window.Dhikr && Dhikr.ui && Dhikr.ui.go) Dhikr.ui.go("reminders");
            if (window.Dhikr && Dhikr.ui && Dhikr.ui.render) Dhikr.ui.render();
          } catch (e) {}
          if (exists && window.toast) say("منبّه الورد في جدولي — ده مكانه");
        }
        return;
      }
      if (act === "page-done") {
        var stt = (typeof window.state === "object" && window.state) ? window.state : null;
        if (stt) {
          var page = Number(S.page);
          if (page > Number(stt.khatmaPages || 0) && !stt.khatmaDone) {
            var res = (typeof window.addWrdPage === "function") ? window.addWrdPage() : null;
            if (res && res.counted) {
              if (res.closed) { if (window.toast) say("مبروك! تممت الختمة — ربنا يتقبل"); }
              else if (window.toast) say("اتحسبت صفحة " + res.page + " في الختمة");
            }
          } else if (window.toast) {
            say(stt.khatmaDone ? "الختمة خلصت — ابدأ ختمة جديدة" : "الصفحة دي محسوبة قبل كده");
          }
          render();
        }
        return;
      }
      if (act === "khatma-new") {
        if (typeof window.startNewKhatma === "function") window.startNewKhatma();
        render();
        return;
      }
      if (act === "page-step") { var p = Math.max(1, Math.min(604, Number(S.page) + Number(v))); S.page = p; save(); render(); return; }
      if (act === "rec-open") { S.recOpen = !S.recOpen; save(); render(); return; }
      if (act === "reciter") { S.reciter = v; S.recOpen = false; save(); if (audio && !audio.paused && play.s) startAyah(play.s, play.a, S.repeat); else render(); return; }
      if (act === "pick-surah") { S.surah = Number(v); S.ayah = 1; save(); startAyah(S.surah, 1, S.repeat); render(); return; }
      if (act === "repeat") { S.repeat = Number(v); save(); render(); return; }
      if (act === "rec-clear") { S.recSearch = ""; save(); render(); return; }
      if (act === "sleep") { setSleep(Number(v)); return; }
      if (act === "sleep-more") { S.sleepMore = !S.sleepMore; save(); render(); return; }
      if (act === "shuffle") { S.shuffle = !S.shuffle; save(); render(); return; }
      if (act === "kids-repeat") { S.kidsRepeat = !S.kidsRepeat; save(); render(); return; }
      if (act === "play") { playPause(); return; }
      if (act === "next") {
        if (play.viaBridge && bridgeHas("quranNext")) { try { bridgeApp().quranNext(); } catch (e) {} render(); return; }
        play.mode = (S.mode === "kids" || S.mode === "kidspage") ? "kids" : "audio"; nextAyah(); render(); return;
      }
      if (act === "prev") {
        if (play.viaBridge && bridgeHas("quranPrevious")) { try { bridgeApp().quranPrevious(); } catch (e) {} render(); return; }
        prevAyah(); render(); return;
      }
      return;
    }
    if (ayahEl) {
      var s = Number(ayahEl.getAttribute("data-s")), a = Number(ayahEl.getAttribute("data-a"));
      S.surah = s; S.ayah = a; save();
      play.mode = (S.mode === "kids" || S.mode === "kidspage") ? "kids" : "audio";
      startAyah(s, a, S.repeat);
      if (S.mode === "kids") render();
      return;
    }
  });

  document.addEventListener("input", function (ev) {
    var el = ev.target;
    if (!el || !el.getAttribute) return;
    var field = el.getAttribute("data-qz-field");
    if (!field) return;
    if (field === "search") { S.search = el.value; save(); render(); }
    if (field === "recSearch") { S.recSearch = el.value; save(); render(); }
    if (field === "q") { S.q = el.value; save(); render(); return; }
    if (field === "page") {
      /* المستخدم بيكتب ١٢٣ عربي — نحوّل قبل ما نحسب */
      var en = String(el.value).replace(/[٠-٩]/g, function (d) { return String("٠١٢٣٤٥٦٧٨٩".indexOf(d)); });
      var p = Math.max(1, Math.min(604, Number(en) || 1));
      if (String(p) === String(el.value).trim()) { S.page = p; save(); render(); }
    }
  });

  function boot() {
    if (window.RP) window.RP.register("quran", render);
    else if (window.SCREEN_RENDERERS) window.SCREEN_RENDERERS.quran = render;
    play.mode = "audio";
  }
  document.addEventListener("click", function (ev) {
    var nav = ev.target && ev.target.closest ? ev.target.closest('[data-screen="quran"]') : null;
    if (nav) { S.mode = "home"; save(); }
  }, true);

  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();

  window.DKQuran = {
    H: {
      esc: esc, surahName: surahName, surahInfo: surahInfo, ayahsOf: ayahsOf, surahAyahOf: surahAyahOf,
      modeBar: modeBar,
      pageOf: pageOf, ensurePage: ensurePage, markAyah: markAyah, startAyah: startAyah, nextAyah: nextAyah,
      prevAyah: prevAyah, stop: stop, save: save, play: play,
      isPlaying: function () { return !!(audio && !audio.paused); },
      wordIdx: function () { return play.wordIdx; },
      ayahText: function (s, a) {
        var list = ayahsOf(s);
        for (var i = 0; i < list.length; i++) if (list[i].a === Number(a)) return list[i].t;
        return "";
      }
    },
    render: render, registerView: registerView, views: VIEWS, state: S, data: D, load: load, reciters: RECS,
    setPos: setPos,   /* الكاتب الوحيد للموضع — أي حد بره الملف يستخدمه */
    pageOf: pageOf, pageRange: pageRange, surahName: surahName,
    modeBar: modeBar,
    url: ayahUrl, playAyah: function (s, a) { play.mode = "audio"; return startAyah(s, a, S.repeat); },
    stop: stop, ayahsOf: ayahsOf, isReady: function () { return D.ready; },
    /* فتح سورة من بره (المساعد) — بيدخل على نفس محرّك المصحف */
    openSurah: function (s, a) {
      setPos({ surah: Number(s) || 1, ayah: Number(a) || 1 });
      S.mode = "read"; save();
      if (typeof window.showScreen === "function") window.showScreen("quran");
      render();
      return true;
    },
    audioEl: function () { return ensureAudio(); }, words: function () { return play.words; }
  };
})();


(function () {
  "use strict";
  /* فورماتر محلي: الدالة ad() بتاعة الملف ده مش في النطاق هنا */
  function num(v) {
    return (typeof window.arabicDigits === "function") ? window.arabicDigits(v) : String(v);
  }
  var KKEY = "rp-kids-v1";
  var K = { done: {} };
  try { var raw = JSON.parse(localStorage.getItem(KKEY) || "null"); if (raw && typeof raw === "object") K = raw; } catch (e) {}
  if (!K.done || typeof K.done !== "object") K.done = {};
  function ksave() { try { localStorage.setItem(KKEY, JSON.stringify(K)); } catch (e) {} }

  function doneList(surah) { var l = K.done[String(surah)]; return Array.isArray(l) ? l.slice() : []; }
  function markDone(surah, ayah) {
    var key = String(surah), list = doneList(surah);
    if (list.indexOf(Number(ayah)) < 0) { list.push(Number(ayah)); K.done[key] = list; ksave(); }
  }
  function stars(surah, total) {
    if (!total) return 0;
    var done = doneList(surah).length;
    if (done >= total) return 3;
    var pct = done / total;
    if (pct >= 0.66) return 2;
    if (pct >= 0.33) return 1;
    return 0;
  }
  function starsHtml(n) {
    var out = "";
    for (var i = 0; i < 3; i++) out += '<span class="qz-star' + (i < n ? " on" : "") + '">★</span>';
    return '<span class="qz-stars" aria-label="' + n + ' من 3 نجوم">' + out + "</span>";
  }
  function childName() {
    var st = (typeof window.state === "object" && window.state) ? window.state : null;
    return (st && st.userName) ? String(st.userName) : "";
  }

  function mapHtml() {
    var Q = window.DKQuran, H = Q.H, D = Q.data;
    var html = '<div class="qz-kids-top"><button class="qz-kbtn" data-qz="kids-home">→ رجوع</button>' +
      "<b>اختار سورة</b><span class=\"qz-kids-name\">" + (childName() ? "يا " + H.esc(childName()) : "") + "</span></div>";
    for (var j = 0; j < D.juzs.length; j++) {
      var jStart = D.juzs[j];
      var jEnd = (j + 1 < D.juzs.length) ? D.juzs[j + 1] - 1 : 6236;
      var list = [];
      for (var n = 1; n <= 114; n++) {
        var g0 = D.starts[n];
        if (g0 >= jStart && g0 <= jEnd) list.push(n);
      }
      var full = list.filter(function (x) { var info = H.surahInfo(x); return stars(x, info ? info.ayahs : 0) === 3; }).length;
      html += '<div class="qz-juzbar"><span>الجزء ' + (j + 1) + "</span><i>" +
        (list.length ? full + "/" + list.length + " خلصوا" : "مفيش سورة بتبدأ هنا") + "</i></div>";
      if (!list.length) {
        html += '<div class="qz-juznote">الجزء ده جوّه سورة كبيرة بدأت في الجزء اللي قبله</div>';
        continue;
      }
      html += '<div class="qz-bubbles">' + list.map(function (x) {
        var info = H.surahInfo(x), total = info ? info.ayahs : 0, s3 = stars(x, total);
        return '<button class="qz-bubble' + (s3 === 3 ? " done" : "") + '" data-qz="kids-open" data-v="' + x + '">' +
          (s3 === 3 ? '<span class="qz-check">✓</span>' : "") +
          "<b>" + H.esc(H.surahName(x)) + "</b><i>" + total + " آية</i>" + starsHtml(s3) + "</button>";
      }).join("") + "</div>";
    }
    return html;
  }

  function pageHtmlKids() {
    var Q = window.DKQuran, H = Q.H, S = Q.state;
    var list = H.ayahsOf(S.surah), total = list.length, at = 0;
    for (var i = 0; i < list.length; i++) if (list[i].a === Number(S.ayah)) at = i + 1;
    var text = H.ayahText(S.surah, S.ayah) || "";
    var playing = H.isPlaying();
    return '<div class="qz-kids-top"><button class="qz-kbtn" data-qz="kids-map">→ السور</button>' +
        "<b>" + H.esc(H.surahName(S.surah)) + "</b>" + starsHtml(stars(S.surah, total)) + "</div>" +
      '<div class="qz-kayah"><span class="qz-kcount">آية ' + num(at) + " من " + num(total) + "</span>" +
        '<div class="qz-ktext">' + H.esc(text) + "</div></div>" +
      '<div class="qz-page" id="qz-page"></div>' +
      '<div class="qz-kdock">' +
        '<div class="qz-kids-controls">' +
          '<button class="qz-kround" data-qz="prev" aria-label="الآية اللي قبل">›</button>' +
          '<button class="qz-kplay" data-qz="play" aria-label="' + (playing ? "وقّف" : "اسمع") + '">' + (playing ? "❚❚" : "▶") + "</button>" +
          '<button class="qz-kround" data-qz="next" aria-label="الآية اللي بعد">‹</button>' +
        "</div>" +
        '<div class="qz-kids-row">' +
          '<button class="qz-kbtn' + (S.kidsRepeat ? " on" : "") + '" data-qz="kids-repeat">ردّد ورايا</button>' +
          '<button class="qz-kbtn gold" data-qz="kids-done">خلّصت ✓</button>' +
          '<button class="qz-kbtn" data-qz="kids-count" aria-label="عدد التكرار">×' + (Number(S.repeat) || 1) + "</button>" +
        "</div>" +
      "</div>";
  }

  function adultHtml() {
    var Q = window.DKQuran, H = Q.H, S = Q.state;
    var list = H.ayahsOf(S.surah), total = list.length, at = 0;
    for (var i = 0; i < list.length; i++) if (list[i].a === Number(S.ayah)) at = i + 1;
    var text = H.ayahText(S.surah, S.ayah) || "";
    var playing = H.isPlaying();
    var recName = (Q.reciters.filter(function (r) { return r.id === S.reciter; })[0] || {}).name || "";
    var picker = "";
    if (S.recPick) {
      var q = S.recSearch || "";
      var recs = Q.reciters.filter(function (r) { return !q || r.name.indexOf(q) >= 0; });
      picker = '<div class="card qz-pickcard"><div class="row"><b>القارئ (' + (q ? recs.length + " من " + Q.reciters.length : Q.reciters.length) + ")</b>" +
        '<button class="qz-chip" data-qz="adult-rec-close">اقفل</button></div>' +
        '<input class="qz-search" placeholder="ابحث باسم القارئ" value="' + H.esc(S.recSearch || "") + '" data-qz-field="recSearch">' +
        '<div class="qz-surahs">' + recs.map(function (r) {
          return '<button class="qz-rec' + (S.reciter === r.id ? " on" : "") + '" data-qz="reciter" data-v="' + r.id + '">' +
            "<span>" + H.esc(r.name) + "</span>" + (r.country ? '<span class="c">' + H.esc(r.country) + "</span>" : "") + "</button>";
        }).join("") + "</div></div>";
    }
    return (Q.modeBar ? Q.modeBar() : "") + '<div class="qz-kids-top"><button class="qz-kbtn" data-qz="kids-home">→ رجوع</button>' +
        "<b>" + H.esc(H.surahName(S.surah)) + '</b><span class="qz-kids-name">' + H.esc(recName) + "</span></div>" +
      '<div class="qz-kayah"><span class="qz-kcount">آية ' + num(at) + " من " + num(total) + "</span>" +
        '<div class="qz-atext">' + H.esc(text) + "</div></div>" +
      picker +
      '<div class="qz-kdock">' +
        '<div class="qz-kids-controls">' +
          '<button class="qz-kround" data-qz="prev" aria-label="الآية السابقة">›</button>' +
          '<button class="qz-kplay" data-qz="play" aria-label="' + (playing ? "وقّف" : "شغّل") + '">' + (playing ? "❚❚" : "▶") + "</button>" +
          '<button class="qz-kround" data-qz="next" aria-label="الآية التالية">‹</button>' +
        "</div>" +
        '<div class="qz-kids-row">' +
          '<button class="qz-kbtn" data-qz="adult-reciter">القارئ</button>' +
          '<button class="qz-kbtn" data-qz="adult-repeat">تكرار ×' + num(Number(S.repeat) || 1) + "</button>" +
          '<button class="qz-kbtn" data-qz="adult-surahs">السور</button>' +
        "</div>" +
        '<div class="qz-kids-row" style="margin-top:8px">' +
          '<button class="qz-kbtn" data-qz="page-done">علّمت الصفحة دي</button>' +
        "</div>" +
      "</div>";
  }

  function draw() {
    var Q = window.DKQuran;
    if (!Q) return;
    var S = Q.state, H = Q.H;
    var host = document.getElementById("screen-quran");
    if (!host) return;
    document.body.classList.add("kids-mode");
    if (!Q.isReady()) {
      host.innerHTML = '<div class="card" style="margin-top:14px"><b>القرآن الكريم</b>' +
        '<div class="qz-loading" style="margin-top:10px"><span class="qz-spin"></span> بنجهّز النص…</div>' +
        '<button class="btn" data-qz="retry" style="margin-top:12px">إعادة المحاولة</button></div>';
      if (!draw.__loading) {
        draw.__loading = true;
        Q.load().then(function () { draw.__loading = false; draw(); })
          .catch(function () { draw.__loading = false; });
      }
      return;
    }
    host.innerHTML = S.mode === "kidsmap" ? mapHtml() : S.mode === "adultpage" ? adultHtml() : pageHtmlKids();
    if (S.mode === "kidspage" || S.mode === "adultpage") { S.page = H.pageOf(S.surah, S.ayah || 1); H.ensurePage(); }
  }

  function measureDock() {
    var dock = document.querySelector(".qz-kdock");
    var root = document.documentElement;
    if (dock && dock.offsetHeight) root.style.setProperty("--qz-dock", dock.offsetHeight + "px");
    else root.style.removeProperty("--qz-dock");
  }
  window.addEventListener("resize", function () { try { measureDock(); } catch (e) {} });
  window.addEventListener("orientationchange", function () { setTimeout(measureDock, 250); });

  /* كل سطر بيانات المفروض يطلع سطر واحد على الشاشة. لو لفّ: نقلّل word-spacing
     بخطوات صغيرة، ولو ما كفاش نصغّر خط السطر ده بس — من غير ما نلمس باقي الصفحة. */
  function fitLines() {
    var host = document.getElementById("qz-page");
    if (!host) return;
    var lines = host.querySelectorAll(".qz-line");
    for (var i = 0; i < lines.length; i++) {
      var line = lines[i];
      if (!line.textContent || !line.textContent.trim()) continue;
      line.style.wordSpacing = "";
      line.style.fontSize = "";
      var base = parseFloat(getComputedStyle(line).lineHeight) || 0;
      if (!base) continue;
      var fits = function () { return line.getBoundingClientRect().height <= base * 1.45; };
      if (fits()) continue;
      var ws = 0, ok = false;
      for (var step = 1; step <= 8; step++) {
        ws = -(step * 0.02);   /* em */
        line.style.wordSpacing = ws + "em";
        if (fits()) { ok = true; break; }
      }
      if (ok) continue;
      var size = parseFloat(getComputedStyle(line).fontSize) || 22;
      for (var d = 0.5; d <= 4; d += 0.5) {
        line.style.fontSize = (size - d) + "px";
        if (fits()) break;
      }
    }
  }

  /* الخط بيوصل بعد الرسم، فلازم نعيد المطابقة بعد تحميله — وإلا سطر بيلفّ
     بعد ثانية من الرسم ومحدش بيصلحه. */
  function fitSoon() {
    try { fitLines(); } catch (e) {}
    try {
      if (document.fonts && document.fonts.ready && !fitSoon.__hooked) {
        fitSoon.__hooked = true;
        document.fonts.ready.then(function () { try { fitLines(); } catch (e) {} });
        document.fonts.addEventListener && document.fonts.addEventListener("loadingdone", function () { try { fitLines(); } catch (e) {} });
      }
    } catch (e) {}
  }
  window.addEventListener("load", function () { setTimeout(function () { try { fitLines(); } catch (e) {} }, 300); });

  function afterPage() {
    try { fitSoon(); } catch (e) {}
    var Q = window.DKQuran; if (!Q) return;
    var S = Q.state;
    if (S.mode !== "kidspage" && S.mode !== "adultpage") return;
    measureDock();
    Q.H.markAyah();
    var on = document.querySelector("#qz-page .qz-ayah.on");
    if (on && on.scrollIntoView) { try { on.scrollIntoView({ block: "center" }); } catch (e) {} }
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest("[data-qz]") : null;
    if (!el) return;
    var Q = window.DKQuran; if (!Q) return;
    var S = Q.state, H = Q.H;
    var act = el.getAttribute("data-qz"), v = el.getAttribute("data-v");
    if (act === "rec-open") return;   /* المعالج الأساسي بيتولّاها — مفيش تبديل مرتين */
    if (act === "kids-home") { S.mode = "home"; Q.render(); return; }
    if (act === "kids-map") { S.mode = "kidsmap"; Q.render(); return; }
    if (act === "kids-open") {
      S.mode = "kidspage"; S.surah = Number(v); S.ayah = 1;
      S.reciter = "husary_muallim";
      H.save();
      H.play.mode = "kids";
      Q.render();
      try { H.startAyah(S.surah, 1, Number(S.repeat) || 1); } catch (e) {}
      ev.stopPropagation();
      return;
    }
    if (act === "kids-done") {
      markDone(S.surah, S.ayah || 1);
      var list = H.ayahsOf(S.surah), at = -1;
      for (var i = 0; i < list.length; i++) if (list[i].a === Number(S.ayah)) at = i;
      if (at >= 0 && at + 1 < list.length) {
        S.ayah = list[at + 1].a;
        H.play.mode = "kids";
        Q.render();
        try { H.startAyah(S.surah, S.ayah, Number(S.repeat) || 1); } catch (e) {}
      } else { Q.render(); if (window.toast) try { window.toast("خلصت " + H.surahName(S.surah) + " — ٣ نجوم"); } catch (e) {} }
      ev.stopPropagation();
      return;
    }
    if (act === "adult-reciter") { S.recPick = true; Q.render(); ev.stopPropagation(); return; }
    if (act === "adult-rec-close") { S.recPick = false; Q.render(); ev.stopPropagation(); return; }
    if (act === "adult-surahs") { S.mode = "home"; S.recPick = false; Q.render(); ev.stopPropagation(); return; }
    if (act === "adult-repeat") {
      S.repeat = (Number(S.repeat) || 1) >= 5 ? 1 : (Number(S.repeat) || 1) + 1;
      H.save();
      if (H.isPlaying()) { try { H.startAyah(S.surah, S.ayah || 1, S.repeat); } catch (e) {} }
      Q.render();
      ev.stopPropagation();
      return;
    }
    if (act === "reciter") {
      S.recPick = false;
      setTimeout(function () { try { Q.render(); } catch (e) {} }, 60);
    }
    if (act === "kids-count") {
      S.repeat = (Number(S.repeat) || 1) >= 5 ? 1 : (Number(S.repeat) || 1) + 1;
      H.save(); Q.render();
      ev.stopPropagation();
      return;
    }
  }, true);

  window.DK_KIDS = { draw: draw, afterPage: afterPage, stars: stars, done: doneList };
})();
try { if (window.DKQuran) window.DKQuran.MODULE = true; } catch (e) {}
window.DK_BUILD="1797427933";
