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
say "--- نفتح شاشة القرآن الأول (الفحص كان بيدوّر على الأطفال وهو على الأذكار) ---"
ANSWER=$(run_js "(function(){try{
  var nav=document.querySelector('[data-nav=\"quran\"]')||document.querySelector('[data-screen=\"quran\"]');
  if(nav){nav.click();return 'clicked quran';}
  return 'no quran nav: screen='+(typeof currentScreen!=='undefined'?currentScreen:'?');
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 6
say ""
say "--- نفتح وضع الأطفال ---"
ANSWER=$(run_js "(function(){try{
  var b=document.querySelector('[data-qz=\"mode\"][data-v=\"kids\"]');
  if(!b){var all=[].slice.call(document.querySelectorAll('button,[data-qz]'));b=all.filter(function(x){return /الأطفال/.test(x.textContent||'');})[0]||null;}
  if(!b) return 'no kids entry';
  b.click(); return 'clicked: '+(b.getAttribute('data-v')||b.textContent||'').trim().slice(0,20);
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 6

say ""
say "--- الحالة قبل أي دوس ---"
ANSWER=$(run_js "(function(){try{
  var head=document.querySelector('.qz-kids-head'), box=document.querySelector('.qz-kids-ayah');
  var a=document.querySelector('audio');
  return JSON.stringify({head:head?head.textContent.trim():'none',
    boxChars:box?(box.textContent||'').length:0,
    clipped:box?Math.max(0,(box.scrollHeight-box.clientHeight)):null,
    fontSize:box?getComputedStyle(box).fontSize:'',
    audio:a?(a.currentSrc||a.src||'').split('/').pop():'none'});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
adb exec-out screencap -p > screenshot-kids-ayah-0.png 2>/dev/null || true

for i in 1 2 3; do
  say ""
  say "--- دوسة «الآية التالية» رقم $i ---"
  ANSWER=$(run_js "(function(){try{
    var wrap=document.querySelector('.qz-kids-btns');
    var btns=wrap?[].slice.call(wrap.querySelectorAll('button')):[].slice.call(document.querySelectorAll('button'));
    var next=btns.filter(function(b){return /التالية|التالي|‹|＞|>/.test(b.textContent||'');})[0]||null;
    if(!next) return JSON.stringify({step:$i,next:'not found',labels:btns.map(function(b){return (b.textContent||'').trim().slice(0,14);}).slice(0,6)});
    var before=(document.querySelector('.qz-kids-head')||{}).textContent||'';
    next.click();
    return JSON.stringify({step:$i,clicked:(next.textContent||'').trim().slice(0,14),before:before.trim()});
  }catch(e){return 'err:'+e;}})()")
  say "  ${ANSWER:-NO ANSWER}"
  sleep 4
  ANSWER=$(run_js "(function(){try{
    var head=document.querySelector('.qz-kids-head'), box=document.querySelector('.qz-kids-ayah');
    var a=document.querySelector('audio');
    return JSON.stringify({step:$i,head:head?head.textContent.trim():'none',
      textStart:box?(box.textContent||'').trim().slice(0,40):'',
      clipped:box?Math.max(0,(box.scrollHeight-box.clientHeight)):null,
      fontSize:box?getComputedStyle(box).fontSize:'',
      audio:a?(a.currentSrc||a.src||'').split('/').pop():'none'});
  }catch(e){return 'err:'+e;}})()")
  say "  بعد:  ${ANSWER:-NO ANSWER}"
  adb exec-out screencap -p > "screenshot-kids-ayah-$i.png" 2>/dev/null || true
done

say ""
say "الحكم: لازم surah/ayah المحفوظة == ملف الصوت == العنوان والنص على الشاشة."
say "لو الصوت اتغيّر والنص فضل زي ما هو، ده بلوكر النشر."
say "=== خلاص ==="
