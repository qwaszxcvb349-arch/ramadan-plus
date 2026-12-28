#!/usr/bin/env bash
# القارئ في وضع الأطفال: التفضيل المحفوظ لازم يفضل alafasy بعد الدخول والتشغيل.
#
# درس الرنات اللي فاتت: الحقن بيسكت بعد ما وضع ثقيل يترسم، فمينفعش نعمل سلسلة
# نداءات. هنا كل الخطوات جوّه حمولة واحدة، والنتايج بتتكتب بـconsole.log
# (اللي بيطلع في logcat تحت chromium) وكمان في window.__kidProbe.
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

say "--- نفتح القرآن ونستنى الموديول (قبل أي وضع تقيل) ---"
say "  open: $(run_js "(function(){try{if(typeof showScreen==='function')showScreen('quran');return 'quran';}catch(e){return 'err:'+e;}})()")"
sleep 3
READY=$(wait_until "(function(){try{
  var m=document.querySelectorAll('[data-qz=\"mode\"]');
  return JSON.stringify({ready:m.length>0, modes:m.length, dk:!!window.DKQuran});
}catch(e){return 'err:'+e;}})()" 5)
say "  ready: ${READY:-NO ANSWER}"

say ""
say "--- حمولة واحدة: تقرا المحفوظ → أطفال → تفتح سورة → تشغّل → ترجع → إعدادات ---"
say "  dispatch: $(run_js "(function(){try{
  var K=[];
  function log(o){ K.push(o); try{console.log('KIDSPROBE '+JSON.stringify(o));}catch(e){} }
  window.__kidProbe=K;
  log({step:'before', raw:localStorage.getItem('rp-quran-v2'),
       reciter:(window.DKQuran?DKQuran.state.reciter:'?')});
  if(!window.DKQuran){ log({step:'no-dk'}); return 'dispatched-no-dk'; }
  setTimeout(function(){
    try{ DKQuran.state.mode='kidsmap'; DKQuran.render(); log({step:'kidsmap', mode:DKQuran.state.mode}); }
    catch(e){ log({step:'kidsmap-err', e:''+e}); }
    setTimeout(function(){
      try{
        var cards=document.querySelectorAll('[data-qz=\"kids-open\"]');
        log({step:'cards', n:cards.length});
        var c=cards[0];
        if(c){ c.click(); log({step:'opened', surah:c.getAttribute('data-v'),
              reciter:DKQuran.state.reciter, raw:localStorage.getItem('rp-quran-v2')}); }
        else log({step:'no-cards'});
      }catch(e){ log({step:'open-err', e:''+e}); }
      setTimeout(function(){
        try{
          var a=document.querySelector('audio'), p=document.querySelector('[data-qz=\"play\"]');
          log({step:'kidspage', mode:DKQuran.state.mode, reciter:DKQuran.state.reciter,
               playBtn:!!p, src:(a?(a.currentSrc||a.src||''):'').split('/').slice(-2).join('/'),
               raw:localStorage.getItem('rp-quran-v2')});
          if(p){ p.click(); log({step:'play-clicked'}); }
          else { try{ DKQuran.H.startAyah(DKQuran.state.surah,1,1); log({step:'startAyah-called'}); }
                 catch(e){ log({step:'startAyah-err', e:''+e}); } }
        }catch(e){ log({step:'play-err', e:''+e}); }
        setTimeout(function(){
          try{
            var a=document.querySelector('audio');
            log({step:'after-play', playing:a?!a.paused:null, t:a?Math.round((a.currentTime||0)*10)/10:null,
                 src:(a?(a.currentSrc||a.src||''):'').split('/').slice(-2).join('/'),
                 reciter:DKQuran.state.reciter, raw:localStorage.getItem('rp-quran-v2')});
            DKQuran.state.mode='home'; DKQuran.render();
            log({step:'back-home', reciter:DKQuran.state.reciter, raw:localStorage.getItem('rp-quran-v2')});
          }catch(e){ log({step:'after-err', e:''+e}); }
          setTimeout(function(){
            try{
              if(typeof showScreen==='function') showScreen('account');
              setTimeout(function(){
                try{
                  var rows=[].slice.call(document.querySelectorAll('*')).filter(function(e){
                    return /القارئ/.test(e.textContent||'') && e.children.length<=3; });
                  log({step:'settings', row:rows.length?rows[rows.length-1].textContent.trim().slice(0,90):'',
                       reciter:DKQuran.state.reciter, raw:localStorage.getItem('rp-quran-v2')});
                }catch(e){ log({step:'settings-err', e:''+e}); }
              }, 2500);
            }catch(e){ log({step:'account-err', e:''+e}); }
          }, 4000);
        }, 7000);
      }, 5000);
    }, 3000);
  }, 2000);
  return 'dispatched';
}catch(e){return 'err:'+e;}})()")"

say "  (بنسيب الحمولة تشتغل لوحدها ٣٥ ثانية وبعدها بنقرا logcat)"
sleep 35
adb exec-out screencap -p > screenshot-kidsrec-1-after.png 2>/dev/null || true

say ""
say "=== خطوط KIDSPROBE من logcat ==="
adb logcat -d 2>/dev/null | grep -F 'KIDSPROBE' | sed 's/^.*KIDSPROBE /  /' | tee -a "$OUT" || true
say ""
say "=== هل console وصل أصلًا؟ (خطوط chromium CONSOLE) ==="
adb logcat -d 2>/dev/null | grep -c 'chromium.*CONSOLE' | sed 's/^/  console lines: /' | tee -a "$OUT" || true

say ""
say "=== محاولة قراية المخزّن بالحقن بعد الرجوع (لو الحقن رجع يرد) ==="
say "  after: $(run_js "(function(){try{return JSON.stringify({raw:localStorage.getItem('rp-quran-v2'),
  reciter:(window.DKQuran?DKQuran.state.reciter:'?'), probe:(window.__kidProbe||[]).length});}catch(e){return 'err:'+e;}})()")"

say ""
say "=== خلاص ==="
