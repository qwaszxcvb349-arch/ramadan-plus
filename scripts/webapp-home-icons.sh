#!/usr/bin/env bash
# How many icons the home screen really draws, counted inside the app rather than in a browser.
#
# Every icon count sent to Ahmed so far came from a browser on a clean profile. He is looking at the
# app on his phone, and he says one shape is showing and it is broken - which is what the identical
# circles looked like before 2.1.53. So this counts in the app's own WebView, on the same page the
# phone draws, and photographs the screen beside the number.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-home-icons.txt"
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

say "=== أيقونات الرئيسية، من جوه التطبيق ==="
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
adb exec-out screencap -p > screenshot-home-icons-01-home.png
say "  frame: screenshot-home-icons-01-home.png"

say ""
say "--- على الرئيسية أولًا ---"
ANSWER=$(run_js "(function(){try{
  var nav=document.querySelector('[data-nav=\"home\"]')||document.querySelector('[data-screen=\"home\"]')||document.querySelector('[data-action=\"go-home\"]');
  if(nav){nav.click();return 'clicked home';}
  return 'no home button: '+(typeof currentScreen!=='undefined'?currentScreen:'?');
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 4

say ""
say "--- كل الأيقونات الظاهرة على الشاشة اللي مفتوحة ---"
ANSWER=$(run_js "(function(){try{
  var all=[].slice.call(document.querySelectorAll('svg'));
  var svgs=all.filter(function(s){return s.getClientRects().length>0;});
  var sig={};
  svgs.forEach(function(s){var h=(s.innerHTML||'').replace(/\\s+/g,'');sig[h]=(sig[h]||0)+1;});
  var keys=Object.keys(sig);
  var counts=keys.map(function(k){return sig[k];}).sort(function(a,b){return b-a;});
  var where=svgs.map(function(s){
    var p=s.closest('[data-action]');
    return p?(p.getAttribute('data-action')||''):'';
  });
  var byAction={};
  where.forEach(function(a){byAction[a]=(byAction[a]||0)+1;});
  return JSON.stringify({screen:(typeof currentScreen!=='undefined'?currentScreen:'?'),
    allSvgs:all.length, onScreen:svgs.length, distinct:keys.length, counts:counts, byAction:byAction});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- أيقونات صفوف الصلوات الخمس (اللي كانت كلها دايرة فاضية قبل 2.1.53) ---"
ANSWER=$(run_js "(function(){try{
  var rows=[].slice.call(document.querySelectorAll('[data-action=\"toggle-prayer\"]')).filter(function(r){return r.getClientRects().length>0;});
  var out=rows.map(function(r){
    var s=r.querySelector('svg');
    return {key:r.getAttribute('data-key')||'?', icon:(s?(s.innerHTML||'').replace(/\\s+/g,'').length:0),
      tag:(s?('svg'):(r.querySelector('img')?'img':'none'))};
  });
  return JSON.stringify({rows:rows.length, detail:out});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- وكل صفحة: كام أيقونة وكام شكل ---"
for SCREEN in home quran adhkar more; do
  ANSWER=$(run_js "(function(){try{
    var nav=document.querySelector('[data-screen=\"$SCREEN\"]')||document.querySelector('[data-nav=\"$SCREEN\"]');
    if(nav){nav.click();}
    return 'clicked $SCREEN';}catch(e){return 'err:'+e;}})()")
  sleep 3
  ANSWER=$(run_js "(function(){try{
    var svgs=[].slice.call(document.querySelectorAll('svg'));
    var sig={};
    svgs.forEach(function(s){var h=(s.innerHTML||'').replace(/\\s+/g,'');sig[h]=(sig[h]||0)+1;});
    return JSON.stringify({screen:'$SCREEN', svgs:svgs.length, distinct:Object.keys(sig).length});
  }catch(e){return 'err:'+e;}})()")
  say "  $SCREEN: ${ANSWER:-NO ANSWER}"
  adb exec-out screencap -p > "screenshot-home-icons-$SCREEN.png" 2>/dev/null || true
done

say ""
say "=== خلاص ==="
