#!/usr/bin/env bash
# Why does the prayer record button do nothing?
#
# The page has a `toggle-prayer` action that either records the prayer or says why it cannot. The
# tester pressed it five times on the live build and nothing happened at all: no toast, no change in
# storage, no aria-pressed. That is either the click never reaching the action, the action throwing
# before it says anything, or the message being swallowed. Each of those leaves a different trace, so
# this run reads all of them instead of guessing.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-prayer.txt"
UI=/tmp/ui-prayer.xml
N=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }
shot() { N=$((N + 1)); local f="screenshot-prayer-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

dump_ui() {
  local i
  for i in 1 2 3; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > "$UI" || true
    if grep -q 'text="[^"]' "$UI" 2>/dev/null; then return 0; fi
    sleep 2
  done
  return 1
}

tap_word() {
  local target="$1" bounds
  dump_ui || return 1
  bounds=$(tr '<' '\n' < "$UI" | grep -F "$target" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 )) >/dev/null 2>&1
}

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
}

# Every answer carries a nonce that only this call knows. A readback that does not carry it is
# reported as NO-ANSWER instead of handing back the previous call's line as if it were this one:
# a stale answer that looks fresh is worse than a missing one, because it gets believed.
ask() {
  local nonce js line
  nonce="N${RANDOM}${RANDOM}"
  js=$(printf 'var __n="%s";var r;try{r=(%s);}catch(e){r="ERR:"+e;}return __n+":"+String(r);' "$nonce" "$1")
  adb logcat -c >/dev/null 2>&1 || true
  bridge "(function(){$js})()"
  sleep 5
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  case "$line" in
    "$nonce":*) echo "${line#"$nonce":}" ;;
    *) echo "NO-ANSWER($nonce) got:[$line]" ;;
  esac
}

say "=== زر تسجيل الصلاة: بيحصل إيه بالظبط ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 25
say "  التطبيق: PID $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- ٠) اقفل شيتات أول تشغيل (اسم/أذكار) بالكود عشان الدُسّات توصل للزر ---"
say "  القفل: $(ask '(function(){try{var n=0;var els=document.querySelectorAll("button,div,span,a");for(var i=0;i<els.length;i++){var e=els[i];var t=(e.textContent||"").trim();if((t==="تخطي"||t==="تم")&&e.children.length<=2){e.click();n++;}}return "closed:"+n;}catch(e){return "err:"+e;}})()')"
sleep 3

say ""
say "--- ١) الحالة اللي الزر بيشتغل عليها ---"
say "  الدوال: $(ask '(function(){return JSON.stringify({canRecordPrayer:typeof canRecordPrayer,showToast:typeof showToast,handleAction:typeof handleAction,ensureToday:typeof ensureToday,saveState:typeof saveState});})()')"
say "  اليوم: $(ask '(function(){try{return JSON.stringify({day:state.day,todayKeys:state.today?Object.keys(state.today):null,prayers:state.today?state.today.prayers:null,bodyClass:document.body.className});}catch(e){return "err:"+e;}})()')"
say "  الأزرار اللي على الشاشة: $(ask '(function(){var bs=document.querySelectorAll("[data-action=\"toggle-prayer\"]");var out=[];for(var i=0;i<bs.length;i++){var b=bs[i];var r=b.getBoundingClientRect();out.push((b.getAttribute("data-key")||"?")+"@"+Math.round(r.left)+","+Math.round(r.top)+" "+Math.round(r.width)+"x"+Math.round(r.height)+" pressed="+b.getAttribute("aria-pressed"));}return out.join(" | ")||"none";})()')"
shot "before"

say ""
say "--- ٢) دُسّة بالكود على زر الفجر ---"
say "  قِبل: $(ask '(function(){window.__errs=[];window.addEventListener("error",function(e){window.__errs.push(String(e.message));});return JSON.stringify({pressed:document.querySelector("[data-action=\"toggle-prayer\"][data-key=\"Fajr\"]")?document.querySelector("[data-action=\"toggle-prayer\"][data-key=\"Fajr\"]").getAttribute("aria-pressed"):null,rec:!!(state.today&&state.today.prayers&&state.today.prayers.Fajr)});})()')"
say "  الدُسّة: $(ask '(function(){try{var b=document.querySelector("[data-action=\"toggle-prayer\"][data-key=\"Fajr\"]");if(!b)return "no button";b.click();return "clicked";}catch(e){return "threw:"+e;}})()')"
sleep 2
say "  بعد: $(ask '(function(){var b=document.querySelector("[data-action=\"toggle-prayer\"][data-key=\"Fajr\"]");var t=document.getElementById("toast");return JSON.stringify({pressed:b?b.getAttribute("aria-pressed"):null,rec:!!(state.today&&state.today.prayers&&state.today.prayers.Fajr),toast:t?t.textContent:"no-toast",toastClass:t?t.className:null,errs:window.__errs||[]});})()')"

say ""
say "--- ٣) دُسّة حقيقية بإحداثيات الشاشة على نفس الزر ---"
COORDS=$(ask '(function(){var b=document.querySelector("[data-action=\"toggle-prayer\"][data-key=\"Fajr\"]");if(!b)return "none";var r=b.getBoundingClientRect();return Math.round(r.left+r.width/2)+" "+Math.round(r.top+r.height/2)+" "+(window.devicePixelRatio||1);})()')
say "  الإحداثيات (css px + dpr): $COORDS"
set -- $COORDS
if [ "$#" -ge 3 ]; then
  adb shell input tap $(( $1 * ${3%.*} )) $(( $2 * ${3%.*} )) >/dev/null 2>&1 || true
  say "  دُسّ على $(( $1 * ${3%.*} )),$(( $2 * ${3%.*} ))"
fi
sleep 2
say "  بعد الدُسّة الحقيقية: $(ask '(function(){var b=document.querySelector("[data-action=\"toggle-prayer\"][data-key=\"Fajr\"]");var t=document.getElementById("toast");return JSON.stringify({pressed:b?b.getAttribute("aria-pressed"):null,rec:!!(state.today&&state.today.prayers&&state.today.prayers.Fajr),toast:t?t.textContent:"no-toast",errs:window.__errs||[]});})()')"
shot "after"

say ""
say "--- ٤) أخطاء الصفحة في اللوج ---"
say "  Uncaught: $(adb logcat -d 2>/dev/null | grep -cE 'Uncaught|\[rp\]')"
adb logcat -d 2>/dev/null | grep -E 'Uncaught|\[rp\]' | tail -5 | sed 's/^/    /' | tee -a "$OUT"

say ""
say "--- ٥) التطبيق حي؟ ---"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r') · وقوع: $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION')"

say ""
say "=== خلاص ==="
say "  الصور: $N"
