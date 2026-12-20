#!/usr/bin/env bash
# A person's first hour in the app, driven with real taps on the emulator.
#
# Nothing here asserts a fix. It records, in order, what a user sees: the words on the screen at each
# step, how long the screen took to arrive, and one frame per step. The point is to find the places
# where a normal person would get stuck, not to prove that the app works.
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

# The words actually on the screen, in reading order, so a finding can quote the screen.
words() {
  grep -oE 'text="[^"]{1,28}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | head -16 | tr '\n' '·'
}

shot() {
  SHOT=$((SHOT + 1))
  local f="screenshot-use-$(printf %02d "$SHOT")-$1.png"
  adb exec-out screencap -p > "$f" 2>/dev/null || true
  echo "  frame: $f"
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
    if tap_word "$w"; then echo "  › دُس «$w»"; return 0; fi
  done
  echo "  › مش لاقي ولا واحد من: $*"
  return 1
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

# Any Android sheet that is not the subject of the run is answered before the screen is read.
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

step() {
  STEP=$((STEP + 1))
  say ""
  say "=== [$STEP] $1 ==="
}

# What is on the screen now, and did the word we expected turn up.
here() {
  dump_ui || true
  say "  على الشاشة: $(words)"
}

expect() {
  local label="$1"; shift
  local w found="لأ"
  for w in "$@"; do
    if grep -qF "$w" "$UI" 2>/dev/null; then found="$w"; break; fi
  done
  say "  $label: $found"
}

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
}

say "=== a phone that has never opened the app, and a person who just installed it ==="
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

step "أول فتحة: الشاشة اللي بيشوفها الشخص"
adb logcat -c >/dev/null 2>&1 || true
T0=$SECONDS
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
say "  استنى: $(waitfor "رمضان" 60) لحد أول كلمة من التطبيق"
answer_sheets
sleep 3
here
shot "first-screen"

step "الأونبوردنج: الاسم"
if tap_word "اسمك"; then
  say "  › دُس خانة الاسم"
  adb shell input text "Ahmed" >/dev/null 2>&1 || true
  sleep 1
  here
  shot "name-typed"
  if tap_any "التالي" "متابعة" "يلا"; then
    say "  بعد «التالي»: $(waitfor "أهلا" 25) لكلمة ترحيب"
    answer_sheets
    sleep 2
    here
    shot "after-name"
  fi
else
  say "  › خانة الاسم مش موجودة (يمكن الشاشة اتغيّرت)"
  here
  shot "no-name-field"
fi

step "أي شيت تاني قبل ما نبدأ"
answer_sheets
sleep 2
here
shot "after-sheets"

step "الرئيسية"
if tap_any "الرئيسية" "الرئيسة"; then
  sleep 3
  here
  shot "home"
fi

step "تاب القرآن"
if tap_any "قرآن" "القرآن"; then
  say "  وقت الوصول: $(waitfor "اقرأ" 20)"
  here
  shot "quran-tab"
fi

step "قراءة صفحة من المصحف"
if tap_any "اقرأ" "المصحف" "ابدأ من صفحة"; then
  say "  وقت الوصول: $(waitfor "البقرة" 25)"
  here
  shot "quran-page"
  adb shell input swipe 540 1300 540 600 400 >/dev/null 2>&1 || true
  sleep 2
  here
  shot "quran-scrolled"
fi

step "تاب العبادات"
if tap_any "عبادات" "العبادات"; then
  say "  وقت الوصول: $(waitfor "الصلاة" 20)"
  here
  shot "worship"
fi

step "تسجيل صلاة من تاب العبادات"
if tap_any "سجّل" "تم" "الفجر" "الظهر"; then
  sleep 3
  answer_sheets
  here
  shot "prayer-tapped"
fi

step "تاب التحديات / يومي"
if tap_any "التحديات" "يومي"; then
  say "  وقت الوصول: $(waitfor "التحديات" 20)"
  here
  shot "challenges"
fi

step "إضافة عمل في يومي"
if tap_any "أعمال اليوم" "سجّل العمل" "أضف" "عمل صالح" "أعمال"; then
  sleep 3
  here
  shot "deed"
fi

step "تاب رحلتي"
if tap_any "رحلتي"; then
  say "  وقت الوصول: $(waitfor "رحلة" 20)"
  here
  shot "journey"
fi

step "المزيد — إيه اللي جواه"
if tap_any "المزيد"; then
  sleep 3
  here
  shot "more"
fi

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
  if tap_any "تشغيل" "شغّل" "▶"; then
    say "  بعد التشغيل: $(waitfor "إيقاف" 20)"
    sleep 4
    here
    shot "radio-playing"
    say "  اللوج: $(adb logcat -d 2>/dev/null | grep -iE 'radio|MediaPlayer|AudioTrack' | tail -3 | tr '\n' ' ')"
    tap_any "إيقاف" "⏸" >/dev/null 2>&1 || true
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

step "المساعد — سؤال بالإنجليزي"
if tap_any "المساعد" "المساعد الذكي"; then
  sleep 3
  here
  shot "assistant"
  if tap_word "اكتب" || tap_word "اسأل" || adb shell input tap 360 1450 >/dev/null 2>&1; then
    adb shell input text "what time is fajr" >/dev/null 2>&1 || true
    sleep 1
    here
    shot "assistant-typed"
    tap_any "إرسال" "➤" "ابعث" >/dev/null 2>&1 || adb shell input keyevent KEYCODE_ENTER >/dev/null 2>&1 || true
    sleep 8
    here
    shot "assistant-answer-en"
  fi
fi

step "المساعد — سؤال بالعربي"
bridge '(function(){var a=[].slice.call(document.querySelectorAll("textarea,input[type=text],input:not([type])")).filter(function(e){return e.offsetParent});if(!a.length)return "no-input";var e=a[a.length-1];e.focus();e.value="امتى الفجر النهاردة؟";e.dispatchEvent(new Event("input",{bubbles:true}));return "set:"+e.value;})()'
here
shot "assistant-arabic-typed"
tap_any "إرسال" "➤" "ابعث" >/dev/null 2>&1 || adb shell input keyevent KEYCODE_ENTER >/dev/null 2>&1 || true
sleep 10
here
shot "assistant-answer-ar"
say "  اللوج: $(adb logcat -d 2>/dev/null | grep -iE 'assistant|assist' | tail -3 | tr '\n' ' ')"

step "حسابي"
if tap_any "حسابي"; then
  sleep 3
  here
  shot "account"
fi

step "آخر حاجة: رجوع للرئيسية"
tap_any "الرئيسية" >/dev/null 2>&1 || true
sleep 3
here
shot "home-again"

say ""
say "=== خلاص ==="
say "  عدد الصور: $SHOT · عدد الخطوات: $STEP"
say "  التطبيق اللي اشتغل: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionName | tr -d '\r')"
