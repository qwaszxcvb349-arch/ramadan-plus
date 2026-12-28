#!/usr/bin/env bash
# وقفة الـJS عند «اسمع الآية»: الصفحة بتتجمد ولا الجسر بيفصل؟
#
# بنحقن نبضة setInterval كل نص ثانية بتكتب في console (اللي بيطلع في logcat
# تحت chromium — اتأكدنا إنه بيوصل). لو النبض وقف عند الدُسّة → الـmain thread
# متجمّد. لو النبض كمل والـevaluateJavascript بس اللي مبقاش يرد → الجسر.
# وكمان بنسجّل أحداث عنصر الصوت وlongtask، عشان نعرف أول حاجة بتحصل بعد الدُسّة.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-freeze-probe.txt"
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

wait_until() {
  local probe="$1" tries="${2:-5}" i=1 answer=""
  while [ "$i" -le "$tries" ]; do
    answer=$(run_js "$probe")
    case "$answer" in
      *'"ready":true'*) echo "$answer"; return 0 ;;
    esac
    i=$((i + 1)); sleep 2
  done
  echo "$answer"
}

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25

say "--- نفتح القرآن ونستنى الموديول ---"
say "  open: $(run_js "(function(){try{if(typeof showScreen==='function')showScreen('quran');return 'quran';}catch(e){return 'err:'+e;}})()")"
sleep 3
READY=$(wait_until "(function(){try{
  var m=document.querySelectorAll('[data-qz=\"mode\"]');
  return JSON.stringify({ready:m.length>0, modes:m.length, dk:!!window.DKQuran});
}catch(e){return 'err:'+e;}})()" 5)
say "  ready: ${READY:-NO ANSWER}"

say ""
say "--- حمولة واحدة: نبضة + longtask + أحداث الصوت، وبعد ٤ ثواني دُسّة على اسمع الآية ---"
adb logcat -c >/dev/null 2>&1 || true
say "  dispatch: $(run_js "(function(){try{
  function log(o){ try{console.log('FREEZEPROBE '+o);}catch(e){} }
  var D=window.DKQuran; if(!D){ log('no-dk'); return 'no-dk'; }
  var st=D.state;
  st.mode='kidsmap'; D.render();
  log('mode='+st.mode+' reciter='+st.reciter+' audios='+document.querySelectorAll('audio').length);
  window.__hb=0;
  window.__hbT=setInterval(function(){ window.__hb++; log('HB '+window.__hb+' now='+Math.round(performance.now())); }, 500);
  try{ new PerformanceObserver(function(l){ l.getEntries().forEach(function(e){ log('LONGTASK '+Math.round(e.duration)); }); })
        .observe({entryTypes:['longtask']}); log('longtask-ok'); }
  catch(e){ log('longtask-err '+e); }
  function hook(a){ if(a.__h) return; a.__h=1;
    ['playing','waiting','stalled','suspend','error','loadedmetadata','durationchange','pause','emptied','progress']
      .forEach(function(t){ a.addEventListener(t,function(){
        log('AUDIO '+t+' rs='+a.readyState+' t='+Math.round((a.currentTime||0)*10)/10+' src='+String(a.currentSrc||a.src||'').slice(-40));
      }); });
  }
  var a0=document.querySelector('audio'); if(a0){ hook(a0); log('hooked-existing'); }
  try{ new MutationObserver(function(){ var a=document.querySelector('audio'); if(a&&!a.__h){ hook(a); log('hooked-new'); } })
        .observe(document.body,{childList:true,subtree:true}); }catch(e){}
  setTimeout(function(){
    var p=document.querySelector('[data-qz=\"play\"]');
    log('pre-play hb='+window.__hb+' playBtn='+!!p+' reciter='+st.reciter+' raw='+String(localStorage.getItem('rp-quran-v2')).slice(0,70));
    if(p){ p.click(); log('PLAYCLICK'); } else { log('no-play'); }
    setTimeout(function(){ log('after5s hb='+window.__hb+' reciter='+st.reciter+' raw='+String(localStorage.getItem('rp-quran-v2')).slice(0,70)); },5000);
    setTimeout(function(){ log('after15s hb='+window.__hb); },15000);
    setTimeout(function(){ log('after25s hb='+window.__hb); },25000);
  },4000);
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

sleep 6
adb exec-out screencap -p > screenshot-freeze-1-play.png 2>/dev/null || true
say "  frame @6s: screenshot-freeze-1-play.png"
sleep 12
adb exec-out screencap -p > screenshot-freeze-2-18s.png 2>/dev/null || true
say "  frame @18s: screenshot-freeze-2-18s.png"
sleep 18

say ""
say "=== خطوط FREEZEPROBE (بالتوقيت) ==="
adb logcat -d -v time 2>/dev/null | grep -F 'FREEZEPROBE' | sed 's/.*FREEZEPROBE /  /' | tee -a "$OUT" || true
say ""
say "=== تحليل: النبض قبل وبعد الدُسّة ==="
adb logcat -d -v time 2>/dev/null | grep -F 'FREEZEPROBE' > /tmp/fz.txt || true
python3 - <<'PY' | tee -a "$OUT"
import re
lines=open('/tmp/fz.txt',errors='ignore').read().splitlines()
rows=[]
for L in lines:
    m=re.search(r'^(\d\d-\d\d)\s+(\d\d:\d\d:\d\d\.\d+).*FREEZEPROBE (.*)$', L)
    if m: rows.append((m.group(2), m.group(3)))
if not rows:
    print('  مفيش سطور FREEZEPROBE خالص — النبضة ماتحقنتش')
else:
    hb=[t for t,s in rows if s.startswith('HB ')]
    click=[t for t,s in rows if s=='PLAYCLICK']
    print(f'  HB lines: {len(hb)} | first={hb[0] if hb else "-"} last={hb[-1] if hb else "-"}')
    print(f'  PLAYCLICK: {click[0] if click else "مفيش"}')
    if hb and click:
        before=[t for t in hb if t<=click[0]]
        after=[t for t in hb if t>click[0]]
        print(f'  HB before click: {len(before)} (last {before[-1] if before else "-"})')
        print(f'  HB after click:  {len(after)} (first {after[0] if after else "-"})')
        if not after:
            print('  => النبض وقف عند الدُسّة: الـmain thread متجمّد')
        else:
            print('  => النبض كمّل بعد الدُسّة: الـmain thread شغال، يبقى الجسر هو اللي فصل')
    others=[s for t,s in rows if not s.startswith('HB ')]
    print('  غير النبض:')
    for s in others[:40]: print('    '+s)
PY

say ""
say "=== أي ANR / WebView / chromium errors ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)|WebViewFactory' | tail -15 | tee -a "$OUT" || true
say ""
say "=== هل الحقن رد تاني بعد كل ده؟ ==="
say "  ping: $(run_js "(function(){return 'pong hb='+(window.__hb||'?');})()")"
say ""
say "=== خلاص ==="
