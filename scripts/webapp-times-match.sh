#!/usr/bin/env bash
# هل الودجت والصفحة بيقولوا نفس الوقت بالثانية؟
#
# المصدر المفروض واحد: AdhanEngine في التطبيق. الودجت بيقرا منه (widgetToday)،
# والصفحة المفروض بتعرض جدول الجهاز من RamadanApp.getSchedule() بدل ما تحسب.
# السكربت ده بيطبع التلاتة جانب بعض: اللي التطبيق حسبه، اللي الصفحة عرضته،
# والفرق بالثواني لكل صلاة. مفيش رأي هنا — أرقام.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-times-match.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

run_js() {
  local script="$1" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0; answer=""
  while [ "$waited" -lt 32 ]; do
    sleep 4; waited=$((waited + 4))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  echo "$answer"
}

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25

say "=== الودجت مقابل الصفحة: نفس الوقت بالثانية؟ ==="
say ""
say "--- اللي التطبيق حسبه (نفس اللي الودجت بيرسمه) ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez dumpTimes true >/dev/null 2>&1 || true
sleep 6
adb logcat -d 2>/dev/null | grep -F "times: " | tail -2 | tee -a "$OUT"

say ""
say "--- اللي الصفحة عرضته، ومن فين ---"
ANSWER=$(run_js "(function(){try{
  var t=state&&state.times; if(!t) return 'no times in state';
  var out={source:t.source||'?', place:(t.place&&t.place.name)||'?', clocks:{}, instants:{}};
  ['Fajr','Dhuhr','Asr','Maghrib','Isha'].forEach(function(k){
    if(t.at&&t.at[k]){ out.instants[k]=t.at[k]; out.clocks[k]=new Date(t.at[k]).toTimeString().slice(0,8); }
  });
  var bad=Object.keys(out.instants).filter(function(k){return !isFinite(out.instants[k]);});
  out.notNumbers=bad;
  return JSON.stringify(out);
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- سطر التطبيق اللي بيقول إنه قرا مواقيت الصفحة ---"
adb logcat -d 2>/dev/null | grep -iE "page times|applyDeviceSchedule|times:" | tail -6 | tee -a "$OUT" || true

say ""
say "=== خلاص ==="
