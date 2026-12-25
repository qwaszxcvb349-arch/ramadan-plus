#!/usr/bin/env bash
# What moves on the home screen when nobody is touching it.
#
# The full re-render was fixed; what is left is lighter - "it moves too much, it is not steady". So
# this counts, inside the app, every DOM change for twenty seconds with the phone left alone, groups
# them by the element they happened on, and adds the two things a person actually sees: layout shifts
# and running animations. A countdown that writes its own text once a second is one number; anything
# that writes the same value sixty times a second is another.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-flicker.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

run_js() {
  local script="$1" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0
  answer=""
  while [ "$waited" -lt 40 ]; do
    sleep 4
    waited=$((waited + 4))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  echo "$answer"
}


# لازم التطبيق يبقى على الرئيسية فعلًا قبل أي قياس: أول تشغيل بيفتح شاشة الصلاحيات
# وحوار إذن الإشعارات، والقياس عليها بيرجّع صفر تغييرات ويبقى رقم كداب.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell input keyevent 4 >/dev/null 2>&1 || true   # اقفل حوار النظام لو ظاهر
sleep 1
say "=== إيه اللي بيتحرك في الرئيسية والتليفون سايب ==="
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
adb exec-out screencap -p > screenshot-flicker-01-home.png
say "  frame: screenshot-flicker-01-home.png"

say ""
say "--- فين التطبيق دلوقتي؟ (مش بنقيس غير على الرئيسية) ---"
WHERE=$(run_js "(function(){try{return (typeof currentScreen!=='undefined')?currentScreen:'?';}catch(e){return 'err';}})()")
say "  currentScreen=${WHERE:-NO ANSWER}"
if [ "${WHERE:-}" != "home" ]; then
  run_js "(function(){try{var b=document.querySelector('[data-nav=\"home\"]');if(b){b.click();return 'clicked home';}return 'no home button';}catch(e){return 'err';}})()" >/dev/null
  sleep 3
  WHERE=$(run_js "(function(){try{return (typeof currentScreen!=='undefined')?currentScreen:'?';}catch(e){return 'err';}})()")
  say "  بعد الدوس على الرئيسية: ${WHERE:-NO ANSWER}"
fi
if [ "${WHERE:-}" != "home" ]; then
  say "  !! القياس اتلغى: التطبيق مش على الرئيسية، فالرقم مش رقم الرئيسية"
fi
adb exec-out screencap -p > screenshot-flicker-00-before.png

say ""
say "--- ٢٠ ثانية مراقبة، الشاشة ساكنة ---"
ANSWER=$(run_js "(function(){try{
  window.__flicker={mut:0,byTarget:{},byAttr:{},chars:0,added:0,removed:0,shift:0,shiftScore:0,frames:0,start:performance.now()};
  var F=window.__flicker;
  function key(n){ if(!n||!n.tagName) return 'text';
    var p=[],e=n,d=0;
    while(e&&e.tagName&&d<4){ var s=e.tagName.toLowerCase();
      if(e.id) s+='#'+e.id;
      else if(e.className&&typeof e.className==='string'){var c=e.className.trim().split(/\\s+/)[0]; if(c) s+='.'+c;}
      p.unshift(s); e=e.parentElement; d++; }
    return p.join('>'); }
  window.__flickerObserver=new MutationObserver(function(list){
    F.mut+=list.length;
    list.forEach(function(m){
      var k=key(m.target);
      F.byTarget[k]=(F.byTarget[k]||0)+1;
      if(m.type==='attributes'){var a=m.attributeName||'?';F.byAttr[a]=(F.byAttr[a]||0)+1;}
      if(m.type==='characterData') F.chars++;
      F.added+=m.addedNodes?m.addedNodes.length:0;
      F.removed+=m.removedNodes?m.removedNodes.length:0;
    });
  });
  window.__flickerObserver.observe(document.body,{subtree:true,childList:true,attributes:true,characterData:true});
  try{ new PerformanceObserver(function(l){ l.getEntries().forEach(function(e){ if(!e.hadRecentInput){F.shift++;F.shiftScore+=e.value;} }); }).observe({type:'layout-shift',buffered:true}); }catch(e){}
  (function loop(){ F.frames++; window.__flickerRaf=requestAnimationFrame(loop); })();
  return 'observing';
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

sleep 21

ANSWER=$(run_js "(function(){try{
  var F=window.__flicker;
  if(window.__flickerObserver)window.__flickerObserver.disconnect();
  if(window.__flickerRaf)cancelAnimationFrame(window.__flickerRaf);
  var secs=(performance.now()-F.start)/1000;
  var top=Object.keys(F.byTarget).sort(function(a,b){return F.byTarget[b]-F.byTarget[a];}).slice(0,8)
    .map(function(k){return k+' x'+F.byTarget[k];});
  var anims=(document.getAnimations?document.getAnimations().length:-1);
  var animNames=(document.getAnimations?document.getAnimations().map(function(a){
    try{return (a.animationName||a.transitionProperty||'?')+'@'+(a.effect&&a.effect.target&&a.effect.target.className?String(a.effect.target.className).split(' ')[0]:'');}catch(e){return '?';}
  }).slice(0,8):[]);
  return JSON.stringify({seconds:Math.round(secs),mutations:F.mut,
    perSecond:Math.round(F.mut/secs*10)/10,chars:F.chars,added:F.added,removed:F.removed,
    attrs:F.byAttr,topTargets:top,layoutShifts:F.shift,
    layoutShiftScore:Math.round(F.shiftScore*1000)/1000,frames:F.frames,
    animations:anims,animationNames:animNames});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- و٢٠ ثانية تانية على شاشة القرآن، عشان نقارن ---"
run_js "(function(){try{var n=document.querySelector('[data-nav=\\"quran\\"]');if(n)n.click();return 'quran';}catch(e){return 'err';}})()" >/dev/null
sleep 4
run_js "(function(){try{
  window.__flicker={mut:0,byTarget:{},byAttr:{},chars:0,added:0,removed:0,shift:0,shiftScore:0,frames:0,start:performance.now()};
  var F=window.__flicker;
  window.__flickerObserver=new MutationObserver(function(list){ F.mut+=list.length;
    list.forEach(function(m){ if(m.type==='characterData')F.chars++; F.added+=m.addedNodes?m.addedNodes.length:0; }); });
  window.__flickerObserver.observe(document.body,{subtree:true,childList:true,attributes:true,characterData:true});
  (function loop(){ F.frames++; window.__flickerRaf=requestAnimationFrame(loop); })();
  return 'observing quran';
}catch(e){return 'err:'+e;}})()" >/dev/null
sleep 21
ANSWER=$(run_js "(function(){try{var F=window.__flicker;
  if(window.__flickerObserver)window.__flickerObserver.disconnect();
  if(window.__flickerRaf)cancelAnimationFrame(window.__flickerRaf);
  var secs=(performance.now()-F.start)/1000;
  return JSON.stringify({screen:'quran',seconds:Math.round(secs),mutations:F.mut,perSecond:Math.round(F.mut/secs*10)/10,chars:F.chars,added:F.added,frames:F.frames});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"


say ""
say "--- شرائح أوضاع القرآن: كل شريحة بتعمل إيه فعلًا ---"
run_js "(function(){try{var n=document.querySelector('[data-nav=\"quran\"]');if(n)n.click();return 'quran';}catch(e){return 'err';}})()" >/dev/null
sleep 4
for CHIP in "القرآن" "الاستماع" "وضع التعلم" "الأطفال" "المزيد"; do
  ANSWER=$(run_js "(function(){try{
    var chips=[].slice.call(document.querySelectorAll('button, [role=tab], .chip, .pill'));
    var hit=chips.filter(function(b){return (b.textContent||'').trim()==='$CHIP';});
    if(!hit.length){return JSON.stringify({chip:'$CHIP',found:0});}
    var before=document.body.innerHTML.length;
    var screenBefore=(typeof currentScreen!=='undefined'?currentScreen:'?');
    hit[0].click();
    var after=document.body.innerHTML.length;
    var screenAfter=(typeof currentScreen!=='undefined'?currentScreen:'?');
    return JSON.stringify({chip:'$CHIP',found:hit.length,before:before,after:after,
      changed:before!==after,screenBefore:screenBefore,screenAfter:screenAfter,
      action:hit[0].getAttribute('data-action')||''});
  }catch(e){return 'err:'+e;}})()")
  say "  $CHIP: ${ANSWER:-NO ANSWER}"
  sleep 2
done
adb exec-out screencap -p > screenshot-flicker-02-quran.png 2>/dev/null || true

say ""
say "--- زر الإيقاف في المصحف: موجود على الشاشة ولا لأ ---"
ANSWER=$(run_js "(function(){try{
  var stops=[].slice.call(document.querySelectorAll('[data-action=\"stop-quran-audio\"], [data-action=\"player-toggle\"], .rp-np-stop, .player-bar'));
  var visible=stops.filter(function(e){return e.getClientRects().length>0;});
  return JSON.stringify({screen:(typeof currentScreen!=='undefined'?currentScreen:'?'),
    stopControls:stops.length, visible:visible.length,
    tags:stops.map(function(e){return (e.getAttribute('data-action')||e.className||e.tagName);}).slice(0,6)});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- القبلة: موجودة في الصفحة ولا لأ ---"
ANSWER=$(run_js "(function(){try{
  var t=document.body.innerHTML;
  var hits=(t.match(/قبلة|بوصلة|qibla/gi)||[]).length;
  return JSON.stringify({qiblaMentions:hits, hasButton:[].slice.call(document.querySelectorAll('button')).filter(function(b){return /قبلة|بوصلة/.test(b.textContent||'');}).length});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "=== خلاص ==="
