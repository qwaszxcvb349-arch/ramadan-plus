#!/usr/bin/env bash
# قياس التجمّد على بناء الموقع الجديد (1798470661) من نسخة نضيفة.
# كاش التطبيق بيتمسح الأول عشان الصفحة تتحمّل من الشبكة مش من الكاش، وبنقرا
# رقم البناء من الصفحة نفسها قبل ما نقيس أي حاجة — لو مش 1798470661 بنقوله.
set -uo pipefail

PKG="com.ramadanplus.web"
WANT="${WANT_BUILD:-1798470661}"
OUT="evidence-newbuild-freeze.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

run_js() {
  local script="$1" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0; answer=""
  while [ "$waited" -lt 40 ]; do
    sleep 4; waited=$((waited + 4))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  echo "$answer"
}

wait_until() {
  local probe="$1" tries="${2:-6}" i=1 answer=""
  while [ "$i" -le "$tries" ]; do
    answer=$(run_js "$probe")
    case "$answer" in
      *'"ready":true'*) echo "$answer"; return 0 ;;
    esac
    i=$((i + 1)); sleep 2
  done
  echo "$answer"
}

say "--- نسخة نضيفة: مسح بيانات التطبيق ---"
adb shell pm clear "$PKG" 2>&1 | sed 's/^/  pm clear: /' | tee -a "$OUT"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30

say ""
say "--- رقم البناء اللي الصفحة شايلاه ---"
BUILD=$(run_js "(function(){try{
  var h=document.documentElement.innerHTML;
  var m=h.match(/بناء[^0-9]{0,60}([0-9]{6,})/);
  var c=(window.CONFIG&&(window.CONFIG.build||window.CONFIG.BUILD))||null;
  return JSON.stringify({fromPage:m?m[1]:null, fromConfig:c?String(c):null, title:document.title});
}catch(e){return 'err:'+e;}})()")
say "  build: ${BUILD:-NO ANSWER}"
case "$BUILD" in
  *"$WANT"*) say "  ✓ البناء هو $WANT" ;;
  *) say "  ✗ البناء مش $WANT (المطلوب $WANT) — هقيس برضه وهقول الرقم الحقيقي" ;;
esac

say ""
say "--- الجسر: موجود ولا لأ على التليفون ---"
say "  bridge: $(run_js "(function(){try{
  var R=window.RamadanApp, N=window.RPNative;
  return JSON.stringify({ramadanApp:typeof R, isApp:R&&R.isApp, keys:R?Object.keys(R).length:0,
    quranStart:R?typeof R.quranStart:'none', quranToggle:R?typeof R.quranToggle:'none',
    nextBatch:typeof window.RP_quranNextBatch, rpNative:typeof N,
    nativeQuranStart:(N?typeof N.quranStart:'none')});
}catch(e){return 'err:'+e;}})()")"

say ""
say "--- نفتح القرآن ونستنى الموديول ---"
say "  open: $(run_js "(function(){try{if(typeof showScreen==='function')showScreen('quran');return 'quran';}catch(e){return 'err:'+e;}})()")"
sleep 3
READY=$(wait_until "(function(){try{
  var m=document.querySelectorAll('[data-qz=\"mode\"]');
  return JSON.stringify({ready:m.length>0, modes:m.length, dk:!!window.DKQuran});
}catch(e){return 'err:'+e;}})()" 6)
say "  ready: ${READY:-NO ANSWER}"

say ""
say "--- نبضة + لفّ الجسر لو موجود + دُسّة على اسمع الآية ---"
adb logcat -c >/dev/null 2>&1 || true
say "  dispatch: $(run_js "(function(){try{
  function log(o){ try{console.log('NB '+o);}catch(e){} }
  var D=window.DKQuran; if(!D){ log('no-dk'); return 'no-dk'; }
  var R=window.RamadanApp;
  log('bridge quranStart='+(R?typeof R.quranStart:'none')+' nextBatch='+(typeof window.RP_quranNextBatch));
  var wrapped=[];
  ['quranStart','quranToggle','quranStop'].forEach(function(n){
    try{ var f=R&&R[n]; if(typeof f!=='function') return;
      R[n]=function(){ var a=arguments[0];
        log('ENTER bridge '+n+((a&&a.items)?(' items='+a.items.length+' win='+a.window):''));
        var r=f.apply(R,arguments); log('EXIT bridge '+n); return r; };
      wrapped.push(n);
    }catch(e){ log('wrap-err '+n+' '+e); }
  });
  log('wrapped='+(wrapped.join(',')||'none'));
  try{ var d=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'src');
    if(d&&d.set){ Object.defineProperty(HTMLMediaElement.prototype,'src',{configurable:true,get:d.get,
      set:function(v){ log('set-src '+String(v).slice(-46)); return d.set.call(this,v); }}); } }catch(e){}
  try{ var op=HTMLMediaElement.prototype.play;
    HTMLMediaElement.prototype.play=function(){ log('play src='+String(this.currentSrc||this.src||'').slice(-38));
      return op.apply(this,arguments); }; }catch(e){}
  document.addEventListener('click', function(ev){
    var t=ev.target&&ev.target.closest?ev.target.closest('[data-qz]'):null;
    log('CLICK '+(t?t.getAttribute('data-qz'):'none'));
  }, true);
  D.state.mode='kidsmap'; D.render();
  log('mode='+D.state.mode+' reciter='+D.state.reciter);
  window.__hb=0;
  setInterval(function(){ window.__hb++; log('HB '+window.__hb); }, 500);
  setTimeout(function(){
    var p=document.querySelector('[data-qz=\"play\"]');
    log('pre-play hb='+window.__hb+' playBtn='+!!p);
    if(p){ p.click(); log('PLAYCLICK'); } else { log('no-play'); }
    setTimeout(function(){ log('after5s hb='+window.__hb); },5000);
    setTimeout(function(){ log('after15s hb='+window.__hb); },15000);
  },4000);
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

sleep 7
adb exec-out screencap -p > screenshot-nb-1-6s.png 2>/dev/null || true
sleep 12
adb exec-out screencap -p > screenshot-nb-2-18s.png 2>/dev/null || true
say "  frames: screenshot-nb-1-6s.png , screenshot-nb-2-18s.png"
say "  md5: $(md5sum screenshot-nb-1-6s.png 2>/dev/null | cut -d' ' -f1) vs $(md5sum screenshot-nb-2-18s.png 2>/dev/null | cut -d' ' -f1)"
sleep 8

say ""
say "=== خطوط NB ==="
adb logcat -d -v time 2>/dev/null | grep -F 'NB ' | sed 's/.*NB //' | tee -a "$OUT" || true
say ""
say "=== آخر ١٥ سطر ==="
adb logcat -d -v time 2>/dev/null | grep -F 'NB ' | tail -15 | tee -a "$OUT" || true
say ""
say "=== ANR / chromium ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)' | tail -8 | tee -a "$OUT" || true
say "  ping: $(run_js "(function(){return 'pong hb='+(window.__hb||'?');})()")"
say "=== خلاص ==="
