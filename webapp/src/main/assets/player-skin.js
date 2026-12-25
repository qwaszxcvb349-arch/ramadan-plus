/* شاشة «صوت فقط» — الشكل اللي أحمد بعته، جوّه التطبيق.
   الحقيقة الواحدة هي <audio id="surah-audio"> بتاع الموقع: الشكل ده بيلبسه ويقوده،
   ومش بينشئ صوت تاني، عشان مايبقاش فيه اتنين بيتنافسوا على نفس السورة. */
(function () {
  if (window.__rpPlayerSkin) return "already";
  window.__rpPlayerSkin = true;

  var STORE = "rp.player.skin";
  var SPEEDS = [0.75, 1, 1.25, 1.5, 2];
  var SLEEPS = [5, 10, 15, 30, 45, 60];
  var prefs = { speed: 1, repeat: "off", favs: [] };
  try {
    var saved = JSON.parse(localStorage.getItem(STORE) || "{}");
    if (saved && typeof saved === "object") {
      if (SPEEDS.indexOf(Number(saved.speed)) >= 0) prefs.speed = Number(saved.speed);
      if (["off", "one", "all"].indexOf(saved.repeat) >= 0) prefs.repeat = saved.repeat;
      if (Object.prototype.toString.call(saved.favs) === "[object Array]") prefs.favs = saved.favs;
    }
  } catch (e) {}
  function savePrefs() { try { localStorage.setItem(STORE, JSON.stringify(prefs)); } catch (e) {} }

  var sleepUntil = 0;
  var sleepTick = null;

  var CSS =
    ".rps{position:fixed;inset:0;z-index:2147482000;display:none;flex-direction:column;" +
    "background:linear-gradient(180deg,#eef6ff 0%,#e6f0fc 45%,#dbe9fa 100%);color:#123;direction:rtl;" +
    "font-family:inherit;overflow:hidden;}" +
    ".rps.on{display:flex;}" +
    ".rps:before{content:'';position:absolute;inset:0;opacity:.5;pointer-events:none;" +
    "background-image:url(\"data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='120' height='120' viewBox='0 0 120 120'><g fill='none' stroke='%23a9c8e8' stroke-width='1'><circle cx='60' cy='60' r='34'/><circle cx='60' cy='60' r='22'/><path d='M60 26v68M26 60h68M36 36l48 48M84 36l-48 48'/></g></svg>\");" +
    "background-size:120px 120px;}" +
    ".rps-top{position:relative;display:flex;align-items:center;gap:10px;padding:14px 16px;}" +
    ".rps-back{width:38px;height:38px;border:0;background:transparent;color:#2b3a55;font-size:22px;line-height:1;}" +
    ".rps-title{flex:1;text-align:center;font-size:17px;font-weight:700;color:#26405f;}" +
    ".rps-body{position:relative;flex:1;display:flex;flex-direction:column;align-items:center;padding:0 22px 18px;}" +
    ".rps-cover{width:min(46vh,62vw);aspect-ratio:1;border-radius:26px;background:linear-gradient(160deg,#f4f9ff,#dcebfb);" +
    "box-shadow:0 18px 40px rgba(70,110,160,.18),inset 0 0 0 1px rgba(255,255,255,.7);" +
    "display:flex;align-items:center;justify-content:center;margin:8px 0 18px;}" +
    ".rps-cover svg{width:38%;height:38%;fill:#8fa3bd;}" +
    ".rps-surah{font-size:26px;font-weight:800;color:#1f3350;margin:0 0 4px;text-align:center;}" +
    ".rps-sheikh{font-size:15px;color:#5b7291;margin:0 0 18px;}" +
    ".rps-track{position:relative;width:100%;height:26px;display:flex;align-items:center;direction:ltr;}" +
    ".rps-track i{display:block;width:100%;height:5px;border-radius:3px;background:#c6d8ee;overflow:hidden;}" +
    ".rps-track i b{display:block;height:100%;width:0;background:#c2185b;border-radius:3px;}" +
    ".rps-dot{position:absolute;top:50%;left:0;width:15px;height:15px;margin:-7.5px 0 0 -7.5px;border-radius:50%;background:#c2185b;" +
    "box-shadow:0 2px 6px rgba(194,24,91,.4);pointer-events:none;}" +
    ".rps-times{width:100%;display:flex;justify-content:space-between;direction:ltr;font-size:12px;color:#5b7291;margin:2px 0 14px;}" +
    ".rps-ctrl{width:100%;display:flex;align-items:center;justify-content:space-between;margin-bottom:6px;}" +
    ".rps-btn{border:0;background:transparent;color:#26405f;display:flex;align-items:center;justify-content:center;padding:8px;}" +
    ".rps-btn svg{width:26px;height:26px;fill:currentColor;}" +
    ".rps-btn.dim{color:#8aa1bd;}" +
    ".rps-btn.act{color:#c2185b;}" +
    ".rps-play{width:74px;height:74px;border-radius:50%;border:2px solid #c2185b;background:rgba(255,255,255,.65);" +
    "color:#c2185b;display:flex;align-items:center;justify-content:center;padding:0;}" +
    ".rps-play svg{width:32px;height:32px;fill:currentColor;}" +
    ".rps-row2{width:100%;display:flex;align-items:center;justify-content:space-between;margin-top:8px;}" +
    ".rps-chip{border:1px solid #b9cde5;background:rgba(255,255,255,.55);color:#26405f;border-radius:14px;" +
    "padding:7px 14px;font-size:13px;font-family:inherit;}" +
    ".rps-chip.on{background:#c2185b;border-color:#c2185b;color:#fff;}" +
    ".rps-sheet{position:absolute;inset:auto 0 0 0;background:#fff;border-radius:20px 20px 0 0;padding:16px;" +
    "box-shadow:0 -10px 30px rgba(40,70,110,.2);display:none;max-height:60vh;overflow:auto;}" +
    ".rps-sheet.on{display:block;}" +
    ".rps-sheet h4{margin:0 0 10px;font-size:15px;color:#26405f;}" +
    ".rps-list{display:flex;flex-wrap:wrap;gap:8px;}" +
    ".rps-item{border:1px solid #c8d9ee;background:#f6faff;border-radius:12px;padding:8px 12px;font-size:13px;font-family:inherit;color:#26405f;}" +
    ".rps-item.cur{background:#c2185b;border-color:#c2185b;color:#fff;}";

  var style = document.createElement("style");
  style.id = "rps-style";
  style.textContent = CSS;
  document.head.appendChild(style);

  var NOTE = '<svg viewBox="0 0 24 24"><path d="M12 3v10.6a4 4 0 1 0 2 3.5V7h5V3h-7z"/></svg>';
  var I = {
    list: '<svg viewBox="0 0 24 24"><path d="M4 6h16v2H4zm0 5h16v2H4zm0 5h10v2H4z"/></svg>',
    prev: '<svg viewBox="0 0 24 24"><path d="M6 6h2v12H6zm3.5 6l8.5 6V6z"/></svg>',
    next: '<svg viewBox="0 0 24 24"><path d="M16 6h2v12h-2zM14.5 12L6 6v12z"/></svg>',
    play: '<svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg>',
    pause: '<svg viewBox="0 0 24 24"><path d="M7 5h4v14H7zm6 0h4v14h-4z"/></svg>',
    repeat: '<svg viewBox="0 0 24 24"><path d="M7 7h10v3l4-4-4-4v3H5v7h2zm10 10H7v-3l-4 4 4 4v-3h12v-7h-2z"/></svg>',
    heart: '<svg viewBox="0 0 24 24"><path d="M12 21s-7-4.5-7-9.5A4.5 4.5 0 0 1 12 8a4.5 4.5 0 0 1 7 3.5C19 16.5 12 21 12 21z"/></svg>'
  };

  var root = document.createElement("div");
  root.className = "rps";
  root.innerHTML =
    '<div class="rps-top"><button class="rps-back" data-rps="close" aria-label="رجوع">\u2192</button>' +
    '<div class="rps-title" id="rps-head">القرآن الكريم</div><span style="width:38px"></span></div>' +
    '<div class="rps-body">' +
    '<div class="rps-cover">' + NOTE + "</div>" +
    '<h3 class="rps-surah" id="rps-surah">—</h3>' +
    '<div class="rps-sheikh" id="rps-sheikh">—</div>' +
    '<div class="rps-track" id="rps-track"><i><b id="rps-fill"></b></i><span class="rps-dot" id="rps-dot"></span></div>' +
    '<div class="rps-times"><span id="rps-now">0:00</span><span id="rps-total">0:00</span></div>' +
    '<div class="rps-ctrl">' +
    '<button class="rps-btn" data-rps="list" aria-label="قائمة السور">' + I.list + "</button>" +
    '<button class="rps-btn" data-rps="prev" aria-label="السورة السابقة">' + I.prev + "</button>" +
    '<button class="rps-play" data-rps="toggle" aria-label="تشغيل/إيقاف" id="rps-toggle">' + I.play + "</button>" +
    '<button class="rps-btn" data-rps="next" aria-label="السورة التالية">' + I.next + "</button>" +
    '<button class="rps-btn dim" data-rps="repeat" aria-label="تكرار" id="rps-repeat">' + I.repeat + "</button>" +
    "</div>" +
    '<div class="rps-row2">' +
    '<button class="rps-chip" data-rps="speed" id="rps-speed">1.0x</button>' +
    '<button class="rps-chip" data-rps="sleep" id="rps-sleep">Sleep timer</button>' +
    '<button class="rps-btn" data-rps="fav" aria-label="المفضلة" id="rps-fav">' + I.heart + "</button>" +
    "</div>" +
    '<div class="rps-sheet" id="rps-sheet"></div>' +
    "</div>";
  document.body.appendChild(root);

  function el(id) { return document.getElementById(id); }
  function audio() { return document.getElementById("surah-audio"); }
  function pad2(n) { n = Math.max(0, Math.floor(n || 0)); return (n < 10 ? "0" : "") + n; }
  function mmss(t) { if (!isFinite(t) || t <= 0) return "0:00"; var m = Math.floor(t / 60), s = Math.floor(t % 60); return m + ":" + pad2(s); }
  function currentNumber() {
    var a = audio(); if (!a) return 1;
    var m = /(\d{3})\.mp3/.exec(a.currentSrc || a.src || "");
    return m ? Number(m[1]) : 1;
  }
  function reciterKey() {
    try { var v = quranState(); if (v && RECITERS[v.reciter]) return v.reciter; } catch (e) {}
    return "yasser";
  }
  function surahName(n) {
    try { var meta = surahMeta(n); if (meta && meta.name) return "سورة " + meta.name; } catch (e) {}
    try { var parts = String(SURAH_NAMES).split("|"); if (parts[n - 1]) return "سورة " + parts[n - 1]; } catch (e) {}
    return "سورة " + n;
  }
  function reciterName() { try { return RECITERS[reciterKey()].name; } catch (e) { return ""; } }

  function paint() {
    var a = audio(); if (!a) return;
    var n = currentNumber();
    el("rps-head").textContent = "القرآن الكريم " + reciterName();
    el("rps-surah").textContent = surahName(n);
    el("rps-sheikh").textContent = reciterName();
    var dur = a.duration, cur = a.currentTime;
    var pct = dur > 0 ? Math.min(100, (cur / dur) * 100) : 0;
    el("rps-fill").style.width = pct + "%";
    el("rps-dot").style.left = pct + "%";
    el("rps-now").textContent = mmss(cur);
    el("rps-total").textContent = mmss(dur);
    el("rps-toggle").innerHTML = a.paused ? I.play : I.pause;
    el("rps-speed").textContent = prefs.speed.toFixed(1).replace(/\.0$/, ".0") + "x";
    el("rps-repeat").className = "rps-btn" + (prefs.repeat === "off" ? " dim" : " act");
    el("rps-repeat").title = prefs.repeat === "off" ? "بدون تكرار" : prefs.repeat === "one" ? "تكرار السورة" : "تكرار الكل";
    el("rps-fav").className = "rps-btn" + (prefs.favs.indexOf(n) >= 0 ? " act" : " dim");
    el("rps-fav").style.color = prefs.favs.indexOf(n) >= 0 ? "#c2185b" : "#8aa1bd";
    if (sleepUntil) {
      var left = Math.max(0, Math.round((sleepUntil - Date.now()) / 1000));
      el("rps-sleep").textContent = "Sleep " + mmss(left);
      el("rps-sleep").className = "rps-chip on";
    } else {
      el("rps-sleep").textContent = "Sleep timer";
      el("rps-sleep").className = "rps-chip";
    }
  }

  function seekAt(clientX) {
    var a = audio(); if (!a || !isFinite(a.duration) || a.duration <= 0) return;
    var r = el("rps-track").getBoundingClientRect();
    /* الشريط اتجاهه LTR زي المرجع: البداية على الشمال */
    var ratio = (clientX - r.left) / r.width;
    ratio = Math.max(0, Math.min(1, ratio));
    a.currentTime = ratio * a.duration;
    paint();
  }

  function play(number) {
    try { playReciter(reciterKey(), number); } catch (e) { return false; }
    setTimeout(function () { applyAudio(); paint(); }, 120);
    return true;
  }
  function applyAudio() {
    var a = audio(); if (!a) return;
    try { a.playbackRate = prefs.speed; } catch (e) {}
    try { a.loop = prefs.repeat === "one"; } catch (e) {}
  }

  function bindAudio() {
    var a = audio(); if (!a || a.__rpsBound) return;
    a.__rpsBound = true;
    ["timeupdate", "durationchange", "play", "pause", "loadedmetadata", "ended"].forEach(function (ev) {
      a.addEventListener(ev, function () {
        if (ev === "ended" && prefs.repeat === "all") {
          var n = currentNumber();
          if (n < 114) play(n + 1);
        }
        paint();
      });
    });
    applyAudio();
  }

  function openSheet(html) { var s = el("rps-sheet"); s.innerHTML = html; s.className = "rps-sheet on"; }
  function closeSheet() { el("rps-sheet").className = "rps-sheet"; }

  root.addEventListener("click", function (ev) {
    var track = ev.target.closest ? ev.target.closest("#rps-track") : null;
    if (track) { seekAt(ev.clientX); return; }
    var b = ev.target.closest ? ev.target.closest("[data-rps]") : null;
    if (!b) return;
    var what = b.getAttribute("data-rps");
    var a = audio();
    if (what === "close") {
      root.className = "rps";
      try { var c = document.querySelector('[data-action="close-audio"]'); if (c) c.click(); } catch (e) {}
      return;
    }
    if (what === "toggle") { if (!a) return; if (a.paused) { a.play().catch(function () {}); } else { a.pause(); } setTimeout(paint, 120); return; }
    if (what === "prev") { var n1 = currentNumber(); if (n1 > 1) play(n1 - 1); return; }
    if (what === "next") { var n2 = currentNumber(); if (n2 < 114) play(n2 + 1); return; }
    if (what === "repeat") {
      prefs.repeat = prefs.repeat === "off" ? "one" : prefs.repeat === "one" ? "all" : "off";
      savePrefs(); applyAudio(); paint();
      if (typeof showToast === "function") showToast(prefs.repeat === "off" ? "التكرار مقفول" : prefs.repeat === "one" ? "تكرار السورة" : "تكرار السور");
      return;
    }
    if (what === "speed") {
      var i = SPEEDS.indexOf(prefs.speed);
      prefs.speed = SPEEDS[(i + 1) % SPEEDS.length];
      savePrefs(); applyAudio(); paint();
      return;
    }
    if (what === "sleep") {
      var opts = "";
      for (var k = 0; k < SLEEPS.length; k++) opts += '<button class="rps-item" data-rps="sleep-set" data-min="' + SLEEPS[k] + '">' + SLEEPS[k] + " دقيقة</button>";
      openSheet('<h4>قفل بعد</h4><div class="rps-list">' + opts + '<button class="rps-item" data-rps="sleep-off">إلغاء</button></div>');
      return;
    }
    if (what === "sleep-set") {
      var min = Number(b.getAttribute("data-min")) || 0;
      sleepUntil = min ? Date.now() + min * 60000 : 0;
      if (sleepTick) clearInterval(sleepTick);
      sleepTick = setInterval(function () {
        if (!sleepUntil) { clearInterval(sleepTick); sleepTick = null; return; }
        if (Date.now() >= sleepUntil) {
          var au = audio(); if (au) { try { au.pause(); } catch (e) {} }
          sleepUntil = 0; clearInterval(sleepTick); sleepTick = null;
        }
        paint();
      }, 1000);
      closeSheet(); paint();
      return;
    }
    if (what === "sleep-off") { sleepUntil = 0; closeSheet(); paint(); return; }
    if (what === "fav") {
      var n3 = currentNumber(), at = prefs.favs.indexOf(n3);
      if (at >= 0) prefs.favs.splice(at, 1); else prefs.favs.push(n3);
      savePrefs(); paint();
      return;
    }
    if (what === "list") {
      var cur = currentNumber(), html = '<h4>السور</h4><div class="rps-list">';
      for (var s2 = 1; s2 <= 114; s2++) {
        html += '<button class="rps-item' + (s2 === cur ? " cur" : "") + '" data-rps="pick" data-n="' + s2 + '">' + s2 + ". " + surahName(s2).replace("سورة ", "") + "</button>";
      }
      openSheet(html + "</div>");
      return;
    }
    if (what === "pick") {
      var pick = Number(b.getAttribute("data-n")) || 1;
      closeSheet(); play(pick);
      return;
    }
  });

  var trackEl = el("rps-track");
  trackEl.addEventListener("touchstart", function (e) { if (e.touches[0]) seekAt(e.touches[0].clientX); }, { passive: true });
  trackEl.addEventListener("touchmove", function (e) { if (e.touches[0]) seekAt(e.touches[0].clientX); }, { passive: true });

  /* الشكل بيظهر بس لما شاشة المشغّل بتاعة الموقع تكون هي الظاهرة، مش أول ما
     عنصر الصوت يوجد في الصفحة: العنصر بيفضل في الـDOM بعد الإغلاق. */
  function sitePlayerVisible() {
    var c = document.querySelector('[data-action="close-audio"]');
    if (c && c.getClientRects().length) return true;
    var bar = document.querySelector(".player-bar");
    return !!(bar && bar.getClientRects().length);
  }
  function maybeShow() {
    var a = audio();
    if (!a || !sitePlayerVisible()) {
      if (root.className.indexOf("on") >= 0) root.className = "rps";
      return;
    }
    bindAudio();
    if (root.className.indexOf("on") < 0) root.className = "rps on";
    paint();
  }

  var timer = null;
  var obs = new MutationObserver(function () {
    if (timer) return;
    timer = setTimeout(function () { timer = null; maybeShow(); }, 250);
  });
  obs.observe(document.body, { childList: true, subtree: true });

  maybeShow();
  return "player skin ready";
})();
