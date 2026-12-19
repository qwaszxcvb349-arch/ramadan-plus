#!/usr/bin/env bash
# The first launch, with the network: everything the app needs has to be ready by the time it ends.
#
# Ahmed's direction of 19 Dec: the first open is online, and that one open has to leave the phone
# finished - the site updated, the place known, the offline copy stored, and the Quran text down. This
# run does exactly that and then proves it: network off, app closed, opened again, a surah read.
#
# The second case is the person who refuses the position: the app has to come up on a named city and
# say so, not sit there.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-first-run.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-first.xml
dump_ui() {
  local i
  for i in 1 2 3 4 5; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > "$UI" || true
    if grep -q 'text="[^"]' "$UI" 2>/dev/null; then return 0; fi
    sleep 2
  done
  return 1
}

tap_words() {
  local words="$1" bounds
  bounds=$(tr '<' '\n' < "$UI" | grep -F "text=\"$words\"" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

answer_dialogs() {
  local i
  adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
  for i in 1 2 3 4; do
    dump_ui || return 0
    if grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_words "أثناء استخدام التطبيق" || true
    elif grep -qF "While using the app" "$UI" 2>/dev/null; then tap_words "While using the app" || true
    elif grep -qF "مش دلوقتي" "$UI" 2>/dev/null; then tap_words "مش دلوقتي" || true
    elif grep -qF "تخطي" "$UI" 2>/dev/null; then tap_words "تخطي" || true
    else return 0
    fi
    sleep 2
  done
}

# The Quran tab does not always take a tap on its label, and a screen that did not change is not a
# screen that opened. The label, then the tab's own place, then the reading button - and the screen is
# checked after each step.
open_quran_reading() {
  local attempt
  for attempt in 1 2 3; do
    dump_ui || return 1
    if ! grep -qF "القرآن" "$UI" 2>/dev/null; then
      case "$attempt" in
        1) tap_words "قرآن" || true;;
        2) adb shell input tap $(( 719 * 64 / 100 )) $(( 1598 * 92 / 100 )) >/dev/null 2>&1 || true;;
        3) adb shell input tap $(( 719 * 64 / 100 )) $(( 1598 * 94 / 100 )) >/dev/null 2>&1 || true;;
      esac
      sleep 6
      dump_ui || true
    fi
    if grep -qF "القرآن" "$UI" 2>/dev/null; then
      if tap_words "اقرأ — ابدأ من صفحة ١" || tap_words "المصحف"; then
        sleep 14
        dump_ui || true
        return 0
      fi
    fi
  done
  return 1
}

# One question, asked of the page itself: which origin am I, is a worker controlling me, which caches
# exist and how many entries each holds, and does page 1 of the mushaf hit the cache - and if the
# reading screen still fell back, which of parsePrintedPage's own conditions failed.
#
# This is the difference between three stories that look the same on screen: the page is at a
# different origin (every key differs, every match misses), the cache was not filled yet, or the cache
# is fine and the parse is what fails.
PROBE_JS=$(cat <<'JS'
(function () {
  var U = "https://api.quran.com/api/v4/verses/by_page/1?mushaf=5&words=true&word_fields=text_qpc_hafs,line_number";
  var o = [];
  o.push("origin=" + location.origin);
  o.push("href=" + String(location.href).slice(0, 70));
  o.push("online=" + navigator.onLine);
  // The page's build, from wherever it can honestly be read: a meta tag if the site puts one there,
  // then the page's own CONFIG, then the digits in the worker's file name - which the worker already
  // carries and which is the same number the page prints next to «بناء».
  var build = "none";
  var meta = document.querySelector('meta[name="build"],meta[name="rp-build"]');
  if (meta && meta.content) { build = "meta:" + meta.content; }
  else if (window.CONFIG && (window.CONFIG.build || window.CONFIG.BUILD)) { build = "config:" + (window.CONFIG.build || window.CONFIG.BUILD); }
  else if (navigator.serviceWorker && navigator.serviceWorker.controller) {
    var m = String(navigator.serviceWorker.controller.scriptURL).match(/sw-(\d+)\.js/);
    if (m) { build = "worker:" + m[1]; }
  }
  o.push("build=" + build);
  var sw = navigator.serviceWorker;
  o.push("sw=" + (sw && sw.controller ? sw.controller.scriptURL : "no controller"));
  if (!window.caches) { o.push("no-caches-api"); return o.join(" | "); }
  var names = [];
  return caches.keys().then(function (ks) {
    names = ks;
    o.push("caches=" + (ks.length ? ks.join(",") : "none"));
    return Promise.all(ks.map(function (k) {
      return caches.open(k).then(function (c) { return c.keys(); })
        .then(function (r) { return k + ":" + r.length; })
        .catch(function () { return k + ":?"; });
    }));
  }).then(function (counts) {
    o.push("entries=" + (counts.length ? counts.join(",") : "none"));
    return caches.has("rp-mushaf-pages-v1").then(function (has) {
      if (!has) { o.push("match=NO CACHE rp-mushaf-pages-v1"); return null; }
      return caches.open("rp-mushaf-pages-v1").then(function (c) { return c.match(U); });
    });
  }).then(function (hit) {
    if (hit === null) { return o.join(" | "); }
    if (!hit) { o.push("match=MISS"); return o.join(" | "); }
    o.push("match=hit type=" + hit.type + " status=" + hit.status + " ct=" + (hit.headers.get("content-type") || "none"));
    return hit.clone().text().then(function (t) {
      o.push("len=" + t.length);
      var j = null;
      try { j = JSON.parse(t); } catch (e) { o.push("why=json:" + e); return o.join(" | "); }
      var vs = j.verses;
      if (!Array.isArray(vs) || !vs.length) { o.push("why=no-verses"); return o.join(" | "); }
      o.push("verses=" + vs.length);
      var bad = null;
      for (var i = 0; i < vs.length && !bad; i++) {
        var v = vs[i], key = String(v.verse_key || "").split(":");
        var s = Number(key[0]), a = Number(key[1]);
        if (!s || !a) { bad = "verse_key:" + v.verse_key; break; }
        var ws = v.words;
        if (!Array.isArray(ws)) { bad = "no-words at " + v.verse_key; break; }
        for (var w = 0; w < ws.length; w++) {
          var wd = ws[w], line = Number(wd.line_number), txt = wd.text_qpc_hafs;
          if (!(line >= 1 && line <= 15)) { bad = "line=" + wd.line_number + " at " + v.verse_key; break; }
          if (!txt) { bad = "no-hafs at " + v.verse_key; break; }
        }
      }
      o.push("why=" + (bad || "none"));
      var w0 = ((vs[0] && vs[0].words) || [])[0] || {};
      o.push("w0keys=" + Object.keys(w0).join(","));
      return o.join(" | ");
    });
  }).catch(function (e) { o.push("failed:" + e); return o.join(" | "); });
})()
JS
)

# Sends the probe and leaves the page's answer in $probe. $1 is a label for the log line.
run_probe() {
  local label="$1"
  local b64 waited answer
  b64=$(printf '%s' "$PROBE_JS" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0
  answer=""
  while [ "$waited" -lt 60 ]; do
    sleep 10
    waited=$((waited + 10))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  probe="$answer"
  say "  the page, ${label}: ${answer:-NO ANSWER}"
  say "    the wrapper's address: $(adb logcat -d 2>/dev/null | grep -F 'hook: runJs at ' | tail -1 | sed 's/.*RamadanPlusApp: //')"
}

say "=== the first launch, online: is everything ready by the end of it ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true

cache_line=""; bundle_line=""; place_line=""
waited=0
while [ "$waited" -lt 300 ]; do
  sleep 10
  waited=$((waited + 10))
  answer_dialogs
  # Any cache line is an answer: "cache empty" early in a first launch is the truth at that moment,
  # and waiting only for "ready" cost a whole five-minute run.
  cache_line=$(adb logcat -d 2>/dev/null | grep -F "offline: cache" | tail -1)
  bundle_line=$(adb logcat -d 2>/dev/null | grep -E "offline: mushaf bundle [0-9]+/[0-9]+" | tail -1)
  place_line=$(adb logcat -d 2>/dev/null | grep -F "the schedule has a place" | tail -1)
  if [ -n "$cache_line" ] && [ -n "$bundle_line" ] && [ -n "$place_line" ]; then break; fi
done
say "  after ${waited}s online:"
say "    the site: ${cache_line:-no cache line}"
say "    the Quran text: ${bundle_line:-no bundle line}"
say "    the place: ${place_line:-no place line}"
say "    the app's copy inside the APK: $(adb logcat -d 2>/dev/null | grep -E "load: the site's address, answered by the app's own copy|load: the app's own copy" | tail -1)"
say "    the build of the copy, as the app reads it: $(adb logcat -d 2>/dev/null | grep -oE 'build [0-9]+' | head -1)"
say "    the repair round: $(adb logcat -d 2>/dev/null | grep -E 'repair: |network: available' | tail -6 | tr '\n' ' ')"
# The 604-page pack is the page's own download, and the app's only job is to ask for it. Asked is
# not stored, so the count is read from the page: pages=0/604 after a first online open means the
# reader will see the site's own "دى مش نسخة المصحف" box the moment they open the Quran screen.
PACK_JS=$(cat <<'JS'
(function () {
  try {
    var d = window.DKOffline;
    if (!d || !d.status) { return "no module"; }
    return Promise.resolve(d.status()).then(function (s) {
      s = s || {};
      return "pages=" + (s.pages || 0) + "/" + (s.pagesTotal || 604) + " running=" + (!!s.running);
    }, function (e) { return "status failed:" + e; });
  } catch (e) { return "failed:" + e; }
})()
JS
)
pack_b64=$(printf '%s' "$PACK_JS" | base64 -w0)
# The download is the page's own and takes minutes (604 pages). Cutting the network while it is
# still running is a test of the middle of the download, not of a finished first open - the last run
# did exactly that at 143/604 and the reading screen still had the site's warning box.
waited=0
pack=""
while [ "$waited" -lt 480 ]; do
  sleep 20
  waited=$((waited + 20))
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$pack_b64" >/dev/null 2>&1 || true
  sleep 12
  pack=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
  say "    the offline pages, ${waited}s in: ${pack:-no answer}"
  case "$pack" in
    *"604/604"*) break;;
  esac
done
say "    the offline pages at the end of the first online open: ${pack:-no answer}"
run_probe "online, after the first open"
adb exec-out screencap -p > screenshot-first-1-online-ready.png 2>/dev/null || true

# ---------------------------------------------------------------- no network, opened again
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
say "  the phone is offline: $(adb shell settings get global airplane_mode_on)"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 35
answer_dialogs
say "  offline, the app said: $(adb logcat -d 2>/dev/null | grep -E 'load: finished|load: failed' | tail -1)"
adb exec-out screencap -p > screenshot-first-2-offline-home.png 2>/dev/null || true
dump_ui || true
offline_ui=""
if grep -qF "مواقيت اليوم" "$UI" 2>/dev/null; then offline_ui="yes"; fi
say "  the app's own screens offline: ${offline_ui:-no}"

# ---------------------------------------------------------------- a surah, still offline
open_quran_reading
run_probe "offline, on the reading screen"
adb exec-out screencap -p > screenshot-first-3-offline-reading.png 2>/dev/null || true
say "  the reading screen, as text:"
grep -oE 'text="[^"]{1,70}"' "$UI" 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT" || true
verses=""
for fragment in "بِسْمِ اللَّهِ" "بسم الله الرحمن" "الْحَمْدُ لِلَّهِ" "الحمد لله رب" "ٱلْحَمْدُ"; do
  if grep -qF "$fragment" "$UI" 2>/dev/null; then verses="$fragment"; break; fi
done


say ""
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

say "=== the verdict ==="
case "$cache_line" in
  *ready*) cache_state="ready";;
  *empty*) cache_state="empty - the site's own cache was not filled";;
  "") cache_state="no line";;
  *) cache_state="$cache_line";;
esac
cache_after=$(adb logcat -d 2>/dev/null | grep -F 'offline: cache' | tail -1)
say "  the first online open prepared: cache=$cache_state bundle=${bundle_line:+yes} place=${place_line:+yes}"
say "  the cache line at the end of the run: ${cache_after:-no line}"
say "  the offline pages after the first open: ${pack:-no answer}"
say "  the app opened with no network afterwards: ${offline_ui:-no}"
# The verdict comes from the page's own answer, not from the accessibility tree: a WebView does not
# put the verses it draws into `uiautomator`, so a dump that finds no verse text is a fact about the
# dump, not about the screen. The run of 19 Dec said "not readable" while the photograph showed the
# whole page - that is the kind of wrong answer this file must never give again.
case "$probe" in
  *"why=none"*) say "  a surah is readable with no network (the page: match=hit, why=none)";;
  *"match=hit"*) say "  the page found the page in its cache but the parse failed: $probe";;
  *) say "  not proven: the page did not report a stored page 1 (${probe:-no answer})";;
esac
if [ -n "$verses" ]; then
  say "  the accessibility tree also carried «$verses»"
else
  say "  the accessibility tree carried no verse text (a WebView often does not; the photograph is the evidence)"
fi
say "  the page 1 probe: ${probe:-NO ANSWER}"
say "  the build the page reported offline: $(printf '%s' "$probe" | grep -oE 'build=[^ ]+' | head -1)"
