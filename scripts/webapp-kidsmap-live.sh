#!/usr/bin/env bash
# هل الصفحة بتعيش بعد فتح «kidsmap»؟
#
# في الرن اللي فات، أول نداء JS رجع، وكل اللي بعده رجع فاضي. ده يا إما الصفحة
# اتعلّقت/اتقتلت، يا إما الحقن نفسه وقف. السكربت ده بيفتح الوضع ويسأل الصفحة
# سؤال تافه بعد ٥ و١٠ و٢٠ ثانية، ويسجّل لوج النظام، ويصوّر.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-kidsmap-live.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

run_js() {
  local script="$1" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0; answer=""
  while [ "$waited" -lt 24 ]; do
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

say "=== kidsmap: الصفحة عايشة ولا معلّقة؟ ==="
say ""
say "--- قبل أي حاجة: هل الصفحة بترد؟ ---"
say "  ping1: $(run_js '(function(){return "alive1";})()')"

say ""
say "--- نفتح القرآن ثم kidsmap ---"
say "  open: $(run_js "(function(){try{if(typeof showScreen==='function')showScreen('quran');return 'quran';}catch(e){return 'err:'+e;}})()")"
sleep 4
say "  click: $(run_js "(function(){try{var b=document.querySelector('[data-qz=\\"mode\\"][data-v=\\"kidsmap\\"]');if(!b)return 'no button';b.click();return 'clicked';}catch(e){return 'err:'+e;}})()")"

for wait_s in 5 10 20; do
  sleep "$wait_s"
  say ""
  say "--- بعد $wait_s ثانية من الدوس ---"
  say "  ping: $(run_js '(function(){return "alive-after-'$wait_s'";})()')"
  adb exec-out screencap -p > "screenshot-kidsmap-live-$wait_s.png" 2>/dev/null || true
  say "  frame: screenshot-kidsmap-live-$wait_s.png"
done

say ""
say "--- لوج النظام: انهيار / ANR / WebView ---"
adb logcat -d 2>/dev/null | grep -iE "FATAL|ANR in|chromium|render process|SIGSEGV|AndroidRuntime" | tail -15 | tee -a "$OUT" || true
say ""
say "--- هل التطبيق لسه في المقدمة؟ ---"
adb shell dumpsys activity activities 2>/dev/null | grep -m3 -E "mResumedActivity|topResumedActivity" | tee -a "$OUT" || true
say ""
say "=== خلاص ==="
