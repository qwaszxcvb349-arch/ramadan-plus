#!/usr/bin/env bash
# Does a person's own progress survive an update, and what does the times card actually say.
#
# Two questions that were left open on 19 Dec:
#   - the update test showed the app coming up with times, but nothing compared a stored value before
#     and after. The state lives in the WebView's localStorage (`ramadan_plus_v1`), and with root on an
#     emulator that file can be read directly - so this run reads the person's numbers before the
#     update and the same numbers after it.
#   - the card line came out as `card=none` because the probe guessed the wrong element id. The page's
#     countdown is `<div class="countdown" id="countdown">`, and this run reads that, `.pc-next` and
#     `.pc-when` by their real names.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-data-carry.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

NEW_APK="${1:-}"
OLD_URL="https://ramadan-plus.hmoo-al-king.workers.dev/download/ramadan-plus.apk"

# The state, straight out of the phone's storage. `points` and `day` are the two the person notices:
# points are what they earned, day is how far they are.
read_state() {
  local tag="$1"
  # Recursive over the whole WebView directory: newer WebView versions keep the same database under
  # `app_webview/Default/Local Storage/leveldb/`, and the first version of this read a fixed path with
  # a space in it and came back with nothing at all.
  adb shell "grep -ra -o '\"points\":[0-9]*' /data/data/$PKG/app_webview 2>/dev/null | head -1" 2>/dev/null | tr -d '\r' | sed "s/^/  $tag points: /" >> "$OUT"
  adb shell "grep -ra -o '\"day\":\"[^\"]*\"' /data/data/$PKG/app_webview 2>/dev/null | head -1" 2>/dev/null | tr -d '\r' | sed "s/^/  $tag day: /" >> "$OUT"
  adb shell "grep -ra -o '\"khatma\":[^,}]*' /data/data/$PKG/app_webview 2>/dev/null | head -1" 2>/dev/null | tr -d '\r' | sed "s/^/  $tag khatma: /" >> "$OUT"
  adb shell "grep -ra -c 'ramadan_plus_v1' /data/data/$PKG/app_webview 2>/dev/null | head -3" 2>/dev/null | tr -d '\r' | sed "s/^/  $tag files holding the state: /" >> "$OUT"
}

PROBE_JS=$(cat <<'JS'
(function () {
  var o = [];
  // The app reopens on the last screen the person used, and the times card lives on the home screen.
  // A probe that reads the DOM where it lands finds no card and says so, which is what happened on
  // 19 Dec (`card=none`) while the card was perfectly fine one tab away.
  function goHome() {
    var tabs = document.querySelectorAll("[data-nav],[data-screen],nav a,nav button");
    for (var i = 0; i < tabs.length; i++) {
      var t = tabs[i];
      var key = (t.getAttribute("data-nav") || t.getAttribute("data-screen") || "");
      var txt = String(t.textContent || "").trim();
      if (key === "home" || txt === "الرئيسية") { try { t.click(); } catch (e) {} return "clicked"; }
    }
    return "no home tab found";
  }
  o.push("home=" + goHome());
  var cd = document.getElementById("countdown") || document.querySelector(".countdown");
  o.push("countdown=" + (cd ? String(cd.textContent).trim() : "no #countdown"));
  var next = document.querySelector(".pc-next");
  o.push("next=" + (next ? String(next.textContent).trim() : "none"));
  var when = document.querySelector(".pc-when");
  o.push("when=" + (when ? String(when.textContent).trim() : "none"));
  o.push("cards=" + document.querySelectorAll(".pc").length);
  var raw = null;
  try { raw = localStorage.getItem("ramadan_plus_v1"); } catch (e) {}
  o.push("stored=" + (raw ? raw.length : 0) + "bytes");
  try {
    var st = raw ? JSON.parse(raw) : null;
    o.push("points=" + (st && st.points !== undefined ? st.points : "none"));
    o.push("day=" + (st && st.day ? st.day : "none"));
    var at = st && st.times && st.times.at;
    o.push("at=" + (at ? Object.keys(at).length : 0));
  } catch (e) { o.push("parse=" + e); }
  return o.join(" | ");
})()
JS
)

run_probe() {
  local label="$1" b64 waited answer
  b64=$(printf '%s' "$PROBE_JS" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
  sleep 8
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0
  answer=""
  while [ "$waited" -lt 50 ]; do
    sleep 10
    waited=$((waited + 10))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  say "  $label: ${answer:-NO ANSWER}"
}

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

say "=== the version on people's phones ==="
curl -fsSL -o /tmp/old-data.apk "$OLD_URL" || { say "  could not download the published APK"; exit 1; }
say "  the published APK: $(sha256sum /tmp/old-data.apk | cut -c1-16)…"
adb uninstall "$PKG" >/dev/null 2>&1 || true
adb install -r -t /tmp/old-data.apk >/dev/null 2>&1 || { say "  the published APK did not install"; exit 1; }
say "  installed: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionName | tr -d '\r')"

# A person uses it: the app is opened with a network, the place is found, and its own state is written.
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 150 ]; do
  sleep 10
  waited=$((waited + 10))
  adb logcat -d 2>/dev/null | grep -qF "the schedule has a place" && break
done
say "  the place on the old build: $(adb logcat -d 2>/dev/null | grep -F 'the schedule has a place' | tail -1)"
sleep 5
adb root >/dev/null 2>&1 || true
sleep 3
say "  root for reading the storage: $(adb shell id 2>/dev/null | tr -d '\r')"
say ""
say "  --- the person's numbers on the old build ---"
read_state "before"

say ""
say "=== the update, over it, without uninstalling ==="
[ -n "$NEW_APK" ] || { say "  no new APK was given"; exit 1; }
adb install -r -t "$NEW_APK" >/dev/null 2>&1 || { say "  the update did not install"; exit 1; }
say "  installed: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionName | tr -d '\r')"

say ""
say "  --- the same numbers after the update ---"
read_state "after"

say ""
say "=== the card, read by its real element ==="
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 3
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
say "  offline, the app said: $(adb logcat -d 2>/dev/null | grep -E 'load: finished|load: failed' | tail -1)"
run_probe "the card after the update, no network"
adb exec-out screencap -p > screenshot-data-carry-1-after-update.png 2>/dev/null || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
say "  the numbers before the update and after it are the lines above"
say "  the card's countdown, next prayer and time are in the probe line above"
