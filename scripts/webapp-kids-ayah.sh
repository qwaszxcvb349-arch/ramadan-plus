#!/usr/bin/env bash
# شاشة الأطفال: هل اللي الطفل شايفه هو اللي بيتسمع؟
#
# البلوكر اللي اتلقى على 1798168891: زر «الآية التالية» بيقدّم الحالة المحفوظة
# وبيشغّل ملف الصوت الصح، بس العنوان والنص واقفين على الآية الأولى. السكربت ده
# بيدوس الزر ويقارن تلاتة مع بعض: الآية المحفوظة، ملف الصوت اللي بيتشغّل،
# والنص/العنوان اللي على الشاشة. لو اتنين منهم بس اتفقوا، الحالة اتسجلت كعيب.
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

say "=== شاشة الأطفال: النص والصوت والحالة ==="
say ""
say "--- نفتح وضع الأطفال ---"
ANSWER=$(run_js "(function(){try{
  var b=document.querySelector('[data-qz=\"mode\"][data-v=\"kidsmap\"]')||document.querySelector('[data-qz=\"mode\"][data-v=\"kids\"]');
  if(!b) return 'no kids button';
  b.click(); return 'clicked kids';
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 6

say ""
say "--- ندوس «الآية التالية» ونسجّل التلاتة مع بعض ---"
for i in 1 2; do
  ANSWER=$(run_js "(function(){try{
    var next=document.querySelector('[data-qz=\"kids-next\"],[data-qz=\"ayah-next\"],[data-qz=\"next-ayah\"]');
    if(!next){var all=[].slice.call(document.querySelectorAll('button'));next=all.filter(function(b){return /التالية|التالي/.test(b.textContent||'');})[0]||null;}
    if(!next) return JSON.stringify({step:$i,next:'not found'});
    var before={title:(document.querySelector('.qz-kids2 .qz-ayah-num,.qz-ayah-num')||{}).textContent||'',
                text:((document.querySelector('.qz-kids2')||{}).textContent||'').slice(0,60),
                audio:(document.getElementById('qz-audio')||{}).src||''};
    next.click();
    return JSON.stringify({step:$i,before:before});
  }catch(e){return 'err:'+e;}})()")
  say "  قبل: ${ANSWER:-NO ANSWER}"
  sleep 4
  ANSWER=$(run_js "(function(){try{
    var st=null; try{ st=(window.RPQuran&&RPQuran.state)||(typeof S!=='undefined'?S:null); }catch(e){}
    var a=document.getElementById('qz-audio')||document.querySelector('audio');
    var title=(document.querySelector('.qz-kids2 .qz-ayah-num,.qz-ayah-num')||{}).textContent||'';
    var body=((document.querySelector('.qz-kids2')||{}).textContent||'').slice(0,60);
    return JSON.stringify({step:$i,surah:st?st.surah:null,ayah:st?st.ayah:null,
      audio:a?(a.currentSrc||a.src||'').split('/').pop():'none',
      titleOnScreen:title, textOnScreen:body});
  }catch(e){return 'err:'+e;}})()")
  say "  بعد:  ${ANSWER:-NO ANSWER}"
  adb exec-out screencap -p > "screenshot-kids-ayah-$i.png" 2>/dev/null || true
done

say ""
say "الحكم: لازم surah/ayah المحفوظة == ملف الصوت == العنوان والنص على الشاشة."
say "لو الصوت اتغيّر والنص فضل زي ما هو، ده بلوكر النشر."
say "=== خلاص ==="
