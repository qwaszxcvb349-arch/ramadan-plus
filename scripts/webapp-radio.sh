#!/usr/bin/env bash
# Does the Cairo station actually play inside the app's own WebView?
#
# The site's radio.js asked radiojar for an https stream, and radiojar answered with a redirect to a
# plain-http mount, which the WebView blocks as mixed content - so the station never made a sound on
# the phone even though the file only held https links. The backend now proxies that station over
# https. A green backend test does not prove the WebView accepts it, so this run presses the station
# with a real finger and reads the audio element's own currentTime twice, three seconds apart.
#
# The player creates its Audio element in a closure, so `new Audio` is wrapped before the first play
# and the element is kept on window.__capA. That is the only way to ask the app's own player what it
# is doing; nothing here changes the page's behaviour.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-radio.txt"
UI=/tmp/ui-radio.xml
N=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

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

longwords() { grep -oE 'text="[^"]{25,400}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | head -6 | tr '\n' '|'; }

words() { grep -oE 'text="[^"]{1,40}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | head -24 | tr '\n' '·'; }

shot() { N=$((N + 1)); local f="screenshot-radio-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

# $2 = "last" picks the last matching node, which is how the list row wins over the card with the
# same name at the top of the screen.
tap_word() {
  local target="$1" pick="${2:-first}" bounds
  dump_ui || return 1
  if [ "$pick" = "last" ]; then
    bounds=$(tr '<' '\n' < "$UI" | grep -F "$target" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | tail -1 || true)
  else
    bounds=$(tr '<' '\n' < "$UI" | grep -F "$target" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  fi
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 )) >/dev/null 2>&1
}

tap_any() {
  local w
  for w in "$@"; do if tap_word "$w"; then say "  › دُس «$w»"; return 0; fi; done
  say "  › مش لاقي ولا واحد من: $*"
  return 1
}

answer_sheets() {
  local i
  for i in 1 2 3 4; do
    dump_ui || return 0
    if grep -qF "While using the app" "$UI" 2>/dev/null; then tap_word "While using the app" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_word "أثناء استخدام التطبيق" || true
    elif grep -qF "الأذان محتاج إذن المنبهات الدقيقة" "$UI" 2>/dev/null; then tap_word "مش دلوقتي" || true
    elif grep -qF "مش دلوقتي" "$UI" 2>/dev/null; then tap_word "مش دلوقتي" || true
    elif grep -qF "Don’t allow" "$UI" 2>/dev/null; then tap_word "Don’t allow" || true
    else return 0
    fi
    sleep 2
  done
}

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
}

# What the app's own player says about itself, read out of the logcat line the hook writes.
reading() {
  adb logcat -c >/dev/null 2>&1 || true
  bridge '(function(){var a=window.__capA;return JSON.stringify({hooked:!!a,paused:a?a.paused:null,t:(a&&typeof a.currentTime==="number")?Math.round(a.currentTime*10)/10:null,ready:a?a.readyState:null,net:a?a.networkState:null,playing:(window.DKRadio&&DKRadio.isPlaying)?DKRadio.isPlaying():null,src:a?String(a.src||"").slice(0,70):""});})()'
  sleep 5
  local line
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  if [ -z "$line" ]; then
    line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  fi
  echo "$line"
}

say "=== الإذاعة: هل محطة القاهرة بتشتغل جوه ويب فيو التطبيق ==="
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 28
answer_sheets
say "  النسخة: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionName | tr -d '\r')"
say "  البناء اللي جوه الصفحة: $(adb logcat -d 2>/dev/null | grep -F 'page build=' | tail -1 | sed 's/.*page build=//')"

say ""
say "--- ١) الشاشة اللي فيها المحطات ---"
if tap_any "المزيد"; then sleep 4; fi
answer_sheets
dump_ui || true
if ! grep -qF "إذاعة القرآن" "$UI" 2>/dev/null; then
  say "  › «إذاعة القرآن» مش على الشاشة — بدُس «المزيد» تاني"
  tap_word "المزيد" || true
  sleep 4
  dump_ui || true
fi
if grep -qF "إذاعة القرآن" "$UI" 2>/dev/null; then
  tap_word "إذاعة القرآن" || true
  sleep 4
else
  say "  › «إذاعة القرآن» لسه مش على الشاشة — بفتح شاشة الإذاعة من راوتر الصفحة"
  bridge "(function(){try{showScreen('radio');return 'ok';}catch(e){return 'err:'+e.message}})()"
  sleep 3
fi
answer_sheets
dump_ui || true
say "  على الشاشة: $(words)"
shot "stations"

say ""
say "--- ٢) قبل أي تشغيل: نلفّ Audio عشان نقدر نسأل المشغّل عن نفسه ---"
bridge '(function(){window.__capA=null;var O=window.Audio;window.Audio=function(){var a=new O();window.__capA=a;return a;};return "hooked";})()'
say "  بعد الهك: $(reading)"
shot "before"

say ""
say "--- ٣) دُس محطة القاهرة (الصف نفسه، مش الكارت) ---"
if tap_word "إذاعة القرآن الكريم من القاهرة" last; then
  say "  › دُس صف «إذاعة القرآن الكريم من القاهرة»"
else
  say "  › الصف مش موجود — دُست الكارت"
  tap_word "إذاعة القرآن الكريم من القاهرة" || true
fi
sleep 2
say "  بعد ثانيتين: $(reading)"
dump_ui || true
say "  على الشاشة: $(words)"
shot "after-station-tap"

say ""
say "--- ٤) تلات ثواني كمان: الوقت بيتحرك؟ ---"
sleep 3
say "  بعد ٥ ثواني: $(reading)"
dump_ui || true
say "  على الشاشة: $(words)"
shot "five-seconds"

say ""
say "--- ٥) لو مابدأش لوحده: دُس «تشغيل» ---"
dump_ui || true
if grep -qF "إيقاف" "$UI" 2>/dev/null; then
  say "  الصفحة بتقول «إيقاف» — يعني شغّال، مش محتاج دُسّة"
else
  if tap_word "تشغيل"; then
    say "  › دُس «تشغيل»"
    sleep 2
    say "  بعد ثانيتين من التشغيل: $(reading)"
    sleep 4
    say "  بعد ٦ ثواني من التشغيل: $(reading)"
    shot "after-play-tap"
  else
    say "  › «تشغيل» مش على الشاشة"
  fi
fi
dump_ui || true
say "  على الشاشة: $(words)"
shot "final"

say ""
say "--- ٦) اللوج: حجب ولا صوت حقيقي؟ ---"
say "  Mixed Content: $(adb logcat -d 2>/dev/null | grep -ci 'Mixed Content')"
say "  أسطر الحجب: $(adb logcat -d 2>/dev/null | grep -i 'insecure audio file' | tail -1 | cut -c1-260)"
say "  سطور الوسائط: $(adb logcat -d 2>/dev/null | grep -iE 'MediaPlayer|AudioTrack|chromium.*(media|audio)' | tail -4 | tr '\n' ' ' | cut -c1-400)"

say ""
say "--- ٧) الصف غير المسجّل: بيسجّل بدُسّة واحدة؟ ---"
counter() { grep -oE 'text="[^"]*من [^"]*"' "$UI" 2>/dev/null | head -1 | sed 's/text="//; s/"$//'; }
if tap_any "التحديات"; then
  sleep 4
  answer_sheets
  dump_ui || true
  say "  العداد قبل: $(counter)"
  say "  على الشاشة: $(words)"
  shot "deeds-before"
  if tap_word "دوس لتسجيله" || tap_word "مش مسند النهاردة"; then
    say "  › دُس على صف عمل غير مسجّل"
    sleep 3
    dump_ui || true
    say "  العداد بعد دُسّة واحدة: $(counter)"
    if grep -qF "علّمه خلص" "$UI" 2>/dev/null; then say "  › فتح شيت «علّمه خلص» — يعني لسه محتاج دُسّة تانية"; else say "  › مفيش شيت — يا سجّل بدُسّة يا مفيش حاجة حصلت"; fi
    say "  على الشاشة: $(words)"
    shot "deeds-after-one-tap"
  else
    say "  › مفيش صف غير مسجّل على الشاشة"
  fi
fi

say ""
say "--- ٨) بحث الحديث من المساعد: «حديث عن النية» ---"
if tap_any "المزيد"; then sleep 4; fi
answer_sheets
if ! tap_any "المساعد الذكي" "المساعد"; then
  say "  › المساعد مش في القائمة — بدُس الزر العايم"
  adb shell input tap 660 1290 >/dev/null 2>&1 || true
  sleep 3
fi
answer_sheets
dump_ui || true
say "  على الشاشة: $(words)"
shot "assistant-open"
bridge '(function(){var a=[].slice.call(document.querySelectorAll("textarea,input[type=text],input:not([type])")).filter(function(e){return e.offsetParent});if(!a.length)return "no-input";var e=a[a.length-1];e.focus();e.value="حديث عن النية";e.dispatchEvent(new Event("input",{bubbles:true}));return "set:"+e.value;})()'
dump_ui || true
say "  الخانة: $(longwords)"
shot "hadith-typed"
if tap_any "إرسال"; then
  sleep 10
  dump_ui || true
  say "  الرد: $(longwords)"
  say "  كل الكلمات: $(words)"
  shot "hadith-answer"
fi

say ""
say "=== خلاص ==="
say "  الصور: $N"
