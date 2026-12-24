#!/usr/bin/env bash
# Do the five prayer rows really draw five different icons inside the app?
#
# The site draws a bare circle in that spot (app.js h2RecordButton), and the wrapper fills it per
# prayer. "I added a script" is not the same as "five icons are on the screen": the script may run
# before the rows exist, the page may re-render over it, or a selector may stop matching after a site
# change. So this reads the real DOM out of the running app, counts how many distinct icons the five
# buttons actually carry, and fails when the answer is fewer than five.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-icons.txt"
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
    *) echo "NO-ANSWER($nonce)" ;;
  esac
}

say "=== أيقونات الصلوات الخمس: خمسة مختلفة ولا دايرة واحدة؟ ==="
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 22
say "  التطبيق: PID $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- اقفل الشيتات وافتح الرئيسية ---"
say "  $(ask '(function(){var n=0;var els=document.querySelectorAll("button,div,span,a");for(var i=0;i<els.length;i++){var e=els[i];var t=(e.textContent||"").trim();if((t==="تخطي"||t==="تم"||t==="سيبها بعدين")&&e.children.length<=2){e.click();n++;}}if(typeof showScreen==="function")showScreen("home");return "closed:"+n;})()')"
sleep 4

say ""
say "--- خمس أيقونات، ومحتوى كل واحدة ---"
RESULT=$(ask '(function(){var bs=document.querySelectorAll(".h2-rec[data-action=\"toggle-prayer\"]");var out=[];var seen={};var distinct=0;for(var i=0;i<bs.length;i++){var b=bs[i];var svg=b.querySelector("svg");var inner=svg?svg.innerHTML:"";var key=b.getAttribute("data-key")||"?";var short=inner.replace(/\s+/g," ").slice(0,70);if(!seen[inner]){seen[inner]=1;distinct++;}out.push(key+" :: "+short);}return JSON.stringify({n:bs.length,distinct:distinct,icons:out,scriptPresent:typeof window.__rpPrayerIcons});})()')
say "  $RESULT"
echo "$RESULT" > /tmp/icons-result.json

say ""
say "--- هل السكربت نفسه موجود وقادر يشتغل؟ ---"
say "  إعادة تطبيق: $(ask '(function(){if(typeof window.__rpPrayerIcons!=="function")return "script missing";return "applied:"+window.__rpPrayerIcons();})()')"
sleep 2
AGAIN=$(ask '(function(){var bs=document.querySelectorAll(".h2-rec[data-action=\"toggle-prayer\"]");var seen={};var d=0;for(var i=0;i<bs.length;i++){var s=bs[i].querySelector("svg");var inner=s?s.innerHTML:"";if(!seen[inner]){seen[inner]=1;d++;}}return d+"/"+bs.length;})()')
say "  بعد إعادة التطبيق: $AGAIN"

adb exec-out screencap -p > screenshot-icons-1.png 2>/dev/null || true
say "  frame: screenshot-icons-1.png"

DISTINCT=$(python3 -c "import json;print(json.load(open('/tmp/icons-result.json')).get('distinct',0))" 2>/dev/null || echo 0)
N=$(python3 -c "import json;print(json.load(open('/tmp/icons-result.json')).get('n',0))" 2>/dev/null || echo 0)
say ""
say "=== الحكم: $DISTINCT أيقونة مختلفة من $N صف ==="
if [ "$DISTINCT" -ge 5 ]; then
  say "  خمس أيقونات مختلفة: سليم"
  exit 0
fi
say "  أيقونات متطابقة: العيب موجود في الـwrapper أو الصفحة"
exit 1
