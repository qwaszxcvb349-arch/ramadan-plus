#!/usr/bin/env bash
# A real prayer, not the test command, and a phone that is trying to save battery.
#
# Every run so far fired the adhan through `--ei adhanInSeconds`, which is a test hook: the receiver
# and the channel are the same ones a prayer uses, but the prayer's name is «تجربة». This run moves the
# phone's clock to three minutes before a prayer the app itself computed, opens the app so it arms its
# own alarms, closes it, and waits for the real thing - the alarm, not the hook.
#
# Then Doze: the phone is forced idle and the adhan is armed again, because "does it still ring when
# Android is trying to save battery" is a question about this app on every phone, not only on Ahmed's.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-real-adhan.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

probe_answer=""
PROBE_JS=$(cat <<'JS'
(function () {
  var o = [];
  try {
    var raw = localStorage.getItem("ramadan_plus_v1");
    var st = raw ? JSON.parse(raw) : null;
    var at = st && st.times && st.times.at;
    o.push("keys=" + (at ? Object.keys(at).join(",") : "none"));
    if (at) {
      for (var k in at) { if (Object.prototype.hasOwnProperty.call(at, k)) { o.push(k + "=" + at[k]); } }
    }
    var cd = document.getElementById("countdown") || document.querySelector(".countdown");
    o.push("countdown=" + (cd ? String(cd.textContent).trim() : "no countdown element"));
    o.push("cards=" + document.querySelectorAll(".pc").length);
    var next = document.querySelector(".pc-next");
    o.push("next=" + (next ? String(next.textContent).trim() : "none"));
    var when = document.querySelector(".pc-when");
    o.push("when=" + (when ? String(when.textContent).trim() : "none"));
  } catch (e) { o.push("failed:" + e); }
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
  while [ "$waited" -lt 50 ]; do
    sleep 10
    waited=$((waited + 10))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  probe_answer="$answer"
  say "  $label: ${answer:-NO ANSWER}"
}

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

say "=== a prayer the app computed itself ==="
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
waited=0
place_line=""
while [ "$waited" -lt 180 ]; do
  sleep 10
  waited=$((waited + 10))
  place_line=$(adb logcat -d 2>/dev/null | grep -F "the schedule has a place" | tail -1)
  [ -n "$place_line" ] && break
done
say "  the place: ${place_line:-no line}"
run_probe "the times the app computed"

# The clock, from the app's own arithmetic: the next prayer's epoch, minus three minutes. The phone has
# to be root for this, which an emulator image is; a real phone is not, and that is why this run is the
# only place the clock is moved.
adb root >/dev/null 2>&1 || true
sleep 3
adb shell settings put global auto_time 0 >/dev/null 2>&1 || true
adb shell settings put global auto_time_zone 0 >/dev/null 2>&1 || true
adb shell setprop persist.sys.timezone Africa/Cairo >/dev/null 2>&1 || true
say "  root: $(adb shell id 2>/dev/null | tr -d '\r')"
say "  the phone's clock before: $(adb shell date 2>/dev/null | tr -d '\r')"
say "  the phone's zone: $(adb shell getprop persist.sys.timezone 2>/dev/null | tr -d '\r')"

say ""
say "=== Doze first: the phone forced idle, then the adhan armed ==="
adb shell dumpsys deviceidle force-idle >/dev/null 2>&1 || true
sleep 3
say "  the phone's idle state: $(adb shell dumpsys deviceidle 2>/dev/null | grep -m1 -E 'mState=|mLightState=' | tr -d '\r')"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 30 --es prayer Fajr >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
waited=0
doze_rang=""
while [ "$waited" -lt 90 ]; do
  sleep 3
  waited=$((waited + 3))
  doze_rang=$(adb logcat -d 2>/dev/null | grep -E "adhan for .* posted" | tail -1)
  [ -n "$doze_rang" ] && break
done
say "  idle, the adhan: ${doze_rang:-did not ring}"
adb shell dumpsys notification --noredact > /tmp/notif-doze.txt 2>/dev/null || true
grep -m1 -E "channel=adhan" /tmp/notif-doze.txt 2>/dev/null | sed 's/^/  the phone record: /' >> "$OUT" || true
adb shell dumpsys deviceidle unforce >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true

say ""
say "=== the real one: the clock three minutes before a prayer the app computed ==="
# The next prayer's time, taken from the page itself, then the clock set three minutes before it. The
# prayer that is due is the one the app armed an alarm for, and the title it posts carries its name.
# From the answer that is already in hand: the logcat buffer is cleared between the probe and this
# line, so re-reading it found nothing and the run said "not measured" about a time it had printed.
now_ms=$(adb shell date +%s 2>/dev/null | tr -d '\r')
now_ms=$(( ${now_ms:-0} * 1000 ))
next_epoch=""
next_name=""
for pair in $(printf '%s' "$probe_answer" | grep -oE '(Fajr|Dhuhr|Asr|Maghrib|Isha)=[0-9]{12,}'); do
  name="${pair%%=*}"
  epoch="${pair##*=}"
  if [ "$epoch" -gt "$now_ms" ]; then
    next_name="$name"
    next_epoch="$epoch"
    break
  fi
done
say "  the next prayer the page holds: ${next_name:-none} at ${next_epoch:-none} (epoch ms)"
if [ -n "$next_epoch" ]; then
  target=$(( next_epoch / 1000 - 180 ))
  adb shell date "@$target" >/dev/null 2>&1 || true
  sleep 2
  say "  the clock is now: $(adb shell date 2>/dev/null | tr -d '\r') (three minutes before $next_name)"
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
  sleep 12
  say "  the alarms the app holds: $(adb logcat -d 2>/dev/null | grep -E 'adhan: scheduled|alarms' | tail -1)"
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
  adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
  waited=0
  real=""
  while [ "$waited" -lt 300 ]; do
    sleep 5
    waited=$((waited + 5))
    real=$(adb logcat -d 2>/dev/null | grep -E "adhan for $next_name posted" | tail -1)
    [ -n "$real" ] && break
  done
  say "  the real prayer's adhan: ${real:-did not ring in 300s}"
  adb shell dumpsys notification --noredact > /tmp/notif-real.txt 2>/dev/null || true
  python3 - >> "$OUT" <<'PY'
import re
lines = open('/tmp/notif-real.txt', errors='replace').read().splitlines()
start = None
for i, line in enumerate(lines):
    if "pkg=com.ramadanplus.web" in line:
        start = i
        break
if start is None:
    print("  the phone's record: nothing of the app's was posted")
else:
    whole = "\n".join(lines[start:start + 120])
    chan = re.search(r"channel=([A-Za-z0-9_]+)", whole)
    when = re.search(r"\bwhen=(\d+)", whole)
    title = re.search(r"android\.title=(?:String \()?([^\n)]*)", whole)
    text = re.search(r"android\.text=(?:String \()?([^\n)]*)", whole)
    print("  the phone's record: channel=" + (chan.group(1) if chan else "?") +
          " | when=" + (when.group(1) if when else "?") +
          " | title=" + (title.group(1).strip() if title else "?") +
          " | text=" + (text.group(1).strip() if text else "?"))
PY
  adb shell dumpsys audio > /tmp/audio-real.txt 2>/dev/null || true
  say "  players started: $(grep -cE 'state:started' /tmp/audio-real.txt 2>/dev/null)"
  cp /tmp/notif-real.txt ./evidence-notif-real-adhan.txt 2>/dev/null || true
  adb exec-out screencap -p > screenshot-real-adhan-lock.png 2>/dev/null || true
else
  say "  not measured: the page did not report a prayer time to move the clock to"
fi

adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell settings put global auto_time 1 >/dev/null 2>&1 || true
adb shell settings put global auto_time_zone 1 >/dev/null 2>&1 || true

say ""
say "=== the verdict ==="
say "  doze: ${doze_rang:-did not ring}"
say "  the real prayer: ${real:-not measured}"
