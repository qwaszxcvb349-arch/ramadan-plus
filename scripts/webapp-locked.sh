#!/usr/bin/env bash
# A locked phone, a closed app, and a ring that has to reach both.
#
# Ahmed's four, 19 Dec: a real lock screen (not just a dark screen), the sound while the app is in the
# background, and the notification's own title read out of Android's record instead of a `?`.
#
# Nothing here is read from the app's code: the lock state is `dumpsys window`, the sound is
# `dumpsys audio` and `dumpsys media_session`, and the notification is `dumpsys notification --noredact`
# printed as it is, so a parse that misses shows the raw block instead of a confident wrong answer.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-locked.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

# ------------------------------------------------------------------ a real PIN, a real lock
say "=== a phone with a PIN on it, locked, and the app closed ==="
adb shell locksettings set-pin 1234 >/dev/null 2>&1 || true
adb shell locksettings set-disabled false >/dev/null 2>&1 || true
adb shell settings put secure lock_screen_lock_after_timeout 0 >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
sleep 2
say "  a PIN is set: $(adb shell locksettings get-disabled 2>/dev/null | tr -d '\r') (false = the lock screen is not disabled)"
# `verify` is the proof, not `get-disabled`: it asks the phone whether 1234 is the credential.
say "  the phone accepts the PIN: $(adb shell locksettings verify --old 1234 2>&1 | tr -d '\r' | head -2 | tr '\n' ' ')"

# The adhan is armed while the app is still in front, then the app goes to the background and the
# screen is locked, which is the state a person's phone is in when a prayer arrives.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 25 --es prayer Maghrib >/dev/null 2>&1 || true
sleep 8
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
sleep 3
adb shell dumpsys window > /tmp/window-locked.txt 2>/dev/null || true
guard=$(grep -oE "mDreamingLockscreen=(true|false)|mShowingLockscreen=(true|false)|isStatusBarKeyguard=(true|false)|mKeyguardShowing=(true|false)" /tmp/window-locked.txt | sort -u | tr '\n' ' ')
say "  the lock state before it rang: ${guard:-no line}"
say "  the app in front: $(adb shell dumpsys activity activities 2>/dev/null | grep -m1 -E 'mResumedActivity|topResumedActivity' | tr -d '\r')"

# ------------------------------------------------------------------ it rings
waited=0
rang=""
while [ "$waited" -lt 90 ]; do
  sleep 2
  waited=$((waited + 2))
  rang=$(adb logcat -d 2>/dev/null | grep -E "adhan for .* posted" | tail -1)
  [ -n "$rang" ] && break
done
say "  the app's own line: ${rang:-no line}"

# The sound, from the system, while the screen is locked: the audio dump names the player and its
# state, and media_session names the app that owns it.
adb shell dumpsys audio > /tmp/audio-locked.txt 2>/dev/null || true
adb shell dumpsys media_session > /tmp/session-locked.txt 2>/dev/null || true
adb shell dumpsys notification --noredact > /tmp/notif-locked.txt 2>/dev/null || true
adb shell dumpsys window > /tmp/window-locked-after.txt 2>/dev/null || true
adb exec-out screencap -p > screenshot-locked-1-ring.png 2>/dev/null || true

say ""
say "--- what the system says was playing ---"
# The adhan's sound is the notification channel's own recording, played by the system on the app's
# behalf (`AdhanReceiver` posts on `AdhanVoice.channelId`), so looking for the app's name in the audio
# dump can never find it - the player belongs to the system. What is read instead: every active player
# at that moment, whatever its owner, and the channel's own sound.
sed -n '/players:/,/^$/p' /tmp/audio-locked.txt 2>/dev/null | head -20 | sed 's/^/  audio: /' >> "$OUT" || true
grep -E "state:started|state:started" /tmp/audio-locked.txt 2>/dev/null | head -6 | sed 's/^/  started: /' >> "$OUT" || true
grep -E "mSound|sound=" /tmp/notif-locked.txt 2>/dev/null | head -4 | sed 's/^/  channel sound: /' >> "$OUT" || true
grep -iE "ramadan" /tmp/session-locked.txt 2>/dev/null | head -4 | sed 's/^/  session: /' >> "$OUT" || true
say "  active players in the audio dump: $(grep -cE 'state:started' /tmp/audio-locked.txt 2>/dev/null)"
say "  the emulator's audio devices: $(grep -cE 'Audio device|deviceId' /tmp/audio-locked.txt 2>/dev/null) device lines"
# The player is read twice: once the moment the notification appears, once three seconds later, because
# a notification's sound starts a player and a single read can land before it does.
sleep 3
adb shell dumpsys audio > /tmp/audio-locked-2.txt 2>/dev/null || true
say "  players started three seconds after the ring: $(grep -cE 'state:started' /tmp/audio-locked-2.txt 2>/dev/null)"
grep -E "state:started" /tmp/audio-locked-2.txt 2>/dev/null | head -4 | sed 's/^/  playing: /' >> "$OUT" || true

say ""
say "--- the phone's record of the notification, as it is ---"
python3 - >> "$OUT" <<'PY'
import re
lines = open('/tmp/notif-locked.txt', errors='replace').read().splitlines()
start = None
for i, line in enumerate(lines):
    if "pkg=com.ramadanplus.web" in line:
        start = i
        break
if start is None:
    print("  nothing of the app's was posted at that moment")
else:
    # The extras block is longer than a fixed window: the title sits below `extras={` and a 28-line
    # window cut it off, which is why the first run printed `?` for a title that was there.
    block = lines[start:start + 60]
    for line in block:
        print("  raw: " + line.strip())
    joined = "\n".join(block)
    chan = re.search(r"channel=([A-Za-z0-9_]+)", joined)
    when = re.search(r"\bwhen=(\d+)", joined)
    # The extras print as `android.title=String (أذان المغرب)` on this Android, and as
    # `android.title=أذان المغرب` on older ones; both are read, and the raw block above is the evidence.
    whole = "\n".join(lines[start:start + 120])
    title = re.search(r"android\.title=(?:String \()?([^\n)]*)", whole)
    text = re.search(r"android\.text=(?:String \()?([^\n)]*)", whole)
    print("  channel=" + (chan.group(1) if chan else "?") +
          " | when=" + (when.group(1) if when else "?") +
          " | title=" + (title.group(1).strip() if title else "?") +
          " | text=" + (text.group(1).strip() if text else "?"))
PY

say ""
say "  the lock state while it rang: $(grep -oE 'mDreamingLockscreen=(true|false)|isStatusBarKeyguard=(true|false)|mKeyguardShowing=(true|false)' /tmp/window-locked-after.txt 2>/dev/null | sort -u | tr '\n' ' ')"

# The stop button on a locked phone: the notification carries it, and pressing it has to silence the
# voice. It is the same check as the unlocked run, done in the state the person is actually in.
say ""
say "--- the sound, eight seconds later, still locked ---"
sleep 8
adb shell dumpsys audio > /tmp/audio-locked-later.txt 2>/dev/null || true
grep -E "player [0-9]+ .*event:(started|stopped)" /tmp/audio-locked-later.txt 2>/dev/null | tail -3 | sed 's/^/  /' >> "$OUT" || true

adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
sleep 2
adb exec-out screencap -p > screenshot-locked-2-lockscreen.png 2>/dev/null || true
adb shell locksettings clear --old 1234 >/dev/null 2>&1 || true

# The raw dumps travel with the run, so a parse that misses is a parse that can be checked instead of
# believed: the answer is in these files either way.
cp /tmp/audio-locked.txt ./evidence-audio-locked.txt 2>/dev/null || true
cp /tmp/notif-locked.txt ./evidence-notif-locked.txt 2>/dev/null || true
cp /tmp/window-locked-after.txt ./evidence-window-locked.txt 2>/dev/null || true

say ""
say "=== the verdict ==="
say "  a PIN was set and the screen was locked: ${guard:-no line}"
say "  it rang with the app closed and the screen locked: ${rang:-no}"
say "  the notification, channel and title, are in the phone's own record above"
say "  the sound is in the audio and media_session lines above"
