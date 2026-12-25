#!/usr/bin/env bash
# شاشة «صوت فقط» جوه التطبيق: شكلها، وكل زر فيها بيعمل إيه فعلًا.
#
# الشكل ده ملف واحد (assets/player-skin.js) بيتحقن بعد ما الصفحة تخلص ويلبس
# <audio id="surah-audio"> بتاع الموقع. السكربت ده مش بيصدّق إنه ظاهر: بيسأل
# الصفحة، وبيدوس كل زر ويقرا الأثر (playbackRate، loop، src، localStorage)،
# وبيصوّر الشاشة في كل خطوة.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-player.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

run_js() {
  local script="$1" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0
  answer=""
  while [ "$waited" -lt 40 ]; do
    sleep 4
    waited=$((waited + 4))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  echo "$answer"
}

say "=== شاشة «صوت فقط» من جوه التطبيق ==="
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25

say ""
say "--- هل الملف اتحقن؟ (سطر اللوج من التطبيق نفسه) ---"
adb logcat -d 2>/dev/null | grep -F 'player skin=' | tail -2 | tee -a "$OUT"

say ""
say "--- نفتح شاشة الاستماع ونشغّل سورة ---"
ANSWER=$(run_js "(function(){try{
  var nav=document.querySelector('[data-nav=\"quran\"]')||document.querySelector('[data-screen=\"quran\"]');
  if(nav){nav.click();}
  return 'quran:'+(typeof currentScreen!=='undefined'?currentScreen:'?');
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 5

ANSWER=$(run_js "(function(){try{
  var plays=[].slice.call(document.querySelectorAll('[data-action=\"play-reciter\"]'));
  var vis=plays.filter(function(b){return b.getClientRects().length>0;});
  if(!vis.length) return 'no play button: '+plays.length+' in dom, screen='+(typeof currentScreen!=='undefined'?currentScreen:'?');
  vis[0].click();
  return 'clicked play, buttons='+vis.length;
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 10
adb exec-out screencap -p > screenshot-player-01-screen.png
say "  frame: screenshot-player-01-screen.png"

say ""
say "--- الشكل بتاعنا ظاهر؟ وإيه اللي مكتوب عليه؟ ---"
ANSWER=$(run_js "(function(){try{
  var root=document.querySelector('.rps');
  var a=document.getElementById('surah-audio');
  if(!root) return JSON.stringify({skin:'missing'});
  var vis=root.getClientRects().length>0;
  var t=function(id){var e=document.getElementById(id);return e?e.textContent:'';};
  return JSON.stringify({skin:vis?'on':'hidden',
    surah:t('rps-surah'), sheikh:t('rps-sheikh'), head:t('rps-head'),
    now:t('rps-now'), total:t('rps-total'),
    fill:(document.getElementById('rps-fill')||{}).style?document.getElementById('rps-fill').style.width:'',
    audioSrc:a?(a.currentSrc||a.src).split('/').pop():'none',
    paused:a?a.paused:null, duration:a?Math.round(a.duration||0):null,
    playbackRate:a?a.playbackRate:null});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- زر السرعة: بيدوّر على 1.0 و1.25 و1.5 ---"
for i in 1 2; do
  ANSWER=$(run_js "(function(){try{
    var b=document.getElementById('rps-speed'); b.click();
    var a=document.getElementById('surah-audio');
    return JSON.stringify({label:b.textContent, playbackRate:a?a.playbackRate:null});
  }catch(e){return 'err:'+e;}})()")
  say "  ${ANSWER:-NO ANSWER}"
  sleep 1
done

say ""
say "--- زر التكرار: off -> one -> all ---"
for i in 1 2 3; do
  ANSWER=$(run_js "(function(){try{
    var b=document.getElementById('rps-repeat'); b.click();
    var a=document.getElementById('surah-audio');
    return JSON.stringify({cls:b.className, loop:a?a.loop:null, title:b.title});
  }catch(e){return 'err:'+e;}})()")
  say "  ${ANSWER:-NO ANSWER}"
  sleep 1
done

say ""
say "--- القلب: بيدخل السورة في المفضلة؟ ---"
ANSWER=$(run_js "(function(){try{
  var b=document.getElementById('rps-fav'); b.click();
  return JSON.stringify({cls:b.className, stored:localStorage.getItem('rp.player.skin')});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "--- مؤقت النوم: الشيت بيفتح؟ وفيه كام اختيار؟ ---"
ANSWER=$(run_js "(function(){try{
  document.getElementById('rps-sleep').click();
  var s=document.getElementById('rps-sheet');
  return JSON.stringify({open:s.className, items:s.querySelectorAll('[data-rps=\"sleep-set\"]').length,
    first:s.textContent.slice(0,40)});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 2
adb exec-out screencap -p > screenshot-player-02-sleep.png

ANSWER=$(run_js "(function(){try{
  var s=document.getElementById('rps-sheet');
  var b=s.querySelector('[data-rps=\"sleep-set\"]'); b.click();
  return JSON.stringify({label:document.getElementById('rps-sleep').textContent,
    sheet:document.getElementById('rps-sheet').className});
}catch(e){return 'err:'+e;}})()")
say "  بعد اختيار ٥ دقايق: ${ANSWER:-NO ANSWER}"

say ""
say "--- قائمة السور: بتفتح بكام سورة؟ ---"
ANSWER=$(run_js "(function(){try{
  document.getElementById('rps-list')||document.querySelector('[data-rps=\"list\"]').click();
  var s=document.getElementById('rps-sheet');
  return JSON.stringify({open:s.className, surahs:s.querySelectorAll('[data-rps=\"pick\"]').length,
    current:(s.querySelector('.rps-item.cur')||{}).textContent||''});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 2
adb exec-out screencap -p > screenshot-player-03-list.png

say ""
say "--- السورة التالية: الصوت بيتغيّر فعلًا؟ ---"
ANSWER=$(run_js "(function(){try{
  var before=(document.getElementById('surah-audio').currentSrc||'').split('/').pop();
  document.querySelector('[data-rps=\"next\"]').click();
  return JSON.stringify({before:before, clicked:1});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 8
ANSWER=$(run_js "(function(){try{
  var a=document.getElementById('surah-audio');
  return JSON.stringify({src:(a.currentSrc||a.src).split('/').pop(), paused:a.paused,
    surah:document.getElementById('rps-surah').textContent,
    total:document.getElementById('rps-total').textContent});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
adb exec-out screencap -p > screenshot-player-04-next.png

say ""
say "--- التقديم على الشريط: بيفوت فعلًا؟ ---"
ANSWER=$(run_js "(function(){try{
  var a=document.getElementById('surah-audio');
  var before=Math.round(a.currentTime||0);
  var t=document.getElementById('rps-track'); var r=t.getBoundingClientRect();
  var x=r.left+r.width*0.5, y=r.top+r.height/2;
  t.dispatchEvent(new MouseEvent('click',{clientX:x,clientY:y,bubbles:true}));
  return JSON.stringify({before:before, duration:Math.round(a.duration||0)});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"
sleep 3
ANSWER=$(run_js "(function(){try{
  var a=document.getElementById('surah-audio');
  return JSON.stringify({after:Math.round(a.currentTime||0), nowLabel:document.getElementById('rps-now').textContent});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

say ""
say "=== خلاص ==="
