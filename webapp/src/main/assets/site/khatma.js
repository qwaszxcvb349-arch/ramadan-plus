/* ============================================================
   رفيق الختمة + لوحة الإنجازات — على عقود الـbackend:
   PUT/GET /groups/{id}/khatma · POST /groups/{id}/khatma/read
   GET /groups/{id}/members (فيه points/level/level_name_ar/member_count)
   كل حاجة بتتقرا من السيرفر — مفيش تقدّم وهمي على الجهاز.
   ============================================================ */
(function () {
  "use strict";

  var state = { loading: false, plan: null, error: "", pages: 5, groupId: "", loaded: false };
  var board = { loading: false, members: [], count: 0, error: "" };

  function ar(n) {
    if (typeof window.arabicDigits === "function") return window.arabicDigits(n);
    return String(n == null ? "" : n);
  }
  function esc(t) {
    return String(t == null ? "" : t).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;");
  }
  function toast(m) { if (typeof window.showToast === "function") window.showToast(m); }
  function title(t) {
    return (typeof sectionTitle === "function") ? sectionTitle(t) : '<div class="section-title">' + t + "</div>";
  }
  function activeGroup() {
    try {
      var groups = window.groupsState ? window.groupsState() : null;
      if (!groups || !groups.active) return null;
      return window.findGroup ? window.findGroup(groups.active) : null;
    } catch (error) { return null; }
  }
  function live() {
    try { return !window.RP_BACKEND.isDemo(); } catch (error) { return false; }
  }
  function backendReady() {
    if (!window.RP_BACKEND || !live()) return false;
    try {
      var s = window.state && window.state.backend;
      return !!(s && s.baseUrl && s.token && s.mode === "live");
    } catch (error) { return false; }
  }
  function clientId() {
    try { if (window.crypto && crypto.randomUUID) return crypto.randomUUID(); } catch (error) {}
    return "kh-" + Date.now().toString(36) + "-" + Math.random().toString(36).slice(2, 8);
  }

  function needGroupCard(what) {
    return '<div class="card"><b>' + what + ' محتاج عيلة</b>' +
      '<div class="muted small mt">الختمة الجماعية بتتقسم على أعضاء العيلة، فاختار عيلتك الأول.</div>' +
      '<button class="btn gold mt" data-action="go-screen" data-screen="family">افتح العيلة</button></div>';
  }
  function needServerCard(what) {
    return '<div class="card"><b>' + what + ' محتاج السيرفر</b>' +
      '<div class="muted small mt">العيلة والختمة المشتركة بيمشوا على السيرفر. حط العنوان والرمز من «حسابي ← السيرفر».</div>' +
      '<button class="btn gold mt" data-action="go-screen" data-screen="account">افتح حسابي</button></div>';
  }

  /* ---------------- رفيق الختمة ---------------- */
  function planBar(from, to, read) {
    var total = Math.max(1, to - from + 1);
    var pct = Math.max(0, Math.min(100, Math.round((Number(read) || 0) / total * 100)));
    return '<div class="kh-bar"><span style="width:' + pct + '%"></span></div>';
  }

  function planHtml(group) {
    var plan = state.plan;
    if (!plan) return "";
    var mine = plan.my_range || null;
    var dist = Array.isArray(plan.distribution) ? plan.distribution : [];
    var day = plan.day || {};
    var myRow = null;
    dist.forEach(function (row) { if (mine && Number(row.from_page) === Number(mine.from)) myRow = row; });
    var readMine = myRow ? Number(myRow.read_pages || 0) : 0;

    var mineCard = "";
    if (mine) {
      var span = Number(mine.to) - Number(mine.from) + 1;
      mineCard = '<div class="card"><div class="row"><b>شريحتك</b>' +
        '<span class="muted tiny">صفحة ' + ar(mine.from) + " – " + ar(mine.to) + "</span></div>" +
        '<div class="kh-big">' + ar(readMine) + " من " + ar(span) + "</div>" +
        planBar(Number(mine.from), Number(mine.to), readMine) +
        '<div class="muted tiny mt">' + (myRow && myRow.done_at ? "خلصت شريحتك ✓" : "باقي " + ar(Math.max(0, span - readMine)) + " صفحة") + "</div>" +
        "</div>";
    } else {
      mineCard = '<div class="card"><b>مفيش شريحة ليك</b>' +
        '<div class="muted small mt">الشريحة بتتحدد لما الخطة تتوزّع. لو لسه عضو جديد، اطلب من صاحب العيلة يعيد التوزيع.</div></div>';
    }

    var dayCard = '<div class="card"><div class="row"><b>صفحاتي النهاردة</b>' +
      '<span class="muted tiny">' + esc(day.date || "") + "</span></div>" +
      '<div class="row mt"><span class="muted small" style="flex:1">قريت ' + ar(day.read || 0) + " · هدف النهاردة " + ar(day.target || 0) + "</span></div>" +
      '<div class="row mt"><input class="field kh-pages" id="kh-pages" type="number" inputmode="numeric" min="1" max="50" value="' + (Number(state.pages) || 5) + '" aria-label="عدد الصفحات">' +
      '<button class="btn gold" data-kh="read">قريت</button></div>' +
      '<div class="muted tiny mt">بيتحسب على شريحتك، وبيتقفل عند آخر صفحة فيها.</div></div>';

    var rows = dist.map(function (row) {
      var span = Number(row.to_page) - Number(row.from_page) + 1;
      var read = Number(row.read_pages || 0);
      var name = row.display_name || "عضو";
      var isMe = mine && Number(row.from_page) === Number(mine.from);
      return '<div class="kh-row' + (isMe ? " on" : "") + '">' +
        '<div class="kh-head"><span class="kh-name">' + esc(name) + (isMe ? " (أنت)" : "") + "</span>" +
        '<span class="muted tiny">' + ar(read) + " / " + ar(span) + "</span></div>" +
        planBar(Number(row.from_page), Number(row.to_page), read) +
        '<div class="muted tiny">من ' + ar(row.from_page) + " إلى " + ar(row.to_page) +
        (row.done_at ? " · خلّص ✓" : "") + "</div></div>";
    }).join("");

    return mineCard + dayCard +
      '<div class="card"><div class="row"><b>توزيع العيلة</b>' +
      '<span class="muted tiny">' + ar(plan.pages_total || 604) + " صفحة</span></div>" +
      '<div class="kh-list mt">' + rows + "</div>" +
      '<button class="btn mt" data-kh="refresh">حدّث</button></div>';
  }

  /* الختمة بقت شخصية: صفحات المستخدم على جهازه — مفيش مجموعة ولا سيرفر.
     شغالة سواء مسجل دخول أو لأ. */
  var TOTAL = 604;

  function personalPages() {
    try { return Math.max(0, Math.min(TOTAL, Number(state.khatmaPages) || 0)); } catch (error) { return 0; }
  }

  function addPages(n) {
    var now = personalPages();
    var next = Math.max(0, Math.min(TOTAL, now + n));
    try {
      window.state.khatmaPages = next;
      if (next >= TOTAL && !window.state.khatmaDone) {
        window.state.khatmaDone = true;
        window.state.khatmas = (Number(window.state.khatmas) || 0) + 1;
      }
      if (typeof saveState === "function") saveState();
    } catch (error) {}
    return next;
  }

  function khatmaBody() {
    var pages = personalPages();
    var pct = Math.round(pages / TOTAL * 100);
    var juz = Math.floor(pages / (TOTAL / 30));
    var left = TOTAL - pages;
    var rows = "";
    for (var k = 1; k <= 30; k++) {
      var from = Math.floor((k - 1) * TOTAL / 30) + 1;
      var to = Math.floor(k * TOTAL / 30);
      var done = pages >= to;
      var part = pages > from ? Math.min(pages, to) - from + 1 : 0;
      rows += '<div class="kh-row' + (done ? " done" : "") + '">' +
        '<span class="kh-juz">الجزء ' + ar(k) + "</span>" +
        '<span class="muted tiny">' + (done ? "تم" : (part > 0 ? ar(part) + " من " + ar(to - from + 1) + " صفحة" : "لسه")) + "</span></div>";
    }
    return '<div class="card"><div class="row"><b>قرأت ' + ar(pages) + " من " + ar(TOTAL) + " صفحة</b>" +
      '<span class="muted small">' + "⁦" + ar(pct) + "⁩" + "٪</span></div>" +
      '<div class="mt">' + (typeof progressBar === "function" ? progressBar(pct) : "") + "</div>" +
      '<div class="muted small mt">فاضل ' + ar(left) + " صفحة · خلّصت " + ar(juz) + " جزء</div>" +
      '<div class="row mt"><button class="btn gold" data-kh="add" data-n="1">+ صفحة</button>' +
      '<button class="btn" data-kh="add" data-n="5">+ ٥ صفحات</button>' +
      '<button class="btn" data-kh="add" data-n="-1">− صفحة</button></div></div>' +
      '<div class="card"><b>الأجزاء</b><div class="kh-list mt">' + rows + "</div></div>";
  }

  function renderKhatma() {
    var host = document.getElementById("screen-khatma");
    if (!host) return;
    host.innerHTML = title("الختمة") +
      '<div class="kh-back"><button class="btn" data-action="go-screen" data-screen="journey">‹ رجوع</button></div>' +
      khatmaBody();
  }

  function loadPlan(groupId) {
    state.groupId = groupId;
    state.loading = true;
    state.error = "";
    state.loaded = true;
    renderKhatma();
    window.RP_BACKEND.khatmaGet(groupId).then(function (res) {
      state.loading = false;
      state.plan = res.ok ? res.plan : null;
      if (typeof currentScreen === "string" && currentScreen === "khatma") renderKhatma();
    }).catch(function (error) {
      state.loading = false;
      state.error = (error && error.message) || "مشكلة في الاتصال";
      if (typeof currentScreen === "string" && currentScreen === "khatma") renderKhatma();
    });
  }

  function planKhatma() {
    var group = activeGroup();
    if (!group) return;
    state.loading = true;
    state.error = "";
    renderKhatma();
    window.RP_BACKEND.khatmaPlan(group.id).then(function (res) {
      state.loading = false;
      state.plan = res.plan;
      toast("الختمة اتوزّعت على " + ar((res.plan && res.plan.distribution ? res.plan.distribution.length : 0)) + " عضو");
      renderKhatma();
    }).catch(function (error) {
      state.loading = false;
      state.error = (error && error.message) || "مش قادر أوزّع";
      renderKhatma();
      toast(state.error);
    });
  }

  function readPages() {
    var group = activeGroup();
    if (!group) return;
    var input = document.getElementById("kh-pages");
    var pages = Math.max(1, Math.min(50, Number(input ? input.value : state.pages) || 5));
    state.pages = pages;
    window.RP_BACKEND.khatmaRead(group.id, pages, clientId()).then(function (res) {
      state.plan = res.plan;
      toast("اتحسبت " + ar(pages) + " صفحة");
      renderKhatma();
    }).catch(function (error) {
      toast((error && error.message) || "مش قادر أسجّل القراءة");
    });
  }

  /* ---------------- لوحة الإنجازات ---------------- */
  function boardBody() {
    var group = activeGroup();
    if (!group) return needGroupCard("لوحة الإنجازات");
    if (!backendReady()) return needServerCard("لوحة الإنجازات");
    if (board.loading) return '<div class="card"><div class="muted small">بجيب نقاط العيلة…</div></div>';
    if (board.error) {
      return '<div class="card"><b>مش قادر أجيب النقاط</b>' +
        '<div class="muted small mt">' + esc(board.error) + "</div>" +
        '<button class="btn gold mt" data-kh="board">حاول تاني</button></div>';
    }
    if (!board.members.length) return '<div class="card"><div class="muted small">مفيش أعضاء لسه.</div></div>';
    var sorted = board.members.slice().sort(function (a, b) { return Number(b.points || 0) - Number(a.points || 0); });
    var myIndex = -1;
    sorted.forEach(function (m, i) { if (m.id === group.me) myIndex = i; });
    var rows = sorted.map(function (m, i) {
      var isMe = m.id === group.me;
      var name = m.defaultName ? "عضو جديد" : (m.name || "عضو");
      return '<div class="kh-row' + (isMe ? " on" : "") + '">' +
        '<div class="kh-head"><span class="kh-name">' + ar(i + 1) + ". " + esc(name) + (isMe ? " (أنت)" : "") + "</span>" +
        '<span class="kh-points">' + ar(Number(m.points || 0)) + " نقطة</span></div>" +
        '<div class="muted tiny">' + esc(window.levelNameFor ? window.levelNameFor(Number(m.points || 0)) : (m.levelName || "")) + "</div>" +
        "</div>";
    }).join("");
    var mine = myIndex >= 0 ? '<div class="card"><div class="row"><b>ترتيبك</b>' +
      '<span class="muted tiny">' + ar(myIndex + 1) + " من " + ar(sorted.length) + "</span></div>" +
      '<div class="kh-big">' + ar(Number(sorted[myIndex].points || 0)) + " نقطة</div>" +
      '<div class="muted tiny mt">' + esc(window.levelNameFor ? window.levelNameFor(Number(sorted[myIndex].points || 0)) : "") + "</div>" +
      "</div>" : "";
    return mine +
      '<div class="card"><div class="row"><b>ترتيب العيلة</b>' +
      '<span class="muted tiny">' + ar(board.count || sorted.length) + " عضو</span></div>" +
      '<div class="kh-list mt">' + rows + "</div>" +
      '<button class="btn mt" data-kh="board">حدّث</button></div>';
  }

  function renderBoard() {
    var host = document.getElementById("screen-achievements");
    if (!host) return;
    host.innerHTML = title("لوحة الإنجازات") + boardBody();
    var group = activeGroup();
    if (group && backendReady() && !board.members.length && !board.loading && !board.error) loadBoard(group.id);
  }

  function loadBoard(groupId) {
    board.loading = true;
    board.error = "";
    renderBoard();
    window.RP_BACKEND.listMembers(groupId).then(function (res) {
      var group = activeGroup();
      board.loading = false;
      board.members = (group && group.members) ? group.members : (res.items || []);
      board.count = (group && group.memberCount) ? group.memberCount : board.members.length;
      if (typeof currentScreen === "string" && currentScreen === "achievements") renderBoard();
    }).catch(function (error) {
      board.loading = false;
      board.error = (error && error.message) || "مشكلة في الاتصال";
      if (typeof currentScreen === "string" && currentScreen === "achievements") renderBoard();
    });
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest("[data-kh]") : null;
    if (!el) return;
    var act = el.getAttribute("data-kh");
    ev.preventDefault();
    ev.stopPropagation();
    if (act === "add") {
      var n = Number(el.getAttribute("data-n")) || 1;
      addPages(n);
      renderKhatma();
      toast(n > 0 ? "اتضافت " + ar(n) + " صفحة" : "اتشالت صفحة");
      return;
    }
    if (act === "plan") { planKhatma(); return; }
    if (act === "read") { readPages(); return; }
    if (act === "refresh") { var g = activeGroup(); if (g) { state.plan = null; state.loaded = false; state.error = ""; loadPlan(g.id); } return; }
    if (act === "board") { var g2 = activeGroup(); if (g2) loadBoard(g2.id); return; }
  }, true);

  function boot() {
    if (window.RP) {
      window.RP.register("khatma", renderKhatma);
      window.RP.register("achievements", renderBoard);
    } else if (window.SCREEN_RENDERERS) {
      window.SCREEN_RENDERERS.khatma = renderKhatma;
      window.SCREEN_RENDERERS.achievements = renderBoard;
    }
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();

  window.DKKhatma = {
    render: renderKhatma,
    board: renderBoard,
    load: loadPlan,
    loadBoard: loadBoard,
    state: state,
    boardState: board
  };
})();
