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
    if pkg not in "\n".join(lines[max(0, i - 14): i + 2]):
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
  adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan|RamadanPlusDhikr|RamadanPlusWird" | tail -4 >> "$OUT" || true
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
  adb shell dumpsys notification --noredact > /tmp/notif-fire.txt 2>/dev/null || true
  adb shell dumpsys audio > /tmp/audio-fire.txt 2>/dev/null || true
  read_back
  adb exec-out screencap -p > "screenshot-notify-${label//[^A-Za-z0-9]/-}.png" 2>/dev/null || true
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  sleep 1
}

fire "adhan, default recording" "adhan for Test posted" 25 --ei adhanInSeconds 25
fire "wird reminder" "wird reminder posted" 25 --ei wirdInSeconds 25 --ei wirdPages 2
fire "dhikr read aloud" "dhikr reminder rang" 25 --ei dhikrInSeconds 25
fire "repeating dhikr" "repeating dhikr rang" 25 --ei repeatInSeconds 25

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

say ""
say "--- what the app has no sound for ---"
say "iqama: no alarm, no channel, no recording in the app (the page shows the iqama time only)"
say "a warning before the adhan: no alarm, no channel in the app"
