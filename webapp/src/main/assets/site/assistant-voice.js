/* ============================================================
   المساعد بالصوت: مايك يحط النص في خانة السؤال، وسماعة تنطق الرد.
   العقد: RamadanApp.listenOnce() و RamadanApp.speak(text).
   الزرارين بيختفوا خالص لو الجسر مش موجود — مش بيبانوا ميتين.
   ============================================================ */
(function () {
  "use strict";

  function app() { return window.RamadanApp || null; }
  function has(name) {
    var a = app();
    return !!(a && typeof a[name] === "function");
  }
  function toast(msg) { if (typeof window.showToast === "function") window.showToast(msg); }

  function input() { return document.getElementById("assist-input"); }
  function setText(text) {
    var el = input();
    if (!el) return;
    el.value = String(text || "");
    try { el.focus(); } catch (e) {}
  }

  var listening = false;

  function micButton() { return document.getElementById("assist-mic"); }
  function setBusy(on, label) {
    var btn = micButton();
    if (btn) {
      btn.disabled = !!on;
      btn.classList.toggle("busy", !!on);
      btn.setAttribute("aria-busy", on ? "true" : "false");
      btn.setAttribute("aria-label", label || (on ? "بسمعك…" : "اسأل بصوتك"));
    }
  }

  function mic() {
    var a = app();
    if (!a || typeof a.listenOnce !== "function") {
      toast("المساعد بالصوت جوه التطبيق بس");
      return;
    }
    if (listening) return;   /* متندهاش مرتين ورا بعض */
    listening = true;
    /* listenOnce متزامنة وبتقف لحد ١٢ ثانية، فبنرسم «بسمعك…» الأول
       وبننفّذ في تايمر بعد الرسم — وإلا الواجهة بتتجمّد من غير أي علامة. */
    setBusy(true);
    toast("اتكلم…");
    setTimeout(function () {
      var text = "";
      try { text = a.listenOnce(); } catch (error) { text = ""; }
      listening = false;
      setBusy(false);
      if (typeof text === "string" && text.trim()) setText(text.trim());
      else toast("مسمعتش حاجة — جرّب تاني");
    }, 60);
  }

  function lastAnswer() {
    var bubbles = document.querySelectorAll("#assist-chat .bubble.bot");
    for (var i = bubbles.length - 1; i >= 0; i--) {
      var text = String(bubbles[i].innerText || "").trim();
      if (text && text.indexOf("بفكر") !== 0) return text;
    }
    return "";
  }

  function speak() {
    var a = app();
    if (!a || typeof a.speak !== "function") {
      toast("النطق جوه التطبيق بس");
      return;
    }
    var text = lastAnswer();
    if (!text) { toast("مفيش رد أسمعه لسه"); return; }
    var btn = document.getElementById("assist-speak");
    var finish = function (ok) {
      if (btn) { btn.disabled = false; btn.classList.remove("busy"); }
      if (ok === false) toast("مقدرتش أتكلم");
    };
    try {
      var result = a.speak(text);
      if (result && typeof result.then === "function") {
        if (btn) { btn.disabled = true; btn.classList.add("busy"); }
        result.then(finish).catch(function () { finish(false); });
      } else finish(result);
    } catch (error) { finish(false); }
  }

  /* الزرارين بيتظهروا بس لما الجسر يدعمهم فعلًا */
  function sync() {
    var micBtn = document.getElementById("assist-mic");
    var speakBtn = document.getElementById("assist-speak");
    var voiceOk = true;
    var a = app();
    if (a && typeof a.voiceAvailable === "function") {
      try { voiceOk = a.voiceAvailable() !== false; } catch (e) { voiceOk = true; }
    }
    if (micBtn) micBtn.hidden = !(has("listenOnce") && voiceOk);
    if (speakBtn) speakBtn.hidden = !(has("speak") && voiceOk);
  }

  document.addEventListener("click", function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest('[data-action="assist-mic"],[data-action="assist-speak"]') : null;
    if (!el) return;
    ev.preventDefault();
    ev.stopPropagation();
    if (el.getAttribute("data-action") === "assist-mic") mic();
    else speak();
  }, true);

  /* كل رسم للشاشة بيعيد بناء الشريط، فبنظبّط الظهور كل مرة */
  function watch() {
    var host = document.getElementById("screen-assistant");
    if (!host || typeof MutationObserver === "undefined") return;
    new MutationObserver(function () { sync(); }).observe(host, { childList: true, subtree: true });
    sync();
  }
  if (window.RP && typeof window.RP.onScreenChange === "function") {
    try { window.RP.onScreenChange(function (name) { if (name === "assistant") watch(); }); } catch (e) {}
  }
  document.addEventListener("DOMContentLoaded", watch);

  window.DKVoice = { mic: mic, speak: speak, sync: sync, lastAnswer: lastAnswer };
})();
