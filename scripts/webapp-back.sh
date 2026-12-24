#!/usr/bin/env bash
# What does back actually do inside the app?
#
# The usability run pressed back on the Quran tab and the screen did not change, with the app still
# alive - which is neither "it went back" nor "it left the app". So this reads the page's own history
# length and current screen before and after the press, and presses twice, instead of describing the
# gesture as working or broken.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-back.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
}

ask() {
  local nonce js line
  nonce="N${RANDOM}${RANDOM}"
  js=$(printf 'var __n="%s";var r;try{r=(%s);}catch(e){r="ERR:"+e;}return __n+":"+String(r);' "$nonce" "$1")
  adb logcat -c >/dev/null 2>&1 || true
  bridge "(function(){$js})()"
  sleep 5
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  case "$line" in
    "$nonce":*) echo "${line#"$nonce":}" ;;
    *) echo "NO-ANSWER" ;;
  esac
}

# An expression, not a statement: the harness wraps this in `r=(...)`, so a blob that starts with
# `return` is a syntax error and every answer comes back NO-ANSWER - which is how the first version of
# this script produced five empty readings and looked like an app that did nothing.
state() { ask '(typeof currentScreen!=="undefined"?currentScreen:"?")+" history="+history.length'; }

say "=== الرجوع: بيرجع شاشة ولا مبيعملش حاجة ولا بيقفل التطبيق ==="
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 22
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- من الرئيسية إلى القرآن (زي المستخدم) ---"
say "  قبل: $(state)"
say "  الانتقال: $(ask '(function(){if(typeof showScreen!=="function")return "no router";showScreen("quran");return "went to quran";})()')"
sleep 3
say "  بعد: $(state)"

say ""
say "--- الدُسّة الأولى على رجوع ---"
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
sleep 3
# Read the log before asking the page anything: ask() clears logcat, so the branch that ran would be
# wiped by the first question and the answer would look like "back was never called".
say "  لوج الرجوع:"
adb logcat -d 2>/dev/null | grep -E "back key|back pressed" | tail -5 | sed 's/^/    /' | tee -a "$OUT"
# Foreground first: asking the page anything brings the app forward by itself, so a reading taken
# after a question says nothing about whether back left the app.
say "  التطبيق في المقدمة؟ $(adb shell dumpsys activity activities 2>/dev/null | grep -c "topResumedActivity.*$PKG" || true)"
say "  الحالة: $(state)"

say ""
say "--- الدُسّة التانية ---"
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
sleep 3
say "  لوج الرجوع:"
adb logcat -d 2>/dev/null | grep -E "back key|back pressed" | tail -5 | sed 's/^/    /' | tee -a "$OUT"
say "  الحالة: $(state)"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r') · في المقدمة؟ $(adb shell dumpsys activity activities 2>/dev/null | grep -c "topResumedActivity.*$PKG" || true)"

say ""
say "--- الرجوع من جوه شاشة عميقة: مصحف ← قائمة ---"
say "  الانتقال: $(ask '(function(){try{if(typeof showScreen==="function")showScreen("quran");var q=document.querySelector("#screen-quran [data-action=\"quran-open\"], #screen-quran .surah-row, #screen-quran [data-surah]");if(q){q.click();return "opened a surah";}return "no surah row";}catch(e){return "err:"+e;}})()')"
sleep 3
say "  الحالة: $(state)"
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
sleep 3
say "  لوج الرجوع:"
adb logcat -d 2>/dev/null | grep -E "back:|back pressed" | tail -4 | sed 's/^/    /' | tee -a "$OUT"
say "  التطبيق في المقدمة؟ $(adb shell dumpsys activity activities 2>/dev/null | grep -c "topResumedActivity.*$PKG" || true)"
say "  الحالة: $(state)"
adb exec-out screencap -p > screenshot-back-deep.png 2>/dev/null || true
say "  frame: screenshot-back-deep.png"

adb exec-out screencap -p > screenshot-back-1.png 2>/dev/null || true
say "  frame: screenshot-back-1.png"
say ""
say "=== خلاص ==="
