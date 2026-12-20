#!/usr/bin/env bash
# The player and the page turn, in the app, with a real finger.
#
# The cloud browser could not answer this: its autoplay is refused, so "the ayah played and the next one
# followed" could only be measured in the wrapper, where the WebView is told that media may start
# without a gesture. That makes the app the only independent place to prove it - and it also has to be
# proved with a real tap, not with a script calling the page's own play function.
#
# What is measured:
#   1) a real tap on the play button (uiautomator finds it, `input tap` presses it), then whether the
#      sound is actually running: currentTime moves, and the button has turned into «إيقاف».
#   2) the ayah ends: `ended` fired, the page moved to the next ayah, the new file is the next ayah's,
#      and the title says «آية ٢٥٦».
#   3) ten fast taps on «التالي», 300ms apart, from ayah 250: ten advances and none eaten.
#   4) the dock at the bottom of the screen is not under the navigation bar, and the last line of the
#      page is not behind it.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-audio-flip.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

UI=/tmp/ui-audioflip.xml
dump_ui() {
  local i
  for i in 1 2 3 4 5; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > "$UI" || true
    if grep -q 'text="[^"]' "$UI" 2>/dev/null; then return 0; fi
    sleep 2
  done
  return 1
}

# A sheet over the screen is not a missing button: the first audio run found
# «الأذان محتاج إذن المنبهات الدقيقة» covering everything, and every reading below it was the sheet
# instead of the page. Anything the app or Android puts in front is answered before reading.
answer_dialogs() {
  local i
  adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
  for i in 1 2 3 4 5; do
    dump_ui || return 0
    if grep -qF "الأذان محتاج إذن المنبهات الدقيقة" "$UI" 2>/dev/null; then tap_word "مش دلوقتي" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_word "أثناء استخدام التطبيق" || true
    elif grep -qF "While using the app" "$UI" 2>/dev/null; then tap_word "While using the app" || true
    elif grep -qF "تخطي" "$UI" 2>/dev/null; then tap_word "تخطي" || true
    elif grep -qF "Wait" "$UI" 2>/dev/null; then tap_word "Wait" || true
    else return 0
    fi
    sleep 2
  done
}

# bounds of the first node whose text or content-desc is exactly this, in the middle of it
tap_word() {
  local words="$1" bounds
  dump_ui || return 1
  bounds=$(tr '<' '\n' < "$UI" | grep -F "$words" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# The mushaf screen is not where the app opens: `setPos` moves the page's position, not the screen, so
# the first two runs set ayah 255 while the home screen was on display and found no player at all. The
# tab is tapped for real, the way a person reaches it, and the mushaf is confirmed on screen before
# anything is measured.
open_the_mushaf() {
  local attempt
  for attempt in 1 2 3; do
    dump_ui || return 1
    if ! grep -qF "صفحة" "$UI" 2>/dev/null; then
      case "$attempt" in
        1) tap_word "قرآن" || true;;
        2) adb shell input tap $(( 719 * 64 / 100 )) $(( 1598 * 92 / 100 )) >/dev/null 2>&1 || true;;
        3) adb shell input tap $(( 719 * 64 / 100 )) $(( 1598 * 94 / 100 )) >/dev/null 2>&1 || true;;
      esac
      sleep 6
      dump_ui || true
    fi
    if grep -qF "المصحف" "$UI" 2>/dev/null; then
      if tap_word "اقرأ — ابدأ من صفحة ١" || tap_word "المصحف" || tap_word "فهرس"; then
        sleep 12
        dump_ui || true
      fi
    fi
    if grep -qF "صفحة" "$UI" 2>/dev/null; then return 0; fi
  done
  return 1
}

run_js() {
  local label="$1" script="$2" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0
  answer=""
  while [ "$waited" -lt 40 ]; do
    sleep 5
    waited=$((waited + 5))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  say "  $label: ${answer:-NO ANSWER}"
  js_answer="$answer"
}

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

say "=== the app, online, on the published build ==="
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 120 ]; do
  sleep 5
  waited=$((waited + 5))
  adb logcat -d 2>/dev/null | grep -qF "load: finished" && break
done
say "  loaded: $(adb logcat -d 2>/dev/null | grep -F 'load: finished' | tail -1)"
sleep 8
answer_dialogs

# Al-Baqarah, ayah 255 - the position is set through the page's own writer (`setPos`), because the
# point of this run is the finger on the player, not a tour through the index screens.
say ""
say "=== onto the mushaf screen ==="
# The tab taps did not land twice in a row, and the screen is not what this run is testing - the finger
# on the player is. The page's own router is called (`showScreen("quran")`), then the screen is checked:
# if «صفحة» is not on it, the taps are tried as a fallback before anything is measured.
run_js "the quran screen" '(function(){try{if(typeof window.showScreen==="function"){window.showScreen("quran");return "showScreen(quran)";}return "no showScreen";}catch(e){return "failed:"+e;}})()'
sleep 8
answer_dialogs
if ! grep -qF "صفحة" "$UI" 2>/dev/null; then open_the_mushaf || true; fi
if grep -qF "صفحة" "$UI" 2>/dev/null; then
  say "  the mushaf is on screen: $(grep -oE 'text="صفحة[^"]*"' "$UI" 2>/dev/null | head -1)"
else
  say "  the mushaf screen was not reached"
fi
adb exec-out screencap -p > screenshot-audioflip-0-mushaf.png 2>/dev/null || true

say ""
say "=== the mode: صوت وصورة ==="
# «صوت وصورة» is the printed page with the recitation - the mode the web could not test. It is a mode
# chip on the Quran screen, and it is tapped for real like any other control.
mode_tap="no"
for label in "صوت وصورة"; do
  if tap_word "$label"; then mode_tap="yes: $label"; break; fi
done
say "  the mode tap: $mode_tap"
sleep 6
run_js "the mode the page is in" '(function(){try{var q=window.DKQuran;var dock=document.querySelector(".qz-kdock");
  return "mode="+(q&&q.state?q.state.mode:"?")+" dock="+(dock?"yes":"none")+" page="+(q&&q.state?q.state.page:"?");
}catch(e){return "failed:"+e;}})()'

say ""
say "=== to Al-Baqarah 255 ==="
run_js "the position" '(function(){try{var q=window.DKQuran;if(!q){return "no DKQuran";}
  if(q.setPos){q.setPos({surah:2,ayah:255});}
  if(q.render){q.render();}
  return "surah="+(q.state&&q.state.surah)+" ayah="+(q.state&&q.state.ayah)+" page="+(q.state&&q.state.page);
}catch(e){return "failed:"+e;}})()'
sleep 8
answer_dialogs
adb exec-out screencap -p > screenshot-audioflip-1-before.png 2>/dev/null || true
dump_ui || true
say "  the screen's own words: $(grep -oE 'text="[^"]{1,30}"' "$UI" 2>/dev/null | head -10 | tr '\n' ' ')"
say "  the play button on screen: $(tr '<' '\n' < "$UI" 2>/dev/null | grep -oE '(text|content-desc)="[^"]*(تشغيل|إيقاف)[^"]*"' | head -3 | tr '\n' ' ')"

say ""
say "=== a real tap on play ==="
# The player's audio is `new Audio()` inside the page's module, not an element in the document, so it is
# caught the moment it plays and `ended` is heard from there.
run_js "watching the audio" '(function(){try{
  window.__rpEnded=0;window.__rpAudio=null;
  var proto=HTMLMediaElement.prototype, orig=proto.play;
  proto.play=function(){window.__rpAudio=this;
    if(!this.__rpWatched){this.__rpWatched=1;this.addEventListener("ended",function(){window.__rpEnded=1;});}
    return orig.apply(this,arguments);};
  return "watching play()";
}catch(e){return "failed:"+e;}})()'
tapped="no"
for label in "▶ تشغيل" "تشغيل" "❚❚ إيقاف"; do
  if tap_word "$label"; then tapped="yes: $label"; break; fi
done
say "  the play tap: $tapped"
sleep 5
run_js "after the tap" '(function(){try{var a=window.__rpAudio;var q=window.DKQuran;
  var btn=document.querySelector("[data-qz=\"play\"]");
  return "captured="+(a?"yes":"no")+
    " t="+(a?a.currentTime.toFixed(2):"none")+" dur="+(a&&a.duration?a.duration.toFixed(1):"none")+
    " src="+(a?String(a.currentSrc||a.src).slice(-18):"none")+
    " paused="+(a?a.paused:"none")+
    " button="+(btn?String(btn.textContent).trim():"none")+
    " ayah="+(q&&q.state?q.state.ayah:"?");
}catch(e){return "failed:"+e;}})()'
sleep 3
run_js "three seconds later" '(function(){try{var a=window.__rpAudio;
  return "t="+(a?a.currentTime.toFixed(2):"none")+" paused="+(a?a.paused:"none");
}catch(e){return "failed:"+e;}})()'

say ""
say "=== the ayah ends ==="
run_js "pushed to the end" '(function(){try{var a=window.__rpAudio;if(!a||!a.duration){return "no duration";}
  a.currentTime=Math.max(0,a.duration-0.6);return "t="+a.currentTime.toFixed(2)+" dur="+a.duration.toFixed(2);
}catch(e){return "failed:"+e;}})()'
sleep 8
run_js "after it ended" '(function(){try{var a=window.__rpAudio;var q=window.DKQuran;
  return "ended="+window.__rpEnded+" ayah="+(q&&q.state?q.state.ayah:"?")+
    " src="+(a?String(a.currentSrc||a.src).slice(-14):"none")+
    " playing="+(a?!a.paused:false);
}catch(e){return "failed:"+e;}})()'
dump_ui || true
say "  the screen after the end: $(grep -oE 'text="[^"]{1,25}"' "$UI" 2>/dev/null | grep -E "آية|البقرة" | head -4 | tr '\n' ' ')"
adb exec-out screencap -p > screenshot-audioflip-2-next-ayah.png 2>/dev/null || true

say ""
say "=== the dock at the bottom ==="
run_js "the dock and the screen" '(function(){try{
  var out=[];
  var dock=document.querySelector(".qz-kdock")||document.querySelector("[class*=dock]");
  var vv=window.visualViewport;
  out.push("innerHeight="+window.innerHeight);
  out.push("visualViewport="+(vv?Math.round(vv.height):"none"));
  if(dock){var r=dock.getBoundingClientRect();
    out.push("dock="+Math.round(r.top)+".."+Math.round(r.bottom)+" h="+Math.round(r.height));
    out.push("dockAboveNavBar="+(Math.round(r.bottom)<=window.innerHeight));}
  else{out.push("dock=none");}
  var host=document.getElementById("qz-page");
  if(host){var hr=host.getBoundingClientRect();out.push("page="+Math.round(hr.top)+".."+Math.round(hr.bottom));}
  var last=document.querySelector(".qz-line:last-child, .qz-ayah:last-child");
  if(last){var lr=last.getBoundingClientRect();out.push("lastLine="+Math.round(lr.top)+".."+Math.round(lr.bottom));
    out.push("lastLineCovered="+(dock?Math.round(lr.bottom)>Math.round(dock.getBoundingClientRect().top):"?"));}
  return out.join(" | ");
}catch(e){return "failed:"+e;}})()'
adb exec-out screencap -p > screenshot-audioflip-4-dock.png 2>/dev/null || true

say ""
say "=== ten fast taps on the next ayah, from 250 ==="
# The ayah step lives in the audio mode («الآية التالية»), because that is where one tap is one ayah:
# in the printed-page mode a tap turns a page, and a page is not an ayah.
run_js "stop, and to ayah 250" '(function(){try{var q=window.DKQuran;if(q.stop){q.stop();}
  if(q.setPos){q.setPos({surah:2,ayah:250});}if(q.render){q.render();}
  return "ayah="+(q.state&&q.state.ayah);}catch(e){return "failed:"+e;}})()'
sleep 4
tap_word "صوت فقط" >/dev/null 2>&1 || true
sleep 6
answer_dialogs
run_js "the mode before the taps" '(function(){try{var q=window.DKQuran;return "mode="+(q&&q.state?q.state.mode:"?")+" ayah="+(q&&q.state?q.state.ayah:"?");}catch(e){return "failed:"+e;}})()'
dump_ui || true
say "  before the taps: $(grep -oE 'text="[^"]*آية [^"]*"' "$UI" 2>/dev/null | head -1)"
for i in $(seq 1 10); do
  tap_word "الآية التالية" >/dev/null 2>&1 || tap_word "التالي" >/dev/null 2>&1 || true
  sleep 0.3
done
sleep 3
run_js "after ten taps" '(function(){try{var q=window.DKQuran;return "ayah="+(q&&q.state?q.state.ayah:"?");}catch(e){return "failed:"+e;}})()'
dump_ui || true
say "  after the taps: $(grep -oE 'text="[^"]*آية [^"]*"' "$UI" 2>/dev/null | head -1)"
adb exec-out screencap -p > screenshot-audioflip-3-after-taps.png 2>/dev/null || true

say ""
say "=== the verdict ==="
say "  the mode tap, the play tap, the moving sound, the ended ayah, the dock and the ten taps are above"
