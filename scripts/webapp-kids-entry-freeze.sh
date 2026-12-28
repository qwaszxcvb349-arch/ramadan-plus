#!/usr/bin/env bash
# وقفة وضع الأطفال — محاولة ٤: زي استخدام حقيقي.
#   ١. نقفل شيت «ندائيك إيه؟» الأول (تمام أو ×) ونستنى اختفاءه.
#   ٢. ندوس كارت «الأطفال» الكبير في شاشة القرآن، مش زرار شريط الأوضاع.
#   ٣. النبضة والخطّافات والبناء قبل أي دُسّة.
#   ٤. نسجّل كل مرشّح للكارت بوسومه وخصائصه عشان نعرف دُسنا على إيه.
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
say "--- البناء + الخطّافات + النبضة، وبعدها الشيت ثم الكارت ---"
adb logcat -c >/dev/null 2>&1 || true
say "  dispatch: $(run_js "(function(){try{
  function log(o){ try{console.log('KE '+o);}catch(e){} }
  function dsc(el){ if(!el) return 'null';
    return el.tagName+(el.getAttribute('data-qz')?('[data-qz='+el.getAttribute('data-qz')+']'):'')+
      (el.getAttribute('data-v')?('[data-v='+el.getAttribute('data-v')+']'):'')+
      (el.className?('.'+String(el.className).split(' ').slice(0,2).join('.')):'')+
      ' "'+String(el.textContent||'').trim().slice(0,24)+'"'; }
  var D=window.DKQuran; if(!D){ log('no-dk'); return 'no-dk'; }
  var b='?';
  try{ var x=new XMLHttpRequest(); x.open('GET','/',false); x.send();
       var m=String(x.responseText).match(/(1[0-9]{9})/g); b=m?m.slice(0,3).join(','):'none'; }
  catch(e){ b='err:'+e; }
  log('BUILD='+b);
  try{ var d=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'src');
    if(d&&d.set){ Object.defineProperty(HTMLMediaElement.prototype,'src',{configurable:true,get:d.get,
      set:function(v){ log('set-src '+String(v).slice(-46)); return d.set.call(this,v); }}); log('src-hooked'); } }catch(e){}
  try{ var op=HTMLMediaElement.prototype.play;
    HTMLMediaElement.prototype.play=function(){ log('play src='+String(this.currentSrc||this.src||'').slice(-38));
      return op.apply(this,arguments); }; log('play-hooked'); }catch(e){}
  try{ var st=window.stopSurahAudio;
    if(typeof st==='function'){ window.stopSurahAudio=function(){ log('stopSurahAudio'); return st.apply(this,arguments); }; log('stop-hooked'); }
    else log('no-stopSurahAudio'); }catch(e){}
  window.__hb=0;
  setInterval(function(){ window.__hb++; log('HB '+window.__hb); }, 500);
  setTimeout(function(){
    var all=[].slice.call(document.querySelectorAll('*'));
    var sheet=all.filter(function(e){ return /ندائيك/.test(e.textContent||'') && e.children.length<=6; }).pop();
    log('sheet-open='+!!sheet+(sheet?(' '+dsc(sheet)):''));
    var closed=false;
    if(sheet){
      var box=sheet; for(var i=0;i<4&&box.parentElement;i++) box=box.parentElement;
      var btns=[].slice.call(box.querySelectorAll('button,[role=\"button\"],div[onclick]'));
      log('sheet-buttons='+btns.map(dsc).join(' | ').slice(0,300));
      var ok=btns.filter(function(b){ return /تمام/.test(b.textContent||''); })[0] ||
             btns.filter(function(b){ return /×|✕|✖/.test(b.textContent||''); })[0] || btns[0];
      if(ok){ log('sheet-click '+dsc(ok)); ok.click(); closed=true; } else log('sheet-no-button');
    }
    var waited=0;
    var t=setInterval(function(){
      waited+=400;
      var still=[].slice.call(document.querySelectorAll('*')).some(function(e){ return /ندائيك/.test(e.textContent||'') && e.children.length<=6; });
      if(!still||waited>=4000){ clearInterval(t);
        log('SHEET-DONE closed='+closed+' stillThere='+still+' waited='+waited+' hb='+window.__hb);
        setTimeout(step2, 800);
      }
    }, 400);
  }, 1500);
  function step2(){
    var cands=[].slice.call(document.querySelectorAll('[data-qz],button,a,div[role=\"button\"]'))
      .filter(function(e){ return /الأطفال/.test(e.textContent||'') && e.offsetParent!==null; });
    log('kids-candidates='+cands.length+' :: '+cands.slice(0,4).map(dsc).join(' | ').slice(0,400));
    var card=cands.filter(function(e){ return !e.getAttribute('data-qz'); })[0] || cands[0];
    if(!card){ log('no-kids-card'); return; }
    log('PRE-CARD-CLICK hb='+window.__hb+' '+dsc(card));
    card.click();
    log('POST-CARD-CLICK mode='+D.state.mode+' hb='+window.__hb);
    setTimeout(function(){
      log('after-card mode='+D.state.mode+' reciter='+D.state.reciter+' playBtn='+!!document.querySelector('[data-qz=\"play\"]')+' hb='+window.__hb);
      var p=document.querySelector('[data-qz=\"play\"]');
      log('pre-play hb='+window.__hb+' playBtn='+!!p);
      if(p){ p.click(); log('PLAYCLICK'); } else { log('no-play'); }
      setTimeout(function(){ log('after5s hb='+window.__hb); },5000);
      setTimeout(function(){ log('after15s hb='+window.__hb); },15000);
    }, 3000);
  }
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

sleep 8
adb exec-out screencap -p > screenshot-ke-1-6s.png 2>/dev/null || true
sleep 12
adb exec-out screencap -p > screenshot-ke-2-18s.png 2>/dev/null || true
say "  md5: $(md5sum screenshot-ke-1-6s.png 2>/dev/null | cut -d' ' -f1) vs $(md5sum screenshot-ke-2-18s.png 2>/dev/null | cut -d' ' -f1)"
sleep 8

say ""
say "=== خطوط KE ==="
adb logcat -d -v time 2>/dev/null | grep -F 'KE ' | sed 's/.*KE //' | tee -a "$OUT" || true
say ""
say "=== آخر ٢٢ سطر ==="
adb logcat -d -v time 2>/dev/null | grep -F 'KE ' | tail -22 | tee -a "$OUT" || true
say ""
say "=== ANR / chromium / dialogs ==="
adb logcat -d 2>/dev/null | grep -Ei 'ANR in|FATAL|chromium.*(ERROR|WARN)|JsPrompt|JsAlert|onJsPrompt' | tail -12 | tee -a "$OUT" || true
say "  ping: $(run_js "(function(){return 'pong hb='+(window.__hb||'?')+' mode='+(window.DKQuran?DKQuran.state.mode:'?');})()")"
say "=== خلاص ==="
