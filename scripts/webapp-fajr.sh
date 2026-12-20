#!/usr/bin/env bash
# Fajr is worth 25 points, and the phone's clock is the only way to get to "after Fajr" from here.
#
# The app refuses to record Fajr before its time, which is correct - but it also means the points cannot
# be checked in Cairo at two in the morning. The clock is moved, by the app's own arithmetic, to twenty
# minutes after the Fajr it computed and still before sunrise, the app is opened, and the button is
# pressed with a real finger. Points before and after are read from the page's own state.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-fajr.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-fajr.xml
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

tap_word() {
  local words="$1" bounds
  dump_ui || return 1
  bounds=$(tr '<' '\n' < "$UI" | grep -F "$words" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

answer_dialogs() {
  local i
  adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
  for i in 1 2 3 4 5; do
    dump_ui || return 0
    if grep -qF "الأذان محتاج إذن المنبهات الدقيقة" "$UI" 2>/dev/null; then tap_word "مش دلوقتي" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_word "أثناء استخدام التطبيق" || true
    elif grep -qF "While using the app" "$UI" 2>/dev/null; then tap_word "While using the app" || true
    elif grep -qF "تخطي" "$UI" 2>/dev/null; then tap_word "تخطي" || true
    else return 0
    fi
    sleep 2
  done
}

PROBE_JS=$(cat <<'JS'
(function () {
  var o = [];
  try {
    var raw = localStorage.getItem("ramadan_plus_v1");
    var st = raw ? JSON.parse(raw) : null;
    o.push("points=" + (st && st.points !== undefined ? st.points : "none"));
    o.push("today.fajrRecorded=" + (st && st.today ? !!st.today.fajrRecorded : "none"));
    o.push("fajrDays=" + (st && Array.isArray(st.fajrDays) ? st.fajrDays.length : "none"));
    o.push("day=" + (st && st.day ? st.day : "none"));
    var at = st && st.times && st.times.at;
    if (at) { o.push("Fajr=" + at.Fajr); o.push("Sunrise=" + at.Sunrise); }
    o.push("toast=" + (window.__rpToast || "none"));
  } catch (e) { o.push("failed:" + e); }
  return o.join(" | ");
})()
JS
)

# The toast is where a refusal speaks, so it is kept: the page's own `showToast` is wrapped before the
# tap, and whatever it says last is read afterwards.
WATCH_TOAST_JS='(function(){try{window.__rpToast="";if(typeof window.showToast==="function"&&!window.__rpToastWrapped){window.__rpToastWrapped=1;var o=window.showToast;window.showToast=function(m){window.__rpToast=String(m);return o.apply(this,arguments);};}return "watching";}catch(e){return "failed:"+e;}})()'

run_js() {
  local label="$1" script="$2" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0
  answer=""
  while [ "$waited" -lt 40 ]; do
    sleep 5
    waited=$((waited + 5))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  say "  $label: ${answer:-NO ANSWER}"
  js_answer="$answer"
}

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

say "=== the app, and the Fajr it computes ==="
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
answer_dialogs
run_js "before anything" "$PROBE_JS"
before_answer="$js_answer"

fajr=$(printf '%s' "$before_answer" | grep -oE 'Fajr=[0-9]{12,}' | cut -d= -f2)
sunrise=$(printf '%s' "$before_answer" | grep -oE 'Sunrise=[0-9]{12,}' | cut -d= -f2)
say "  the app's Fajr: ${fajr:-none} · sunrise: ${sunrise:-none} (epoch ms)"

if [ -z "$fajr" ]; then
  say "  not measured: the app has not computed a Fajr time yet"
  exit 1
fi

target=$(( fajr / 1000 + 20 * 60 ))
say "  moving the clock to twenty minutes after Fajr: $target"
adb root >/dev/null 2>&1 || true
sleep 3
adb shell settings put global auto_time 0 >/dev/null 2>&1 || true
adb shell settings put global auto_time_zone 0 >/dev/null 2>&1 || true
adb shell setprop persist.sys.timezone Africa/Cairo >/dev/null 2>&1 || true
adb shell date "@$target" >/dev/null 2>&1 || true
sleep 2
say "  the phone's clock now: $(adb shell date 2>/dev/null | tr -d '\r')"
if [ -n "$sunrise" ]; then
  now_s=$(adb shell date +%s 2>/dev/null | tr -d '\r')
  say "  before sunrise? $(( now_s * 1000 < sunrise ))"
fi

say ""
say "=== the Fajr card, and a real tap on it ==="
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
answer_dialogs
run_js "watching the toast" "$WATCH_TOAST_JS"
dump_ui || true
say "  the screen's words: $(grep -oE 'text="[^"]{1,30}"' "$UI" 2>/dev/null | head -12 | tr '\n' ' ')"
found="no"
for label in "سجّل فجر النهاردة" "سجل الفجر" "الفجر"; do
  if tap_word "$label"; then found="yes: $label"; break; fi
done
say "  the tap: $found"
sleep 6
run_js "after the tap" "$PROBE_JS"
adb exec-out screencap -p > screenshot-fajr-1-after-tap.png 2>/dev/null || true

say ""
say "=== the verdict ==="
say "  before: ${before_answer}"
say "  after:  ${js_answer}"
say "  the Fajr the app computed: ${fajr:-none} (the clock was moved to $target)"
adb shell settings put global auto_time 1 >/dev/null 2>&1 || true
adb shell settings put global auto_time_zone 1 >/dev/null 2>&1 || true
