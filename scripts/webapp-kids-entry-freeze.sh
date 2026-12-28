#!/usr/bin/env bash
# وقفة التشغيل في وضع الأطفال — دخول من زرار الموقع نفسه، وتحديد بناء الصفحة.
#
# الرن اللي فات (52323634278) لسه متجمّد، بس كان فيه نقطتين مش سليمين:
#   ١. رقم البناء ماتقريش لا من الصفحة ولا من CONFIG، فمش متأكدين الصفحة كانت
#      1798470661.
#   ٢. دخلنا الأطفال بضبط DKQuran.state.mode='kidsmap' من بره، مش بالدُسّة على
#      زرار الموقع — فممكن نكون بنقيس مسار تاني غير اللي الباني صلّحه.
# هنا: بنقرا البناء بـfetch('/') وcaches.keys()، وبندخل بالدُسّة على زرار الوضع.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-kidsentry-freeze.txt"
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

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 28

say "--- نفتح القرآن ونستنى الموديول ---"
say "  open: $(run_js "(function(){try{if(typeof showScreen==='function')showScreen('quran');return 'quran';}catch(e){return 'err:'+e;}})()")"
sleep 3
READY=$(wait_until "(function(){try{
  var m=document.querySelectorAll('[data-qz=\"mode\"]');
  return JSON.stringify({ready:m.length>0, modes:m.length, dk:!!window.DKQuran});
}catch(e){return 'err:'+e;}})()" 6)
say "  ready: ${READY:-NO ANSWER}"

say ""
say "--- حمولة واحدة: بناء الصفحة + دخول الأطفال بالزرار + نبضة + دُسّة ---"
adb logcat -c >/dev/null 2>&1 || true
say "  dispatch: $(run_js "(function(){try{
  function log(o){ try{console.log('KE '+o);}catch(e){} }
  var D=window.DKQuran; if(!D){ log('no-dk'); return 'no-dk'; }
  try{ fetch('/').then(function(r){return r.text();}).then(function(t){
        var m=t.match(/(1[0-9]{9})/g); log('PAGEBUILD-html='+(m?m.slice(0,3).join(','):'none'));
      }).catch(function(e){ log('pagebuild-err '+e); }); }catch(e){ log('fetch-err '+e); }
  try{ if(window.caches&&caches.keys) caches.keys().then(function(k){ log('CACHES='+k.join('|').slice(0,200)); }); }catch(e){}
  var modes=[].slice.call(document.querySelectorAll('[data-qz=\"mode\"]')).map(function(e){return e.getAttribute('data-v');});
  log('mode-buttons='+modes.join(','));
  var kb=document.querySelector('[data-qz=\"mode\"][data-v=\"kidsmap\"]');
  log('kidsBtn='+!!kb);
  if(kb){ kb.click(); log('KIDS-CLICKED'); } else { log('no-kids-btn'); }
  setTimeout(function(){
    var st=D.state;
    log('after-kids mode='+st.mode+' reciter='+st.reciter+' playBtn='+!!document.querySelector('[data-qz=\"play\"]'));
    try{ var d=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'src');
      if(d&&d.set){ Object.defineProperty(HTMLMediaElement.prototype,'src',{configurable:true,get:d.get,
        set:function(v){ log('set-src '+String(v).slice(-46)); return d.set.call(this,v); }}); } }catch(e){}
    try{ var op=HTMLMediaElement.prototype.play;
      HTMLMediaElement.prototype.play=function(){ log('play src='+String(this.currentSrc||this.src||'').slice(-38));
        return op.apply(this,arguments); }; }catch(e){}
    window.__hb=0;
    setInterval(function(){ window.__hb++; log('HB '+window.__hb); }, 500);
    setTimeout(function(){
      var p=document.querySelector('[data-qz=\"play\"]');
      log('pre-play hb='+window.__hb+' playBtn='+!!p+' mode='+D.state.mode);
      if(p){ p.click(); log('PLAYCLICK'); } else { log('no-play'); }
      setTimeout(function(){ log('after5s hb='+window.__hb); },5000);
      setTimeout(function(){ log('after15s hb='+window.__hb); },15000);
    }, 3000);
  }, 2500);
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

sleep 7
adb exec-out screencap -p > screenshot-ke-1-6s.png 2>/dev/null || true
sleep 12
adb exec-out screencap -p > screenshot-ke-2-18s.png 2>/dev/null || true
say "  md5: $(md5sum screenshot-ke-1-6s.png 2>/dev/null | cut -d' ' -f1) vs $(md5sum screenshot-ke-2-18s.png 2>/dev/null | cut -d' ' -f1)"
sleep 8

say ""
say "=== خطوط KE ==="
adb logcat -d -v time 2>/dev/null | grep -F 'KE ' | sed 's/.*KE //' | tee -a "$OUT" || true
say ""
say "=== آخر ١٦ سطر ==="
adb logcat -d -v time 2>/dev/null | grep -F 'KE ' | tail -16 | tee -a "$OUT" || true
say ""
say "=== ANR / chromium ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)' | tail -8 | tee -a "$OUT" || true
say "  ping: $(run_js "(function(){return 'pong hb='+(window.__hb||'?')+' mode='+(window.DKQuran?DKQuran.state.mode:'?');})()")"
say "=== خلاص ==="
