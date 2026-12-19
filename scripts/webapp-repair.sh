#!/usr/bin/env bash
# The app looking after itself: take something away, give it a network, and see whether it notices.
#
# Ahmed's rule of 19 Dec: the first online open finishes the phone, and after that the app should need
# no network - unless something was deleted or the site has an update. This run stores everything, then
# deletes the Quran text from the phone's caches through the app's own test hook, then lets the repair
# round run, and reads whether it said what was missing and whether the text came back.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-repair.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-repair.xml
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
    elif grep -qF "مش دلوقتي" "$UI" 2>/dev/null; then tap_words "مش دلوقتي" || true
    elif grep -qF "تخطي" "$UI" 2>/dev/null; then tap_words "تخطي" || true
    else return 0
    fi
    sleep 2
  done
}

say "=== the repair round: something is taken away, the app has to put it back ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true

bundle=""
waited=0
while [ "$waited" -lt 300 ]; do
  sleep 10
  waited=$((waited + 10))
  answer_dialogs
  bundle=$(adb logcat -d 2>/dev/null | grep -E "offline: mushaf bundle [0-9]+/[0-9]+" | tail -1)
  case "$bundle" in *" 4/4"*|*" 3/3"*) break;; esac
done
say "  before anything is taken away: ${bundle:-no bundle line}"
say "  the caches: $(adb logcat -d 2>/dev/null | grep -F 'offline: cache ready' | tail -1)"
adb exec-out screencap -p > screenshot-repair-1-ready.png 2>/dev/null || true

# What to remove: the cache the text lives in. Its name is in the cache line above.
names=$(adb logcat -d 2>/dev/null | grep -F 'offline: cache ready' | tail -1 | sed 's/.* in //')
say "  the caches on the phone: ${names:-unknown}"

adb logcat -c >/dev/null 2>&1 || true
# A cache the text lives in is emptied through the page, which is the only thing that owns it.
# The script goes over as base64: adb hands a plain extra to the device's own shell, which eats the
# brackets and semicolons and delivers an empty string - which looked exactly like a hook that ran.
TAKE_AWAY_JS='(function(){var out=[];var p=[];'\
'if(window.caches&&caches.keys){p.push(caches.keys().then(function(ns){return Promise.all(ns.filter(function(k){return /text|mushaf|quran|offline|pack/i.test(k);}).map(function(k){out.push("cache:"+k);return caches.delete(k);}));}));}'\
'if(window.indexedDB&&indexedDB.databases){p.push(indexedDB.databases().then(function(dbs){return Promise.all((dbs||[]).filter(function(d){return /text|mushaf|quran|offline|pack/i.test(d.name||"");}).map(function(d){out.push("idb:"+d.name);return new Promise(function(r){var q=indexedDB.deleteDatabase(d.name);q.onsuccess=q.onerror=q.onblocked=function(){r();};});}));}));}'\
'return Promise.all(p).then(function(){return out.length?out.join(" "):"nothing matched";},function(e){return "failed:"+e;});'\
'})()'
encoded=$(printf '%s' "$TAKE_AWAY_JS" | base64 -w0)
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$encoded" >/dev/null 2>&1 || true
sleep 8
hook=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1)
say "  the page's answer to taking it away: ${hook:-NO ANSWER - the hook never ran}"
say "  the text now: $(adb logcat -d 2>/dev/null | grep -E 'offline: mushaf bundle' | tail -1)"
say "  the pack now: $(adb logcat -d 2>/dev/null | grep -E 'repair: (missing )?offline pack' | tail -1)"
case "$hook" in
  *"nothing matched"*) say "  !! nothing was taken away, so the round below has nothing to repair";;
  *"hook: runJs result="*) : ;;
  *) say "  !! no answer from the hook - this run does not prove the repair round";;
esac

# ---------------------------------------------------------------- the network appears, the round runs
say ""
say "  the network goes away and comes back, which is what queues a repair round:"
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 5
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 240 ]; do
  sleep 10
  waited=$((waited + 10))
  adb logcat -d 2>/dev/null | grep -qF "repair: done" && break
done
say "  what the round said:"
adb logcat -d 2>/dev/null | grep -E "repair: |network: available" | tail -12 | sed 's/^/    /' >> "$OUT" || true

say ""
say "  whether the text came back: $(adb logcat -d 2>/dev/null | grep -E 'offline: mushaf bundle [0-9]+/[0-9]+' | tail -1)"
adb exec-out screencap -p > screenshot-repair-2-after.png 2>/dev/null || true

fixed=""
if adb logcat -d 2>/dev/null | grep -qF "repair: missing"; then fixed="yes"; fi
done_line=$(adb logcat -d 2>/dev/null | grep -F "repair: done" | tail -1)
back=$(adb logcat -d 2>/dev/null | grep -E 'offline: mushaf bundle [0-9]+/[0-9]+' | tail -1)

say ""
say "=== the verdict ==="
say "  the round noticed something missing: ${fixed:-no}"
say "  the round ended with: ${done_line:-no line}"
say "  the text after the round: ${back:-no line}"
if [ -n "$fixed" ]; then
  say "  the app found what was taken away by itself"
else
  say "  not proven: the round did not report anything missing"
fi
