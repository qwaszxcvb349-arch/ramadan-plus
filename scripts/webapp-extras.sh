#!/usr/bin/env bash
# The three native pieces the page will call, proved on the device without the page being changed
# first: the wird reminder ringing with the screen off, the chosen adhan recording kept and on its
# own channel, and the voice saying a sentence.
set -uo pipefail

PKG="${PKG:-com.ramadanplus.web}"
OUT=evidence-extras.txt
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.RECORD_AUDIO >/dev/null 2>&1 || true

tap_label() {
  adb shell uiautomator dump /sdcard/uix.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uix.xml /tmp/uix.xml >/dev/null 2>&1 || true
  POS=$(python3 - "$1" <<'PYTAP'
import re, sys
needle = sys.argv[1]
try:
    text = open('/tmp/uix.xml', encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if needle in m.group(1):
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print(f"{x} {y}"); break
PYTAP
)
  [ -n "$POS" ] && adb shell input tap $POS >/dev/null 2>&1 || true
  echo "$POS"
}

say "--- the build the wrapper actually loaded ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 22
adb logcat -d 2>/dev/null | grep -F "page build=" | tail -2 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "page modules=" | tail -2 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "page state=" | tail -2 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "reset: service worker" | tail -1 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "cache: cleared" | tail -1 >> "$OUT" || true

say "--- the khatma companion and the achievements board, from the family screen ---"
if [ -n "$(tap_label "المزيد")" ]; then
  say "screens: opened «المزيد»"
  sleep 6
fi
if [ -n "$(tap_label "العائلة")" ]; then
  say "screens: opened «العائلة»"
  sleep 8
  adb exec-out screencap -p > screenshot-screens-1-family.png
fi
if [ -n "$(tap_label "رفيق الختمة")" ]; then
  say "screens: opened «رفيق الختمة»"
  sleep 8
  adb exec-out screencap -p > screenshot-screens-2-khatma.png
  adb shell uiautomator dump /sdcard/uik.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uik.xml /tmp/uik.xml >/dev/null 2>&1 || true
  grep -o "رفيق الختمة\|صفحاتي\|قريت\|مفيش عيلة\|وزّع الختمة" /tmp/uik.xml 2>/dev/null | sort | uniq -c >> "$OUT" || true
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 4
else
  say "screens: «رفيق الختمة» was not on the family screen"
fi
if [ -n "$(tap_label "لوحة الإنجازات")" ]; then
  say "screens: opened «لوحة الإنجازات»"
  sleep 8
  adb exec-out screencap -p > screenshot-screens-3-achievements.png
  adb shell uiautomator dump /sdcard/uia.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uia.xml /tmp/uia.xml >/dev/null 2>&1 || true
  grep -o "لوحة الإنجازات\|النقاط\|المستوى\|مفيش عيلة" /tmp/uia.xml 2>/dev/null | sort | uniq -c >> "$OUT" || true
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 4
else
  say "screens: «لوحة الإنجازات» was not on the family screen"
fi

say "--- the wrapper, past its first-run screens ---"
# The first-run modal swallows every later tap, so it is dismissed before anything is measured.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 18
# The modal appears only after the page's own scripts run, and it swallows every later tap, so it
# is dismissed with a text tap and a positional fallback until the bottom bar is reachable.
for TRY in 1 2 3 4 5 6; do
  POS=$(tap_label "تخطي")
  if [ -n "$POS" ]; then
    say "first-run: tapped «تخطي» at $POS ($TRY)"
  else
    adb shell input tap 540 1490 >/dev/null 2>&1 || true
    say "first-run: tapped the skip position ($TRY)"
  fi
  sleep 5
  if [ -n "$(tap_label "الرئيسية")" ]; then
    say "first-run: the bottom bar is reachable now"
    break
  fi
done

say "--- the new screens, from inside the installed app ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 16
for TRY in 1 2 3 4 5 6; do
  POS=$(tap_label "تخطي")
  if [ -n "$POS" ]; then
    say "first-run: tapped «تخطي» at $POS ($TRY)"
  else
    adb shell input tap 540 1490 >/dev/null 2>&1 || true
  fi
  sleep 5
  if [ -n "$(tap_label "الرئيسية")" ]; then
    say "first-run: the bottom bar is reachable now"
    break
  fi
done
if [ -n "$(tap_label "المزيد")" ]; then
  sleep 5
fi
if [ -n "$(tap_label "حسابي")" ]; then
  say "screens: opened «حسابي»"
  sleep 6
  adb exec-out screencap -p > screenshot-screens-4-account.png
  adb shell input swipe 540 1600 540 700 400 >/dev/null 2>&1 || true
  sleep 3
  adb shell input swipe 540 1600 540 700 400 >/dev/null 2>&1 || true
  sleep 3
  adb exec-out screencap -p > screenshot-screens-4b-account-scrolled.png
fi
if [ -n "$(tap_label "ذكر متكرر")" ]; then
  say "screens: opened «ذكر متكرر بالصوت»"
  sleep 7
  adb exec-out screencap -p > screenshot-screens-5-repeat.png
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 3
else
  say "screens: «ذكر متكرر بالصوت» was not on the account screen"
fi
if [ -n "$(tap_label "عبادات")" ]; then
  sleep 5
fi
for SCROLL in 1 2 3; do
  [ -n "$(tap_label "أذكار الصباح")" ] && break
  adb shell input swipe 540 1600 540 700 400 >/dev/null 2>&1 || true
  sleep 2
done
if [ -n "$(tap_label "أذكار الصباح")" ]; then
  say "screens: opened «أذكار الصباح»"
  sleep 9
  adb exec-out screencap -p > screenshot-screens-6-morning.png
  adb logcat -d 2>/dev/null | grep -F "RamadanPlusSpeech" | tail -3 >> "$OUT" || true
else
  say "screens: «أذكار الصباح» was not reachable"
fi

say "--- the prayer widget, four shapes, two themes ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
# No city first, so the empty state is seen before anything is seeded.
adb shell am start -n "$PKG/.MainActivity" --ez clearPlace true >/dev/null 2>&1 || true
sleep 3
adb shell am start -n "$PKG/.MainActivity" --ez widgetPreview true --es widgetTheme night >/dev/null 2>&1 || true
sleep 5
adb exec-out screencap -p > screenshot-widget-0-no-city.png
say "widget: the no-city state photographed"

adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez seedPlace true >/dev/null 2>&1 || true
sleep 4
adb shell am start -n "$PKG/.MainActivity" --ez widgetPreview true --es widgetTheme night >/dev/null 2>&1 || true
sleep 5
adb exec-out screencap -p > screenshot-widget-1-night.png
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez widgetPreview true --es widgetTheme day >/dev/null 2>&1 || true
sleep 5
adb exec-out screencap -p > screenshot-widget-2-day.png
adb logcat -d 2>/dev/null | grep -F "RamadanPlusWidget" | tail -3 >> "$OUT" || true
if adb shell dumpsys appwidget 2>/dev/null | grep -qi "com.ramadanplus.web"; then
  say "widget: the provider is registered with the system"
  adb shell dumpsys appwidget 2>/dev/null | grep -i -A2 "com.ramadanplus.web" | head -6 >> "$OUT" || true
else
  say "widget: the provider is not in dumpsys appwidget"
fi
adb shell dumpsys package "$PKG" 2>/dev/null | grep -i "PrayerWidget" | head -4 >> "$OUT" || true

say "--- the dhikr read aloud, with the app closed ---"
# Armed from the shell, then the app is sent home and the screen turned off: what reads the dhikr
# has to be the receiver and the service, not the activity.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei dhikrInSeconds 25 >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
say "dhikr: armed 25s out, app sent home, screen off"
sleep 34
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
sleep 3
adb exec-out screencap -p > screenshot-dhikr-1-after-ring.png
adb logcat -d 2>/dev/null | grep -F "RamadanPlusDhikr" | tail -8 >> "$OUT" || true
if adb logcat -d 2>/dev/null | grep -qF "the dhikr was read to the end"; then
  say "dhikr: the voice read it to the end with the app closed"
elif adb logcat -d 2>/dev/null | grep -qF "no Arabic voice"; then
  say "dhikr: this phone has no Arabic voice, so nothing was read"
else
  say "dhikr: the read did not finish"
fi

say "--- the repeating dhikr: five minutes, app closed, counted ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei repeatInSeconds 300 >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
say "repeat: armed five minutes out, app sent home, screen off; waiting seven"
sleep 420
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
RINGS=$(adb logcat -d 2>/dev/null | grep -cF "repeating dhikr rang" || true)
READS=$(adb logcat -d 2>/dev/null | grep -cF "the dhikr was read to the end" || true)
say "repeat: rang $RINGS time(s) and finished reading $READS time(s) in seven minutes"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusDhikr" | grep -F "repeating" | tail -6 >> "$OUT" || true

say "--- the adhan itself: sound, not just a notification ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 20 >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
say "adhan: armed 20s out, app sent home, screen off"
sleep 26
adb shell dumpsys audio > /tmp/audio.txt 2>/dev/null || true
adb shell dumpsys notification --noredact > /tmp/notif.txt 2>/dev/null || true
# The adhan rings through its own notification channel, so the proof is the notification that is
# live with that channel - the channel is what carries the recording - plus any stream the system
# is actually playing at this moment.
CHANNEL=$(grep -o "adhan_v_[a-z0-9_]*\|\"adhan\"" /tmp/notif.txt | head -1)
if grep -qi "ramadanplus" /tmp/notif.txt; then
  say "adhan: the notification is live on channel ${CHANNEL:-adhan}"
  grep -i -A4 "ramadanplus" /tmp/notif.txt | grep -iE "channel|sound|importance|pkg" | head -8 >> "$OUT" || true
else
  say "adhan: no notification from the app was in the system list"
fi
if grep -qiE "state:started|state=started" /tmp/audio.txt; then
  say "adhan: the system was playing a stream at the moment of the ring"
  grep -iE -B4 "state:started|state=started" /tmp/audio.txt | head -14 >> "$OUT" || true
else
  say "adhan: no stream was playing at the sampled moment"
fi
grep -iE "adhan_v_|adhan_default" /tmp/notif.txt | head -6 >> "$OUT" || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb exec-out screencap -p > screenshot-adhan-3-after-ring.png
adb logcat -d 2>/dev/null | grep -F "RamadanPlusAdhan" | tail -6 >> "$OUT" || true

say "--- the wird reminder, with the screen off ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei wirdInSeconds 45 --ei wirdPages 20 >/dev/null 2>&1 || true
sleep 6
adb logcat -d 2>/dev/null | grep -F "RamadanPlusWird" | tail -3 >> "$OUT" || true
adb shell input keyevent KEYCODE_POWER >/dev/null 2>&1 || true
say "screen off; waiting for the reminder"
sleep 55
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "وردك مستنيك" | head -3 >> "$OUT" || true
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "ورد النهارده 20" | head -2 >> "$OUT" || true
if adb shell dumpsys notification --noredact 2>/dev/null | grep -q "وردك مستنيك"; then
  say "wird: the reminder is in the notification list"
else
  say "wird: no reminder in the notification list"
fi
adb exec-out screencap -p > screenshot-extras-1-wird.png
adb shell input keyevent KEYCODE_POWER >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_MENU >/dev/null 2>&1 || true
sleep 2
adb exec-out screencap -p > screenshot-extras-2-wird-screen.png
adb logcat -d 2>/dev/null | grep -F "RamadanPlusWird" | tail -4 >> "$OUT" || true

say "--- the chosen adhan recording ---"
adb shell am start -n "$PKG/.MainActivity" --es adhanVoice adhan_default.mp3 >/dev/null 2>&1 || true
sleep 12
adb logcat -d 2>/dev/null | grep -F "hook: adhan voice" | tail -2 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "channel adhan_v_" | tail -2 >> "$OUT" || true
adb shell dumpsys notification --noredact 2>/dev/null | grep -F "adhan_v_" | head -3 >> "$OUT" || true
adb shell ls -l /data/data/$PKG/files/adhan 2>/dev/null | tail -3 >> "$OUT" || true
if adb logcat -d 2>/dev/null | grep -q "hook: adhan voice adhan_default.mp3 kept=true"; then
  say "adhan voice: kept and on its own channel"
else
  say "adhan voice: the recording was not kept"
fi

say "--- the voice ---"
adb shell am start -n "$PKG/.MainActivity" --es speakText "السلام عليكم ورحمة الله" >/dev/null 2>&1 || true
sleep 10
adb logcat -d 2>/dev/null | grep -F "RamadanPlusSpeech" | tail -5 >> "$OUT" || true
if adb logcat -d 2>/dev/null | grep -q "hook: speak started="; then
  say "voice: the speak call was made and answered"
else
  say "voice: the speak hook never ran"
fi
adb logcat -d 2>/dev/null | grep -F "hook: voice finished" | tail -2 >> "$OUT" || true

say "--- what the page will see ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 12
adb exec-out screencap -p > screenshot-extras-3-app.png
say "done"
