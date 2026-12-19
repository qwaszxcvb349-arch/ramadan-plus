#!/usr/bin/env bash
# What survives a restart, and what the phone itself says when the adhan rings.
#
# Three questions from the web measurement of 19 Dec:
#   1) The times come back from storage after the app is closed and opened again - as a real date,
#      not the string "[object Date]", and the countdown computes a number instead of concatenating.
#   2) The notification is read from Android's own record (`dumpsys notification --noredact`): title,
#      post time and channel - not a toast and not a line the app wrote about itself.
#   3) The phone is locked when it rings, so the path that posted it is the original one.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-restore.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-restore.xml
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

# What the page holds, what it thinks a date is, and what the card says. The storage key and the shape
# are the page's own (`ramadan_plus_v1` -> `.times.at`), read here rather than assumed: a probe that
# asks the wrong key reports "nothing stored" no matter what is stored.
PROBE_JS=$(cat <<'JS'
(function () {
  var o = [];
  var raw = null, st = null;
  try { raw = localStorage.getItem("ramadan_plus_v1"); } catch (e) {}
  try { st = raw ? JSON.parse(raw) : null; } catch (e) { o.push("parse=" + e); }
  o.push("stored=" + (raw ? raw.length : 0) + "bytes");
  var t = st && st.times;
  o.push("times=" + (t ? Object.keys(t).join(",") : "none"));
  if (t && t.at) {
    var keys = Object.keys(t.at);
    o.push("at=" + keys.length);
    var k0 = keys[0], v0 = t.at[k0];
    o.push("first=" + k0 + "=" + JSON.stringify(v0) + " typeof=" + typeof v0);
    var d = new Date(v0);
    o.push("asDate=" + (isNaN(d.getTime()) ? "INVALID" : d.toISOString().slice(11, 16)));
    o.push("sum=" + (typeof (v0 + 1000)) + ":" + String(v0 + 1000).slice(0, 30));
  } else {
    o.push("at=none");
  }
  o.push("placeTz=" + (t && t.place && t.place.tz ? t.place.tz : "none"));
  o.push("state.times=" + (window.state && window.state.times ? "yes" : "no"));
  var body = "";
  try { body = document.body ? document.body.innerText : ""; } catch (e) {}
  o.push("nan=" + (/NaN/.test(body) ? "YES" : "no"));
  o.push("objdate=" + (/\[object Date\]/.test(body) ? "YES" : "no"));
  var card = document.getElementById("times-summary-card") || document.getElementById("times-settings-card");
  if (card) {
    o.push("card=" + String(card.innerText).replace(/\s+/g, " ").trim().slice(0, 90));
  } else {
    o.push("card=none");
  }
  return o.join(" | ");
})()
JS
)

run_probe() {
  local label="$1" b64 waited answer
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
  say "  $label: ${answer:-NO ANSWER}"
}

# ---------------------------------------------------------------- a first open, online
say "=== what the app keeps, and what the phone says when it rings ==="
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
waited=0
place_line=""
while [ "$waited" -lt 180 ]; do
  sleep 10
  waited=$((waited + 10))
  answer_dialogs
  place_line=$(adb logcat -d 2>/dev/null | grep -F "the schedule has a place" | tail -1)
  [ -n "$place_line" ] && break
done
say "  the place, online: ${place_line:-no line}"
say "  the times the app computed: $(adb logcat -d 2>/dev/null | grep -E 'adhan: (today|schedule|times)' | tail -3 | tr '\n' ' ')"
run_probe "before the restart, online"
adb exec-out screencap -p > screenshot-restore-1-online.png 2>/dev/null || true

# ---------------------------------------------------------------- closed, opened again, no network
# The restart is the point: a value that survives in memory and a value that survives storage are
# different things, and only the second one is on the phone when a person opens it in the morning.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
say "  the phone is offline: $(adb shell settings get global airplane_mode_on)"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
answer_dialogs
say "  offline, the app said: $(adb logcat -d 2>/dev/null | grep -E 'load: finished|load: failed' | tail -1)"
run_probe "after the restart, no network"
dump_ui || true
say "  the card, as the screen shows it:"
grep -oE 'text="[^"]{1,60}"' "$UI" 2>/dev/null | head -14 | sed 's/^/    /' >> "$OUT" || true
adb exec-out screencap -p > screenshot-restore-2-offline.png 2>/dev/null || true

# ---------------------------------------------------------------- the phone's own record of a ring
say ""
say "--- the adhan, armed with the app closed and the screen locked ---"
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 20 --es prayer Maghrib >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
waited=0
rang=""
while [ "$waited" -lt 90 ]; do
  sleep 2
  waited=$((waited + 2))
  rang=$(adb logcat -d 2>/dev/null | grep -E "adhan for .* posted|adhan .* posted" | tail -1)
  [ -n "$rang" ] && break
done
say "  the app's own line: ${rang:-no line}"
adb shell dumpsys notification --noredact > /tmp/notif-restore.txt 2>/dev/null || true
adb shell dumpsys window > /tmp/window-restore.txt 2>/dev/null || true
adb shell dumpsys power > /tmp/power-restore.txt 2>/dev/null || true

python3 - >> "$OUT" <<'PY'
import re
lines = open('/tmp/notif-restore.txt', errors='replace').read().splitlines()
found = []
for i, line in enumerate(lines):
    if "pkg=com.ramadanplus.web" not in line:
        continue
    window = "\n".join(lines[i:i + 30])
    # The dump prints the extras either inline (`android.title=String (text)`) or as a small block, so
    # both shapes are read; a `?` here means the parse missed, not that the phone has no title.
    title = re.search(r'android\.title=(?:String \()?([^)\n]*)\)?', window)
    text = re.search(r'android\.text=(?:String \()?([^)\n]*)\)?', window)
    when = re.search(r"\bwhen=(\d+)", window)
    chan = re.search(r"channel=([A-Za-z0-9_]+)", line)
    imp = re.search(r"mImportance=(\d+)", window)
    found.append("  the phone's record: channel={c} | importance={i} | title={t} | text={x} | when={w}".format(
        c=(chan.group(1) if chan else "?"),
        i=(imp.group(1) if imp else "?"),
        t=(title.group(1).strip() if title else "?"),
        x=(text.group(1).strip() if text else "?"),
        w=(when.group(1) if when else "?")))
if not found:
    found.append("  the phone's record: nothing of the app's was posted at that moment")
print("\n".join(dict.fromkeys(found)))
win = open('/tmp/window-restore.txt', errors='replace').read()
guard = []
for key in ("mDreamingLockscreen", "mShowingLockscreen", "isStatusBarKeyguard", "mKeyguardShowing"):
    m = re.search(key + r"=(\w+)", win)
    if m:
        guard.append(key + "=" + m.group(1))
print("  the lock screen at that moment: " + (", ".join(guard) if guard else "no line"))
powr = open('/tmp/power-restore.txt', errors='replace').read()
for key in ("mWakefulness=", "Display Power: state="):
    for m in re.finditer(re.escape(key) + r"(\w+)", powr):
        print("  " + key + m.group(1))
        break
PY
adb exec-out screencap -p > screenshot-restore-3-ring.png 2>/dev/null || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
say "  the storage line and the countdown are in the probe lines above"
say "  the notification line and the lock-screen line are in the phone's record above"
