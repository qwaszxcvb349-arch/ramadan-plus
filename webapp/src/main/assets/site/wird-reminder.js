/* ============================================================
   منبه الورد: وقت + عدد صفحات، والتنبيه نفسه في الغلاف.
   العقد المتفق عليه: RamadanApp.setWirdReminder(hhmm, pages)
   وclearWirdReminder() وgetWirdReminder(). في المتصفح مفيش تنبيه،
   وبنقول ده صريح بدل ما الزرار يبان شغال وهو مش شغال.
   ============================================================ */
(function () {
  "use strict";

  var KEY = "rp-wird-reminder";

  function app() { return window.RamadanApp || null; }
  function bridgeFn(name) {
    var a = app();
    if (a && typeof a[name] === "function") return a[name].bind(a);
    return null;
  }
  function insideApp() {
    try {
      if (typeof window.isInsideApp === "function") return window.isInsideApp();
    } catch (e) {}
    return /RamadanPlusApp/i.test(navigator.userAgent || "");
  }
  function toast(msg) { if (typeof window.showToast === "function") window.showToast(msg); }

  function load() {
    try {
      var v = JSON.parse(localStorage.getItem(KEY) || "{}") || {};
      return {
        time: /^\d{1,2}:\d{2}$/.test(String(v.time || "")) ? String(v.time) : "21:00",
        pages: Math.max(1, Math.min(60, Number(v.pages) || 5)),
        on: !!v.on
      };
    } catch (e) { return { time: "21:00", pages: 5, on: false }; }
  }
  function save(v) { try { localStorage.setItem(KEY, JSON.stringify(v)); } catch (e) {} }

  function pad2(n) { return (Number(n) < 10 ? "0" : "") + Number(n); }
  function normalizeTime(value) {
    var m = /^(\d{1,2}):(\d{2})$/.exec(String(value || "").trim());
    if (!m) return null;
    var h = Number(m[1]), mi = Number(m[2]);
    if (h > 23 || mi > 59) return null;
    return pad2(h) + ":" + pad2(mi);
  }
  function arabicDigits(n) {
    if (typeof window.arabicDigits === "function") return window.arabicDigits(n);
    return String(n);
  }

  function hourOptions(time) {
    var h = Number(String(time).split(":")[0]) || 0;
    var out = "";
    for (var i = 0; i < 24; i++) {
      out += '<option value="' + pad2(i) + '"' + (i === h ? " selected" : "") + ">" + arabicDigits(pad2(i)) + "</option>";
    }
    return out;
  }
  /* أرقام عربية في القايمة — input type=number بيعرض لاتيني مهما عملت */
  function pagesOptions(pages) {
    var cur = Number(pages) || 1;
    var out = "";
    for (var i = 1; i <= 60; i++) {
      out += '<option value="' + i + '"' + (i === cur ? " selected" : "") + ">" + arabicDigits(i) + "</option>";
    }
    return out;
  }
  function minuteOptions(time) {
    var m = Number(String(time).split(":")[1]) || 0;
    var out = "";
    for (var i = 0; i < 60; i += 5) {
      out += '<option value="' + pad2(i) + '"' + (i === m ? " selected" : "") + ">" + arabicDigits(pad2(i)) + "</option>";
    }
    return out;
  }
  function readTime() {
    var h = document.getElementById("wird-rem-hour");
    var m = document.getElementById("wird-rem-min");
    var hh = h ? h.value : "";
    var mm = m ? m.value : "";
    return normalizeTime(hh + ":" + mm);
  }

  function statusText(v) {
    var setFn = bridgeFn("getWirdReminder");
    var fromApp = null;
    if (setFn) { try { fromApp = setFn(); } catch (e) { fromApp = null; } }
    var live = !!(fromApp && (fromApp.hhmm || fromApp.time));
    if (v.on && live) {
      var t = fromApp.hhmm || fromApp.time;
      var pages = Number(fromApp.pages || v.pages) || v.pages;
      return { text: "شغال في التطبيق: " + arabicDigits(t) + " · " + arabicDigits(pages) + " صفحات", cls: "ok" };
    }
    if (v.on && !bridgeFn("setWirdReminder") && !insideApp()) {
      return { text: "محفوظ هنا، والتنبيه نفسه بيشتغل جوه التطبيق بس", cls: "warn" };
    }
    if (v.on && insideApp() && !bridgeFn("setWirdReminder")) {
      return { text: "الغلاف ده لسه مش بيدعم منبه الورد — نزّل نسخة أحدث من التطبيق", cls: "warn" };
    }
    if (v.on) return { text: "مفروض يبقى شغال — لو مفيش تنبيه، افتح التطبيق تاني", cls: "warn" };
    return { text: "مقفول", cls: "" };
  }

  function html() {
    var v = load();
    var st = statusText(v);
    var canArm = !!bridgeFn("setWirdReminder");
    var dis = canArm ? "" : ' disabled aria-disabled="true"';
    /* صفوف بنفس شكل التطبيق (ios-row) — مفيش قوايم native ولا label سايب */
    return '<div class="wird-rem">' +
      '<div class="ios-row ios-row-static"><span class="ios-row-label">منبّه الورد</span>' +
        '<span class="ios-row-value muted small">' + (canArm ? "بيتظبط في التطبيق" : (insideApp() ? "محتاج نسخة أحدث" : "جوه التطبيق بس")) + "</span></div>" +
      '<div class="ios-row ios-row-static"><span class="ios-row-label">الوقت (٢٤ ساعة)</span>' +
        '<span class="ios-row-value wird-rem-clock">' +
          '<span class="wird-rem-box"><select id="wird-rem-hour" class="wird-rem-sel" aria-label="الساعة"' + dis + '>' + hourOptions(v.time) + "</select><i class=wird-rem-caret></i></span>" +
          '<b class="wird-rem-colon">:</b>' +
          '<span class="wird-rem-box"><select id="wird-rem-min" class="wird-rem-sel" aria-label="الدقيقة"' + dis + '>' + minuteOptions(v.time) + "</select><i class=wird-rem-caret></i></span>" +
        "</span></div>" +
      '<div class="ios-row ios-row-static"><span class="ios-row-label">عدد الصفحات</span>' +
        '<span class="ios-row-value"><span class="wird-rem-box"><select id="wird-rem-pages" class="wird-rem-sel" aria-label="عدد صفحات الورد"' + dis + '>' + pagesOptions(v.pages) + "</select><i class=wird-rem-caret></i></span></span></div>" +
      '<div class="ios-row ios-row-static"><span class="ios-row-label">التنبيه ' + (v.on ? "مفعّل" : "مقفول") + "</span>" +
        '<button class="ios-switch' + (v.on ? " on" : "") + '" role="switch" aria-checked="' + (v.on ? "true" : "false") + '" data-action="wird-rem-toggle" aria-label="تشغيل منبّه الورد"' + dis + '><i></i></button></div>' +
      '<div class="ios-row ios-row-static"><span class="ios-row-label muted small">الحالة</span>' +
        '<span class="ios-row-value wird-rem-state ' + st.cls + '">' + st.text + "</span></div>" +
      "</div>";
  }

  function mount() {
    var slot = document.getElementById("wird-reminder-slot");
    if (!slot) return;
    slot.innerHTML = html();
  }

  function toggle() {
    var v = load();
    var pagesInput = document.getElementById("wird-rem-pages");
    var time = readTime() || v.time;
    var pages = Math.max(1, Math.min(60, Number(pagesInput ? pagesInput.value : v.pages) || v.pages));

    if (v.on) {
      var clearFn = bridgeFn("clearWirdReminder");
      if (clearFn) { try { clearFn(); } catch (e) {} }
      save({ time: time, pages: pages, on: false });
      toast("منبه الورد اتقفل");
      mount();
      return;
    }

    var setFn = bridgeFn("setWirdReminder");
    if (!setFn) {
      save({ time: time, pages: pages, on: false });
      toast(insideApp()
        ? "الغلاف ده لسه مش بيدعم منبه الورد — نزّل نسخة أحدث من التطبيق"
        : "التنبيه بيشتغل جوه التطبيق بس — هنا في المتصفح مش هيوصلك");
      mount();
      return;
    }
    /* العقد: setWirdReminder("HH:MM", pages) بترجّع true/false.
       false معناها الوقت نفسه غلط — مش بنسيب المستخدم فاكر إنه اتحفظ. */
    var accepted = false;
    try { accepted = (setFn(time, pages) !== false); } catch (e) { accepted = false; }
    if (!accepted) {
      save({ time: time, pages: pages, on: false });
      toast("التطبيق رفض الوقت " + arabicDigits(time) + " — جرّب وقت تاني (٢٤ ساعة، مثال ٢١:٣٠)");
      mount();
      return;
    }
    save({ time: time, pages: pages, on: true });
    toast("منبه الورد اتظبط: " + arabicDigits(time) + " · " + arabicDigits(pages) + " صفحات");
    mount();
  }

  /* لو المنبه كان مفعّل وفتح التطبيق، بنعيد تسليحه — التطبيق بيفقد المواعيد لوحده */
  function rearm() {
    var v = load();
    if (!v.on) return;
    var setFn = bridgeFn("setWirdReminder");
    if (!setFn) return;
    try { setFn(v.time, v.pages); } catch (e) {}
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest('[data-action="wird-rem-toggle"]') : null;
    if (!el) return;
    ev.preventDefault();
    ev.stopPropagation();
    toggle();
  }, true);

  window.DKWird = { mount: mount, load: load, rearm: rearm, toggle: toggle };
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", rearm);
  else rearm();
})();
