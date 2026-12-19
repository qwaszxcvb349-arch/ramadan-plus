/* الألقاب والشهادات والإطارات: كلها مكافآت لعبادة **مسجّلة بالفعل**، مش حاجة جديدة تتلاحق.
   المقفول بيظهر هادي (مطفّي + سبب الفتح)، من غير زرار ولا إلحاح. */
(function () {
  var KEY = "rp-rewards";

  function st() { try { return state || {}; } catch (e) { return {}; } }
  function num(v) { return Number(v) || 0; }
  function points() { return num(st().points); }
  function streak() { return num(st().streak); }
  function fajrCount() { var f = st().fajrDays; return Array.isArray(f) ? f.length : 0; }
  function khatmaPages() { return num(st().khatmaPages); }
  function khatmaDone() { return khatmaPages() >= 604; }
  function esc(t) { try { if (typeof escapeHtml === "function") return escapeHtml(t); } catch (e) {} return String(t || ""); }
  function title(txt) { try { if (typeof sectionTitle === "function") return sectionTitle(txt); } catch (e) {} return "<h2>" + esc(txt) + "</h2>"; }
  function ad(n) { try { if (typeof arabicDigits === "function") return arabicDigits(n); } catch (e) {} return String(n); }
  function toast(t) { try { if (typeof showToast === "function") { showToast(t); return; } } catch (e) {} }

  var TITLES = [
    { id: "start",  name: "بداية الطريق", why: "أول ما تفتح التطبيق", need: function () { return true; } },
    { id: "mover",  name: "مواصل",        why: "١٠٠ نقطة",              need: function () { return points() >= 100; } },
    { id: "wird",   name: "صاحب ورد",      why: "٧ أيام متتابعة",        need: function () { return streak() >= 7; } },
    { id: "fajr",   name: "قائم الفجر",    why: "٣٠ فجرًا مسجّلًا",       need: function () { return fajrCount() >= 30; } },
    { id: "khatma", name: "خاتم القرآن",   why: "ختمة كاملة (٦٠٤ صفحة)",  need: function () { return khatmaDone(); } },
    { id: "dhakir", name: "ذاكر",          why: "١٠٠٠ نقطة",             need: function () { return points() >= 1000; } }
  ];

  var FRAMES = [
    { id: "gold",   name: "إطار ذهبي",   why: "١٠٠ نقطة",        need: function () { return points() >= 100; } },
    { id: "fajr",   name: "إطار الفجر",   why: "٣٠ فجرًا مسجّلًا", need: function () { return fajrCount() >= 30; } },
    { id: "khatma", name: "إطار الختمة",  why: "ختمة كاملة",      need: function () { return khatmaDone(); } }
  ];

  var CERTS = [
    { id: "khatma", name: "شهادة إتمام الختمة", why: "ختمة كاملة (٦٠٤ صفحة)", need: function () { return khatmaDone(); } },
    { id: "wird",   name: "شهادة المداومة",     why: "٣٠ يومًا متتابعة",       need: function () { return streak() >= 30; } },
    { id: "fajr",   name: "شهادة سجل الفجر",    why: "٣٠ فجرًا مسجّلًا",        need: function () { return fajrCount() >= 30; } }
  ];

  function read() {
    var v = null;
    try { v = st().rewards || null; } catch (e) {}
    if (!v) { try { v = JSON.parse(localStorage.getItem(KEY) || "null"); } catch (e) { v = null; } }
    v = v || {};
    return { frame: String(v.frame || ""), seen: v.seen || {} };
  }
  function write(next) {
    var v = Object.assign(read(), next || {});
    try { st().rewards = v; if (typeof saveState === "function") saveState(); } catch (e) {}
    try { localStorage.setItem(KEY, JSON.stringify(v)); } catch (e) {}
    return v;
  }

  function earnedCount(list) { return list.filter(function (x) { return x.need(); }).length; }
  function currentTitle() {
    var out = TITLES[0];
    TITLES.forEach(function (t) { if (t.need()) out = t; });
    return out;
  }

  function row(item, right, locked) {
    return '<div class="rw-row' + (locked ? " locked" : "") + '">' +
      '<span class="rw-ico">' + (locked
        ? '<svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="10" width="14" height="10" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/></svg>'
        : '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 6L9 17l-5-5"/></svg>') + "</span>" +
      '<span class="rw-main"><b>' + esc(item.name) + "</b>" +
        '<i>' + esc(locked ? ("بيتفتح عند " + item.why) : (item.why || "")) + "</i></span>" +
      '<span class="rw-right">' + (right || "") + "</span></div>";
  }

  function certCard(item) {
    var name = "";
    try { name = String((st().userName) || ""); } catch (e) {}
    var today = new Date();
    var dateTxt = ad(today.getDate()) + " / " + ad(today.getMonth() + 1) + " / " + ad(today.getFullYear());
    return '<div class="rw-cert" data-cert="' + esc(item.id) + '">' +
      '<div class="rw-cert-top">RAMADAN+</div>' +
      '<div class="rw-cert-title">' + esc(item.name) + "</div>" +
      (name ? '<div class="rw-cert-name">' + esc(name) + "</div>" : "") +
      '<div class="rw-cert-date">' + esc(dateTxt) + "</div>" +
      '<button class="btn wide mt" data-rw="save-cert" data-v="' + esc(item.id) + '">حفظ كصورة</button>' +
      "</div>";
  }

  function render() {
    var host = document.getElementById("screen-rewards");
    if (!host) return;
    var v = read();
    var cur = currentTitle();

    var titles = TITLES.map(function (t) {
      var got = t.need();
      var right = got ? (t.id === cur.id ? '<span class="rw-chip on">لقبك الحالي</span>' : '<span class="rw-chip">مفتوح</span>') : "";
      return row(t, right, !got);
    }).join("");

    var frames = FRAMES.map(function (f) {
      var got = f.need();
      var right = got
        ? (v.frame === f.id ? '<span class="rw-chip on">مختار</span>' : '<button class="btn tiny" data-rw="frame" data-v="' + esc(f.id) + '">اختاره</button>')
        : "";
      return row(f, right, !got);
    }).join("") + (v.frame
      ? '<button class="btn wide mt" data-rw="frame" data-v="">من غير إطار</button>'
      : "");

    var certs = CERTS.map(function (c) {
      var got = c.need();
      return got ? certCard(c) : row(c, "", true);
    }).join("");

    host.innerHTML = title("الألقاب والشهادات") +
      '<div class="rp-back"><button class="btn" data-action="go-screen" data-screen="account">‹ حسابي</button></div>' +
      '<div class="card rw-hero"><div class="muted small">لقبك الحالي</div><b class="rw-hero-title">' + esc(cur.name) + "</b>" +
        '<div class="muted tiny mt">' + ad(points()) + " نقطة · " + ad(streak()) + " يوم متتابع · " + ad(khatmaPages()) + " صفحة ختمة</div></div>" +
      '<div class="rw-sec"><div class="rw-sec-h">الألقاب <span class="muted tiny">' + ad(earnedCount(TITLES)) + " من " + ad(TITLES.length) + "</span></div>" + titles + "</div>" +
      '<div class="rw-sec"><div class="rw-sec-h">الإطارات <span class="muted tiny">' + ad(earnedCount(FRAMES)) + " من " + ad(FRAMES.length) + "</span></div>" + frames + "</div>" +
      '<div class="rw-sec"><div class="rw-sec-h">الشهادات <span class="muted tiny">' + ad(earnedCount(CERTS)) + " من " + ad(CERTS.length) + "</span></div>" + certs + "</div>";
  }

  /* حفظ الشهادة كصورة (canvas → تنزيل) */
  function saveCert(id) {
    var item = CERTS.filter(function (c) { return c.id === id; })[0];
    if (!item || !item.need()) return;
    var name = "";
    try { name = String(st().userName || ""); } catch (e) {}
    var c = document.createElement("canvas");
    c.width = 1080; c.height = 1350;
    var g = c.getContext("2d");
    var grd = g.createLinearGradient(0, 0, 0, c.height);
    grd.addColorStop(0, "#0e1524"); grd.addColorStop(1, "#080d18");
    g.fillStyle = grd; g.fillRect(0, 0, c.width, c.height);
    g.strokeStyle = "#e8c268"; g.lineWidth = 6; g.strokeRect(40, 40, c.width - 80, c.height - 80);
    g.fillStyle = "#e8c268"; g.textAlign = "center";
    g.font = "bold 54px system-ui, sans-serif"; g.fillText("RAMADAN+", c.width / 2, 200);
    g.fillStyle = "#eae3d2"; g.font = "bold 64px system-ui, sans-serif";
    g.fillText(item.name, c.width / 2, 420);
    if (name) { g.font = "bold 52px system-ui, sans-serif"; g.fillStyle = "#e8c268"; g.fillText(name, c.width / 2, 560); }
    g.fillStyle = "#b9b3a3"; g.font = "36px system-ui, sans-serif";
    var d = new Date();
    g.fillText(ad(d.getDate()) + " / " + ad(d.getMonth() + 1) + " / " + ad(d.getFullYear()), c.width / 2, 700);
    g.font = "34px system-ui, sans-serif"; g.fillStyle = "#8f8a7c";
    g.fillText("شهادة من تطبيق رمضان بلس", c.width / 2, c.height - 140);
    try {
      var a = document.createElement("a");
      a.href = c.toDataURL("image/png");
      a.download = "ramadan-certificate-" + id + ".png";
      document.body.appendChild(a); a.click(); a.remove();
      toast("الشهادة اتحفظت كصورة");
    } catch (e) { toast("مش قادر أحفظ الصورة"); }
  }

  document.addEventListener("click", function (event) {
    var el = event.target.closest ? event.target.closest("[data-rw]") : null;
    if (!el) return;
    var act = el.getAttribute("data-rw");
    if (act === "frame") {
      event.preventDefault();
      write({ frame: String(el.getAttribute("data-v") || "") });
      render();
      toast(el.getAttribute("data-v") ? "الإطار اتظبط" : "شيلنا الإطار");
      return;
    }
    if (act === "save-cert") { event.preventDefault(); saveCert(String(el.getAttribute("data-v") || "")); }
  });

  window.RPRewards = { render: render, read: read, currentTitle: currentTitle, TITLES: TITLES, FRAMES: FRAMES, CERTS: CERTS };

  function boot() {
    if (window.RP && typeof window.RP.register === "function") window.RP.register("rewards", render);
    else if (window.SCREEN_RENDERERS) window.SCREEN_RENDERERS.rewards = render;
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();
})();
