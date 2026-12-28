#!/usr/bin/env bash
# اختبار نضيف: لمس حقيقي بس، من غير أي JavaScript محقون.
# الهدف: نشوف هل شاشة الأطفال بتظهر لما ندوس بكارت حقيقي، ولا الصفحة بتتجمّد
# حتى من غير حقن. مفيش هنا أي am start --es runJsB64، ولا نبضة، ولا خطّافات.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-nohook.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

say "--- pm clear ---"
adb shell pm clear "$PKG" 2>&1 | sed 's/^/  /' | tee -a "$OUT"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 35

SIZE=$(adb shell wm size | sed -n 's/.*: \([0-9]*x[0-9]*\).*/\1/p' | head -1)
W=${SIZE%x*}; H=${SIZE#*x}
say "  screen: ${W}x${H}"

adb exec-out screencap -p > nohook-0-start.png 2>/dev/null || true
say "  frame 0: nohook-0-start.png (قبل أي دُسّة)"

# الشيت مش بيتقفل بالدُسّة على «تمام» (اتجرّب مرتين)، فبنجرّب زرار الرجوع
# الأول، وبعدها دُسّة على برّه الشيت، وبعد كل خطوة صورة نتأكد بيها.
say "--- ١. قفل الشيت: keyevent BACK ---"
adb shell input keyevent 4 >/dev/null 2>&1 || true
sleep 3
adb exec-out screencap -p > nohook-1-after-back.png 2>/dev/null || true
say "  frame 1: nohook-1-after-back.png"

OUT_X=$((W*500/1000)); OUT_Y=$((H*120/1000))
say "--- ٢. لو لسه: دُسّة برّه الشيت عند ($OUT_X,$OUT_Y) ---"
adb shell input tap "$OUT_X" "$OUT_Y" >/dev/null 2>&1 || true
sleep 3
adb exec-out screencap -p > nohook-2-after-outside.png 2>/dev/null || true
say "  frame 2: nohook-2-after-outside.png"

TAB_X=$((W*695/1000)); TAB_Y=$((H*926/1000))
say "--- ٣. دُسّة على تاب «قرآن» عند ($TAB_X,$TAB_Y) ---"
adb shell input tap "$TAB_X" "$TAB_Y" >/dev/null 2>&1 || true
sleep 4
adb exec-out screencap -p > nohook-3-quran-tab.png 2>/dev/null || true
say "  frame 3: nohook-3-quran-tab.png"

KID_X=$((W*274/1000)); KID_Y=$((H*413/1000))
say "--- ٤. دُسّة على كارت «الأطفال» عند ($KID_X,$KID_Y) ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell input tap "$KID_X" "$KID_Y" >/dev/null 2>&1 || true
sleep 5
adb exec-out screencap -p > nohook-4-kids-5s.png 2>/dev/null || true
say "  frame 4: nohook-4-kids-5s.png"
sleep 10
adb exec-out screencap -p > nohook-5-kids-15s.png 2>/dev/null || true
say "  frame 5: nohook-5-kids-15s.png"

say "--- ٥. دُسّة تانية على نفس الكارت (لو الأولى اتبلعت) ---"
adb shell input tap "$KID_X" "$KID_Y" >/dev/null 2>&1 || true
sleep 5
adb exec-out screencap -p > nohook-6-kids-again.png 2>/dev/null || true
say "  frame 6: nohook-6-kids-again.png"

say ""
say "=== هل شاشتي الأطفال زي بعض؟ ==="
say "  md5 4: $(md5sum nohook-4-kids-5s.png 2>/dev/null | cut -d' ' -f1)"
say "  md5 5: $(md5sum nohook-5-kids-15s.png 2>/dev/null | cut -d' ' -f1)"

say ""
say "=== أخطاء / ANR / حوارات ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)|JsPrompt|JsAlert|onJsPrompt' | tail -12 | tee -a "$OUT" || true

say ""
say "=== مين اللي على الشاشة، والـrenderer بياكل CPU؟ ==="
adb shell dumpsys activity activities 2>/dev/null | grep -E 'topResumedActivity|mResumedActivity' | head -3 | tee -a "$OUT" || true
adb shell top -b -n 1 -o PID,%CPU,ARGS 2>/dev/null | sort -k2 -nr | head -12 | tee -a "$OUT" || true
say "  --- أعلى ٨ عمليات باستهلاك CPU (ps) ---"
adb shell ps -A -o PID,NAME,%CPU 2>/dev/null | sort -k3 -nr | head -8 | tee -a "$OUT" || true
say "  --- مين الـwebview renderer ---"
adb shell ps -A -o PID,NAME,%CPU 2>/dev/null | grep -i 'webview\|ramadan' | head -8 | tee -a "$OUT" || true
say "=== خلاص ==="
