(function () {
  "use strict";

  function bridge() { return window.RamadanApp || null; }

  /* تشخيص حي: أي فشل في الجسر بيتسجل باسمه، مش بيتاكل في صمت.
     قبل كده pushSchedule كان بيرجع null من غير أي أثر، فالصفحة كانت فاكرة
     إنها بعتت والتطبيق عمره ما شاف حاجة. */
  var DIAG = { detected: false, how: null, attempts: 0, ok: 0, lastError: null, lastOkAt: 0, lastBytes: 0, form: null, loggedPayload: false };
  function logLine(msg) { try { console.warn("[RPBridge] " + msg); } catch (e) {} }
  function fail(code, detail) {
    DIAG.lastError = { code: code, detail: String(detail && detail.message ? detail.message : (detail || "")), at: Date.now() };
    try { console.error("[RPBridge] " + code + ": " + DIAG.lastError.detail); } catch (e) {}
  }

  /* التطبيق بيتعرف عليه بطريقتين: علم isApp، أو وجود setSchedule نفسه.
     بعض نسخ الغلاف مابتعرضش isApp، فوجود setSchedule كفاية — ده اللي كان
     بيخلي الصفحة تفتكر إنها في متصفح وهي جوه التطبيق. */
  function isApp() {
    var a = bridge();
    if (!a) return false;
    var flag = false, hasSet = false;
    try { flag = !!a.isApp; } catch (e) { flag = false; }
    try { hasSet = typeof a.setSchedule === "function"; } catch (e) { hasSet = false; }
    if (!flag && !hasSet) return false;
    if (!DIAG.detected) {
      DIAG.detected = true;
      DIAG.how = flag ? "isApp flag" : "setSchedule present";
      logLine("app bridge detected via " + DIAG.how);
    }
    return true;
  }

  var cached = null;
  function status() {
    var a = bridge();
    if (!a || typeof a.status !== "function") return null;
    try { cached = a.status(); } catch (e) { cached = null; }
    return cached;
  }

  function problems(s) {
    if (!s) return [];
    var out = [];
    if (s.notifications === false) out.push("إشعارات رمضان بلس مقفولة من إعدادات الموبايل — مفيش تذكير هيوصلك");
    if (s.exact === false) out.push("التنبيهات بالثانية مش مسموحة (Alarms & reminders) — التذكير ممكن يتأخر دقايق");
    if (s.battery === false) out.push("تحسين البطارية بيقفل التطبيق في الخلفية — اقفله لرمضان بلس");
    if (s.location === false) out.push("إذن الموقع مقفول — المواقيت بتتحسب على المدينة اللي اختارتها");
    if (Number(s.scheduled) === 0) out.push("مفيش تذكيرات متسجلة على الموبايل لسه");
    return out;
  }

  function card() {
    if (!isApp()) return "";
    var s = status();
    var list = problems(s);
    if (!list.length) return "";
    return '<div class="card" style="border-color:rgba(232,194,104,.55)">' +
      "<b>أذونات رمضان بلس</b>" +
      list.map(function (t) { return '<div class="muted small" style="margin-top:7px;line-height:1.6">• ' + t + "</div>"; }).join("") +
      '<div style="margin-top:12px"><button class="btn gold" data-action="open-permissions">افتح أذونات رمضان بلس</button></div>' +
      "</div>";
  }

  function openPermissions() {
    var a = bridge();
    if (a && typeof a.openPermissions === "function") { try { a.openPermissions(); } catch (e) {} }
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest('[data-action="open-permissions"]') : null;
    if (!el) return;
    ev.preventDefault();
    ev.stopPropagation();
    openPermissions();
  }, true);

  function accountRow() {
    if (!isApp()) return;
    var host = document.getElementById("screen-account");
    if (!host || !host.classList.contains("active")) return;
    if (host.querySelector('[data-action="open-permissions"]')) return;
    var s = status();
    var label = problems(s).length ? "في أذونات محتاجة تتفتح" : "كل الأذونات مفتوحة";
    var diag = "";
    if (s) {
      var bits = [];
      if (s.scheduled !== undefined && s.scheduled !== null) bits.push("التنبيهات المسجّلة: " + s.scheduled);
      if (s.pageState !== undefined) bits.push("الصفحة بتوصل للتطبيق: " + (s.pageState ? "✓" : "•"));
      if (s.lastWarning) bits.push("آخر تحذير: " + String(s.lastWarning).slice(0, 80));
      if (bits.length) diag = '<div class="muted tiny" style="margin-top:6px;line-height:1.6">' + bits.join(" · ") + "</div>";
    }
    var box = document.createElement("div");
    box.className = "card";
    box.innerHTML = '<div class="row"><div><b>أذونات رمضان بلس</b>' +
      '<div class="muted small" style="margin-top:4px">' + label + "</div>" + diag + "</div>" +
      '<button class="btn gold" data-action="open-permissions">افتح</button></div>' +
      '<div class="row" style="margin-top:10px;border-top:1px solid var(--border);padding-top:10px">' +
      '<div><b>جرّب تذكير حقيقي بعد دقيقة</b>' +
      '<div class="muted small" style="margin-top:4px">هيسجّل تنبيه بعد ٦٠ ثانية ويشغّل الأذان. اقفل الشاشة وسيب التطبيق في الخلفية عشان تعرف إذا كان هيوصل.</div></div>' +
      '<button class="btn" data-action="test-reminder">جرّب</button></div>';
    host.appendChild(box);
  }

  function setStatus(host, text, bad) {
    var line = host.querySelector("[data-rp-backup-status]");
    if (!line) return;
    line.textContent = text || "";
    line.style.color = bad ? "#e8a3a3" : "";
  }

  function backupCard() {
    if (!window.RPServer || !RPServer.isSignedIn()) return;
    var host = document.getElementById("screen-account");
    if (!host || !host.classList.contains("active")) return;
    if (host.querySelector("[data-rp-backup-card]")) return;
    var box = document.createElement("details");
    box.className = "card acc-backup";
    box.setAttribute("data-rp-backup-card", "1");
    box.innerHTML = '<summary class="ios-group-title acc-sum"><span>نسخة احتياطية</span>' +
      '<b class="acc-count">نزّل أو استرجع</b></summary>' +
      '<div class="row"><div>' +
      '<div class="muted small" style="margin-top:4px">بينزّل ملف نسخة احتياطية فيه حسابك. الاسترجاع بيرجّع تقدم القرآن والعلامات والملاحظات والكردونة وأيام الفجر والأعمال المسجّلة.</div>' +
      '<div class="muted tiny" style="margin-top:6px">الاسترجاع <b>مش</b> بيلمس النقط ولا الشارات ولا اسم الحساب ولا أرقام الموبايل ولا الأجهزة.</div>' +
      '<div class="muted tiny" data-rp-backup-status style="margin-top:6px"></div></div>' +
      '<div style="display:flex;gap:8px;flex-wrap:wrap">' +
      '<button class="btn gold" data-action="rp-backup">نزّل</button>' +
      '<button class="btn" data-action="rp-restore">استرجع</button>' +
      '</div></div>' +
      '<input type="file" accept="application/json,.json" data-rp-restore-file style="display:none">';
    host.appendChild(box);

    box.querySelector('[data-action="rp-backup"]').addEventListener("click", function () {
      setStatus(box, "بنجهّز الملف…");
      RPServer.backupNow().then(function (res) {
        if (!res || !res.ok) { setStatus(box, "النسخة ما نزلتش — " + ((res && res.error && res.error.code) === "offline" ? "مفيش نت دلوقتي" : "السيرفر رفض الطلب"), true); return; }
        var text = JSON.stringify(res.data, null, 2);
        var name = "ramadan-plus-backup-" + new Date().toISOString().slice(0, 10) + ".json";
        setStatus(box, RPServer.download(name, text) ? "الملف نزل: " + name : "المتصفح منع التنزيل", false);
      });
    });

    var fileInput = box.querySelector("[data-rp-restore-file]");
    box.querySelector('[data-action="rp-restore"]').addEventListener("click", function () { fileInput.click(); });
    fileInput.addEventListener("change", function () {
      var file = fileInput.files && fileInput.files[0];
      if (!file) return;
      var reader = new FileReader();
      reader.onload = function () {
        var parsed = null;
        try { parsed = JSON.parse(String(reader.result || "")); } catch (e) { parsed = null; }
        if (!parsed) { setStatus(box, "الملف مش نسخة احتياطية صالحة", true); return; }
        setStatus(box, "بنسترجع…");
        RPServer.restoreNow(parsed, "merge").then(function (res) {
          if (!res || !res.ok) { setStatus(box, "الاسترجاع ما تمّش — " + ((res && res.error && res.error.code) === "offline" ? "مفيش نت دلوقتي" : "السيرفر رفض الملف"), true); return; }
          var d = res.data || {};
          var bits = [];
          var restored = d.restored || {};
          Object.keys(restored).forEach(function (k) {
            var v = restored[k];
            if (v && typeof v === "object" && v.restored) bits.push(k + ": " + v.restored);
          });
          var ignored = Array.isArray(d.ignored) && d.ignored.length ? " · مش بيتسترجع: " + d.ignored.join("، ") : "";
          setStatus(box, (bits.length ? "اتسترجع — " + bits.join(" · ") : "الملف اتقرا") + ignored, false);
        });
      };
      reader.readAsText(file);
      fileInput.value = "";
    });
  }

  function hookAccount() {
    var table = window.SCREEN_RENDERERS;
    if (!table || typeof table.account !== "function" || table.account.__rpWrapped) return;
    var original = table.account;
    var wrapped = function () { var out = original.apply(this, arguments); accountRow(); backupCard(); return out; };
    wrapped.__rpWrapped = true;
    if (window.RP) window.RP.register("account", wrapped);
    else table.account = wrapped;
  }

  function hookDhikr() {
    if (!window.Dhikr || !Dhikr.ui) return;
    ["viewSettings", "viewSchedule"].forEach(function (name) {
      var fn = Dhikr.ui[name];
      if (typeof fn !== "function" || fn.__rpWrapped) return;
      var wrapped = function () { return card() + fn.apply(this, arguments); };
      wrapped.__rpWrapped = true;
      Dhikr.ui[name] = wrapped;
    });
  }

  function hookInstall() {
    if (typeof window.showInstallBar !== "function" || window.showInstallBar.__rpWrapped) return;
    var original = window.showInstallBar;
    var wrapped = function () { if (isApp()) { if (typeof window.hideInstallBar === "function") window.hideInstallBar(); return; } return original.apply(this, arguments); };
    wrapped.__rpWrapped = true;
    window.showInstallBar = wrapped;
  }

  function hookNotifications() {
    if (!window.Dhikr || !Dhikr.NotificationManager) return;
    var nm = Dhikr.NotificationManager;
    if (nm.ask.__rpWrapped) return;
    var original = nm.ask;
    nm.ask = function () {
      if (isApp()) {
        var s = status();
        if (s && s.notifications === true) return Promise.resolve("granted");
        openPermissions();
        return Promise.resolve("denied");
      }
      return original.apply(this, arguments);
    };
    nm.ask.__rpWrapped = true;
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest('[data-action="test-reminder"]') : null;
    if (!el) return;
    ev.preventDefault();
    ev.stopPropagation();
    var a = bridge();
    if (a && typeof a.testReminder === "function") {
      try { a.testReminder(); if (window.showToast) showToast("التنبيه اتسجل — اقفل الشاشة واستنى دقيقة"); } catch (e) {}
    } else if (window.showToast) {
      showToast("التجربة دي شغالة جوه التطبيق بس");
    }
  }, true);

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest('[data-action="test-adhan"]') : null;
    if (!el || !isApp()) return;
    var a = bridge();
    if (!a || typeof a.testAdhan !== "function") return;
    ev.preventDefault();
    ev.stopPropagation();
    try { a.testAdhan(); } catch (e) {}
  }, true);


  function hhmm(v, fallback) {
    var t = String(v == null ? "" : v).trim();
    return /^\d{1,2}:\d{2}$/.test(t) ? t : fallback;
  }
  function num(v, fallback) {
    var n = Number(v);
    return isFinite(n) ? n : fallback;
  }
  function days(v, fallback) {
    if (!Array.isArray(v) || !v.length) return fallback;
    var out = v.filter(function (d) { return d >= 0 && d <= 6; });
    return out.length ? out : fallback;
  }


  function windowMorning() {
    try { if (window.Dhikr && Dhikr.AdhkarWindow) return Dhikr.AdhkarWindow.get("morning").from; } catch (e) {}
    return null;
  }
  function windowEvening() {
    try { if (window.Dhikr && Dhikr.AdhkarWindow) return Dhikr.AdhkarWindow.get("evening").from; } catch (e) {}
    return null;
  }

  function payload() {
    var st = (typeof window.state === "object" && window.state) ? window.state : null;
    var cfg = (typeof window.CONFIG === "object" && window.CONFIG) ? window.CONFIG : {};
    var prefs = null;
    try {
      if (window.Dhikr && Dhikr.UserPreferences && Dhikr.UserPreferences.get) prefs = Dhikr.UserPreferences.get();
    } catch (e) { prefs = null; }
    var times = st && st.times ? st.times : null;
    var place = times && times.place ? times.place : null;
    /* لو الإحداثيات مش أرقام صحيحة، مفيش جدول — بنقولها صريح بدل ما نبعت أصفار */
    var lat = place ? Number(place.lat) : NaN;
    var lng = place ? Number(place.lng) : NaN;
    if (!isFinite(lat) || !isFinite(lng)) place = null;
    var perPrayer = (st && st.adhanPrayers) || null;
    var anyPrayer = perPrayer ? ["Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"].some(function (k) { return perPrayer[k] !== false; }) : true;
    var p = prefs || {};
    var periodic = p.periodic || {};
    var items = Array.isArray(p.schedule) ? p.schedule : [];
    return {
      ready: !!place,
      city: (times && times.city) ? String(times.city) : null,
      /* place هو العقد الرسمي؛ والحقول المسطحة تحت تكرار مقصود لنفس القيم
         عشان أي قارئ بيقرا lat/lng من الجذر يلاقيها. مفيش قيم مخترعة. */
      place: place ? { lat: lat, lng: lng, tz: (place.tz || (times && times.tz) || null),
        name: String(place.name || (times && times.city) || "") } : null,
      lat: place ? lat : null,
      lng: place ? lng : null,
      tz: place ? (place.tz || (times && times.tz) || null) : null,
      method: num(st && st.method, 5),
      school: num(st && st.school, 0),
      /* زوايا الحساب الفعلية اللي المواقيت اتحسبت بيها — من نفس جدول الطرق */
      angles: (function () {
        try {
          var m = (typeof window.methodParams === "function") ? window.methodParams(num(st && st.method, 5)) : null;
          if (!m) return null;
          return { fajr: Number(m.fajr), isha: Number(m.isha) };
        } catch (e) { return null; }
      })(),
      adhan: !!(st && st.adhanSound) && anyPrayer,
      adhanPerPrayer: {
        Fajr: !perPrayer || perPrayer.Fajr !== false,
        Dhuhr: !perPrayer || perPrayer.Dhuhr !== false,
        Asr: !perPrayer || perPrayer.Asr !== false,
        Maghrib: !perPrayer || perPrayer.Maghrib !== false,
        Isha: !perPrayer || perPrayer.Isha !== false
      },
      iqamaMinutes: {
        Fajr: num(st && st.iqamaMinutes && st.iqamaMinutes.Fajr, 0),
        Dhuhr: num(st && st.iqamaMinutes && st.iqamaMinutes.Dhuhr, 0),
        Asr: num(st && st.iqamaMinutes && st.iqamaMinutes.Asr, 0),
        Maghrib: num(st && st.iqamaMinutes && st.iqamaMinutes.Maghrib, 0),
        Isha: num(st && st.iqamaMinutes && st.iqamaMinutes.Isha, 0)
      },
      suhoor: !!(st && st.suhoorAlert),
      iftar: !!(st && st.iftarAlert),
      suhoorMinutes: num(cfg.suhoorMinutesBeforeFajr, 30),
      iftarMinutes: num(cfg.iftarMinutesBeforeMaghrib, 5),
      dhikr: {
        on: p.on !== false,
        morningOn: p.morningOn !== false,
        morningAt: hhmm(windowMorning(), hhmm(p.morningAt, "06:00")),
        eveningOn: p.eveningOn !== false,
        eveningAt: hhmm(windowEvening(), hhmm(p.eveningAt, "18:00")),
        periodicOn: p.periodicOn !== false,
        every: num(periodic.every, 30),
        from: hhmm(periodic.from, "08:00"),
        to: hhmm(periodic.to, "22:00"),
        days: days(periodic.days, [0, 1, 2, 3, 4, 5, 6]),
        dnd: !!p.dnd,
        sleepFrom: hhmm(p.sleepFrom, "23:30"),
        sleepTo: hhmm(p.sleepTo, "05:00"),
        reciter: p.quran && p.quran.reciter ? p.quran.reciter : "alafasy",
        periodicSchedules: (function () {
          var out = [];
          try {
            var lib = (window.Dhikr && Dhikr.DhikrLibrary) ? Dhikr.DhikrLibrary : null;
            var nextPhrase = null;
            if (lib) {
              var chosen = (periodic.phrases || []).map(function (id) { return lib.phraseById(id); }).filter(Boolean);
              if (!chosen.length) chosen = lib.phrases();
              var mode = periodic.mode || "order";
              if (mode === "random") nextPhrase = chosen[Math.floor(Math.random() * chosen.length)];
              else {
                var idx = Number(periodic.orderIndex || 0) % (chosen.length || 1);
                nextPhrase = chosen[idx] || null;
              }
            }
            out.push({
              id: "periodic-1",
              phraseId: nextPhrase ? String(nextPhrase.id) : "",
              text: nextPhrase ? String(nextPhrase.t) : "",
              every: num(periodic.every, 30),
              from: hhmm(periodic.from, "08:00"),
              to: hhmm(periodic.to, "22:00"),
              days: days(periodic.days, [0, 1, 2, 3, 4, 5, 6]),
              on: p.periodicOn !== false,
              sound: nextPhrase && nextPhrase.audio ? String(nextPhrase.audio) : ""
            });
          } catch (e) {}
          return out;
        })(),
        schedule: items.map(function (item) {
          var ref = item.ref || null;
          var outRef = null;
          if (item.kind === "quran" && ref) outRef = { surah: num(ref.surah, 1), ayah: num(ref.ayah, 1) };
          return {
            id: String(item.id || ""),
            title: String(item.title || "تذكير"),
            at: hhmm(item.at, "09:00"),
            kind: item.kind === "quran" || item.kind === "dua" ? item.kind : "dhikr",
            on: item.on !== false,
            days: days(item.days, []),
            ref: outRef
          };
        })
      }
    };
  }

  var lastPush = "";
  var retryTimer = null, retryCount = 0;
  function scheduleRetry() {
    if (retryTimer || retryCount >= 5) return;
    retryCount++;
    retryTimer = setTimeout(function () { retryTimer = null; pushSchedule(true); }, 2000 * retryCount);
  }

  function pushSchedule(force) {
    var a = bridge();
    if (!a) return null;
    if (typeof a.setSchedule !== "function") { fail("setSchedule_missing", "RamadanApp.setSchedule is not a function"); return null; }
    var data;
    try { data = payload(); } catch (e) { fail("payload_failed", e); scheduleRetry(); return null; }
    var sig;
    try { sig = JSON.stringify(data); } catch (e) { fail("payload_not_serialisable", e); scheduleRetry(); return null; }
    if (!force && sig === lastPush) return null;
    DIAG.attempts++;
    var ok = false, thrown = null, form = null;
    /* جسر أندرويد (addJavascriptInterface) بيستقبل نصوص مش كائنات. بنبعت JSON نص،
       ولو الغلاف بيرفض النص بنبعت الكائن نفسه. الشكل اللي نجح بيتسجل. */
    try { ok = a.setSchedule(sig) === true; if (ok) form = "json"; } catch (e) { thrown = e; }
    if (!ok) {
      try { ok = a.setSchedule(data) === true; if (ok) form = "object"; } catch (e2) { thrown = thrown || e2; }
    }
    if (!ok) {
      fail("setSchedule_refused", thrown || "setSchedule returned false for both json and object");
      scheduleRetry();
      return { ok: false, scheduled: null };
    }
    DIAG.form = form;
    if (!DIAG.loggedPayload) {
      DIAG.loggedPayload = true;
      try { console.info("[RPBridge] payload sent (" + form + ", " + sig.length + " chars): " + sig.slice(0, 420)); } catch (e) {}
    }
    lastPush = sig;
    retryCount = 0;
    DIAG.ok++;
    DIAG.lastOkAt = Date.now();
    DIAG.lastBytes = sig.length;
    DIAG.lastError = null;
    return { ok: true, scheduled: (function () { var s = status(); return s ? s.scheduled : null; })() };
  }

  var watcher = null, watching = false;
  function startWatcher() {
    if (watcher) return;
    watcher = setInterval(function () { pushSchedule(false); }, 5000);
  }
  function stopWatcher() {
    if (watcher) { clearInterval(watcher); watcher = null; }
  }
  function watchSchedule() {
    if (!isApp() || watching) return;
    watching = true;
    startWatcher();
    document.addEventListener("visibilitychange", function () {
      if (document.visibilityState === "visible") { pushSchedule(true); startWatcher(); }
      else stopWatcher();
    });
  }

  /* الجسر ممكن يتزرع بعد تحميل الصفحة. لو لسه مش موجود، بنستناه لحد ٦٠ ثانية
     بدل ما نفضل واقفين على push واحد ضاع. */
  var waiting = null, waitedMs = 0;
  function waitForBridge() {
    if (waiting || isApp()) return;
    waiting = setInterval(function () {
      waitedMs += 1500;
      if (isApp()) { clearInterval(waiting); waiting = null; boot(); return; }
      if (waitedMs >= 60000) { clearInterval(waiting); waiting = null; }
    }, 1500);
  }

  function boot() {
    hookAccount(); hookDhikr(); hookInstall(); hookNotifications();
    if (!isApp()) waitForBridge();
    if (isApp()) {
      pushSchedule(true);
      watchSchedule();
      accountRow();
      if (window.Dhikr && Dhikr.ui && typeof Dhikr.ui.render === "function") { try { Dhikr.ui.render(); } catch (e) {} }
    }
  }

  window.addEventListener("ramadanapp-ready", function () { boot(); });
  document.addEventListener("ramadanapp-ready", function () { boot(); });
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();

  window.RPPrecache = {
    check: function () {
      if (!window.caches) return Promise.resolve(null);
      /* تقرير الـprecache بقى جوه كاش الشِل نفسه (مفيش كاش منفصل باسم «ناقص») */
      return caches.keys().then(function (keys) {
        var shell = keys.filter(function (k) { return k.indexOf("ramadan-plus-shell-") === 0; })[0];
        if (!shell) return null;
        return caches.open(shell).then(function (c) { return c.match("/__precache-missing"); })
          .then(function (r) { return r ? r.json() : null; });
      }).catch(function () { return null; });
    }
  };

  function diagnostics() {
    var sample = null, sampleError = null;
    try { sample = payload(); } catch (e) { sampleError = String(e && e.message ? e.message : e); }
    return {
      detected: DIAG.detected, how: DIAG.how, attempts: DIAG.attempts, ok: DIAG.ok, form: DIAG.form,
      lastError: DIAG.lastError, lastOkAt: DIAG.lastOkAt, lastBytes: DIAG.lastBytes,
      bridgeKeys: (function () { try { return Object.keys(bridge() || {}); } catch (e) { return []; } })(),
      payloadSample: sample ? { ready: sample.ready, city: sample.city, place: sample.place, adhan: sample.adhan, angles: sample.angles } : null,
      payloadError: sampleError
    };
  }

  window.RPBridge = { isApp: isApp, status: status, problems: problems, openPermissions: openPermissions,
    refresh: boot, pushSchedule: pushSchedule, payload: payload, diagnostics: diagnostics };
})();
