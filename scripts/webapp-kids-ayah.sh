#!/usr/bin/env bash
# شاشة الأطفال: النص، الصوت، وأطول آية.
#
# الأسئلة التلاتة: (١) لما الطفل يدوس «اسمع الآية»، الملف اللي بيتشغّل هو نفس
# الآية اللي على الشاشة؟ (٢) أطول آية في المصحف (البقرة ٢٨٢) بتدخل الكارت من
# غير قص؟ (٣) لما ندوّر للي بعدها، النص والخط بيتغيّروا؟
# كل رقم هنا مقروء من الصفحة نفسها، مش من صورة ولا من تخمين.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-kids-ayah.txt"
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

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25

say "=== شاشة الأطفال: الصوت، أطول آية، والتنقّل ==="
say ""
say "--- نفتح شاشة القرآن (showScreen) ثم وضع الأطفال من زر الموقع نفسه ---"
ANSWER=$(run_js "(function(){try{
  if(typeof showScreen!=='function') return 'no showScreen';
  showScreen('quran');
  return 'screen='+(typeof currentScreen!=='undefined'?currentScreen:'?');
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 5

ANSWER=$(run_js "(function(){try{
  var modes=[].slice.call(document.querySelectorAll('[data-qz=\"mode\"]')).map(function(b){return b.getAttribute('data-v');});
  /* الموقع ماعندهوش وضع اسمه «kids» — الوضع اللي بيرسم شاشة الأطفال اسمه
     «kidsmap» في شريط الأوضاع. ده اللي الفحص كان بيدوّر عليه غلط. */
  var kids=document.querySelector('[data-qz=\"mode\"][data-v=\"kidsmap\"]')||document.querySelector('[data-qz=\"mode\"][data-v=\"kids\"]');
  if(!kids) return JSON.stringify({clicked:false, modeButtons:modes.slice(0,12), screen:(typeof currentScreen!=='undefined'?currentScreen:'?')});
  kids.click();
  return JSON.stringify({clicked:true, modeButtons:modes.slice(0,12)});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 5

ANSWER=$(run_js "(function(){try{
  var st=window.DKQuran?DKQuran.state:null;
  var head=document.querySelector('.qz-kids-head');
  return JSON.stringify({mode:st?st.mode:'?', surah:st?st.surah:null, ayah:st?st.ayah:null,
    head:head?head.textContent.trim():'none'});
}catch(e){return 'err:'+e;}})()")
say "  الحالة بعد الدوس: ${ANSWER:-NO ANSWER}"
sleep 2

say ""
say "--- (١) «اسمع الآية»: الملف اللي اتشغّل مقابل الآية اللي على الشاشة ---"
ANSWER=$(run_js "(function(){try{
  var head=document.querySelector('.qz-kids-head');
  var btn=document.querySelector('[data-qz=\"play\"]')||[].slice.call(document.querySelectorAll('.qz-kids-btns button'))[0];
  var before=head?head.textContent.trim():'none';
  if(btn) btn.click();
  return JSON.stringify({headBefore:before, clicked:btn?(btn.textContent||'').trim().slice(0,20):'none'});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 8
ANSWER=$(run_js "(function(){try{
  var a=document.querySelector('audio');
  var head=document.querySelector('.qz-kids-head');
  var playing=false; try{playing=DKQuran.H.isPlaying();}catch(e){}
  return JSON.stringify({head:head?head.textContent.trim():'none',
    audio:(a?(a.currentSrc||a.src||''):'').split('/').pop(),
    playing:playing, at:a?Math.round(a.currentTime*10)/10:null});
}catch(e){return 'err:'+e;}})()")
say "  بعد التشغيل: ${ANSWER:-NO ANSWER}"
adb exec-out screencap -p > screenshot-kids-ayah-1-play.png 2>/dev/null || true

say ""
say "--- (٢) البقرة ٢٨٢: أطول آية ---"
ANSWER=$(run_js "(function(){try{
  DKQuran.setPos({surah:2, ayah:282}); DKQuran.render();
  return 'jumped';
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 6
ANSWER=$(run_js "(function(){try{
  var head=document.querySelector('.qz-kids-head'), box=document.querySelector('.qz-kids-ayah');
  return JSON.stringify({head:head?head.textContent.trim():'none',
    chars:box?(box.textContent||'').length:0,
    clipped:box?Math.max(0,box.scrollHeight-box.clientHeight):null,
    fontSize:box?getComputedStyle(box).fontSize:'',
    overflow:box?getComputedStyle(box).overflow:''});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
adb exec-out screencap -p > screenshot-kids-ayah-2-baqarah.png 2>/dev/null || true

say ""
say "--- (٣) «الآية التالية» من ٢٨٢ ---"
ANSWER=$(run_js "(function(){try{
  var wrap=document.querySelector('.qz-kids-btns');
  var btns=wrap?[].slice.call(wrap.querySelectorAll('button')):[].slice.call(document.querySelectorAll('button'));
  var next=btns.filter(function(b){return /التالية|التالي/.test(b.textContent||'');})[0]||null;
  if(!next) return 'no next button';
  next.click(); return 'clicked';
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 5
ANSWER=$(run_js "(function(){try{
  var head=document.querySelector('.qz-kids-head'), box=document.querySelector('.qz-kids-ayah');
  return JSON.stringify({head:head?head.textContent.trim():'none',
    chars:box?(box.textContent||'').length:0,
    clipped:box?Math.max(0,box.scrollHeight-box.clientHeight):null,
    fontSize:box?getComputedStyle(box).fontSize:''});
}catch(e){return 'err:'+e;}})()")
say "  بعد التالية: ${ANSWER:-NO ANSWER}"
adb exec-out screencap -p > screenshot-kids-ayah-3-next.png 2>/dev/null || true

say ""
say "الحكم: (١) رقم الآية في العنوان لازم يطابق رقم ملف الصوت. (٢) clipped لازم يكون ٠ في ٢٨٢. (٣) العنوان والنص والخط لازم يتغيّروا."
say "=== خلاص ==="
