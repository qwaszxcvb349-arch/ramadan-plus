#!/usr/bin/env bash
# البند ٧٨: الدُسّة على شريط التقدّم بتغيّر currentTime؟
#
# المتصفح مابيقدرش يقيسه لأن التلاوة مش بتتحمّل هناك. هنا التطبيق: بنشغّل تلاوة
# فعليًا، نستنى المدة تبقى رقم حقيقي، وبعدين ندوس تلات مواضع مختلفة على الشريط
# ونسجّل: currentTime قبل/بعد، النسبة المطلوبة، النسبة اللي اتطبقت، وواجهة
# الشريط (الوقت المعروض وعرض الامتلاء). مفيش استنتاج من الصورة.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-seek.txt"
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

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25

say "=== البند ٧٨: شريط التقدّم في الاستماع ==="
say ""
say "--- نفتح القرآن ثم وضع الاستماع ---"
ANSWER=$(run_js "(function(){try{
  if(typeof showScreen==='function') showScreen('quran');
  var b=document.querySelector('[data-qz=\"mode\"][data-v=\"audio\"]');
  if(!b) return JSON.stringify({modeButton:false, modes:[].slice.call(document.querySelectorAll('[data-qz=\"mode\"]')).map(function(x){return x.getAttribute('data-v');})});
  b.click(); return JSON.stringify({modeButton:true, mode:window.DKQuran?DKQuran.state.mode:'?'});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 5

say ""
say "--- هل الشريط موجود أصلًا؟ ---"
ANSWER=$(run_js "(function(){try{
  var bar=document.querySelector('[data-qz=\"seek\"]');
  if(!bar) return JSON.stringify({bar:false, screen:(typeof currentScreen!=='undefined'?currentScreen:'?'), mode:window.DKQuran?DKQuran.state.mode:'?'});
  var r=bar.getBoundingClientRect();
  return JSON.stringify({bar:true, rect:{left:Math.round(r.left),top:Math.round(r.top),w:Math.round(r.width),h:Math.round(r.height)},
    ltr:getComputedStyle(bar).direction});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- نشغّل التلاوة ونستنى المدة تبقى حقيقية ---"
ANSWER=$(run_js "(function(){try{
  var p=document.querySelector('[data-qz=\"play\"]');
  if(p) p.click(); else { var h=window.DKQuran&&DKQuran.H; if(h&&h.play) h.play(DKQuran.state.surah,DKQuran.state.ayah||1); }
  return 'clicked play';
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 12
ANSWER=$(run_js "(function(){try{
  var a=document.querySelector('audio');
  return JSON.stringify({duration:a?Math.round(a.duration||0):null, currentTime:a?Math.round((a.currentTime||0)*10)/10:null,
    paused:a?a.paused:null, src:(a?(a.currentSrc||a.src||''):'').split('/').pop()});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

for RATIO in 0.2 0.5 0.8; do
  say ""
  say "--- دُسّة عند $RATIO من الشريط ---"
  ANSWER=$(run_js "(function(){try{
    var bar=document.querySelector('[data-qz=\"seek\"]');
    var a=document.querySelector('audio');
    if(!bar) return JSON.stringify({bar:false});
    if(!a||!isFinite(a.duration)||a.duration<=0) return JSON.stringify({ready:false, duration:a?a.duration:null});
    var r=bar.getBoundingClientRect();
    var before=Math.round((a.currentTime||0)*10)/10;
    var want=$RATIO;
    var x=r.left+r.width*want;
    bar.dispatchEvent(new MouseEvent('click',{bubbles:true,clientX:x,clientY:r.top+r.height/2}));
    var after=Math.round((a.currentTime||0)*10)/10;
    var uiCur=(document.getElementById('qz-t-cur')||{}).textContent||'';
    var fill=(document.getElementById('qz-seek-i')||{}).style?document.getElementById('qz-seek-i').style.width:'';
    return JSON.stringify({want:want, before:before, after:after,
      expected:Math.round(a.duration*want*10)/10, duration:Math.round(a.duration||0),
      uiClock:uiCur, uiFill:fill});
  }catch(e){return 'err:'+e;}})()")
  say "  ${ANSWER:-NO ANSWER}"
  sleep 3
done

adb exec-out screencap -p > screenshot-seek.png 2>/dev/null || true
say ""
say "=== خلاص ==="
