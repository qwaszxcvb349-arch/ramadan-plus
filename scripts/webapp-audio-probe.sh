#!/usr/bin/env bash
# بندين على شاشة الاستماع/الأطفال، بالقياس مش بالعين:
#   ٧٨ — الدُسّة على شريط التقدّم بتغيّر currentTime؟
#   القارئ — وضع الأطفال بيقرا بالحصري من غير ما يغيّر تفضيل المستخدم؟
#
# الدرس من الرنات اللي فاتت: موديول القرآن بيتحمّل بعد ما الشاشة تفتح، فأي نداء
# قبل ما يجهز بيرجع فاضي. عشان كده كل خطوة بتستنى شرطها (عناصر الأوضاع موجودة،
# الشريط موجود، المدة رقم حقيقي) وبتطبع اللي شافته لو الشرط ماجاش.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-audio-probe.txt"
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

# بيسأل نفس السؤال لحد ما الشرط يتحقق أو المحاولات تخلص، ويرجع آخر إجابة
wait_until() {
  local probe="$1" tries="${2:-5}" i=1 answer=""
  while [ "$i" -le "$tries" ]; do
    answer=$(run_js "$probe")
    case "$answer" in
      *'"ready":true'*) echo "$answer"; return 0 ;;
    esac
    i=$((i + 1))
    sleep 2
  done
  echo "$answer"
}

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25

say "=== القياس ١: القارئ المحفوظ قبل أي حاجة ==="
ANSWER=$(run_js "(function(){try{
  var raw=localStorage.getItem('rp-quran-v2');
  var pref=null; try{pref=JSON.parse(raw||'{}').reciter||null;}catch(e){}
  return JSON.stringify({ready:true, stored:raw?raw.slice(0,160):null, reciterPref:pref,
    kidsReciter:(window.DKQuran&&DKQuran.state)?DKQuran.state.reciter:null});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- نفتح القرآن ونستنى الموديول يجهز ---"
ANSWER=$(run_js "(function(){try{if(typeof showScreen==='function')showScreen('quran');return 'quran';}catch(e){return 'err:'+e;}})()")
say "  open: ${ANSWER:-NO ANSWER}"
sleep 3
ANSWER=$(wait_until "(function(){try{
  var modes=document.querySelectorAll('[data-qz=\"mode\"]');
  return JSON.stringify({ready:modes.length>0, modes:modes.length, dk:!!window.DKQuran, mode:window.DKQuran?DKQuran.state.mode:'?'});
}catch(e){return 'err:'+e;}})()" 5)
say "  ready: ${ANSWER:-NO ANSWER}"

say ""
say "=== القياس ٢ (بند ٧٨): وضع الاستماع وشريط التقدّم ==="
ANSWER=$(run_js "(function(){try{
  if(!window.DKQuran) return 'no DKQuran';
  DKQuran.state.mode='audio'; DKQuran.render();
  return 'mode='+DKQuran.state.mode;
}catch(e){return 'err:'+e;}})()")
say "  mode: ${ANSWER:-NO ANSWER}"
sleep 4
ANSWER=$(wait_until "(function(){try{
  var bar=document.querySelector('[data-qz=\"seek\"]');
  return JSON.stringify({ready:!!bar, bar:!!bar, mode:window.DKQuran?DKQuran.state.mode:'?'});
}catch(e){return 'err:'+e;}})()" 4)
say "  bar: ${ANSWER:-NO ANSWER}"

ANSWER=$(run_js "(function(){try{
  var p=document.querySelector('[data-qz=\"play\"]');
  if(p){p.click(); return 'play clicked';}
  return 'no play button';
}catch(e){return 'err:'+e;}})()")
say "  play: ${ANSWER:-NO ANSWER}"

ANSWER=$(wait_until "(function(){try{
  var a=document.querySelector('audio');
  var d=a?Number(a.duration):0;
  return JSON.stringify({ready:isFinite(d)&&d>0, duration:Math.round(d||0), t:a?Math.round((a.currentTime||0)*10)/10:null});
}catch(e){return 'err:'+e;}})()" 6)
say "  audio: ${ANSWER:-NO ANSWER}"

for RATIO in 0.2 0.5 0.8; do
  ANSWER=$(run_js "(function(){try{
    var bar=document.querySelector('[data-qz=\"seek\"]'), a=document.querySelector('audio');
    if(!bar||!a) return JSON.stringify({bar:!!bar, audio:!!a});
    if(!isFinite(a.duration)||a.duration<=0) return JSON.stringify({ready:false,duration:a.duration});
    var r=bar.getBoundingClientRect(), want=$RATIO;
    var before=Math.round((a.currentTime||0)*10)/10;
    bar.dispatchEvent(new MouseEvent('click',{bubbles:true,clientX:r.left+r.width*want,clientY:r.top+r.height/2}));
    var after=Math.round((a.currentTime||0)*10)/10;
    return JSON.stringify({want:want, before:before, after:after,
      expected:Math.round(a.duration*want*10)/10, duration:Math.round(a.duration||0),
      uiClock:(document.getElementById('qz-t-cur')||{}).textContent||'',
      uiFill:(document.getElementById('qz-seek-i')||{style:{}}).style.width||''});
  }catch(e){return 'err:'+e;}})()")
  say "  tap@$RATIO: ${ANSWER:-NO ANSWER}"
  sleep 2
done
adb exec-out screencap -p > screenshot-audioprobe-1-seek.png 2>/dev/null || true

say ""
say "=== القياس ٣: وضع الأطفال والقارئ ==="
ANSWER=$(run_js "(function(){try{
  var b=document.querySelector('[data-qz=\"mode\"][data-v=\"kidsmap\"]');
  if(b){b.click(); return 'kidsmap clicked';}
  return JSON.stringify({clicked:false, modes:[].slice.call(document.querySelectorAll('[data-qz=\"mode\"]')).map(function(x){return x.getAttribute('data-v');})});
}catch(e){return 'err:'+e;}})()")
say "  kidsmap: ${ANSWER:-NO ANSWER}"
sleep 5
ANSWER=$(run_js "(function(){try{
  var st=window.DKQuran?DKQuran.state:null;
  return JSON.stringify({ready:!!st, mode:st?st.mode:'?', reciter:st?st.reciter:'?',
    stored:(localStorage.getItem('rp-quran-v2')||'').slice(0,160)});
}catch(e){return 'err:'+e;}})()")
say "  state: ${ANSWER:-NO ANSWER}"

ANSWER=$(run_js "(function(){try{
  var p=document.querySelector('[data-qz=\"play\"]');
  if(p){p.click(); return 'play clicked in kids';}
  return 'no play button';
}catch(e){return 'err:'+e;}})()")
say "  play(kids): ${ANSWER:-NO ANSWER}"
sleep 6
ANSWER=$(run_js "(function(){try{
  var a=document.querySelector('audio');
  return JSON.stringify({src:(a?(a.currentSrc||a.src||''):'').split('/').pop(),
    playing:a?!a.paused:null, duration:a?Math.round(a.duration||0):null,
    reciter:(window.DKQuran?DKQuran.state.reciter:'?'),
    stored:(localStorage.getItem('rp-quran-v2')||'').slice(0,160)});
}catch(e){return 'err:'+e;}})()")
say "  after(kids): ${ANSWER:-NO ANSWER}"
adb exec-out screencap -p > screenshot-audioprobe-2-kids.png 2>/dev/null || true

say ""
say "=== القياس ٤: بعد الرجوع، القارئ في الإعدادات ==="
ANSWER=$(run_js "(function(){try{
  if(typeof showScreen==='function') showScreen('account');
  return 'account';
}catch(e){return 'err:'+e;}})()")
say "  open settings: ${ANSWER:-NO ANSWER}"
sleep 4
ANSWER=$(run_js "(function(){try{
  var rows=[].slice.call(document.querySelectorAll('*')).filter(function(e){return /القارئ/.test(e.textContent||'')&&e.children.length<=3;});
  var t=rows.length?rows[rows.length-1].textContent.trim().slice(0,80):'';
  return JSON.stringify({ready:rows.length>0, reciterRow:t,
    reciterPref:(window.DKQuran?DKQuran.state.reciter:'?'),
    stored:(localStorage.getItem('rp-quran-v2')||'').slice(0,160)});
}catch(e){return 'err:'+e;}})()")
say "  settings: ${ANSWER:-NO ANSWER}"
adb exec-out screencap -p > screenshot-audioprobe-3-settings.png 2>/dev/null || true

say ""
say "=== خلاص ==="
