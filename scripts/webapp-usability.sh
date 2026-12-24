#!/usr/bin/env bash
# A person's first hour in the app, driven with real taps on the emulator.
#
# Nothing here asserts a fix. It records, in order, what a user sees: the words on the screen at each
# step, how long the screen took to arrive, and one frame per step. The point is to find the places
# where a normal person would get stuck, not to prove that the app works.
#
# The first attempt at this measured nothing: the exact-alarm dialog came up over the home page a few
# seconds after launch and, being modal, it emptied the accessibility tree - every later step read the
# dialog instead of the app and could not find a single button. So every step now answers whatever
# Android sheet is up before it reads the screen, and a tab that cannot be found by its label is
# reached through the page's own router and said so out loud.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-use.txt"
UI=/tmp/ui-use.xml
STEP=0
SHOT=0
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

# Every word on the screen, so a finding can quote the screen instead of my memory of it.
grab() { grep -oE "text=\"$1\"" "$UI" 2>/dev/null | head -1 | sed 's/^text="//; s/"$//'; }

allwords() {
  grep -oE 'text="[^"]{1,40}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | head -40 | tr '\n' '·'
}

shot() {
  SHOT=$((SHOT + 1))
  local f="screenshot-use-$(printf %02d "$SHOT")-$1.png"
  adb exec-out screencap -p > "$f" 2>/dev/null || true
  say "  frame: $f"
}

tap_word() {
  local target="$1" bounds
  dump_ui || return 1
  bounds=$(tr '<' '\n' < "$UI" | grep -F "$target" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -n "$bounds" ] || return 1
  set -- $(echo "$bounds" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 )) >/dev/null 2>&1
}

tap_any() {
  local w
  for w in "$@"; do
    if tap_word "$w"; then say "  › دُس «$w»"; return 0; fi
  done
  say "  › مش لاقي ولا واحد من: $*"
  return 1
}

# A tab: by its own label when the page's tree is readable, otherwise through the page's router.
go() {
  local label="$1" screen="$2"
  if tap_word "$label"; then say "  › دُس «$label»"; return 0; fi
  say "  › «$label» مش في شجرة الشاشة — فتحتها من راوتر الصفحة ($screen)"
  bridge "(function(){try{showScreen('$screen');return 'ok';}catch(e){return 'err:'+e.message}})()"
  sleep 2
}

# Seconds until a word shows up. This is the "is it slow" number, measured the way a person feels it.
waitfor() {
  local w="$1" max="${2:-20}" t0=$SECONDS
  while [ $((SECONDS - t0)) -lt "$max" ]; do
    if dump_ui && grep -qF "$w" "$UI"; then echo "$((SECONDS - t0))s"; return 0; fi
    sleep 1
  done
  echo ">${max}s"
  return 1
}

answer_sheets() {
  local i
  for i in 1 2 3 4; do
    dump_ui || return 0
    if grep -qF "While using the app" "$UI" 2>/dev/null; then tap_word "While using the app" || true
    elif grep -qF "أثناء استخدام التطبيق" "$UI" 2>/dev/null; then tap_word "أثناء استخدام التطبيق" || true
    elif grep -qF "الأذان محتاج إذن المنبهات الدقيقة" "$UI" 2>/dev/null; then say "  (شيت إذن المنبهات كان مفتوح — دُس «مش دلوقتي»)"; tap_word "مش دلوقتي" || true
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

# The page's own answer, written where the frame and the evidence file can both read it.
#
# The bridge fires a script and forgets it, so every answer it gave lived in my memory of the run.
# This puts the answer into the page: the screenshot shows it, uiautomator reads it, and the line in
# the evidence file quotes the page instead of quoting me. Presses here go through the page's own
# click handler - the finger path is the taps above, and when the two disagree the finger wins.
page() {
  bridge "(function(){var out;try{out=String(($1));}catch(e){out='ERR '+e.message;}
    var d=document.getElementById('harness-note');
    if(!d){d=document.createElement('div');d.id='harness-note';
      d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483647;pointer-events:none;background:#000;color:#0f0;font:13px monospace;padding:6px;direction:ltr';
      document.body.appendChild(d);}
    d.textContent='HN '+out;return out;})()" >/dev/null 2>&1 || true
  sleep 1
  dump_ui || true
  local note
  note=$(grep -oE 'text="HN [^"]*"' "$UI" | head -1 | sed 's/^text="HN //; s/"$//')
  if [ -n "$note" ]; then say "  الصفحة: $note"; else say "  الصفحة: (مفيش جواب — الجسر مارجعش)"; fi
}

step() {
  STEP=$((STEP + 1))
  say ""
  say "=== [$STEP] $1 ==="
  answer_sheets
}

here() { dump_ui || true; say "  على الشاشة: $(allwords)"; }

expect() {
  local label="$1"; shift
  local w found="لأ"
  for w in "$@"; do if grep -qF "$w" "$UI" 2>/dev/null; then found="$w"; break; fi; done
  say "  $label: $found"
}

say "=== تليفون عمره ما فتح التطبيق، وشخص لسه مثبّته ==="
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

step "أول فتحة: الشاشة اللي بيشوفها الشخص، وإمتى بيطلب الاسم"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
say "  أول كلمة من التطبيق بعد: $(waitfor "رمضان" 60)"
say "  شيت الاسم ظهر بعد: $(waitfor "نناديك" 40)"
answer_sheets
sleep 2
here
shot "first-screen"

step "الأونبوردنج: كتابة الاسم"
# The input is a WebView field with an empty value, so uiautomator has no text to find it by and the
# tap by text could not open it. The page knows where its own field is.
if tap_any "اسمك"; then
  adb shell input text "Ahmed" >/dev/null 2>&1 || true
  sleep 1
  here
  shot "name-typed"
  if tap_any "التالي" "متابعة" "يلا"; then
    sleep 4
    answer_sheets
    here
    shot "after-name"
  fi
else
  here
  shot "no-name-field"
  say "  الخانة في الصفحة: $(page "(function(){var e=document.getElementById('name-ask-input');return e?('موجودة '+(e.offsetParent?'وظاهرة':'ومخفية')):'مفيش';})()" | sed 's/^  الصفحة: //')"
  page "(function(){var e=document.getElementById('name-ask-input');if(!e)return 'no-input';e.focus();e.value='Ahmed';e.dispatchEvent(new Event('input',{bubbles:true}));return 'value='+e.value;})()"
  shot "name-typed-by-page"
  page "(function(){var b=document.querySelector('[data-action=name-ask-save]');if(!b)return 'no-button';b.click();return 'pressed تمام';})()"
  sleep 3
  answer_sheets
  say "  الاسم في الحالة: $(page "state.userName||'(فاضي)'" | sed 's/^  الصفحة: //')"
  here
  shot "after-name"
fi

step "شيتات أول تشغيل: المدينة وأي حاجة تانية"
answer_sheets
sleep 3
here
shot "after-sheets"

step "الرئيسية: إيه اللي قدامه"
go "الرئيسية" "home"
sleep 3
answer_sheets
here
shot "home"

step "تنزيل تسجيلات الأذكار: بيحصل لوحده؟"
# The wrapper fetches the morning and evening recordings on open, and until now nothing measured it.
say "  من اللوج: $(adb logcat -d 2>/dev/null | grep -F "session recordings" | tail -2 | tr -d '\r' | tr '\n' ' ')"
say "  ذِكر التنزيل في اللوج: $(adb logcat -d 2>/dev/null | grep -c "RamadanPlusDhikr" || true) سطر"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusDhikr" | tail -6 | sed 's/^/    /' | tee -a "$OUT"

step "تاب القرآن"
go "قرآن" "quran"
say "  وقت الوصول: $(waitfor "اقرأ" 20)"
here
shot "quran-tab"

step "قراءة صفحة من المصحف"
if tap_any "اقرأ" "المصحف" "ابدأ من صفحة"; then
  say "  وقت الوصول: $(waitfor "البقرة" 25)"
  here
  shot "quran-page"
  say "  الصفحة قبل السحب: $(grab 'صفحة [^ ]+ من')"
  adb shell input swipe 540 1300 540 600 400 >/dev/null 2>&1 || true
  sleep 2
  here
  say "  بعد سحب لتحت: $(grab 'صفحة [^ ]+ من')"
  shot "quran-scrolled"
  adb shell input swipe 650 800 120 800 350 >/dev/null 2>&1 || true
  sleep 2
  dump_ui || true
  say "  بعد سحب بالعرض: $(grab 'صفحة [^ ]+ من')"
  shot "quran-swiped-side"
fi

step "تاب العبادات"
go "عبادات" "worship"
say "  وقت الوصول: $(waitfor "الصلاة" 20)"
here
shot "worship"

step "تسجيل صلاة"
# The tap by text could not press this one: uiautomator hands back the label's box, not the button's,
# and the screen did not change. Both paths are recorded, so the next reader knows which one ran.
if tap_any "سجّل" "تم" "الفجر" "الظهر"; then
  sleep 3
  answer_sheets
  here
  shot "prayer-tapped"
fi
say "  أزرار الصلاة في الصفحة: $(page "(function(){var a=[].slice.call(document.querySelectorAll('[data-action=toggle-prayer]'));return a.length+' ['+a.map(function(b){return b.dataset.key+(b.classList.contains('done')?'✓':'')}).join(' ')+']';})()" | sed 's/^  الصفحة: //')"
say "  قبل الضغط: $(page "JSON.stringify(state.today.prayers||{})" | sed 's/^  الصفحة: //')"
page "(function(){var b=document.querySelector('[data-action=toggle-prayer][data-key=Fajr]');if(!b)return 'no-button';b.click();return 'pressed Fajr';})()"
sleep 3
say "  بعد الضغط: $(page "JSON.stringify(state.today.prayers||{})" | sed 's/^  الصفحة: //')"
here
shot "prayer-recorded"

step "تاب التحديات / يومي"
go "التحديات" "challenges"
say "  وقت الوصول: $(waitfor "التحديات" 20)"
here
shot "challenges"

step "إضافة عمل في يومي: الصف بيتداس ولا لازم ✓"
dump_ui || true
say "  العداد قبل: $(grab 'أعمال اليوم')"
if tap_word "قراءة صفحة من القرآن"; then
  say "  › دُس على صف العمل نفسه"
  sleep 3
  dump_ui || true
  say "  العداد بعد الصف: $(grab 'أعمال اليوم')"
  here
  shot "deed-row-tapped"
fi
if tap_word "✓"; then
  say "  › دُس على دايرة ✓"
  sleep 3
  dump_ui || true
  say "  العداد بعد ✓: $(grab 'أعمال اليوم')"
  here
  shot "deed-ticked"
fi
say "  أعمال اليوم في الحالة: $(page "(function(){var d=state.today.deedsDone||{};return Object.keys(d).filter(function(k){return d[k]}).length+' من '+state.today.deeds.length;})()" | sed 's/^  الصفحة: //')"
page "(function(){var a=[].slice.call(document.querySelectorAll('[data-action=toggle-deed]'));if(!a.length)return 'no-deed-buttons';a[0].click();return 'pressed deed '+a[0].dataset.index;})()"
sleep 2
say "  بعد الضغط: $(page "(function(){var d=state.today.deedsDone||{};return Object.keys(d).filter(function(k){return d[k]}).length+' من '+state.today.deeds.length;})()" | sed 's/^  الصفحة: //')"
here
shot "deed-pressed"

step "تاب رحلتي"
go "رحلتي" "journey"
say "  وقت الوصول: $(waitfor "رحلة" 20)"
here
shot "journey"

step "المزيد: إيه اللي جواه"
go "المزيد" "more"
sleep 3
here
shot "more"

step "السبحة"
if tap_any "السبحة" "سبحة"; then
  sleep 3
  here
  shot "tasbih"
  for i in 1 2 3 4 5; do
    tap_word "سبحان" >/dev/null 2>&1 || adb shell input tap 360 900 >/dev/null 2>&1
    sleep 1
  done
  here
  shot "tasbih-counted"
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 2
fi

step "إذاعة القرآن"
if tap_any "إذاعة القرآن" "الإذاعة" "إذاعة"; then
  sleep 3
  here
  shot "radio"
  if tap_any "تشغيل" "شغّل"; then
    say "  بعد التشغيل: $(waitfor "إيقاف" 20)"
    sleep 4
    here
    shot "radio-playing"
    say "  اللوج: $(adb logcat -d 2>/dev/null | grep -iE 'radio|MediaPlayer' | tail -3 | tr '\n' ' ')"
    tap_any "إيقاف" >/dev/null 2>&1 || true
  fi
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 2
fi

step "تغيير المؤذن"
if tap_any "اختيار المؤذن" "المؤذن" "مؤذن"; then
  sleep 3
  here
  shot "muezzin-list"
  adb shell input tap 360 700 >/dev/null 2>&1 || true
  sleep 2
  here
  shot "muezzin-picked"
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 2
fi

step "تغيير المدينة"
if tap_any "المدينة" "مدينة"; then
  sleep 3
  here
  shot "city-screen"
  tap_any "دوّر على مدينة" "الإسكندرية" "القاهرة" "الجيزة" >/dev/null 2>&1 || true
  sleep 2
  here
  shot "city-picked"
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 2
fi

step "المساعد: سؤال مكتوب بالإنجليزي"
if tap_any "المساعد" "المساعد الذكي"; then
  sleep 3
  here
  shot "assistant"
  if tap_word "اكتب" || tap_word "اسأل" || adb shell input tap 360 1450 >/dev/null 2>&1; then
    adb shell input text "what time is fajr" >/dev/null 2>&1 || true
    sleep 1
    here
    shot "assistant-typed"
    tap_any "إرسال" "ابعث" >/dev/null 2>&1 || adb shell input keyevent KEYCODE_ENTER >/dev/null 2>&1 || true
    sleep 8
    here
    shot "assistant-answer-en"
  fi
fi

step "المساعد: سؤال بالعربي (عن طريق الجسر، لأن adb مابيكتبش عربي)"
bridge '(function(){var a=[].slice.call(document.querySelectorAll("textarea,input[type=text],input:not([type])")).filter(function(e){return e.offsetParent});if(!a.length)return "no-input";var e=a[a.length-1];e.focus();e.value="امتى الفجر النهاردة؟";e.dispatchEvent(new Event("input",{bubbles:true}));return "set:"+e.value;})()'
here
shot "assistant-arabic-typed"
# With the keyboard up the send button sits under it, so a tap at its box lands on the keyboard and
# nothing is sent. Both routes are recorded: the finger, then the page's own button.
tap_any "إرسال" "ابعث" >/dev/null 2>&1 || adb shell input keyevent KEYCODE_ENTER >/dev/null 2>&1 || true
sleep 10
here
shot "assistant-answer-ar"
say "  الخانة بعد الإرسال بالصباع: $(page "(function(){var e=document.getElementById('assist-input');return e?('['+e.value+']'):'مفيش خانة';})()" | sed 's/^  الصفحة: //')"
page "(function(){var e=document.getElementById('assist-input');if(!e)return 'no-input';if(!e.value)e.value='امتى الفجر النهاردة؟';var b=document.querySelector('[data-action=assist-send]');if(!b)return 'no-button';b.click();return 'pressed إرسال';})()"
sleep 6
say "  الخانة بعد ضغط الصفحة: $(page "(function(){var e=document.getElementById('assist-input');return e?('['+e.value+']'):'مفيش خانة';})()" | sed 's/^  الصفحة: //')"
say "  آخر الرد: $(page "(function(){var c=document.getElementById('assist-chat');if(!c)return 'no-chat';return c.innerText.slice(-140).replace(/\n/g,' | ');})()" | sed 's/^  الصفحة: //')"
here
shot "assistant-answer-ar-page"

step "حسابي"
if tap_any "حسابي" "حسابى"; then
  sleep 3
  here
  shot "account"
fi

step "الرجوع: بيقفل التطبيق ولا بيرجع شاشة"
# Back is the one gesture every person uses and no run had ever pressed. On a gesture-navigation
# phone a plain Activity only receives it through onBackPressed, so an app that handles onKeyDown
# alone leaves the app from any screen - and it looks like nothing happened until it closes.
say "  الشاشة قبل الرجوع: $(adb shell dumpsys activity activities 2>/dev/null | grep -m1 "$PKG/.MainActivity" | tr -d '\r' | sed 's/^ *//' | cut -c1-80)"
go "قرآن" "quran"
sleep 3
here
shot "back-before"
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
sleep 3
answer_sheets
say "  بعد الرجوع، التطبيق حي؟ PID $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"
say "  في المقدمة؟ $(adb shell dumpsys activity activities 2>/dev/null | grep -c "topResumedActivity.*$PKG" || true)"
here
shot "back-after"

step "آخر حاجة: رجوع للرئيسية"
go "الرئيسية" "home"
sleep 3
here
shot "home-again"

say ""
say "=== خلاص ==="
say "  عدد الصور: $SHOT · عدد الخطوات: $STEP"
say "  التطبيق اللي اشتغل: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionName | tr -d '\r')"
