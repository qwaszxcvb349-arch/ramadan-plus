/* الملف الشخصي: صورة من الجهاز + اسم مستخدم فريد + نبذة.
   الحالة محلية (state.profile و localStorage) وبتتبعت للسيرفر لو بيدعمها. */
(function () {
  var KEY = "rp-profile";
  var MAX_AVATAR = 256;

  function read() {
    var p = null;
    try { p = state.profile || null; } catch (error) {}
    if (!p) {
      try { p = JSON.parse(localStorage.getItem(KEY) || "null"); } catch (error) { p = null; }
    }
    p = p || {};
    return { username: String(p.username || ""), bio: String(p.bio || ""), avatar: String(p.avatar || "") };
  }

  function write(next) {
    var value = Object.assign(read(), next || {});
    value.username = String(value.username || "").trim().slice(0, 20);
    value.bio = String(value.bio || "").trim().slice(0, 140);
    try { state.profile = value; saveState(); } catch (error) {}
    try { localStorage.setItem(KEY, JSON.stringify(value)); } catch (error) {}
    return value;
  }

  function esc(text) {
    try { if (typeof escapeHtml === "function") return escapeHtml(text); } catch (error) {}
    return String(text || "");
  }

  /* اسم المستخدم: لاتيني وأرقام و_ بس، ٣–٢٠ */
  function usernameError(name) {
    var v = String(name || "").trim();
    if (!v) return "";
    if (v.length < 3) return "٣ حروف على الأقل";
    if (v.length > 20) return "٢٠ حرف كحد أقصى";
    if (!/^[a-zA-Z0-9_]+$/.test(v)) return "حروف إنجليزية وأرقام و_ بس";
    return "";
  }

  function render() {
    var host = document.getElementById("screen-profile");
    if (!host) return;
    var p = read();
    var err = usernameError(p.username);
    host.innerHTML = (typeof sectionTitle === "function" ? sectionTitle("الملف الشخصي") : "<h1>الملف الشخصي</h1>") +
      '<div class="rp-back"><button class="btn" data-action="go-screen" data-screen="account">‹ حسابي</button></div>' +
      '<div class="card pf-head">' +
        '<div class="pf-ava' + (function () { try { var f = window.RPRewards && RPRewards.read().frame; return f ? " frame-" + f : ""; } catch (e) { return ""; } })() + '">' + (p.avatar
          ? '<img src="' + p.avatar + '" alt="صورتك">'
          : '<span>' + esc(String((state && state.userName) || "أ").trim().slice(0, 1)) + "</span>") + "</div>" +
        '<label class="btn wide pf-pick">اختار صورة من الجهاز<input type="file" id="pf-file" accept="image/*" hidden></label>' +
        (p.avatar ? '<button class="btn wide mt" data-pf="avatar-clear">امسح الصورة</button>' : "") +
      "</div>" +
      '<div class="card"><b>اسم المستخدم</b>' +
        '<div class="muted small">حروف إنجليزية وأرقام و_ · ٣ إلى ٢٠ حرف. لازم يكون فريد.</div>' +
        '<input class="field mt" id="pf-username" dir="ltr" maxlength="20" placeholder="ahmed_2005" value="' + esc(p.username) + '">' +
        '<div class="muted tiny mt" id="pf-user-note">' + (err ? esc(err) : (p.username ? "هنتأكد من التكرار من السيرفر." : "")) + "</div>" +
      "</div>" +
      '<div class="card"><b>نبذة</b>' +
        '<div class="muted small">١٤٠ حرف كحد أقصى — بتظهر لك أنت بس لحد ما نضيف الأصدقاء.</div>' +
        '<textarea class="field mt" id="pf-bio" rows="3" maxlength="140" placeholder="حاجة عنك في سطرين">' + esc(p.bio) + "</textarea>" +
      "</div>" +
      '<button class="btn gold wide" data-pf="save">احفظ</button>';
  }

  /* نصغّر الصورة قبل الحفظ: ٢٥٦px مربّعة، JPEG — عشان الحالة تفضل خفيفة */
  function shrink(file) {
    return new Promise(function (resolve) {
      var reader = new FileReader();
      reader.onload = function () {
        var img = new Image();
        img.onload = function () {
          var canvas = document.createElement("canvas");
          var side = Math.min(img.width, img.height);
          canvas.width = MAX_AVATAR;
          canvas.height = MAX_AVATAR;
          var ctx = canvas.getContext("2d");
          ctx.drawImage(img, (img.width - side) / 2, (img.height - side) / 2, side, side, 0, 0, MAX_AVATAR, MAX_AVATAR);
          try { resolve(canvas.toDataURL("image/jpeg", 0.82)); } catch (error) { resolve(""); }
        };
        img.onerror = function () { resolve(""); };
        img.src = String(reader.result || "");
      };
      reader.onerror = function () { resolve(""); };
      reader.readAsDataURL(file);
    });
  }

  /* ===== التفرّد من السيرفر — مفيش تحقق محلي بيقول «فريد» ===== */
  var checkTimer = null;
  var lastCheck = { name: "", state: "idle", message: "" };

  function apiBase() {
    try { return (state.backend && state.backend.baseUrl) || ""; } catch (error) { return ""; }
  }
  function token() {
    try { return (state.backend && state.backend.token) || ""; } catch (error) { return ""; }
  }
  function serverReady() {
    try { return !!(apiBase() && token()); } catch (error) { return false; }
  }

  function note(text, tone) {
    var el = document.getElementById("pf-user-note");
    if (!el) return;
    el.textContent = text || "";
    el.style.color = tone === "bad" ? "#e08a7a" : tone === "good" ? "#8fd19e" : "";
  }

  function checkUsername(name) {
    var v = String(name || "").trim();
    if (!v || usernameError(v)) return;
    if (!serverReady()) { note("هنتأكد من التكرار لما السيرفر يبقى مضبوط."); return; }
    note("بنتأكد من الاسم…");
    fetch(apiBase().replace(/\/$/, "") + "/usernames/" + encodeURIComponent(v) + "/available", {
      headers: { authorization: "Bearer " + token() },
      signal: AbortSignal.timeout(12000)
    }).then(function (r) { return r.json().then(function (body) { return { ok: r.ok, body: body }; }); })
      .then(function (res) {
        var body = res.body || {};
        var available = body.available !== false;
        lastCheck = { name: v, state: available ? "free" : "taken", message: body.message || "" };
        if (!res.ok) { note("مش قادر أتأكد دلوقتي — جرّب تحفظ وهنقولك.", "bad"); return; }
        if (available) note("الاسم متاح ✓", "good");
        else note(body.message || (body.reason === "reserved" ? "الاسم ده محجوز." : "الاسم ده متاخد. جرّب اسم تاني."), "bad");
      })
      .catch(function () { note("مش قادر أتأكد دلوقتي — جرّب تحفظ وهنقولك.", "bad"); });
  }

  function save() {
    var username = (document.getElementById("pf-username") || {}).value || "";
    var bio = (document.getElementById("pf-bio") || {}).value || "";
    var err = usernameError(username);
    if (err) { showToast(err); return; }
    var prev = read();
    var value = write({ username: username, bio: bio });
    if (!serverReady()) {
      showToast("اتحفظ على الجهاز — السيرفر مش مضبوط");
      render();
      return;
    }
    /* الحفظ على السيرفر: الاسم والنبذة في نفس النداء */
    var payload = { username: value.username || undefined, bio: value.bio || undefined };
    fetch(apiBase().replace(/\/$/, "") + "/me", {
      method: "PATCH",
      headers: { "content-type": "application/json", authorization: "Bearer " + token() },
      signal: AbortSignal.timeout(15000),
      body: JSON.stringify(payload)
    }).then(function (r) { return r.json().catch(function () { return null; }).then(function (body) { return { status: r.status, body: body }; }); })
      .then(function (res) {
        var err = res.body && res.body.error ? res.body.error : null;
        if (res.status >= 200 && res.status < 300) { showToast("اتحفظ على السيرفر"); render(); return; }
        /* السيرفر رفض → نرجّع القيمة القديمة، ما نسيبش اسم مرفوض معروض كأنه اسمه */
        write({ username: prev.username, bio: prev.bio }); render();
        if (res.status === 409) { note((err && err.message) || "الاسم ده متاخد. جرّب اسم تاني.", "bad"); showToast((err && err.message) || "الاسم متاخد"); return; }
        if (res.status === 403 && err && err.code === "username_change_limit") {
          note("وصلت حد تغيير الاسم (٣ مرات في الشهر).", "bad"); showToast("حد تغيير الاسم ٣ مرات في الشهر"); return;
        }
        if (res.status === 400) { note((err && err.message) || "الاسم مش مقبول.", "bad"); showToast((err && err.message) || "الاسم مش مقبول"); return; }
        write({ username: prev.username, bio: prev.bio }); render();
        note("السيرفر رفض الحفظ — اتأكد من الاتصال.", "bad");
        showToast("السيرفر رفض الحفظ");
      })
      .catch(function () { note("مش قادر أوصل للسيرفر — اتحفظ على الجهاز بس.", "bad"); showToast("اتحفظ على الجهاز بس"); });
    render();
  }

  document.addEventListener("change", function (event) {
    if (!event.target || event.target.id !== "pf-file") return;
    var file = event.target.files && event.target.files[0];
    if (!file) return;
    shrink(file).then(function (data) {
      if (!data) { showToast("مش قادر أقرا الصورة دي"); return; }
      write({ avatar: data });
      render();
      showToast("اتغيرت صورتك");
    });
  }, true);

  document.addEventListener("input", function (event) {
    if (!event.target || event.target.id !== "pf-username") return;
    var value = event.target.value;
    var err = usernameError(value);
    note(err || (value ? "بنتأكد من التكرار…" : ""));
    if (err) return;
    clearTimeout(checkTimer);
    checkTimer = setTimeout(function () { checkUsername(value); }, 550);
  }, true);

  document.addEventListener("click", function (event) {
    var el = event.target.closest ? event.target.closest("[data-pf]") : null;
    if (!el) return;
    var act = el.getAttribute("data-pf");
    if (act === "save") { event.preventDefault(); save(); return; }
    if (act === "avatar-clear") { event.preventDefault(); write({ avatar: "" }); render(); return; }
  }, true);

  window.RPProfile = { read: read, write: write, render: render, usernameError: usernameError };

  function boot() {
    if (window.RP && typeof window.RP.register === "function") window.RP.register("profile", render);
    else if (window.SCREEN_RENDERERS) window.SCREEN_RENDERERS.profile = render;
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();
})();
