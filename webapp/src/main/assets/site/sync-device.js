/* ============================================================
   مزامنة الأجهزة: جلسة مجهولة أول ما التطبيق يفتح، GET /v1/sync،
   تحويل الحساب لحساب دائم بكود استرجاع، ودخول من جهاز تاني.
   القاعدة: مفيش ادعاء. أي فشل بيظهر للمستخدم بنصه، ومفيش كتابة
   للسيرفر لسه (دفع الأعمال المحلية مش موصول — ده مكتوب في الشاشة).
   ============================================================ */
(function () {
  "use strict";
  var BASE = "https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1";
  var TOK = "rp-server-session", DEV = "rp-server-device", LAST = "rp-sync-last";
  var busy = false;

  function read(k, d) { try { var v = localStorage.getItem(k); return v ? JSON.parse(v) : d; } catch (e) { return d; } }
  function write(k, v) { try { localStorage.setItem(k, JSON.stringify(v)); } catch (e) {} }
  function deviceId() {
    var id = read(DEV, null);
    if (!id) { id = "web-" + Date.now().toString(36) + Math.random().toString(36).slice(2, 8); write(DEV, id); }
    return id;
  }
  function sess() { return read(TOK, null); }
  function tokens() { var s = sess(); return s && s.tokens && s.tokens.access_token ? s.tokens : null; }
  function setSession(t, user) { write(TOK, { tokens: { access_token: t.access_token, refresh_token: t.refresh_token || null }, user: user || null }); }

  async function api(path, opt) {
    opt = opt || {};
    var h = { "content-type": "application/json" };
    var t = tokens();
    if (t && t.access_token) h.authorization = "Bearer " + t.access_token;
    var res, body = null;
    try {
      res = await fetch(BASE + path, { method: opt.method || "GET", headers: h, signal: AbortSignal.timeout(15000), body: opt.body === undefined ? undefined : JSON.stringify(opt.body) });
    } catch (e) { return { ok: false, error: { code: "offline", message: "مفيش اتصال بالنت" } }; }
    try { body = await res.json(); } catch (e) { body = null; }
    if (res.ok) return { ok: true, data: body };
    return { ok: false, error: (body && body.error) || { code: "http_" + res.status, message: "السيرفر رفض الطلب" } };
  }

  async function ensureSession() {
    if (tokens()) return { ok: true };
    if (window.RPServer && window.RPServer.ensureAccount) {
      var rr = await window.RPServer.ensureAccount();
      return rr && rr.ok ? { ok: true } : { ok: false, error: (rr && rr.error) || { code: "offline" } };
    }
    var r = await api("/auth/anonymous", { method: "POST", body: { device_id: deviceId(), device_name: "المتصفح", platform: "web" } });
    if (r.ok) setSession(r.data && r.data.tokens, r.data && r.data.user);
    return r;
  }

  var state = { status: "idle", me: null, last: read(LAST, null), code: null, mode: null, err: null, daily: null, refused: [] };

  /* نصوص المقارنة: نشيل التشكيل والتطويل ونوحّد الألف والياء والتاء المربوطة */
  function norm(t) {
    return String(t || "")
      .replace(/[\u064B-\u0652\u0670\u0640]/g, "")
      .replace(/[\u0623\u0625\u0622]/g, "\u0627")
      .replace(/\u0649/g, "\u064A")
      .replace(/\u0629/g, "\u0647")
      .replace(/[^\u0600-\u06FF0-9a-zA-Z ]/g, " ")
      .replace(/\s+/g, " ")
      .trim();
  }

  /* أعمال اليوم من السيرفر: كل عمل ليه deed_id. المطابقة بالاسم بعد التوحيد،
     وكمان لو اسم محلي جوه اسم السيرفر أو العكس — عشان الصياغة مختلفة. */
  function deedIdFor(title) {
    var items = (state.daily && state.daily.items) || [];
    var t = norm(title);
    if (!t || !items.length) return null;
    var i;
    for (i = 0; i < items.length; i++) if (norm(items[i].title_ar) === t) return items[i].deed_id;
    for (i = 0; i < items.length; i++) {
      var srv = norm(items[i].title_ar);
      if (srv.length >= 8 && (srv.indexOf(t) >= 0 || t.indexOf(srv) >= 0)) return items[i].deed_id;
    }
    return null;
  }


  /* ---------- كتالوج الأعمال من السيرفر ---------- */
  var CAT = "rp-deeds-catalog";

  async function loadCatalog(force) {
    var cached = read(CAT, null);
    if (cached && !force && cached.items && cached.items.length) {
      /* بنجدد بس لو السيرفر قال إن النسخة اتغيّرت — أو لو الكاش قديم قوي */
      state.catalog = cached;
    }
    var r = await api("/deeds/catalog");
    if (!r.ok) return state.catalog || null;
    var data = r.data || {};
    var items = data.items || [];
    if (!items.length) return state.catalog || null;
    if (!cached || cached.version !== data.version || force) {
      state.catalog = { version: data.version || "1", items: items, total: data.total || items.length };
      write(CAT, state.catalog);
    }
    return state.catalog;
  }

  /* الموديل اللي الشاشة بترسم منه: كل الكتالوج، والمُسند النهاردة بس هو اللي بيتفتح.
     لو الكتالوج أو الإسناد مش متاحين → null، والشاشة بتقول للمستخدم إنها محتاجة نت. */
  function deedsModel() {
    var cat = state.catalog, daily = state.daily;
    if (!cat || !cat.items || !cat.items.length || !daily || !daily.items) return null;
    var assigned = {};
    daily.items.forEach(function (i) { assigned[i.deed_id] = i; });
    var localDone = {};
    try { var appState = window.state; if (appState && appState.today && appState.today.deedsDoneById) localDone = appState.today.deedsDoneById; } catch (e) {}
    var rows = cat.items.map(function (it) {
      var a = assigned[it.deed_id];
      return {
        deed_id: it.deed_id,
        title: it.title_ar,
        desc: it.description_ar || "",
        points: it.points,
        assigned: !!a,
        done: !!(a && a.completed_at) || !!localDone[it.deed_id]
      };
    });
    var assignedRows = rows.filter(function (r) { return r.assigned; });
    return {
      rows: rows,
      assigned: assignedRows.length,
      done: assignedRows.filter(function (r) { return r.done; }).length,
      date: daily.date || ""
    };
  }

  async function loadDaily() {
    var r = await api("/daily/today");
    if (r.ok) { state.daily = r.data; return r.data; }
    return null;
  }

  /* بينادى من app.js لما المستخدم يعلّم عمل. لو العمل مش في قايمة السيرفر
     مبنبعتش حاجة خالص — مش بنخترع id. */
  function deedCompletedById(id) {
    try {
      if (!id) return { sent: false, reason: "no_id" };
      var bus = (typeof window.pointEvent === "function") ? window.pointEvent
        : (typeof window.RP_pointEvent === "function" ? window.RP_pointEvent : null);
      if (bus) { bus("daily_deed", { deed_id: id }); return { sent: true, deed_id: id }; }
    } catch (e) {}
    return { sent: false, reason: "no_event_bus" };
  }

  function deedCompleted(title) {
    try {
      var id = deedIdFor(title);
      if (!id) return { sent: false, reason: "not_assigned" };
      if (typeof window.pointEvent === "function") { window.pointEvent("daily_deed", { deed_id: id }); return { sent: true, deed_id: id }; }
    } catch (e) {}
    return { sent: false, reason: "no_event_bus" };
  }

  /* جلسة مرفوضة (401) مش نهاية الطريق: بنعمل جلسة مجهولة جديدة مرة واحدة
     ونحاول تاني — بدل ما الشاشة تفضل معلّقة على «السيرفر رفض» للأبد. */
  async function recoverSession() {
    try {
      var r = await api("/auth/anonymous", { method: "POST", body: { device_id: deviceId(), device_name: "المتصفح", platform: "web" } });
      if (!r.ok) return false;
      setSession(r.data && r.data.tokens, r.data && r.data.user);
      try { if (window.RPServer && window.RPServer.boot) window.RPServer.boot(); } catch (e) {}
      return true;
    } catch (e) { return false; }
  }

  function arError(code) {
    if (code === "offline") return "مفيش اتصال بالنت";
    if (code === "unauthorized" || code === "http_401") return "الجلسة انتهت — عملنا جلسة جديدة";
    if (code === "rate_limited") return "طلبات كتير — استنى شوية";
    if (code === "validation_failed") return "بيانات ناقصة";
    return "مش قادر أزامن دلوقتي";
  }

  async function pullOnce() {
    var r;
    if (window.RPServer && window.RPServer.syncNow) r = await window.RPServer.syncNow();
    else r = await api("/sync");
    return r;
  }

  /* أي فشل شكله مصادقة (401/403 أو كود فيه token/refresh/session) بيتعامل
     كجلسة ميتة: بنعمل جلسة مجهولة جديدة مرة واحدة ونحاول تاني. */
  function isAuthFailure(r) {
    if (!r || r.ok) return false;
    if (r.status === 401 || r.status === 403) return true;
    var c = (r.error && r.error.code) || "";
    return /unauth|token|refresh|session|expired/i.test(c);
  }

  async function pull() {
    var r = await pullOnce();
    if (isAuthFailure(r)) {
      var ok = await recoverSession();
      if (ok) { state.recovered = true; r = await pullOnce(); }
    }
    if (r.ok) {
      state.status = "synced"; state.me = r.data && r.data.me || null;
      /* وقت الرد نفسه: السيرفر بيرجّع synced_at بتوقيته هو؛ لو مش موجود نقع على وقت الرد المحلي */
      var srvAt = r.data && (r.data.synced_at || r.data.server_time) ? Date.parse(r.data.synced_at || r.data.server_time) : NaN;
      state.last = isFinite(srvAt) ? srvAt : Date.now();
      state.err = null; state.needFresh = false; write(LAST, state.last);
    } else {
      var c2 = r.error && r.error.code || "";
      state.status = c2 === "offline" ? "offline" : "error";
      /* مفيش رسالة سيرفر إنجليزي خام وسط العربي */
      state.err = arError(c2);
      /* خطأ ٥٠٠ مش بالضرورة جلسة ميتة — منقفلش الجلسة لوحدنا، بس نعرض للمستخدم
         زرار «ابدأ جلسة جديدة» صريح بدل ما يفضل معلّق. */
      state.needFresh = !!(r.status >= 500 || c2 === "internal");
      if (state.needFresh) state.err = "السيرفر مش مستجيب دلوقتي — جرّب تاني بعد شوية";
    }
    render();
    return r;
  }

  async function boot() {
    var e = await ensureSession();
    if (!e.ok) { state.status = "offline"; state.err = e.error && e.error.message; render(); return; }
    await loadCatalog();
    await loadDaily();
    await pull();
  }

  function t2(n) { return String(n).padStart(2, "0"); }
  function arabicDigits(s) { return String(s).replace(/[0-9]/g, function (d) { return "٠١٢٣٤٥٦٧٨٩"[Number(d)]; }); }
  function lastSyncLabel() {
    if (!state.last) return "—";
    var d = new Date(state.last);
    var h = d.getHours(), m = d.getMinutes();
    var am = h < 12;
    var h12 = h % 12; if (h12 === 0) h12 = 12;
    return arabicDigits(h12) + ":" + arabicDigits(t2(m)) + " " + (am ? "ص" : "م");
  }
  function hhmm(ts) { if (!ts) return "—"; var d = new Date(ts); return t2(d.getHours()) + ":" + t2(d.getMinutes()); }

  function statusLine() {
    if (state.status === "synced") return "متزامن";
    if (state.status === "offline") return "مش متصل بالنت";
    if (state.status === "error") return "السيرفر رفض";
    return "بيحاول…";
  }
  function typeLine() {
    var me = state.me;
    if (!me) return "—";
    if (me.account_type === "email") return 'دائم · <span class="sync-mail" data-latin title="' + (me.email || "") + '">' + (me.email || "") + "</span>";
    return "ضيف (بيت مسح لو مسحت التطبيق)";
  }

  function formHtml(kind) {
    return '<div class="sync-form" data-kind="' + kind + '">' +
      '<input class="sync-in" data-latin type="email" inputmode="email" placeholder="الإيميل" autocomplete="username">' +
      '<input class="sync-in" data-latin type="password" placeholder="كلمة السر (٨ حروف على الأقل)" autocomplete="current-password">' +
      '<div class="sync-form-row"><button class="btn gold" data-action="sync-submit">' + (kind === "upgrade" ? "خلّي الحساب دائم" : "دخول") + "</button>" +
      '<button class="btn" data-action="sync-cancel">إلغاء</button></div>' +
      '<div class="sync-err" hidden></div></div>';
  }

  function html() {
    var me = state.me;
    var isEmail = me && me.account_type === "email";
    /* سطر واحد مقفول: الحالة والنقاط باينة، والتفاصيل بتتفتح بضغطة. */
    var h = '<details class="card acc-sync" id="sync-card">' +
      '<summary class="ios-group-title acc-sum acc-sync-sum"><span>المزامنة بين الأجهزة</span>' +
        '<b class="acc-count"><i id="sync-line-when">آخر مزامنة ' + lastSyncLabel() + "</i>" +
          '<i id="sync-line-bal">الرصيد: ' + (me && me.points != null ? arabicDigits(me.points) + " نقطة" : "—") + "</i></b></summary>" +
      '<div class="ios-group">' +
        '<div class="ios-row ios-row-static"><span class="ios-row-label">حالة المزامنة</span><span class="ios-row-value" id="sync-state">' + statusLine() + "</span></div>" +
        '<div class="ios-row ios-row-static"><span class="ios-row-label">نوع الحساب</span><span class="ios-row-value" id="sync-type">' + typeLine() + "</span></div>" +
        (me ? '<div class="ios-row ios-row-static"><span class="ios-row-label">النقاط على السيرفر</span><span class="ios-row-value" id="sync-points">' + (me.points != null ? me.points : "—") + "</span></div>" : "") +
      "</div>";
    if (state.code) {
      h += '<div class="sync-code-box"><div class="sync-code-label">كود الاسترجاع — اكتبه في مكان آمن، مش هيظهر تاني</div>' +
        '<div class="sync-code" data-latin id="sync-code">' + state.code + "</div>" +
        '<button class="btn" data-action="sync-copy">انسخ الكود</button></div>';
    }
    if (state.mode) h += formHtml(state.mode);
    else h += '<div class="sync-form-row">' +
      (isEmail ? '<button class="btn" data-action="sync-login">دخول من جهاز تاني</button>'
               : '<button class="btn gold" data-action="sync-upgrade">خلّي الحساب دائم</button>' +
                 '<button class="btn" data-action="sync-login">عندي حساب</button>') + "</div>";
    if (state.recovered) h += '<div class="sync-refused" id="sync-recovered">الجلسة القديمة انتهت، فعملنا جلسة ضيف جديدة — تقدر تحوّلها لحساب دائم من هنا.</div>';
    if (state.needFresh) h += '<div class="sync-form-row"><button class="btn" data-action="sync-new-session" id="sync-new-session">ابدأ جلسة جديدة</button></div>';
    if (state.err) h += '<div class="muted small" id="sync-err-line">' + state.err + "</div>";
    if (state.refused && state.refused.length) {
      h += '<div class="sync-refused" id="sync-refused">' + state.refused.map(function (t) { return "• " + t; }).join("<br>") + "</div>";
    }
    h += '<div class="muted small">القرآن والأذكار والأعمال بتتسجل على الجهاز الأول، وبتترفع للسيرفر لما يكون فيه نت. الرصيد اللي فوق هو اللي على السيرفر، وهو المرجع.</div>';
    return h + "</details>";
  }

  function render() {
    var host = document.getElementById("screen-account");
    if (!host) return;
    var old = document.getElementById("sync-card");
    var wrap = old || document.createElement("div");
    wrap.innerHTML = html();
    if (!old) {
      var node = wrap.firstElementChild;
      var anchor = host.querySelector(".acc-settings");
      if (anchor && anchor.parentNode === host) host.insertBefore(node, anchor);
      else host.appendChild(node);
    } else wrap.replaceWith(wrap.firstElementChild);
  }


  /* الرصيد بعد أي دفعة: السيرفر هو المرجع، فبنسحب فورًا بعد نجاح الدفع
     بدل ما الكارت يفضل حاطط رقم قديم. */
  function wrapPush() {
    try {
      if (!window.RPServer || typeof window.RPServer.pushEvents !== "function" || window.RPServer.__rpSyncWrapped) return;
      var orig = window.RPServer.pushEvents;
      window.RPServer.pushEvents = function () {
        var args = arguments;
        return orig.apply(window.RPServer, args).then(function (r) {
          if (r && r.ok) { handleRefused(r.data); setTimeout(pull, 0); }
          return r;
        });
      };
      window.RPServer.__rpSyncWrapped = true;
    } catch (e) {}
  }

  var REASON_AR = {
    not_assigned: "العمل ده مش مسند ليك النهاردة، فمتسجلش",
    deed_id_required: "العمل اتبعت من غير رقمه",
    page_required: "صفحة القرآن ناقصة",
    future_date: "تاريخ في المستقبل"
  };

  /* الرفض الجزئي: الحدث المرفوض بيتشال من الطابور المحلي عشان مايفضلش يحاول
     للأبد، وبيظهر للمستخدم سبب مفهوم. */
  function handleRefused(data) {
    var refused = (data && data.refused) || [];
    if (!refused.length) return;
    var gone = {};
    refused.forEach(function (x) { gone[x.client_id] = REASON_AR[x.reason] || x.reason || "مرفوض"; });
    try {
      var appState = window.state;
      if (appState && Array.isArray(appState.rpEvents)) {
        appState.rpEvents = appState.rpEvents.filter(function (e) { return !gone[e.client_id]; });
        if (typeof window.saveState === "function") window.saveState();
      }
    } catch (e) {}
    var mine = [];
    refused.forEach(function (x) { var t = gone[x.client_id]; if (mine.indexOf(t) < 0) mine.push(t); });
    state.refused = mine;
    render();
  }

  function mount() { try { render(); } catch (e) {} }

  async function submit(kind) {
    var box = document.querySelector(".sync-form");
    if (!box) return;
    var ins = box.querySelectorAll("input");
    var email = (ins[0] && ins[0].value || "").trim();
    var pass = (ins[1] && ins[1].value) || "";
    var errBox = box.querySelector(".sync-err");
    if (!email || !pass) { if (errBox) { errBox.hidden = false; errBox.textContent = "اكتب الإيميل وكلمة السر."; } return; }
    if (busy) return;
    busy = true;
    var r = kind === "upgrade" ? await api("/auth/upgrade", { method: "POST", body: { email: email, password: pass } })
                               : await api("/auth/email/login", { method: "POST", body: { email: email, password: pass, device_id: deviceId() } });
    busy = false;
    if (!r.ok) {
      if (errBox) { errBox.hidden = false; errBox.textContent = (r.error && r.error.message) || "فشل الطلب"; }
      return;
    }
    if (kind === "upgrade") {
      state.code = r.data && r.data.recovery_code || null;
      state.me = r.data && r.data.user || state.me;
      try { if (window.RPServer && window.RPServer.boot) window.RPServer.boot(); } catch (e) {}
    } else {
      setSession(r.data && r.data.tokens, r.data && r.data.user);
      state.code = null;
      try { if (window.RPServer && window.RPServer.boot) window.RPServer.boot(); } catch (e) {}
    }
    state.mode = null;
    render();
    if (kind === "login") await pull();
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest("[data-action]") : null;
    if (!el) return;
    var a = el.getAttribute("data-action");
    if (a === "sync-upgrade") { state.mode = "upgrade"; state.err = null; render(); }
    else if (a === "sync-login") { state.mode = "login"; state.err = null; render(); }
    else if (a === "sync-cancel") { state.mode = null; render(); }
    else if (a === "sync-new-session") { ev.preventDefault(); recoverSession().then(function () { pull(); }); }
    else if (a === "sync-submit") { ev.preventDefault(); submit(state.mode || "login"); }
    else if (a === "sync-copy") {
      try { navigator.clipboard.writeText(state.code || ""); if (window.showToast) showToast("الكود اتنسخ"); } catch (e) {}
    }
  }, true);

  window.DKSync = { boot: boot, pull: pull, mount: mount, state: state, hook: hookAccount, deedCompleted: deedCompleted, deedCompletedById: deedCompletedById, deedIdFor: deedIdFor, loadDaily: loadDaily, loadCatalog: loadCatalog, deedsModel: deedsModel, norm: norm };
  /* نلفّ راسم شاشة «حسابي» نفسه (نفس طريقة app-bridge) بدل الاعتماد على هوك
     لسه مش متسجل وقت تحميل السكربت. بنعيد المحاولة لحد ما app.js يكون جاهز. */
  function hookAccount() {
    try {
      var table = window.SCREEN_RENDERERS;
      if (!table || typeof table.account !== "function" || table.account.__rpSync) return false;
      var original = table.account;
      var wrapped = function () {
        var out = original.apply(this, arguments);
        setTimeout(mount, 0);
        return out;
      };
      wrapped.__rpSync = true;
      if (window.RP && window.RP.register) window.RP.register("account", wrapped);
      else table.account = wrapped;
      return true;
    } catch (e) { return false; }
  }
  function hookSoon(n) {
    if (hookAccount()) return;
    if (n > 0) setTimeout(function () { hookSoon(n - 1); }, 700);
  }
  window.DKSyncHook = hookAccount;
  hookSoon(8);
  wrapPush();
  setTimeout(wrapPush, 1500);
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", function () { hookSoon(8); setTimeout(boot, 1200); });
  else { setTimeout(boot, 1200); }
})();
