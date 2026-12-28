#!/usr/bin/env bash
# وقفة التشغيل في وضع الأطفال — محاولة ٣.
#
# محاولة ٢ (52329535649 و52327816460) وقفت عند الدُسّة على زرار الوضع:
#   mode-buttons=read,kidsmap,audio,adultpage,learn → kidsBtn=true → KIDS-CLICKED
#   وبعدها ولا سطر، ولا رجع جواب الحقن نفسه. يعني التجمّد حصل جوّه دالة الدُسّة،
#   قبل ما أركّب خطّافات set-src/play وقبل النبضة (كانوا متأخّرين ٢.٥ ثانية).
#   والصورتين مختلفين بس في ساعة شريط الحالة (٣:٥٧ → ٣:٥٨)، الشاشة نفسها ثابتة.
# هنا: النبضة والخطّافات والبناء بيتقروا **قبل** الدُسّة، وبنقول إذا كان
# click() رجع ولا لأ.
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
say "--- البناء + نبضة + خطّافات، كلهم قبل الدُسّة ---"
adb logcat -c >/dev/null 2>&1 || true
say "  dispatch: $(run_js "(function(){try{
  function log(o){ try{console.log('KE '+o);}catch(e){} }
  var D=window.DKQuran; if(!D){ log('no-dk'); return 'no-dk'; }
  var b='?';
  try{ var x=new XMLHttpRequest(); x.open('GET','/',false); x.send(); var m=String(x.responseText).match(/(1[0-9]{9})/g); b=m?m.slice(0,3).join(','):'none'; }
  catch(e){ b='err:'+e; }
  log('BUILD='+b);
  log('sheet='+!!document.querySelector('.rp-sheet,.sheet,[data-sheet]'));
  try{ var d=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'src');
    if(d&&d.set){ Object.defineProperty(HTMLMediaElement.prototype,'src',{configurable:true,get:d.get,
      set:function(v){ log('set-src '+String(v).slice(-46)); return d.set.call(this,v); }}); log('src-hooked'); } }catch(e){ log('src-err '+e); }
  try{ var op=HTMLMediaElement.prototype.play;
    HTMLMediaElement.prototype.play=function(){ log('play src='+String(this.currentSrc||this.src||'').slice(-38));
      return op.apply(this,arguments); }; log('play-hooked'); }catch(e){ log('play-err '+e); }
  try{ var st=window.stopSurahAudio; window.stopSurahAudio=function(){ log('stopSurahAudio called'); return st.apply(this,arguments); }; log('stop-hooked'); }catch(e){}
  window.__hb=0;
  setInterval(function(){ window.__hb++; log('HB '+window.__hb); }, 500);
  setTimeout(function(){
    log('PRE-KIDS-CLICK hb='+window.__hb+' mode='+D.state.mode);
    var kb=document.querySelector('[data-qz=\"mode\"][data-v=\"kidsmap\"]');
    if(!kb){ log('no-kids-btn'); return; }
    kb.click();
    log('POST-KIDS-CLICK mode='+D.state.mode+' hb='+window.__hb);
    setTimeout(function(){
      log('after-kids mode='+D.state.mode+' reciter='+D.state.reciter+' playBtn='+!!document.querySelector('[data-qz=\"play\"]')+' hb='+window.__hb);
      var p=document.querySelector('[data-qz=\"play\"]');
      log('pre-play hb='+window.__hb+' playBtn='+!!p);
      if(p){ p.click(); log('PLAYCLICK'); } else { log('no-play'); }
      setTimeout(function(){ log('after5s hb='+window.__hb); },5000);
      setTimeout(function(){ log('after15s hb='+window.__hb); },15000);
    }, 3000);
  }, 2000);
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
say "=== آخر ٢٠ سطر ==="
adb logcat -d -v time 2>/dev/null | grep -F 'KE ' | tail -20 | tee -a "$OUT" || true
say ""
say "=== ANR / chromium / dialogs ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)|JsPrompt|JsAlert|JsConfirm|onJsPrompt' | tail -12 | tee -a "$OUT" || true
say "  ping: $(run_js "(function(){return 'pong hb='+(window.__hb||'?')+' mode='+(window.DKQuran?DKQuran.state.mode:'?');})()")"
say "=== خلاص ==="
