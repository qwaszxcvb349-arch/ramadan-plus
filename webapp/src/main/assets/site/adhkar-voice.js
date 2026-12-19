/* نطق الأذكار — TTS من جسر التطبيق (RamadanApp.speak).
   القاعدة: مفيش نطق في المتصفح، ومفيش نطق لو المستخدم قفله.
   الصوت اختياري: مفعّل افتراضيًا في الشاشة، ومحفوظ في state.dhikrVoice
   عشان الغلاف (الإشعار) يقرا نفس الاختيار. */
(function () {
  var play = { on: false, token: 0, kind: "", index: -1 };

  function bridge() { return window.RamadanApp || null; }

  function available() {
    var b = bridge();
    return !!(b && typeof b.speak === "function");
  }

  function enabled() {
    try { return state.dhikrVoice !== false; } catch (error) { return false; }
  }

  function setEnabled(value) {
    try {
      state.dhikrVoice = !!value;
      saveState();
      localStorage.setItem("rp-dhikr-voice", value ? "1" : "0");
    } catch (error) {}
  }

  /* النطق بيرجع Promise بيتحل لما الصوت يخلص (أو بعد مهلة معقولة لو الجسر
     ما رجعش رد) عشان السلسلة تعرف تكمل على اللي بعده. */
  function speak(text) {
    var body = String(text || "").trim();
    if (!body) return Promise.resolve(false);
    if (!available()) return Promise.resolve(false);
    return new Promise(function (resolve) {
      var done = false;
      var guard = setTimeout(function () {
        if (done) return;
        done = true;
        resolve(true);   /* الجسر بدأ النطق ومردّش — بنكمل بدل ما نعلّق */
      }, Math.max(6000, Math.min(90000, body.length * 120)));
      function finish(value) {
        if (done) return;
        done = true;
        clearTimeout(guard);
        resolve(value);
      }
      try {
        var result = bridge().speak(body);
        if (result && typeof result.then === "function") {
          result.then(function () { finish(true); }, function () { finish(false); });
        } else {
          finish(true);
        }
      } catch (error) { finish(false); }
    });
  }

  function stop() {
    play.token += 1;
    play.on = false;
    play.index = -1;
    var b = bridge();
    if (b) {
      try { if (typeof b.stopSpeaking === "function") b.stopSpeaking(); } catch (error) {}
      try { if (typeof b.stop === "function") b.stop(); } catch (error) {}
    }
  }

  function isPlaying() { return play.on; }

  /* سلسلة القراءة: الذكر الحالي، وبعد ما يخلص اللي بعده، لحد آخر القائمة */
  function playKind(kind, startIndex) {
    if (!available()) { showToast("النطق جوه التطبيق بس"); return false; }
    if (!enabled()) { showToast("النطق مقفول — شغّله من «حسابي»"); return false; }
    stop();
    var token = play.token;
    play.on = true;
    play.kind = kind;
    play.index = Number(startIndex) || 0;
    var list = (typeof adhkarList === "function") ? adhkarList(kind) : [];
    function step(i) {
      if (!play.on || token !== play.token) return;
      if (i >= list.length) { play.on = false; play.index = -1; refresh(); return; }
      play.index = i;
      var item = list[i];
      refresh();
      speak(item ? item.t : "").then(function (ok) {
        if (!play.on || token !== play.token) return;
        if (!ok) { play.on = false; refresh(); return; }
        /* بنحرّك المؤشر للذكر اللي بعده من غير ما نعلّمه «خلصت» — القرار للمستخدم */
        try {
          var prog = adhkarProgress(kind) || {};
          if (typeof adhkarSave === "function") {
            adhkarSave(kind, { doneIds: prog.doneIds || [], cursorId: String(Math.min(i + 1, list.length - 1)), paused: false });
          }
        } catch (error) {}
        if (typeof renderAdhkarPlayer === "function") renderAdhkarPlayer();
        step(i + 1);
      });
    }
    step(play.index);
    return true;
  }

  function refresh() {
    try { if (typeof renderAdhkarPlayer === "function") renderAdhkarPlayer(); } catch (error) {}
    try { if (typeof renderAccountScreen === "function") renderAccountScreen(); } catch (error) {}
  }

  /* ضغطة العدّاد على ذكر قصير: يتقال مرة لو النطق شغال */
  function speakOnTap(text) {
    if (!enabled() || !available()) return;
    if (play.on) return;              /* سلسلة شغالة — مش بنقطعها بضغطة */
    var body = String(text || "").trim();
    if (!body || body.length > 200) return;
    speak(body);
  }

  window.DhikrVoice = {
    available: available,
    enabled: enabled,
    setEnabled: setEnabled,
    speak: speak,
    stop: stop,
    isPlaying: isPlaying,
    playKind: playKind,
    speakOnTap: speakOnTap,
    current: function () { return { on: play.on, kind: play.kind, index: play.index }; }
  };
})();
