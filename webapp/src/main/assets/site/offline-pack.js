/* ============================================================
   التحميل للاستخدام أوفلاين: صفحات المصحف الـ٦٠٤ + الأصوات.
   - بيعرض الحجم قبل ما يبدأ، وبيكمّل من حيث وقف لو النت قطع.
   - واي فاي افتراضيًا، وفيه خيار «استخدم بياناتي».
   - مفيش ادعاء: النسبة من عدد الملفات المتخزنة فعلًا، والمساحة من
     navigator.storage.estimate().
   ============================================================ */
(function () {
  "use strict";
  var KEY = "rp-offline-pack", PREF = "rp-offline-wifi-only";
  var PAGE_CACHE = "rp-mushaf-pages-v1", SND_CACHE = "rp-offline-sounds-v1";
  var TOTAL_PAGES = 604, SAMPLE_BYTES = 45706; /* مقاس من صفحة ٣ فعلًا */
  var running = false, abort = false, sounds = null;

  function load() { try { return JSON.parse(localStorage.getItem(KEY) || "{}"); } catch (e) { return {}; } }
  function save(s) { try { localStorage.setItem(KEY, JSON.stringify(s)); } catch (e) {} }
  function pageUrl(p) { return "https://api.quran.com/api/v4/verses/by_page/" + p + "?mushaf=5&words=true&word_fields=text_qpc_hafs,line_number"; }
  function wifiOnly() { try { var v = localStorage.getItem(PREF); return v === null ? true : v === "1"; } catch (e) { return true; } }
  function setWifiOnly(v) { try { localStorage.setItem(PREF, v ? "1" : "0"); } catch (e) {} }
  function conn() { return navigator.connection || navigator.mozConnection || navigator.webkitConnection || null; }
  function onWifi() { var c = conn(); if (!c || !c.type) return null; return c.type === "wifi" || c.type === "ethernet"; }

  async function soundList() {
    if (sounds) return sounds;
    try {
      var r = await fetch("sounds.json", { cache: "force-cache", signal: AbortSignal.timeout(15000) });
      var d = await r.json();
      var rows = (d && (d.items || d.sounds)) || (Array.isArray(d) ? d : []);
      /* ملفات محلية بس: صفوف التلاوة فيها {ayah} وبتيجي من CDN تاني — مش جزء من الحزمة */
      sounds = rows.filter(function (x) {
        return x && x.url && /\.mp3$/i.test(x.url) && x.url.indexOf("{") < 0 && !/^https?:/i.test(x.url);
      });
    } catch (e) {
      /* مفيش قائمة أصوات = الحزمة هتنزل من غير الأصوات. لازم المستخدم يعرف. */
      sounds = [];
      try {
        var hint = document.getElementById("offline-hint");
        if (hint) hint.textContent = "مش قادر أجيب قائمة الأصوات (النت واقف) — التنزيل هيكمّل الصفحات بس. جرّب تاني لما النت يرجع.";
        else if (typeof showToast === "function") showToast("مش قادر أجيب قائمة الأصوات — جرّب تاني");
      } catch (e2) { /* صامت-مقصود: لو حتى التنبيه فشل، مفيش حاجة تانية تتعمل هنا */ }
    }
    return sounds;
  }

  async function pagesCached() {
    try { var c = await caches.open(PAGE_CACHE); var k = await c.keys(); return k.filter(function (r) { return /by_page\//.test(r.url); }).length; }
    catch (e) { return 0; }
  }
  async function soundsCached() {
    var list = await soundList();
    if (!list.length) return 0;
    try {
      var c = await caches.open(SND_CACHE); var n = 0;
      for (var i = 0; i < list.length; i++) { if (await c.match(new URL(list[i].url, location.href).href)) n++; }
      return n;
    } catch (e) { return 0; }
  }

  async function estimate() {
    var list = await soundList();
    var sBytes = list.reduce(function (n, x) { return n + (Number(x.bytes) || 0); }, 0);
    var pagesBytes = TOTAL_PAGES * SAMPLE_BYTES;
    return { pages: TOTAL_PAGES, pageBytes: pagesBytes, soundCount: list.length, soundBytes: sBytes, total: pagesBytes + sBytes };
  }

  async function usage() {
    try { var e = await navigator.storage.estimate(); return e.usage || 0; } catch (e) { return 0; }
  }

  async function status() {
    var p = await pagesCached(), s = await soundsCached();
    var list = await soundList();
    var st = load();
    return { pages: p, pagesTotal: TOTAL_PAGES, sounds: s, soundsTotal: list.length,
             pct: Math.round((p + s) / (TOTAL_PAGES + Math.max(1, list.length)) * 100),
             running: running, startedAt: st.startedAt || null, finishedAt: st.finishedAt || null,
             bytes: await usage(), wifiOnly: wifiOnly(), onWifi: onWifi() };
  }

  async function put(cacheName, url) {
    var c = await caches.open(cacheName);
    var hit = await c.match(url);
    if (hit) return true;
    try {
      var r = await fetch(url, { cache: "reload", signal: AbortSignal.timeout(20000) });
      if (!r || !r.ok) return false;
      await c.put(url, r.clone());
      return true;
    } catch (e) {
      /* صامت-مقصود: ملف واحد فشل في التحميل — بنعدّيه ونكمل الباقي، والعدّاد بيقول للمستخدم كام ناقص */
      return false;
    }
  }

  async function start(opts) {
    if (running) return { ok: false, error: "running" };
    opts = opts || {};
    if (wifiOnly() && onWifi() === false && !opts.allowData) return { ok: false, error: "not_wifi" };
    running = true; abort = false;
    var st = load(); st.startedAt = st.startedAt || Date.now(); st.finishedAt = null; save(st);
    var list = await soundList();
    try {
      for (var p = 1; p <= TOTAL_PAGES && !abort; p++) {
        try { await put(PAGE_CACHE, pageUrl(p)); } catch (e) {}
        if (p % 20 === 0) { save({ startedAt: st.startedAt, pages: p }); }
      }
      for (var i = 0; i < list.length && !abort; i++) {
        try { await put(SND_CACHE, new URL(list[i].url, location.href).href); } catch (e) {}
        save({ startedAt: st.startedAt, sounds: i + 1 });
      }
    } finally {
      running = false;
      save({ startedAt: st.startedAt, finishedAt: abort ? null : Date.now(), aborted: abort });
    }
    return { ok: true, aborted: abort };
  }
  function stop() { abort = true; }

  window.DKOffline = { estimate: estimate, status: status, start: start, stop: stop,
                       wifiOnly: wifiOnly, setWifiOnly: setWifiOnly, isRunning: function () { return running; } };
})();
