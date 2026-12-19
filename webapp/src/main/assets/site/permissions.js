/* كارت الصلاحيات: بيقرا الحالة الحقيقية من الجهاز عبر RamadanApp.permissionState()
   وكل سطر ليه زراره. لما المنبهات الدقيقة تكون مقفولة، بنقولها بالعربي الصريح
   إن الأذان ممكن يتأخر — مش تحذير مدفون في الإعدادات. */
(function () {
  var KINDS = [
    { id: "notifications", name: "الإشعارات", why: "من غيرها مش هيوصلك تنبيه الصلاة" },
    { id: "exactAlarm",    name: "المنبهات الدقيقة", why: "من غيرها النظام بيأجّل التنبيه" },
    { id: "battery",       name: "الاستثناء من توفير البطارية", why: "عشان النظام ما يقفلش التطبيق في الخلفية" },
    { id: "sound",         name: "الصوت", why: "عشان تسمع الأذان" }
  ];
  var LATE = "الأذان ممكن يتأخر لحد ما تسمح بالمنبهات الدقيقة";

  function bridge() { return window.RamadanApp || null; }
  function isApp() { return !!(window.RamadanApp && window.RamadanApp.isApp); }
  function esc(t) { try { if (typeof escapeHtml === "function") return escapeHtml(t); } catch (e) {} return String(t || ""); }
  function title(t) { try { if (typeof sectionTitle === "function") return sectionTitle(t); } catch (e) {} return "<h2>" + esc(t) + "</h2>"; }
  function toast(t) { try { if (typeof showToast === "function") showToast(t); } catch (e) {} }

  function states() {
    var s = null;
    try { var b = bridge(); if (b && typeof b.permissionState === "function") s = b.permissionState(); } catch (e) { s = null; }
    if (s && typeof s === "object") return s;
    /* على الويب: إذن الإشعارات من المتصفح، والباقي مالوش وجود */
    var n = "unknown";
    try { if (typeof Notification !== "undefined") n = Notification.permission; } catch (e) {}
    return { notifications: n === "granted" ? true : (n === "denied" ? false : "unknown"), exactAlarm: null, battery: null, sound: null };
  }

  function open(kind) {
    try {
      var b = bridge();
      if (b && typeof b.openPermission === "function") { b.openPermission(kind); return true; }
    } catch (e) {}
    return false;
  }

  function stateChip(v) {
    if (v === true) return '<span class="pm-chip on">مسموح</span>';
    if (v === false) return '<span class="pm-chip off">مقفول</span>';
    if (v === "unknown") return '<span class="pm-chip">مش معروف</span>';
    return '<span class="pm-chip">مش متاح</span>';
  }

  function render() {
    var host = document.getElementById("screen-permissions");
    if (!host) return;
    var s = states();
    var late = s.exactAlarm === false;

    var rows = KINDS.map(function (k) {
      var v = s[k.id];
      var canOpen = isApp() && v !== true;
      return '<div class="pm-row' + (v === true ? " ok" : (v === false ? " bad" : "")) + '">' +
        '<div class="pm-main"><b>' + esc(k.name) + "</b><i>" + esc(k.why) + "</i></div>" +
        stateChip(v) +
        (canOpen ? '<button class="btn tiny" data-pm="' + esc(k.id) + '">افتح الإعداد</button>' : "") +
        "</div>";
    }).join("");

    host.innerHTML = title("الأذان والصلاحيات") +
      '<div class="rp-back"><button class="btn" data-action="go-screen" data-screen="account">‹ حسابي</button></div>' +
      (late ? '<div class="card pm-late"><b>' + esc(LATE) + "</b></div>" : "") +
      (isApp() ? "" : '<div class="card pm-note">دي إعدادات تطبيق أندرويد. على الويب بنستخدم إذن الإشعارات بس.</div>') +
      '<div class="card">' + rows +
        '<button class="btn wide mt" data-pm="refresh">حدّث الحالة</button>' +
      "</div>" +
      '<div class="muted tiny pm-foot">الحالة دي بتتقرا من الجهاز نفسه كل مرة تفتح الشاشة.</div>';
  }

  document.addEventListener("click", function (event) {
    var el = event.target.closest ? event.target.closest("[data-pm]") : null;
    if (!el) return;
    event.preventDefault();
    var kind = el.getAttribute("data-pm");
    if (kind === "refresh") { render(); return; }
    if (!open(kind)) toast("افتح الإعدادات من التطبيق");
  });

  /* أول فتح: الكارت يظهر مرة واحدة لوحده، وبعد كده مكانه في «حسابي» */
  function maybeShowFirstRun() {
    try {
      if (!isApp()) return;
      if (state.permissionsSeen) return;
      var s = states();
      var missing = KINDS.some(function (k) { return s[k.id] === false; });
      state.permissionsSeen = true;
      if (typeof saveState === "function") saveState();
      if (missing && typeof showScreen === "function") setTimeout(function () { showScreen("permissions"); }, 1200);
    } catch (e) {}
  }

  window.RPPermissions = { render: render, states: states, KINDS: KINDS };

  /* الملف بيتحمّل قبل app.js، فلازم نستنى لحد ما RP/S CREEN_RENDERERS يبقوا موجودين */
  function boot() {
    if (window.RP && typeof window.RP.register === "function") {
      window.RP.register("permissions", render);
      maybeShowFirstRun();
      return true;
    }
    if (window.SCREEN_RENDERERS) { window.SCREEN_RENDERERS.permissions = render; maybeShowFirstRun(); return true; }
    return false;
  }
  if (!boot()) {
    document.addEventListener("DOMContentLoaded", function () { if (!boot()) setTimeout(boot, 300); });
  }
})();
