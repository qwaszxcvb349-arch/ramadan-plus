#!/usr/bin/env bash
# What the app tells the phone, and what it plays.
#
# Ahmed's ask, in two parts: every notification channel the app has, when each one fires, and whether
# it carries a stop button; then every sound the app itself makes, with the app closed and the screen
# off, and whether a notification came with it.
#
# Nothing here is read out of the settings code. The channel a notification lands on, that channel's
# sound and the notification's buttons are read back from `dumpsys notification --noredact` while the
# notification is on screen; the sound is read from `dumpsys audio` at the same moment. A channel that
# never posts anything is listed from the dump and has no ring to show - which is said in words rather
# than left to look like a pass.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-notify-audit.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true

# ------------------------------------------------------------------ the channels the phone holds
say "--- every channel the system holds for $PKG ---"
adb shell dumpsys notification --noredact > /tmp/notif-all.txt 2>/dev/null || true
python3 - "$PKG" >> "$OUT" <<'PY'
import re, sys
pkg = sys.argv[1]
lines = open('/tmp/notif-all.txt', errors='replace').read().splitlines()
found = []
for i, line in enumerate(lines):
    if "mId='" not in line:
        continue
    if pkg not in "\n".join(lines[max(0, i - 40): i + 2]):
        continue
    mid = re.search(r"mId='([^']*)'", line)
    name = re.search(r"mName='([^']*)'", line)
    imp = re.search(r"mImportance=(\d+)", line)
    snd = re.search(r"mSound=([^,\n]+)", line)
    found.append("  channel {id} | name={name} | importance={imp} | sound={snd}".format(
        id=mid.group(1) if mid else "?",
        name=name.group(1) if name else "?",
        imp=imp.group(1) if imp else "?",
        snd=snd.group(1).strip() if snd else "none"))
if found:
    print("\n".join(dict.fromkeys(found)))
else:
    print("  the dump names no channel for the app")
PY

say ""
say "--- the raw channel block the dump holds for the app ---"
grep -A 24 "AppSettings: com.ramadanplus.web" /tmp/notif-all.txt 2>/dev/null | head -28 >> "$OUT" || true

# ------------------------------------------------------------------ what a posted notification is
read_back() {
  python3 - >> "$OUT" <<'PY'
import re
lines = open('/tmp/notif-fire.txt', errors='replace').read().splitlines()
posted = []
for i, line in enumerate(lines):
    if "pkg=com.ramadanplus.web" not in line:
        continue
    window = "\n".join(lines[i:i + 16])
    chan = re.search(r"channel=([A-Za-z0-9_]+)", line)
    mid = re.search(r"mId='([^']*)'", window)
    imp = re.search(r"mImportance=(\d+)", window)
    snd = re.search(r"mSound=([^,\n]+)", window)
    acts = re.search(r"actions=(\d+)", window)
    stop = "yes" if ("ACTION_STOP" in window or "قف" in window or (acts and acts.group(1) != "0")) else "no"
    posted.append(
        "  posted: channel={c} | name={n} | importance={i} | sound={s} | buttons={b} | stop button={st}".format(
            c=(chan.group(1) if chan else "?"),
            n=(mid.group(1) if mid else "?"),
            i=(imp.group(1) if imp else "?"),
            s=(snd.group(1).strip() if snd else "none"),
            b=(acts.group(1) if acts else "0"),
            st=stop))
if posted:
    print("\n".join(dict.fromkeys(posted)))
else:
    print("  posted: nothing of the app's was in the shade at that moment")
audio = open('/tmp/audio-fire.txt', errors='replace').read().splitlines()
played = [l.strip() for l in audio if re.search(r"player .*event:(started|stopped)", l)]
print("  audio: " + (" | ".join(played[-4:]) if played else "no player started"))
PY
  adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan|RamadanPlusDhikr|RamadanPlusWird|RamadanPlusReminders" | tail -4 >> "$OUT" || true
}

# fire <label> <log marker that means it rang> <seconds out> [extra am flags...]
# The app is opened, the alarm armed, then the phone goes home and dark: everything below happens with
# the app closed and the screen off, which is the only state that counts. The phone is read the moment
# the ring is in the log, because a notification that only lives while the voice speaks is gone by the
# time a fixed sleep is over.
fire() {
  local label="$1" marker="$2" secs="$3"; shift 3
  say ""
  say "--- $label: armed ${secs}s out, app closed, screen off ---"
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  # An empty buffer per test: a marker that means "it rang" has to mean it rang now, not half an hour
  # ago. The first version of this script matched an old line and reported a ring that never happened.
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" "$@" >/dev/null 2>&1 || true
  sleep 6
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
  adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
  local waited=0 rang=""
  while [ "$waited" -lt $((secs + 70)) ]; do
    sleep 2
    waited=$((waited + 2))
    rang=$(adb logcat -d 2>/dev/null | grep -F "$marker" | tail -1)
    [ -n "$rang" ] && break
  done
  if [ -n "$rang" ]; then
    say "  it rang: $rang"
  else
    say "  it did not ring within $((secs + 70))s"
  fi
  sleep 2
  adb shell dumpsys notification --noredact > /tmp/notif-fire.txt 2>/dev/null || true
  adb shell dumpsys audio > /tmp/audio-fire.txt 2>/dev/null || true
  read_back
  # Whether the sound lasted: a channel's recording can be cut short by the next thing that runs, so
  # the player is asked again a few seconds later.
  sleep 8
  adb shell dumpsys audio > /tmp/audio-fire-later.txt 2>/dev/null || true
  grep -E "player .*event:(started|stopped)" /tmp/audio-fire-later.txt | tail -2 | sed 's/^/  audio eight seconds later: /' >> "$OUT" || true
  adb exec-out screencap -p > "screenshot-notify-${label//[^A-Za-z0-9]/-}.png" 2>/dev/null || true
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  sleep 1
}

fire "adhan, default recording" "adhan for Test posted" 25 --ei adhanInSeconds 25
fire "wird reminder" "wird reminder posted" 25 --ei wirdInSeconds 25 --ei wirdPages 2
fire "dhikr read aloud" "dhikr reminder rang" 25 --ei dhikrInSeconds 25
fire "repeating dhikr" "repeating dhikr rang" 25 --ei repeatInSeconds 25
fire "iqama" "iqama for Maghrib posted" 25 --ei iqamaInSeconds 25 --es prayer Maghrib
fire "warning before the adhan" "warning for Maghrib posted" 25 --ei soonInSeconds 25 --es prayer Maghrib

# The chosen recording is its own channel, because a channel's sound is fixed when it is created. The
# page names the recording; the name the app would take from the page is handed to it here.
VOICE="${ADHAN_VOICE:-adhan_default.mp3}"
say ""
say "--- adhan on a chosen recording ($VOICE) ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es adhanVoice "$VOICE" >/dev/null 2>&1 || true
sleep 20
adb logcat -d 2>/dev/null | grep -E "adhan voice|channel adhan_v_" | tail -3 >> "$OUT" || true
fire "adhan on the chosen recording" "adhan for Test posted" 25 --ei adhanInSeconds 25

# ------------------------------------------------------------------ the stop button, pressed
# Opened shade, the button's place read out of the view tree, a real tap, and then the two things that
# have to be true afterwards: the notification is gone and the sound stopped. The adhan is the sound to
# press it on, because it is the one that lasts long enough to stop.
say ""
say "--- the stop button, pressed on a sound that is actually playing ---"
# The iqama's recording runs 19.7 seconds, so there is time to open the shade, read the button out of
# the view tree, ask the player what it is doing, tap, and ask again. The adhan was too long-lived for
# one run and too short for the next; this is the one that can be caught in the act.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei iqamaInSeconds 20 --es prayer Maghrib >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
waited=0
while [ "$waited" -lt 90 ]; do
  sleep 2
  waited=$((waited + 2))
  adb logcat -d 2>/dev/null | grep -qF "iqama for Maghrib posted" && break
done
say "  ringing: $(adb logcat -d 2>/dev/null | grep -F 'iqama for Maghrib posted' | tail -1)"
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb shell cmd statusbar expand-notifications >/dev/null 2>&1 || true
sleep 2
adb shell dumpsys audio > /tmp/audio-before-tap.txt 2>/dev/null || true
say "  the player just before the tap: $(grep -E "player .*event:(started|stopped)" /tmp/audio-before-tap.txt | tail -1)"
adb exec-out screencap -p > screenshot-stop-1-shade.png 2>/dev/null || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
if ! grep -q "إيقاف" /tmp/ui.xml 2>/dev/null; then
  adb shell input swipe 540 420 540 1100 400 >/dev/null 2>&1 || true
  sleep 2
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > /tmp/ui.xml 2>/dev/null || true
fi
rm -f /tmp/tap.txt
python3 - >> "$OUT" <<'PY2'
import re
xml = open('/tmp/ui.xml', errors='replace').read()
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
    open('/tmp/tap.txt', 'w').write(str(point[0]) + " " + str(point[1]))
PY2
if [ -s /tmp/tap.txt ]; then
  read -r X Y < /tmp/tap.txt
  say "  pressing it at $X,$Y"
  adb shell input tap "$X" "$Y" >/dev/null 2>&1 || true
  sleep 2
  adb shell dumpsys audio > /tmp/audio-after-tap.txt 2>/dev/null || true
  say "  the player just after the tap: $(grep -E "player .*event:(started|stopped)" /tmp/audio-after-tap.txt | tail -1)"
  adb exec-out screencap -p > screenshot-stop-2-after-tap.png 2>/dev/null || true
  adb shell dumpsys notification --noredact > /tmp/notif-after-tap.txt 2>/dev/null || true
  if grep -q "pkg=com.ramadanplus.web" /tmp/notif-after-tap.txt; then
    say "  it is still in the shade after the tap"
  else
    say "  it is gone from the shade after the tap"
  fi
  adb logcat -d 2>/dev/null | grep -F "the person stopped the sound" | tail -1 >> "$OUT" || true
  sleep 3
  adb shell dumpsys audio > /tmp/audio-after-tap-later.txt 2>/dev/null || true
  say "  the player three seconds later: $(grep -E "player .*event:(started|stopped)" /tmp/audio-after-tap-later.txt | tail -1)"
else
  say "  there was no stop button on the screen to press"
  say "  what the screen shows instead:"
  grep -oE 'text="[^"]{1,40}"' /tmp/ui.xml 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT" || true
fi
adb shell cmd statusbar collapse >/dev/null 2>&1 || true

say ""
say "--- the order of the page's drawing and the location question ---"
adb logcat -d 2>/dev/null | grep -E "page first paint|page state=|geolocation: the page asked" | head -6 >> "$OUT" || true
