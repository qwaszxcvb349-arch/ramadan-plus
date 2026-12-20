#!/usr/bin/env bash
# Do the app's notifications actually make a sound on this phone?
#
# The complaint was that everything arrives silently: the adhan, the reminders, the morning and
# evening dhikr. A channel's sound is fixed when the channel is created, so a phone that has been
# updated over itself for weeks can be holding a silent channel that no later build can change - and
# the app goes on posting notifications that look right in every log line. This run reads the channels
# the phone actually holds, makes the app repair them, posts a real adhan, and asks the system's own
# audio dump whether a player started.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-channels.txt"
N=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

shot() { N=$((N + 1)); local f="screenshot-channels-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

say "=== قنوات الإشعارات: صوت ولا سكوت ==="
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell dnd off >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
say "  نسخة التطبيق: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionName | tr -d '\r')"
say "  وضع عدم الإزعاج: $(adb shell settings get global zen_mode 2>/dev/null | tr -d '\r')"
say "  صوت الوسائط: $(adb shell settings get system volume_music_speaker 2>/dev/null | tr -d '\r') / ١٥"

say ""
say "--- ١) التطبيق أول مرة: القنوات اللي بيتعملها إنشاء ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 26
say "  سطور القنوات:"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusChannels" | tail -8 | sed 's/^/    /' | tee -a "$OUT"
shot "first-open"

say ""
say "--- ٢) تقرير من التطبيق نفسه: كل قناة وimportanceها وصوتها ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ez testChannels true >/dev/null 2>&1 || true
sleep 8
adb logcat -d 2>/dev/null | grep -F "report: " | tail -1 | sed 's/.*report: //' | tr ' ' '\n' | sed 's/^/    /' | tee -a "$OUT"

say ""
say "--- ٣) القنوات من النظام نفسه (dumpsys notification) ---"
adb shell dumpsys notification --noredact 2>/dev/null | sed -n '/mNotificationChannels\|NotificationChannel{/,$p' | grep -E "NotificationChannel\{|importance=|sound=" | head -20 | sed 's/^/    /' | tee -a "$OUT" || true

say ""
say "--- ٤) أذان حقيقي بعد ٨ ثواني، والشاشة مقفولة ---"
# The adhan hook is read when the activity is created, not when it is already on screen: an `am start`
# onto a running app delivers onNewIntent and the hook never runs. The first attempt at this measured
# nothing for exactly that reason, so the app is stopped first and started cold.
adb shell cmd notification set_dnd off >/dev/null 2>&1 || true
adb shell settings put global zen_mode 0 >/dev/null 2>&1 || true
say "  zen بعد الإطفاء: $(adb shell settings get global zen_mode 2>/dev/null | tr -d '\r')"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 8 >/dev/null 2>&1 || true
sleep 12
say "  اللوج بعد الجدولة: $(adb logcat -d 2>/dev/null | grep -iE 'test adhan scheduled|adhan for' | tail -2 | tr '\n' ' ')"
adb shell input keyevent KEYCODE_POWER >/dev/null 2>&1 || true
sleep 18
adb shell dumpsys audio > /tmp/ch-audio.txt 2>/dev/null || true
adb shell dumpsys notification --noredact > /tmp/ch-notif.txt 2>/dev/null || true
say "  اللوج: $(adb logcat -d 2>/dev/null | grep -iE 'adhan for|adhan scheduled|RamadanPlusChannels' | tail -4 | tr '\n' ' ')"
say "  مشغّلات شغالة في الـaudio dump: $(grep -cE 'state:started' /tmp/ch-audio.txt 2>/dev/null)"
grep -E "state:started" /tmp/ch-audio.txt 2>/dev/null | head -4 | sed 's/^/    playing: /' | tee -a "$OUT" || true
say "  الإشعار موجود: $(grep -cF 'حان وقت الفجر' /tmp/ch-notif.txt 2>/dev/null) سطر"
grep -E "channel=|sound=" /tmp/ch-notif.txt 2>/dev/null | head -4 | sed 's/^/    /' | tee -a "$OUT" || true
say "  صوت المتصفح/النظام وقت الأذان: $(grep -E 'player [0-9]+' /tmp/ch-audio.txt 2>/dev/null | tail -3 | tr '\n' ' ' | cut -c1-300)"

say ""
say "--- ٥) بعد ٣ ثواني كمان: الصوت لسه شغال؟ ---"
sleep 3
adb shell dumpsys audio > /tmp/ch-audio2.txt 2>/dev/null || true
say "  مشغّلات شغالة: $(grep -cE 'state:started' /tmp/ch-audio2.txt 2>/dev/null)"

say ""
say "--- ٦) تذكير رفيق الذكر: بيتكلم؟ ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei dhikrInSeconds 5 >/dev/null 2>&1 || true
sleep 16
adb shell dumpsys audio > /tmp/ch-audio3.txt 2>/dev/null || true
say "  اللوج: $(adb logcat -d 2>/dev/null | grep -iE 'RamadanPlusDhikr|dhikr reminder|voice service' | tail -4 | tr '\n' ' ')"
say "  مشغّلات شغالة: $(grep -cE 'state:started' /tmp/ch-audio3.txt 2>/dev/null)"
grep -E "state:started" /tmp/ch-audio3.txt 2>/dev/null | head -3 | sed 's/^/    playing: /' | tee -a "$OUT" || true

say ""
say "=== خلاص ==="
say "  الصور: $N"
