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
