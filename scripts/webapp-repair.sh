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

adb logcat -c >/dev/null 2>&1 || true# A cache the text lives in is emptied through the page, which is the only thing that owns it.
# The script goes over as base64: adb hands a plain extra to the device's own shell, which eats the
# brackets and semicolons and delivers an empty string - which looked exactly like a hook that ran.
TAKE_AWAY_JS=$(cat <<'JS'
(function () {
  var out = [];
  function st() {
    try {
      if (window.DKOffline && window.DKOffline.status) {
        return Promise.resolve(window.DKOffline.status()).catch(function () { return null; });
      }
    } catch (e) {}
    return Promise.resolve(null);
  }
  function del() {
    var p = [];
    if (window.caches && caches.keys) {
      p.push(caches.keys().then(function (ns) {
        return Promise.all(ns.filter(function (k) {
          return /text|mushaf|quran|offline|pack|sound/i.test(k);
        }).map(function (k) { out.push("cache:" + k); return caches.delete(k); }));
      }));
    }
    if (window.indexedDB && indexedDB.databases) {
      p.push(indexedDB.databases().then(function (dbs) {
        return Promise.all((dbs || []).filter(function (d) {
          return /text|mushaf|quran|offline|pack|sound/i.test(d.name || "");
        }).map(function (d) {
          out.push("idb:" + d.name);
          return new Promise(function (r) {
            var q = indexedDB.deleteDatabase(d.name);
            q.onsuccess = q.onerror = q.onblocked = function () { r(); };
          });
        }));
      }));
    }
    return Promise.all(p);
  }
  function n(x) { return x ? ((x.pages || 0) + "/" + (x.pagesTotal || 604)) : "unknown"; }
  return st().then(function (b) {
    return del().then(function () { return st(); }).then(function (a) {
      return "pages before=" + n(b) + " after=" + n(a) + " deleted=" + (out.join(",") || "nothing matched");
    });
  });
})()
JS
)
encoded=$(printf '%s' "$TAKE_AWAY_JS" | base64 -w0)
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$encoded" >/dev/null 2>&1 || true
waited=0
hook=""
while [ "$waited" -lt 60 ]; do
  sleep 6
  waited=$((waited + 6))
  hook=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1)
  [ -n "$hook" ] && break
done
say "  the page's answer to taking it away: ${hook:-NO ANSWER - the hook never ran}"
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
adb exec-out screencap -p > screenshot-repair-2-after.png 2>/dev/null || true
done_line=$(adb logcat -d 2>/dev/null | grep -F "repair: done" | tail -1)
missing_line=$(adb logcat -d 2>/dev/null | grep -E "repair: (missing|still)" | tail -1)

# ---------------------------------------------------------------- does the pack come back
# The round asks the page to download; the download is the page's own and takes minutes. Asking the
# page for its count every half minute is the only way to see it climb, and a count that stays put
# means the round asked and nothing happened.
COUNT_JS=$(cat <<'JS'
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
count_b64=$(printf '%s' "$COUNT_JS" | base64 -w0)
say ""
say "  the pack after the round, read from the page every 30 seconds:"
first=""; last=""
i=0
while [ "$i" -lt 8 ]; do
  i=$((i + 1))
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$count_b64" >/dev/null 2>&1 || true
  sleep 14
  line=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
  [ -z "$line" ] && line="no answer"
  say "    read $i: $line"
  [ -z "$first" ] && first="$line"
  last="$line"
  sleep 16
done

adb exec-out screencap -p > screenshot-repair-3-after-pack.png 2>/dev/null || true

say ""
say "=== the verdict ==="
say "  the page's answer to the deletion: ${hook:-none}"
say "  the round noticed something missing: ${missing_line:-no line}"
say "  the round ended with: ${done_line:-no line}"
say "  the pack at the first read: ${first:-none}"
say "  the pack at the last read: ${last:-none}"
case "$hook" in
  *"nothing matched"*) say "  NOT PROVEN: nothing was taken away";;
  *"NO ANSWER"*|"") say "  NOT PROVEN: the hook never ran";;
  *)
    if [ -n "$missing_line" ]; then
      say "  the app found what was taken away by itself, and asked for it back"
    else
      say "  NOT PROVEN: the round did not report anything missing"
    fi
    ;;
esac
