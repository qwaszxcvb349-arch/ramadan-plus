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
say "    the app's copy inside the APK: $(adb logcat -d 2>/dev/null | grep -F "load: the app's own copy" | tail -1)"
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
adb exec-out screencap -p > screenshot-first-3-offline-reading.png 2>/dev/null || true
say "  the reading screen, as text:"
grep -oE 'text="[^"]{1,70}"' "$UI" 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT" || true
verses=""
for fragment in "بِسْمِ اللَّهِ" "بسم الله الرحمن" "الْحَمْدُ لِلَّهِ" "الحمد لله رب" "ٱلْحَمْدُ"; do
  if grep -qF "$fragment" "$UI" 2>/dev/null; then verses="$fragment"; break; fi
done
# The reading screen can say «دى مش نسخة المصحف» while the pack reports 604/604, and the two answers
# come from different places: the count is the cache's keys, the box is the page deciding its own
# fetch or parse failed. This asks the page, with no network, which of the two is true.
PROBE_JS=$(cat <<'JS'
(function () {
  var U = "https://api.quran.com/api/v4/verses/by_page/1?mushaf=5&words=true&word_fields=text_qpc_hafs,line_number";
  var out = ["online=" + navigator.onLine];
  if (!window.caches) { return "no caches api"; }
  return caches.keys().then(function (ks) {
    out.push("caches=" + ks.join(","));
    return caches.open("rp-mushaf-pages-v1");
  }).then(function (c) {
    return c.keys().then(function (k) {
      out.push("pages=" + k.filter(function (r) { return /by_page\//.test(r.url); }).length);
      out.push("first=" + (k[0] ? k[0].url : "none"));
      return c.match(U);
    });
  }).then(function (hit) {
    if (!hit) { out.push("match=MISS"); return out.join(" | "); }
    out.push("match=hit status=" + hit.status + " type=" + (hit.headers.get("content-type") || "none"));
    return hit.clone().text().then(function (t) {
      out.push("len=" + t.length);
      try {
        var j = JSON.parse(t);
        var v = j.verses && j.verses[0];
        var w = v && v.words && v.words[0];
        out.push("verses=" + (j.verses ? j.verses.length : 0));
        out.push("w0=" + (w ? ((w.text_qpc_hafs ? "hafs" : "no-hafs") + ",line=" + w.line_number) : "no words"));
      } catch (e) { out.push("json=" + e); }
      return out.join(" | ");
    });
  }).catch(function (e) { return "failed:" + e; });
})()
JS
)
probe_b64=$(printf '%s' "$PROBE_JS" | base64 -w0)
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$probe_b64" >/dev/null 2>&1 || true
waited=0
probe=""
while [ "$waited" -lt 60 ]; do
  sleep 10
  waited=$((waited + 10))
  probe=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$probe" ] && break
done
say "  the page's own answer about page 1, with no network: ${probe:-NO ANSWER}"
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true


say ""
say "=== the verdict ==="
case "$cache_line" in
  *ready*) cache_state="ready";;
  *empty*) cache_state="empty - the site's own cache was not filled";;
  "") cache_state="no line";;
  *) cache_state="$cache_line";;
esac
say "  the first online open prepared: cache=$cache_state bundle=${bundle_line:+yes} place=${place_line:+yes}"
say "  the offline pages after the first open: ${pack:-no answer}"
say "  the app opened with no network afterwards: ${offline_ui:-no}"
if [ -n "$verses" ]; then
  say "  a surah is readable with no network (matched «$verses»)"
else
  say "  a surah was not readable with no network"
fi
say "  the page 1 probe: ${probe:-NO ANSWER}"
