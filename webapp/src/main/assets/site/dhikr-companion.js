/* ============================================================
   رفيق الذكر — مستند الحالة (وفق سبيك v1، القسم ٢ و٩)
   متجر واحد، كاتب واحد، مفتاح واحد. مش بيكتب في ramadan_plus_state.
   ============================================================ */
(function () {
  "use strict";
  var DB_NAME = "ramadan_plus", STORE = "kv", KEY = "dhikrCompanion", MIRROR = "dhikrCompanion.mirror";

  function progress() { return { date: null, doneIds: [], cursorId: null, paused: false }; }

  var DEFAULTS = {
    schemaVersion: 1,
    rev: 0,
    updatedAt: null,
    prefs: {
      enabled: true, audioEnabled: true, mode: "sound", volume: 0.8, defaultVoiceId: null, vibration: true,
      days: [0, 1, 2, 3, 4, 5, 6],
      quiet: { enabled: true, start: "23:00", end: "06:00", behavior: "silent" },
      sleep: { enabled: false, start: "00:00", end: "05:00" },
      dnd: { respect: true },
      smart: { noOverlap: true, respectDuration: true, noPileUp: true, staleAfterMin: 10, avoidRepeatWithinMin: 30, deferIfBusy: true },
      snoozeOptions: [5, 10, 15],
      notifications: { enabled: true, lastPermissionAskAt: null }
    },
    adhkar: {
      morning: { enabled: false, basis: "prayerEdge", offsetMin: 0, fixedClock: "06:00", voiceId: null,
        order: "sequential", repeatEach: 1, progress: progress() },
      evening: { enabled: false, basis: "prayerEdge", offsetMin: 0, fixedClock: "18:00", voiceId: null,
        order: "sequential", repeatEach: 1, progress: progress() }
    },
    periodic: { enabled: false, items: [] },
    daily: { items: [] },
    quran: { items: [] },
    duas: { enabled: true, items: [] },
    library: { customPhrases: [] }
  };

  function clone(v) { return JSON.parse(JSON.stringify(v)); }
  function merge(base, saved) {
    if (!saved || typeof saved !== "object") return clone(base);
    var out = clone(base);
    Object.keys(saved).forEach(function (k) {
      if (saved[k] && typeof saved[k] === "object" && !Array.isArray(saved[k]) && out[k] && typeof out[k] === "object" && !Array.isArray(out[k])) {
        out[k] = merge(out[k], saved[k]);
      } else if (saved[k] !== undefined) {
        out[k] = saved[k];
      }
    });
    return out;
  }

  var state = null;
  var dbPromise = null;

  function openDb() {
    if (dbPromise) return dbPromise;
    dbPromise = new Promise(function (resolve) {
      try {
        var req = indexedDB.open(DB_NAME, 1);
        req.onupgradeneeded = function () {
          var db = req.result;
          if (!db.objectStoreNames.contains(STORE)) db.createObjectStore(STORE);
        };
        req.onsuccess = function () { resolve(req.result); };
        req.onerror = function () { resolve(null); };
      } catch (e) { resolve(null); }
    });
    return dbPromise;
  }

  function idbGet() {
    return openDb().then(function (db) {
      if (!db) return null;
      return new Promise(function (resolve) {
        try {
          var tx = db.transaction(STORE, "readonly");
          var req = tx.objectStore(STORE).get(KEY);
          req.onsuccess = function () { resolve(req.result || null); };
          req.onerror = function () { resolve(null); };
        } catch (e) { resolve(null); }
      });
    });
  }

  function idbPut(value) {
    return openDb().then(function (db) {
      if (!db) return false;
      return new Promise(function (resolve) {
        try {
          var tx = db.transaction(STORE, "readwrite");
          tx.objectStore(STORE).put(value, KEY);
          tx.oncomplete = function () { resolve(true); };
          tx.onerror = function () { resolve(false); };
          tx.onabort = function () { resolve(false); };
        } catch (e) { resolve(false); }
      });
    });
  }

  function readMirror() {
    try { return JSON.parse(localStorage.getItem(MIRROR) || "null"); } catch (e) { return null; }
  }

  function load() {
    if (state) return Promise.resolve(state);
    return idbGet().then(function (stored) {
      var saved = stored || readMirror();
      state = merge(DEFAULTS, saved);
      if (!state.updatedAt) state.updatedAt = new Date().toISOString();
      return state;
    });
  }

  /* الكاتب الوحيد: أي تعديل بيمر من هنا */
  function update(mutator) {
    return load().then(function (st) {
      var next = clone(st);
      mutator(next);
      next.rev = (st.rev || 0) + 1;
      next.updatedAt = new Date().toISOString();
      next.schemaVersion = DEFAULTS.schemaVersion;
      state = next;
      try { localStorage.setItem(MIRROR, JSON.stringify(next)); } catch (e) {}
      return idbPut(next).then(function () { return next; });
    });
  }

  function get() { return state; }

  /* ---------- حساب وقت الجهة من حدود المواقيت ----------
     basis: prayerEdge (فجر/عصر + إزاحة) أو fixed (ساعة ثابتة). بيرجّع Date أو null. */
  function resolveWindow(kind, times) {
    var st = state && state.adhkar ? state.adhkar[kind] : null;
    if (!st) return null;
    if (st.basis === "fixed") {
      var m = /^(\d{1,2}):(\d{2})$/.exec(String(st.fixedClock || ""));
      if (!m) return null;
      var d = new Date(); d.setHours(Number(m[1]), Number(m[2]), 0, 0);
      return d;
    }
    var edgeKey = kind === "morning" ? "Fajr" : "Asr";
    var at = times && times.at ? times.at[edgeKey] : null;
    if (!at) return null;
    var base = at instanceof Date ? at : new Date(at);
    if (isNaN(base.getTime())) return null;
    return new Date(base.getTime() + (Number(st.offsetMin) || 0) * 60000);
  }

  window.DhikrCompanion = {
    DEFAULTS: DEFAULTS, load: load, get: get, update: update,
    resolveWindow: resolveWindow, mirrorKey: MIRROR
  };
})();
