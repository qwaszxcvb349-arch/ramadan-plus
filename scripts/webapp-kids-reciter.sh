#!/usr/bin/env bash
# القارئ في وضع الأطفال — محاولة ٢.
# الرن الأول: الـconsole وصل (١٢ سطر) والحمولة اشتغلت لحد play، لكن
#   (أ) مفيش كروت سور اتلقت ([data-qz="kids-open"] = 0)
#   (ب) بعد play الـtimers وقفت (نفس سكوت الحقن، بس المرة دي مسكنا اللحظة).
# فالمرة دي: نجيب جرد الـ[data-qz] الموجود في وضع الأطفال، ونقرا المخزّن
# متزامنًا بعد الدخول للسورة (قبل أي تشغيل)، ونأجل التشغيل لآخر خطوة.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-kids-reciter.txt"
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
  return JSON.stringify({ready:m.length>0, modes:m.length, dk:!!window.DKQuran,
    build:(window.SITE_BUILD||document.querySelector('meta[name=build]')||{}).content||null});
}catch(e){return 'err:'+e;}})()" 5)
say "  ready: ${READY:-NO ANSWER}"

say ""
say "--- حمولة واحدة: مخزّن → أطفال → جرد العناصر → فتح سورة → مخزّن → تشغيل ---"
say "  dispatch: $(run_js "(function(){try{
  var K=[]; function log(o){ K.push(o); try{console.log('KIDSPROBE '+JSON.stringify(o));}catch(e){} }
  window.__kidProbe=K;
  var D=window.DKQuran, st=D?D.state:null;
  log({step:'before', reciter:st?st.reciter:'?', raw:localStorage.getItem('rp-quran-v2'),
       hasData:!!(D&&D.data), dataKeys:(D&&D.data)?Object.keys(D.data).slice(0,6):null});
  if(!D){ log({step:'no-dk'}); return 'dispatched-no-dk'; }
  setTimeout(function(){
    try{ st.mode='kidsmap'; D.render(); log({step:'kidsmap', mode:st.mode}); }
    catch(e){ log({step:'kidsmap-err', e:''+e}); }
    setTimeout(function(){
      try{
        var all=[].slice.call(document.querySelectorAll('[data-qz]'));
        var acts={}; all.forEach(function(e){ var a=e.getAttribute('data-qz'); acts[a]=(acts[a]||0)+1; });
        log({step:'inventory', n:all.length, acts:acts,
             hostLen:(document.querySelector('#qz-kids')||document.querySelector('[data-qz=\"kidsmap\"]')||{innerHTML:''}).innerHTML.length,
             bodyKids:(document.body.innerHTML.match(/qz-bubble/g)||[]).length});
      }catch(e){ log({step:'inv-err', e:''+e}); }
      setTimeout(function(){
        try{
          var cards=document.querySelectorAll('[data-qz=\"kids-open\"]');
          log({step:'cards', n:cards.length});
          if(cards.length){
            var c=cards[0];
            log({step:'clicking', v:c.getAttribute('data-v'), txt:(c.textContent||'').trim().slice(0,30)});
            c.click();
            log({step:'after-open-sync', mode:st.mode, surah:st.surah, reciter:st.reciter,
                 raw:localStorage.getItem('rp-quran-v2')});
            setTimeout(function(){
              log({step:'after-open-2s', reciter:st.reciter, raw:localStorage.getItem('rp-quran-v2'),
                   playBtn:!!document.querySelector('[data-qz=\"play\"]')});
              setTimeout(function(){
                try{
                  var p=document.querySelector('[data-qz=\"play\"]');
                  var a=document.querySelector('audio');
                  log({step:'pre-play', reciter:st.reciter, raw:localStorage.getItem('rp-quran-v2'),
                       src:(a?(a.currentSrc||a.src||''):'')});
                  if(p){ p.click(); log({step:'play-clicked'}); }
                }catch(e){ log({step:'play-err', e:''+e}); }
                setTimeout(function(){
                  var a=document.querySelector('audio');
                  log({step:'after-play', playing:a?!a.paused:null, t:a?Math.round((a.currentTime||0)*10)/10:null,
                       src:(a?(a.currentSrc||a.src||''):''), reciter:st.reciter,
                       raw:localStorage.getItem('rp-quran-v2')});
                }, 4000);
              }, 2000);
            }, 2000);
          } else { log({step:'no-cards'}); }
        }catch(e){ log({step:'open-err', e:''+e}); }
      }, 3000);
    }, 3000);
  }, 2000);
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

say "  (بنسيب الحمولة ٣٠ ثانية وبعدها بنقرا logcat)"
sleep 30
adb exec-out screencap -p > screenshot-kidsrec-1-after.png 2>/dev/null || true

say ""
say "=== خطوط KIDSPROBE ==="
adb logcat -d 2>/dev/null | grep -F 'KIDSPROBE' | sed 's/^.*KIDSPROBE //' | sed 's/", source: .*$//' | sort -u | tee -a "$OUT" || true
say ""
say "=== console lines ==="
adb logcat -d 2>/dev/null | grep -c 'chromium.*CONSOLE' | sed 's/^/  /' | tee -a "$OUT" || true
say ""
say "=== خلاص ==="
