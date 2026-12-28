#!/usr/bin/env bash
# وقفة التشغيل: نجيب آخر خطوة اشتغلت جوّه الصفحة قبل ما تتجمّد.
#
# الرن اللي فات أثبت إن الـmain thread بيتجمّد عند الدُسّة (النبضة وقفت،
# والصورتين متطابقتين بالبايت، ومفيش ANR). هنا بنلفّ الدوال اللي بتشتغل في
# مسار التشغيل بحيث تسجّل قبل ما تنفّذ، فآخر سطر بيقولنا وقفت فين بالظبط.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-play-trace.txt"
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
say "--- حمولة واحدة: نلفّ مسار التشغيل، نبضة، وبعد ٤ ثواني دُسّة ---"
adb logcat -c >/dev/null 2>&1 || true
say "  dispatch: $(run_js "(function(){try{
  function log(o){ try{console.log('TRACE '+o);}catch(e){} }
  var D=window.DKQuran; if(!D){ log('no-dk'); return 'no-dk'; }
  var st=D.state;
  st.mode='kidsmap'; D.render();
  log('mode='+st.mode+' reciter='+st.reciter);
  document.addEventListener('click', function(ev){
    var t=ev.target&&ev.target.closest?ev.target.closest('[data-qz]'):null;
    log('CLICK-CAPTURED '+(t?t.getAttribute('data-qz'):'none'));
  }, true);
  window.__hb=0;
  setInterval(function(){ window.__hb++; log('HB '+window.__hb); }, 500);
  try{
    var d=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'src');
    if(d&&d.set){ Object.defineProperty(HTMLMediaElement.prototype,'src',{configurable:true,get:d.get,
      set:function(v){ log('ENTER set-src '+String(v).slice(-48)); return d.set.call(this,v); }}); log('src-hooked'); }
    else log('src-no-descriptor');
  }catch(e){ log('src-hook-err '+e); }
  try{
    var op=HTMLMediaElement.prototype.play;
    HTMLMediaElement.prototype.play=function(){
      log('ENTER play rs='+this.readyState+' src='+String(this.currentSrc||this.src||'').slice(-40));
      var p; try{ p=op.apply(this,arguments); }catch(e){ log('play-threw '+e); throw e; }
      try{ if(p&&p.then) p.then(function(){log('play-resolved');}).catch(function(err){log('play-rejected '+err);}); }catch(e){}
      return p;
    };
    var oq=HTMLMediaElement.prototype.pause;
    HTMLMediaElement.prototype.pause=function(){ log('ENTER pause'); return oq.apply(this,arguments); };
    log('media-hooked');
  }catch(e){ log('media-hook-err '+e); }
  try{
    var of=window.fetch; window.fetch=function(u){ log('ENTER fetch '+String(u).slice(0,70)); return of.apply(this,arguments); };
    var ox=XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open=function(m,u){ log('ENTER xhr '+String(u).slice(0,70)); return ox.apply(this,arguments); };
    log('net-hooked');
  }catch(e){ log('net-hook-err '+e); }
  try{ if(D.url){ var ou=D.url; D.url=function(){ log('ENTER ayahUrl'); return ou.apply(this,arguments); }; log('url-hooked'); } }catch(e){ log('url-hook-err '+e); }
  setTimeout(function(){
    var p=document.querySelector('[data-qz=\"play\"]');
    log('pre-play hb='+window.__hb+' playBtn='+!!p);
    if(p){ p.click(); log('PLAYCLICK'); } else { log('no-play'); }
    setTimeout(function(){ log('after5s hb='+window.__hb); },5000);
    setTimeout(function(){ log('after15s hb='+window.__hb); },15000);
  },4000);
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

sleep 25
adb exec-out screencap -p > screenshot-trace-1.png 2>/dev/null || true
say "  frame: screenshot-trace-1.png"

say ""
say "=== خطوط TRACE (بالتوقيت، مكرّرة زي ما هي) ==="
adb logcat -d -v time 2>/dev/null | grep -F 'TRACE ' | sed 's/.*TRACE //' | tee -a "$OUT" || true
say ""
say "=== آخر ١٢ سطر قبل التجمّد ==="
adb logcat -d -v time 2>/dev/null | grep -F 'TRACE ' | tail -12 | tee -a "$OUT" || true
say ""
say "=== ANR / chromium errors ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)' | tail -10 | tee -a "$OUT" || true
say "  ping: $(run_js "(function(){return 'pong hb='+(window.__hb||'?');})()")"
say "=== خلاص ==="
