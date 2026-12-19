/* ============================================================
   ملاحظات قرآنية: ملاحظة على آية، محفوظة على الجهاز بس،
   وبتظهر في المصحف كخط دهبي تحت الآية.
   الضغط العادي على الآية بيفضل زي ما هو (تشغيل التلاوة) —
   الملاحظة بتفتح بضغطة مطوّلة (٥٥٠ مللي).
   ============================================================ */
(function () {
  "use strict";

  var KEY = "rp-quran-notes";
  var HINT_KEY = "rp-quran-notes-hint";
  var LONG = 550;
  var timer = null;
  var startXY = null;
  var suppressUntil = 0;
  var observing = false;
  var debounce = null;

  function esc(t) {
    return String(t == null ? "" : t).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
  }
  function all() {
    try { return JSON.parse(localStorage.getItem(KEY) || "{}") || {}; } catch (e) { return {}; }
  }
  function put(key, value) {
    var m = all();
    if (value && String(value).trim()) m[key] = String(value).trim();
    else delete m[key];
    try { localStorage.setItem(KEY, JSON.stringify(m)); } catch (e) {}
    decorate();
    return Object.prototype.hasOwnProperty.call(m, key);
  }
  function count() { return Object.keys(all()).length; }

  function ayahText(s, a) {
    try { return (window.DKQuran && DKQuran.H && DKQuran.H.ayahText(s, a)) || ""; } catch (e) { return ""; }
  }
  function surahName(s) {
    try { return (window.DKQuran && DKQuran.H && DKQuran.H.surahName(s)) || ("سورة " + s); } catch (e) { return "سورة " + s; }
  }
  function toast(msg) { if (typeof window.showToast === "function") window.showToast(msg); }

  /* ---------- العلامة في المصحف ---------- */
  function decorate() {
    var host = document.getElementById("screen-quran");
    if (!host) return;
    var notes = all();
    var nodes = host.querySelectorAll(".qz-ayah");
    for (var i = 0; i < nodes.length; i++) {
      var k = nodes[i].getAttribute("data-s") + ":" + nodes[i].getAttribute("data-a");
      if (notes[k]) nodes[i].classList.add("rp-has-note");
      else nodes[i].classList.remove("rp-has-note");
    }
  }
  function watch() {
    if (observing) return;
    var host = document.getElementById("screen-quran");
    if (!host || typeof MutationObserver === "undefined") return;
    observing = true;
    new MutationObserver(function () {
      if (debounce) return;
      debounce = setTimeout(function () { debounce = null; decorate(); }, 120);
    }).observe(host, { childList: true, subtree: true });
    decorate();
  }

  /* ---------- الضغطة المطوّلة ---------- */
  /* الآية عنصر inline، فالمسافات بين الكلمات وأول السطر مش جواه.
     لو الضغطة وقعت على حرف آية نرجّعها، وإلا بندوّر على أقرب آية في نفس السطر. */
  function ayahNearPoint(x, y) {
    var nodes = document.querySelectorAll("#screen-quran .qz-ayah");
    var best = null, bestDx = Infinity;
    for (var i = 0; i < nodes.length; i++) {
      var r = nodes[i].getBoundingClientRect();
      if (!r.width || !r.height) continue;
      if (y < r.top - 2 || y > r.bottom + 2) continue;
      var dx = (x < r.left) ? (r.left - x) : (x > r.right ? (x - r.right) : 0);
      if (dx < bestDx) { bestDx = dx; best = nodes[i]; }
    }
    return best;
  }

  function ayahAt(target, point) {
    var direct = (target && target.closest) ? target.closest(".qz-ayah") : null;
    if (direct) return direct;
    if (point && typeof point.clientX === "number") {
      var host = target && target.closest ? target.closest("#screen-quran") : null;
      if (host) return ayahNearPoint(point.clientX, point.clientY);
    }
    return null;
  }
  function onStart(ev) {
    var point = ev.touches ? ev.touches[0] : ev;
    if (!point) return;
    var el = ayahAt(ev.target, point);
    if (!el) return;
    startXY = { x: point.clientX, y: point.clientY };
    clearTimeout(timer);
    timer = setTimeout(function () {
      suppressUntil = Date.now() + 900;
      openSheet(el);
    }, LONG);
  }
  function onMove(ev) {
    if (!startXY || !timer) return;
    var point = ev.touches ? ev.touches[0] : ev;
    if (!point) return;
    if (Math.abs(point.clientX - startXY.x) > 10 || Math.abs(point.clientY - startXY.y) > 10) {
      clearTimeout(timer);
      timer = null;
    }
  }
  function onEnd() { clearTimeout(timer); timer = null; startXY = null; }

  /* الضغطة المطوّلة مش المفروض تشغّل التلاوة كمان */
  document.addEventListener("click", function (ev) {
    if (Date.now() < suppressUntil) {
      ev.stopPropagation();
      ev.preventDefault();
    }
  }, true);

  document.addEventListener("touchstart", onStart, { passive: true });
  document.addEventListener("touchmove", onMove, { passive: true });
  document.addEventListener("touchend", onEnd, { passive: true });
  document.addEventListener("touchcancel", onEnd, { passive: true });
  document.addEventListener("mousedown", onStart);
  document.addEventListener("mousemove", onMove);
  document.addEventListener("mouseup", onEnd);

  /* ---------- الشيت ---------- */
  function closeSheet() {
    var el = document.getElementById("rp-note-sheet");
    if (el && el.parentNode) el.parentNode.removeChild(el);
  }

  function openSheet(el) {
    var s = Number(el.getAttribute("data-s"));
    var a = Number(el.getAttribute("data-a"));
    var key = s + ":" + a;
    var current = all()[key] || "";
    closeSheet();
    var scrim = document.createElement("div");
    scrim.className = "rp-note-scrim";
    scrim.id = "rp-note-sheet";
    scrim.setAttribute("data-s", String(s));
    scrim.setAttribute("data-a", String(a));
    scrim.innerHTML =
      '<div class="rp-note-sheet" role="dialog" aria-label="ملاحظة على الآية">' +
        '<div class="rp-note-head"><b>ملاحظة على ' + esc(surahName(s)) + " · آية " + a + "</b>" +
          '<button class="rp-note-x" data-nt="close" aria-label="إغلاق">×</button></div>' +
        '<div class="rp-note-ayah">' + esc(ayahText(s, a)) + "</div>" +
        '<textarea id="rp-note-input" class="rp-note-input" rows="3" placeholder="اكتب ملاحظتك هنا…">' + esc(current) + "</textarea>" +
        '<div class="rp-note-row">' +
          '<button class="btn gold" data-nt="save">حفظ الملاحظة</button>' +
          (current ? '<button class="btn" data-nt="delete">حذف</button>' : "") +
          '<span class="muted tiny">محفوظة على جهازك بس</span>' +
        "</div>" +
        (count() ? '<button class="rp-note-all" data-nt="list">كل الملاحظات (' + count() + ")</button>" : "") +
      "</div>";
    document.body.appendChild(scrim);
    var input = document.getElementById("rp-note-input");
    if (input) { try { input.focus(); } catch (e) {} }
  }

  function openList() {
    var notes = all();
    var keys = Object.keys(notes);
    var rows = keys.map(function (k) {
      var parts = k.split(":");
      var s = Number(parts[0]), a = Number(parts[1]);
      return '<button class="rp-note-item" data-nt="goto" data-s="' + s + '" data-a="' + a + '">' +
        '<span class="rp-ni-head">' + esc(surahName(s)) + " · آية " + a + "</span>" +
        '<span class="rp-ni-text">' + esc(notes[k]) + "</span></button>";
    }).join("");
    var scrim = document.getElementById("rp-note-sheet");
    if (!scrim) return;
    scrim.innerHTML =
      '<div class="rp-note-sheet" role="dialog" aria-label="كل الملاحظات">' +
        '<div class="rp-note-head"><b>ملاحظاتي (' + keys.length + ")</b>" +
          '<button class="rp-note-x" data-nt="close" aria-label="إغلاق">×</button></div>' +
        (keys.length ? rows : '<div class="muted small">لسه مفيش ملاحظات. دوس مطوّل على أي آية في المصحف واكتب ملاحظتك.</div>') +
      "</div>";
  }

  function gotoAyah(s, a) {
    closeSheet();
    var q = window.DKQuran;
    if (!q || !q.state) { toast("المصحف لسه بيتحمّل — جرّب بعد لحظة"); return; }
    try {
      q.state.surah = s;
      q.state.ayah = a;
      q.state.mode = "read";
      if (q.H && q.H.save) q.H.save();
    } catch (e) {}
    if (typeof window.showScreen === "function") window.showScreen("quran");
    try { q.render(); } catch (e) {}
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest("[data-nt]") : null;
    if (!el) {
      var scrim = ev.target && ev.target.id === "rp-note-sheet" ? ev.target : null;
      if (scrim) closeSheet();
      return;
    }
    var act = el.getAttribute("data-nt");
    var sheet = document.getElementById("rp-note-sheet");
    if (act === "close") { ev.preventDefault(); closeSheet(); return; }
    if (act === "list") { ev.preventDefault(); openList(); return; }
    if (act === "goto") {
      ev.preventDefault();
      gotoAyah(Number(el.getAttribute("data-s")), Number(el.getAttribute("data-a")));
      return;
    }
    if (!sheet) return;
    var s = Number(sheet.getAttribute("data-s"));
    var a = Number(sheet.getAttribute("data-a"));
    if (act === "save") {
      ev.preventDefault();
      var input = document.getElementById("rp-note-input");
      var value = input ? input.value : "";
      var kept = put(s + ":" + a, value);
      closeSheet();
      toast(kept ? "الملاحظة اتحفظت على جهازك" : "الملاحظة اتفضّت");
      return;
    }
    if (act === "delete") {
      ev.preventDefault();
      put(s + ":" + a, "");
      closeSheet();
      toast("الملاحظة اتشالت");
      return;
    }
  }, true);

  document.addEventListener("keydown", function (ev) {
    if (ev.key === "Escape") closeSheet();
  });

  /* ---------- تلميح أول مرة ---------- */
  function maybeHint() {
    watch();
    decorate();
    /* التلميح بيتكلم عن الضغط المطوّل على آية، فبيتحط جوّه المحتوى فوق الآية
       (مش توست فوق الأزرار اللي بيتكلم عنها)، وبيتشال أول ما حد يلمس حاجة. */
    var host = document.getElementById("screen-quran");
    if (!host || host.querySelector(".qz-note-hint")) return;
    if (!host.querySelector(".qz-ayah, .qz-atext")) return;
    try {
      if (localStorage.getItem(HINT_KEY) === "1") return;
      localStorage.setItem(HINT_KEY, "1");
    } catch (e) { return; }
    setTimeout(function () {
      var h = document.getElementById("screen-quran");
      if (!h || h.querySelector(".qz-note-hint")) return;
      var target = h.querySelector(".qz-kayah") || h.querySelector(".qz-ayah");
      if (!target || !target.parentNode) return;
      var box = document.createElement("div");
      box.className = "qz-note-hint";
      box.textContent = "دوس مطوّل على أي آية عشان تكتب ملاحظة عليها";
      target.parentNode.insertBefore(box, target);
      var drop = function () {
        if (box.parentNode) box.parentNode.removeChild(box);
        document.removeEventListener("click", drop, true);
        document.removeEventListener("touchstart", drop, true);
      };
      document.addEventListener("click", drop, true);
      document.addEventListener("touchstart", drop, true);
      setTimeout(drop, 9000);
    }, 1200);
  }

  if (window.RP && typeof window.RP.onScreenChange === "function") {
    try {
      window.RP.onScreenChange(function (name) { if (name === "quran") maybeHint(); });
    } catch (e) {}
  }
  /* فتح سورة جوه المصحف = أول لحظة فيها آيات */
  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest("[data-qz]") : null;
    if (!el) return;
    var act = el.getAttribute("data-qz"), v = el.getAttribute("data-v");
    if ((act === "mode" && (v === "read" || v === "adultpage" || v === "page")) || act === "open" || act === "resume" || act === "play-here") {
      setTimeout(maybeHint, 900);
    }
  }, true);
  document.addEventListener("DOMContentLoaded", watch);

  window.DKNotes = {
    all: all,
    count: count,
    decorate: decorate,
    open: function (s, a) {
      var el = document.querySelector('#screen-quran .qz-ayah[data-s="' + s + '"][data-a="' + a + '"]');
      if (el) openSheet(el);
      else gotoAyah(s, a);
    }
  };
})();
