#!/usr/bin/env bash
# هل التجمّد قبل جسر RamadanApp.quranStart ولا جوّه؟
# رن التتبع السابق: الدُسّة وصلت الصفحة (CLICK-CAPTURED play)، واتشغّل صوتان
# (سورة بالقارئ المفضّل + آية بالحصري المعلم)، وبعد آخر سطر مفيش أي نبضة.
# الجسر نفسه مكنش متلفّف، فمش عارفين هو اللي وقف ولا حاجة بعده. هنا بنلفّه.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-bridge-trace.txt"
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
  return JSON.stringify({ready:m.length>0, modes:m.length, dk:!!window.DKQuran, ra:typeof window.RamadanApp});
}catch(e){return 'err:'+e;}})()" 5)
say "  ready: ${READY:-NO ANSWER}"

say ""
say "--- نلفّ الجسر ونبضة، وبعد ٤ ثواني دُسّة ---"
adb logcat -c >/dev/null 2>&1 || true
say "  dispatch: $(run_js "(function(){try{
  function log(o){ try{console.log('BRIDGE '+o);}catch(e){} }
  var D=window.DKQuran; if(!D){ log('no-dk'); return 'no-dk'; }
  var R=window.RamadanApp;
  log('typeof='+(typeof R)+' isApp='+(R&&R.isApp)+' keys='+Object.keys(R||{}).length);
  try{ log('quranStart-type='+(R?typeof R.quranStart:'none')); }catch(e){ log('qs-type-err '+e); }
  try{ log('quranStart-src='+String(R&&R.quranStart).slice(0,90)); }catch(e){}
  var wrapped=[];
  ['quranStart','quranToggle','quranStop','quranSeek','quranNext','quranPrev','quranClose'].forEach(function(n){
    try{
      var f=R&&R[n]; if(typeof f!=='function') return;
      R[n]=function(){ var a=arguments[0];
        log('ENTER bridge '+n+((a&&a.items)?(' items='+a.items.length):''));
        var r=f.apply(R,arguments);
        log('EXIT bridge '+n+' -> '+String(r).slice(0,40));
        return r; };
      wrapped.push(n);
    }catch(e){ log('wrap-err '+n+' '+e); }
  });
  log('wrapped='+wrapped.join(','));
  try{ log('wrap-alive='+(String(R&&R.quranStart).indexOf('ENTER bridge')>0)); }catch(e){}
  D.state.mode='kidsmap'; D.render();
  log('mode='+D.state.mode+' reciter='+D.state.reciter);
  window.__hb=0;
  setInterval(function(){ window.__hb++; log('HB '+window.__hb); }, 500);
  setTimeout(function(){
    var p=document.querySelector('[data-qz=\"play\"]');
    log('pre-play hb='+window.__hb+' playBtn='+!!p);
    if(p){ p.click(); log('PLAYCLICK'); } else { log('no-play'); }
    log('post-click-sync hb='+window.__hb);
    setTimeout(function(){ log('after5s hb='+window.__hb); },5000);
    setTimeout(function(){ log('after15s hb='+window.__hb); },15000);
  },4000);
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

sleep 25
adb exec-out screencap -p > screenshot-bridge-1.png 2>/dev/null || true
say "  frame: screenshot-bridge-1.png"

say ""
say "=== خطوط BRIDGE ==="
adb logcat -d -v time 2>/dev/null | grep -F 'BRIDGE ' | sed 's/.*BRIDGE //' | tee -a "$OUT" || true
say ""
say "=== آخر ١٥ سطر بالترتيب ==="
adb logcat -d -v time 2>/dev/null | grep -F 'BRIDGE ' | tail -15 | tee -a "$OUT" || true
say ""
say "=== ANR / chromium ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)' | tail -8 | tee -a "$OUT" || true
say "  ping: $(run_js "(function(){return 'pong hb='+(window.__hb||'?');})()")"
say "=== خلاص ==="
