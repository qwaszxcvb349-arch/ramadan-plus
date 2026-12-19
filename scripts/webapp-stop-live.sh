#!/usr/bin/env bash
# «إيقاف» pressed on a sound that is actually playing, measured on the system's own audio player.
#
# The earlier attempt could not answer the question: it asked the app's own player, and the sound
# comes from the notification channel, so the app owns no player to ask. The system does. `dumpsys
# audio` lists every live playback with its state, and that list is what this reads before the tap,
# after it, and three seconds later.
#
# The sound is the adhan, because it is the longest one the app has (the default recording runs about
# 43 seconds, measured in the earlier audit), and the shade is opened before the alarm goes off so the
# tap lands while it is still ringing rather than after the clip has ended.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-stop-live.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# The live players, one line each, from `dumpsys audio`'s own players block.
players() {
  adb shell dumpsys audio 2>/dev/null \
    | sed -n '/players:/,/^ *$/p' \
    | grep -E "piid|state|uid" || true
}
started_count() { players | grep -c "state:started" || true; }

say "=== «إيقاف» on a live sound ==="
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true

# The alarm 40 seconds out, then the shade opened straight away and left open, so the notification
# appears in a shade that is already drawn and the button can be found without waiting for a dump.
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 40 >/dev/null 2>&1 || true
sleep 8
adb shell cmd statusbar expand-notifications >/dev/null 2>&1 || true
sleep 2
say "  the app's hook: $(adb logcat -d 2>/dev/null | grep -E 'hook: test adhan' | tail -1)"

waited=0
while [ "$waited" -lt 90 ]; do
  sleep 2
  waited=$((waited + 2))
  adb logcat -d 2>/dev/null | grep -qF "adhan for Test posted" && break
done
say "  ringing: $(adb logcat -d 2>/dev/null | grep -F 'adhan for Test posted' | tail -1)"
sleep 1

say "  the system's players just before the tap:"
players | sed 's/^/    /' >> "$OUT" || true
say "  started before the tap: $(started_count)"
adb exec-out screencap -p > screenshot-stop-live-1-shade.png 2>/dev/null || true

adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml > /tmp/ui-live.xml 2>/dev/null || true
rm -f /tmp/tap-live.txt
python3 - >> "$OUT" <<'PY2'
import re
xml = open('/tmp/ui-live.xml', errors='replace').read()
point = None
for node in re.findall(r'<node[^>]*>', xml):
    if 'إيقاف' not in node and 'ايقاف' not in node:
        continue
    bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        point = ((x1 + x2) // 2, (y1 + y2) // 2)
        break
print("  the stop button on the screen: " + (str(point) if point else "not in the view tree"))
if point:
    open('/tmp/tap-live.txt', 'w').write(str(point[0]) + " " + str(point[1]))
PY2

if [ -s /tmp/tap-live.txt ]; then
  read -r X Y < /tmp/tap-live.txt
  say "  pressing it at $X,$Y"
  adb shell input tap "$X" "$Y" >/dev/null 2>&1 || true
  sleep 1
  say "  the system's players just after the tap:"
  players | sed 's/^/    /' >> "$OUT" || true
  say "  started just after the tap: $(started_count)"
  sleep 3
  say "  the system's players three seconds later:"
  players | sed 's/^/    /' >> "$OUT" || true
  say "  started three seconds later: $(started_count)"
  adb exec-out screencap -p > screenshot-stop-live-2-after-tap.png 2>/dev/null || true
  adb shell dumpsys notification --noredact > /tmp/notif-live.txt 2>/dev/null || true
  if grep -q "pkg=com.ramadanplus.web" /tmp/notif-live.txt; then
    say "  the notification is still in the shade after the tap"
  else
    say "  the notification is gone from the shade after the tap"
  fi
  say "  the app's own line: $(adb logcat -d 2>/dev/null | grep -F 'the person stopped the sound' | tail -1)"
else
  say "  there was no stop button on the screen to press"
  grep -oE 'text="[^"]{1,40}"' /tmp/ui-live.xml 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT" || true
fi

say ""
say "  every player event since the buffer was cleared:"
adb shell dumpsys audio 2>/dev/null | grep -E "player .*event:(started|stopped)" | sed 's/^/    /' >> "$OUT" || true
adb shell cmd statusbar collapse >/dev/null 2>&1 || true

before=$(grep -m1 "started before the tap:" "$OUT" | grep -oE "[0-9]+$")
after=$(grep -m1 "started just after the tap:" "$OUT" | grep -oE "[0-9]+$")
later=$(grep -m1 "started three seconds later:" "$OUT" | grep -oE "[0-9]+$")
say ""
say "=== the verdict ==="
if [ -n "${before:-}" ] && [ "$before" -gt 0 ] && [ -n "${after:-}" ] && [ "$after" -lt "$before" ]; then
  say "  the sound was playing when the button was pressed and was not playing after it"
else
  say "  not proven (started before=${before:-?}, after=${after:-?}, three seconds later=${later:-?})"
fi
