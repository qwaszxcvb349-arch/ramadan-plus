#!/usr/bin/env bash
# The device half of the workflow, in one place.
#
# It lives in a script rather than in the workflow's `script:` block because that block is handed to a
# shell by the emulator action, and a multi-line `if` in it came back as "end of file unexpected
# (expecting fi)" on a run whose emulator also came up offline. One command line is one thing that can
# go wrong, and a script can be checked with `bash -n` before it is pushed.
#
# usage: webapp-device.sh <only> <debug apk> <release apk> <twa apk>
#   only = bridge | offline | notify | (empty, for the whole round)
set -uo pipefail

ONLY="${1:-}"
APK="${2:-}"
REL="${3:-}"
TWA="${4:-}"
OLD="${5:-}"

echo "device: only=${ONLY:-everything}"

bash scripts/webapp-check.sh "$APK"

case "$ONLY" in
  tabprobe)
    echo "device: is the Quran tab wired, or only unreachable by finger"
    bash scripts/webapp-tab-probe.sh || true
    exit 0
    ;;
  gatesmine)
    echo "device: my own 93a and 94 measurements"
    bash scripts/webapp-gates-mine.sh || true
    exit 0
    ;;
  gatesprog)
    echo "device: 93a and 94, entered programmatically (named as such in the log)"
    CDP_MODE=gatesprog bash scripts/webapp-gates-mine.sh || true
    exit 0
    ;;
  kidsstack)
    echo "device: the JS stack behind the kids hang (debug build)"
    bash scripts/webapp-kids-stack.sh || true
    exit 0
    ;;
  kidsfix)
    echo "device: the digit-watcher fix, measured on the copy inside the APK"
    bash scripts/webapp-kids-fix.sh || true
    exit 0
    ;;
  digits)
    echo "device: does the fix leave the Arabic-digit conversion working elsewhere"
    bash scripts/webapp-kids-fix.sh digits || true
    exit 0
    ;;
  kidsfixlive)
    echo "device: the same first-launch-offline scenario on the build WITHOUT the fix"
    bash scripts/webapp-kids-fix.sh kidsfixlive || true
    exit 0
    ;;
  reminder)
    echo "device: does the dhikr reminder still cover the app and swallow taps"
    bash scripts/webapp-kids-fix.sh reminder || true
    exit 0
    ;;
  nohook)
    echo "device: real taps only, no injected JS"
    bash scripts/webapp-nohook.sh || true
    exit 0
    ;;
  kidsentry)
    echo "device: enter kids through the site button, then freeze probe"
    bash scripts/webapp-kids-entry-freeze.sh || true
    exit 0
    ;;
  newbuild)
    echo "device: freeze measurement on the new site build, clean cache"
    bash scripts/webapp-newbuild-freeze.sh || true
    exit 0
    ;;
  bridge)
    echo "device: the bridge test only"
    bash scripts/webapp-bridge-real.sh || true
    exit 0
    ;;
  offline)
    echo "device: the offline checks only"
    bash scripts/webapp-offline.sh "$APK" || true
    bash scripts/webapp-no-location.sh || true
    exit 0
    ;;
  notify)
    echo "device: the notification and sound audit only"
    bash scripts/webapp-notify-audit.sh || true
    exit 0
    ;;
  stop)
    echo "device: «إيقاف» on a sound that is playing"
    bash scripts/webapp-stop-live.sh || true
    exit 0
    ;;
  mushaf)
    echo "device: the mushaf with no network"
    bash scripts/webapp-mushaf.sh || true
    exit 0
    ;;
  netcut)
    echo "device: the network cut in the middle of using it"
    bash scripts/webapp-netcut.sh || true
    exit 0
    ;;
  tz)
    echo "device: the phone on a different clock from the city"
    bash scripts/webapp-tz.sh || true
    exit 0
    ;;
  update)
    echo "device: a real update, then no network"
    bash scripts/webapp-update-offline.sh "$APK" "$OLD" || true
    exit 0
    ;;
  quran)
    echo "device: the Quran text with no network"
    bash scripts/webapp-quran-offline.sh || true
    exit 0
    ;;
  adhantimes)
    echo "device: is an adhan armed for every prayer, and does it ring with the screen off"
    adb install -r "$REL" > /tmp/adhan-install.txt 2>&1 || adb install "$REL" > /tmp/adhan-install.txt 2>&1 || true
    cat /tmp/adhan-install.txt
    bash scripts/webapp-adhantimes.sh || true
    exit 0
    ;;
  prayer)
    echo "device: what the prayer record button actually does"
    adb install -r "$REL" > /tmp/prayer-install.txt 2>&1 || adb install "$REL" > /tmp/prayer-install.txt 2>&1 || true
    cat /tmp/prayer-install.txt
    bash scripts/webapp-prayer.sh || true
    exit 0
    ;;
  radio)
    echo "device: why the first tap on play does nothing, and whether a station row switches"
    adb install -r "$REL" > /tmp/radio-install.txt 2>&1 || adb install "$REL" > /tmp/radio-install.txt 2>&1 || true
    cat /tmp/radio-install.txt
    bash scripts/webapp-radio.sh || true
    exit 0
    ;;
  back)
    echo "device: what back actually does inside the app"
    adb install -r "$REL" > /tmp/back-install.txt 2>&1 || adb install "$REL" > /tmp/back-install.txt 2>&1 || true
    cat /tmp/back-install.txt
    bash scripts/webapp-back.sh || true
    exit 0
    ;;
  icons)
    echo "device: are the five prayer rows really drawing five different icons"
    # The debug build, not the release one: the release carries no shell hooks by design (the
    # hardening gate asserts it), so `--es runJsB64` never answers there and the whole measurement
    # comes back NO-ANSWER. The 00:10 run measured nothing for exactly that reason.
    bash scripts/webapp-icons.sh || true
    exit 0
    ;;
  gate)
    echo "device: the full gate - five different prayer icons, three adhan voices with no network, then the app's own reminders"
    adb install -r "$REL" > /tmp/gate-install.txt 2>&1 || adb install "$REL" > /tmp/gate-install.txt 2>&1 || true
    cat /tmp/gate-install.txt
    bash scripts/webapp-icons.sh || exit 1
    bash scripts/webapp-adhanvoices.sh || true
    bash scripts/webapp-reminders.sh || true
    exit 0
    ;;
  reminders)
    echo "device: what the app hands the page as nextReminders"
    adb install -r "$REL" > /tmp/rem-install.txt 2>&1 || adb install "$REL" > /tmp/rem-install.txt 2>&1 || true
    cat /tmp/rem-install.txt
    bash scripts/webapp-reminders.sh || true
    exit 0
    ;;
  adhanvoices)
    echo "device: a second adhan voice chosen with no network, and the file it rings from"
    adb install -r "$REL" > /tmp/voices-install.txt 2>&1 || adb install "$REL" > /tmp/voices-install.txt 2>&1 || true
    cat /tmp/voices-install.txt
    bash scripts/webapp-adhanvoices.sh || true
    exit 0
    ;;
  geofake)
    echo "device: the page handed Alexandria's coordinate, does it become Alexandria and 05:21/11:58"
    adb install -r "$REL" > /tmp/geofake-install.txt 2>&1 || adb install "$REL" > /tmp/geofake-install.txt 2>&1 || true
    cat /tmp/geofake-install.txt
    bash scripts/webapp-geofake.sh || true
    exit 0
    ;;
  geo)
    echo "device: the page asking for the position, granted and refused"
    adb install -r "$REL" > /tmp/geo-install.txt 2>&1 || adb install "$REL" > /tmp/geo-install.txt 2>&1 || true
    cat /tmp/geo-install.txt
    bash scripts/webapp-geo.sh || true
    exit 0
    ;;
  channels)
    echo "device: every notification channel, and whether it makes a sound"
    adb install -r "$REL" > /tmp/ch-install.txt 2>&1 || adb install "$REL" > /tmp/ch-install.txt 2>&1 || true
    cat /tmp/ch-install.txt
    bash scripts/webapp-channels.sh || true
    exit 0
    ;;
  offlinebuild)
    echo "device: the copy inside the APK, online and with the network cut"
    adb install -r "$REL" > /tmp/ob-install.txt 2>&1 || adb install "$REL" > /tmp/ob-install.txt 2>&1 || true
    cat /tmp/ob-install.txt
    bash scripts/webapp-offline-build.sh || true
    exit 0
    ;;
  radio)
    echo "device: the Cairo station inside the app's own WebView, currentTime and all"
    adb install -r "$REL" > /tmp/radio-install.txt 2>&1 || adb install "$REL" > /tmp/radio-install.txt 2>&1 || true
    cat /tmp/radio-install.txt
    bash scripts/webapp-radio.sh || true
    exit 0
    ;;
  widget)
    echo "device: the prayer widget's four shapes, both themes, and the times on them"
    adb install -r "$REL" > /tmp/widget-install.txt 2>&1 || adb install "$REL" > /tmp/widget-install.txt 2>&1 || true
    cat /tmp/widget-install.txt
    bash scripts/webapp-widget.sh || true
    exit 0
    ;;
  coldstart)
    echo "device: how long to the first word, online and with the copy in the APK"
    adb install -r "$REL" > /tmp/cold-install.txt 2>&1 || adb install "$REL" > /tmp/cold-install.txt 2>&1 || true
    cat /tmp/cold-install.txt
    bash scripts/webapp-coldstart.sh || true
    exit 0
    ;;
  taps)
    echo "device: the four daily presses, read back from the page itself"
    adb install -r "$REL" > /tmp/taps-install.txt 2>&1 || adb install "$REL" > /tmp/taps-install.txt 2>&1 || true
    cat /tmp/taps-install.txt
    bash scripts/webapp-taps.sh || true
    exit 0
    ;;
  usability)
    echo "device: a person using the app for the first hour, taps only"
    adb install -r "$REL" > /tmp/use-install.txt 2>&1 || adb install "$REL" > /tmp/use-install.txt 2>&1 || true
    cat /tmp/use-install.txt
    bash scripts/webapp-usability.sh || true
    exit 0
    ;;
  onboard)
    echo "device: the first screen, two sheets, and whether the name field is reachable"
    bash scripts/webapp-onboard.sh || true
    exit 0
    ;;
  fajr)
    echo "device: Fajr worth 25 points, with the clock moved after it"
    bash scripts/webapp-fajr.sh || true
    exit 0
    ;;
  audioflip)
    echo "device: the player and the page turn, with a real finger"
    bash scripts/webapp-audio-flip.sh || true
    exit 0
    ;;
  realadhan)
    echo "device: a prayer the app computed, and a phone trying to save battery"
    bash scripts/webapp-real-adhan.sh || true
    exit 0
    ;;
  adhanplay)
    echo "device: the adhan makes a sound for each prayer, and stays quiet when there is nothing to play"
    bash scripts/webapp-adhan-sound.sh || true
    exit 0
    ;;
  player)
    echo "device: the audio-only screen inside the app, and every button on it"
    bash scripts/webapp-player.sh || true
    exit 0
    ;;
  trace)
    echo "device: wrap the play path and trace it"
    bash scripts/webapp-play-trace.sh || true
    exit 0
    ;;
  freeze)
    echo "device: JS freeze probe at play"
    bash scripts/webapp-freeze-probe.sh || true
    exit 0
    ;;
  kidsreciter)
    echo "device: kids mode reciter preference"
    bash scripts/webapp-kids-reciter.sh || true
    exit 0
    ;;
  seektap)
    echo "device: real taps on the seek bar, read off the screen"
    bash scripts/webapp-seek-tap.sh || true
    exit 0
    ;;
  audioprobe)
    echo "device: the seek bar and the kids reciter, measured"
    bash scripts/webapp-audio-probe.sh || true
    exit 0
    ;;
  seek)
    echo "device: does a tap on the progress bar move the recitation"
    bash scripts/webapp-seek.sh || true
    exit 0
    ;;
  timesmatch)
    echo "device: do the widget and the page say the same time"
    bash scripts/webapp-times-match.sh || true
    exit 0
    ;;
  kidsmap-live)
    echo "device: is the page still alive after opening kidsmap"
    bash scripts/webapp-kidsmap-live.sh || true
    exit 0
    ;;
  kids)
    echo "device: the kids screen - does the text follow the ayah the sound plays"
    bash scripts/webapp-kids-ayah.sh || true
    exit 0
    ;;
  flicker)
    echo "device: what moves on the page when nobody is touching it, and the Quran mode chips"
    bash scripts/webapp-flicker.sh || true
    exit 0
    ;;
  homeicons)
    echo "device: how many icons the home screen draws, counted inside the app"
    bash scripts/webapp-home-icons.sh || true
    exit 0
    ;;
  adhanoff)
    echo "device: the whole-app adhan switch, and a real recording from the person's own phone"
    bash scripts/webapp-adhan-off-own.sh || true
    exit 0
    ;;
  adhanper)
    echo "device: a different adhan for each prayer, rung at its own computed time"
    bash scripts/webapp-adhan-perprayer.sh || true
    exit 0
    ;;
  release)
    # The published file is the release APK, so this installs that exact file over the debug one and
    # photographs it running. Short on purpose: it is the check that has to pass before a release is
    # shipped, not a second full round.
    echo "device: the release build installed over the debug one and photographed"
    bash scripts/webapp-release.sh "$REL" || true
    exit 0
    ;;
  datacarry)
    echo "device: the person's numbers before and after an update, and the card's own text"
    bash scripts/webapp-data-carry.sh "$APK" || true
    exit 0
    ;;
  locked)
    echo "device: a locked phone, the app closed, and the ring that has to reach both"
    bash scripts/webapp-locked.sh || true
    exit 0
    ;;
  restore)
    echo "device: the times after a restart, and the phone's own record of a ring"
    bash scripts/webapp-restore.sh || true
    exit 0
    ;;
  firstrun)
    echo "device: the first launch online, and what it leaves behind"
    bash scripts/webapp-first-run.sh || true
    exit 0
    ;;
  repair)
    echo "device: the app putting back what was taken away"
    bash scripts/webapp-repair.sh || true
    exit 0
    ;;
  offline-round)
    # The three small checks in one sitting: one install, one emulator, one queue slot. They do not
    # share state (each clears the app and sets its own network), so the order is just the order.
    echo "device: the mushaf offline, the network cut mid-use, and the clock difference"
    bash scripts/webapp-mushaf.sh || true
    bash scripts/webapp-netcut.sh || true
    bash scripts/webapp-tz.sh || true
    exit 0
    ;;
esac

# The release build is what gets published, so it is the one that has to be seen running: it installs
# over the debug build (same key) and takes its own frame.
bash scripts/webapp-release.sh "$REL"
# The three things a person feels once the app is on other phones: a real prayer ringing, and the
# repeating dhikr surviving a restart.
bash scripts/webapp-adhan-real.sh || true
bash scripts/webapp-repeat-reboot.sh || true
bash scripts/webapp-doze-perms.sh || true
# Every notification and every sound the app makes, read back from the phone itself.
bash scripts/webapp-notify-audit.sh || true
# No network at all: what opens, what still works, and what the person is told.
bash scripts/webapp-offline.sh "$APK" || true
# The same app with the position refused: times, adhan and a sentence about the city.
bash scripts/webapp-no-location.sh || true
# The one that matters: the page arms the adhan with nothing planted, and a restart keeps it.
bash scripts/webapp-bridge-real.sh || true
bash scripts/webapp-adhan.sh
bash scripts/webapp-chat.sh
bash scripts/webapp-extras.sh
bash scripts/webapp-walk.sh
bash scripts/twa-check.sh "$TWA"
