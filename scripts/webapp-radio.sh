#!/usr/bin/env bash
# Why does the first tap on play do nothing, and does a station row really switch the station?
#
# The tester pressed play on seven stations and got silence the first time and sound the second,
# every time. Guesses about autoplay policy are cheap; the events are not. This run wraps the media
# element's own play() before any tap, so the log says whether play() was refused, whether the
# promise settled, when the stream reached "playing", and what the element's readyState and error
# code were at each step. Then it does the same for a station row.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-radio.txt"
UI=/tmp/ui-radio.xml
N=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }
shot() { N=$((N + 1)); local f="screenshot-radio-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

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

say "=== الراديو: أول دُسّة على التشغيل ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 25
say "  التطبيق: PID $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- ٠) اقفل شيتات أول تشغيل وافتح شاشة الراديو ---"
say "  القفل: $(ask '(function(){try{var n=0;var els=document.querySelectorAll("button,div,span,a");for(var i=0;i<els.length;i++){var e=els[i];var t=(e.textContent||"").trim();if((t==="تخطي"||t==="تم")&&e.children.length<=2){e.click();n++;}}showScreen("radio");return "closed:"+n+" screen:"+(typeof currentScreen!=="undefined"?currentScreen:"?");}catch(e){return "err:"+e;}})()')"
sleep 3

say ""
say "--- ١) تسليح المراقبة قبل أي دُسّة ---"
say "  التسليح: $(ask '(function(){try{window.__rd=[];window.__rdT0=Date.now();function mark(ev,x){var o={ms:Date.now()-window.__rdT0,ev:ev};if(x)for(var k in x)o[k]=x[k];window.__rd.push(o);}var proto=window.HTMLMediaElement&&HTMLMediaElement.prototype;if(!proto)return "no media element";if(!proto.__rdHooked){var orig=proto.play;proto.play=function(){var el=this;window.__rdEl=el;mark("play() called",{src:String(el.src||"").slice(0,90)});var p;try{p=orig.apply(this,arguments);}catch(e){mark("play() threw",{name:e.name,msg:String(e.message).slice(0,120)});throw e;}if(p&&p.then){p.then(function(){mark("play() promise resolved");}).catch(function(e){mark("play() promise rejected",{name:e.name,msg:String(e.message).slice(0,120)});});}var evs=["playing","waiting","stalled","error","pause","loadedmetadata","canplay","suspend","abort","emptied"];for(var i=0;i<evs.length;i++){(function(n){el.addEventListener(n,function(){var er=el.error?{code:el.error.code,msg:String(el.error.message||"").slice(0,80)}:null;mark("event "+n,{readyState:el.readyState,networkState:el.networkState,paused:el.paused,error:er});});})(evs[i]);}return p;};proto.__rdHooked=true;}mark("armed");return "armed play hook";}catch(e){return "err:"+e;}})()')"

say ""
say "--- ٢) زر التشغيل: مكانه على الشاشة ---"
BTN=$(ask '(function(){var b=document.querySelector(".rd-play");if(!b)return "none";var r=b.getBoundingClientRect();return Math.round(r.left+r.width/2)+" "+Math.round(r.top+r.height/2)+" "+(window.devicePixelRatio||1)+" "+Math.round(r.width);})()')
say "  زر التشغيل (css px, dpr, عرض): $BTN"
say "  المحطة اللي هيبدأ عليها: $(ask '(function(){try{return JSON.stringify({saved:localStorage.getItem("rp-radio-station"),hero:(document.querySelector(".rd-name")||{}).textContent||null,status:document.querySelector(".rd-live")?"playing":(document.querySelector(".rd-err")?"error":"idle")});}catch(e){return "err:"+e;}})()')"
shot "radio-idle"

set -- $BTN
if [ "$#" -ge 3 ] && [ "$1" != "none" ]; then
  say ""
  say "--- ٣) الدُسّة الأولى الحقيقية ---"
  adb shell input tap $(( $1 * ${3%.*} )) $(( $2 * ${3%.*} )) >/dev/null 2>&1 || true
  say "  دُسّ على $(( $1 * ${3%.*} )),$(( $2 * ${3%.*} ))"
  sleep 4
  say "  ٤ ثواني بعدها: $(ask '(function(){var el=window.__rdEl;return JSON.stringify({events:window.__rd,el:el?{readyState:el.readyState,networkState:el.networkState,paused:el.paused,currentTime:el.currentTime,src:String(el.src).slice(0,90),err:el.error?el.error.code:null}:null,ui:{live:!!document.querySelector(".rd-live"),err:(document.querySelector(".rd-err")||{}).textContent||null,loading:!!document.querySelector(".muted.small.mt")}});})()')"
  sleep 8
  say "  ١٢ ثانية بعدها: $(ask '(function(){var el=window.__rdEl;return JSON.stringify({n:window.__rd.length,tail:window.__rd.slice(-6),el:el?{readyState:el.readyState,networkState:el.networkState,paused:el.paused,currentTime:Math.round(el.currentTime*10)/10,err:el.error?el.error.code:null}:null,live:!!document.querySelector(".rd-live")});})()')"
  shot "after-first-tap"
else
  say "  مش لاقي زر التشغيل — الشاشة مش مفتوحة"
fi

say ""
say "--- ٤) الدُسّة التانية (نفس الزر) ---"
set -- $BTN
if [ "$#" -ge 3 ] && [ "$1" != "none" ]; then
  adb shell input tap $(( $1 * ${3%.*} )) $(( $2 * ${3%.*} )) >/dev/null 2>&1 || true
  sleep 10
  say "  بعد ١٠ ثواني: $(ask '(function(){var el=window.__rdEl;return JSON.stringify({n:window.__rd.length,tail:window.__rd.slice(-8),el:el?{readyState:el.readyState,networkState:el.networkState,paused:el.paused,currentTime:Math.round(el.currentTime*10)/10,src:String(el.src).slice(0,90),err:el.error?el.error.code:null}:null,live:!!document.querySelector(".rd-live"),err:(document.querySelector(".rd-err")||{}).textContent||null});})()')"
  shot "after-second-tap"
fi

say ""
say "--- ٥) صف محطة تانية (الشريم): بيتغيّر ولا لأ ---"
ROW=$(ask '(function(){var b=document.querySelector("[data-rd=\"station\"][data-id=\"shuraim\"]");if(!b)return "none";var r=b.getBoundingClientRect();return Math.round(r.left+r.width/2)+" "+Math.round(r.top+r.height/2)+" "+(window.devicePixelRatio||1);})()')
say "  صف الشريم: $ROW"
set -- $ROW
if [ "$#" -ge 3 ] && [ "$1" != "none" ]; then
  say "  قبل: $(ask '(function(){var el=window.__rdEl;return JSON.stringify({src:el?String(el.src).slice(0,90):null,name:(document.querySelector(".rd-name")||{}).textContent||null,paused:el?el.paused:null});})()')"
  adb shell input tap $(( $1 * ${3%.*} )) $(( $2 * ${3%.*} )) >/dev/null 2>&1 || true
  sleep 12
  say "  بعد ١٢ ثانية: $(ask '(function(){var el=window.__rdEl;return JSON.stringify({src:el?String(el.src).slice(0,90):null,name:(document.querySelector(".rd-name")||{}).textContent||null,paused:el?el.paused:null,currentTime:el?Math.round(el.currentTime*10)/10:null,tail:window.__rd.slice(-4)});})()')"
  shot "after-station-row"
fi

say ""
say "--- ٦) أخطاء الصفحة ---"
adb logcat -d 2>/dev/null | grep -E 'Uncaught|\[rp\]' | tail -6 | sed 's/^/    /' | tee -a "$OUT"

say ""
say "--- ٧) التطبيق حي؟ ---"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r') · وقوع: $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION')"

say ""
say "=== خلاص ==="
say "  الصور: $N"
