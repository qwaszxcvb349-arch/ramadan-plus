#!/usr/bin/env bash
# Everything the emulator job does, in one file.
#
# android-emulator-runner executes the workflow's `script:` one line at a time, each in its own
# `sh -c`, so shell variables do not survive from one line to the next. The first version of this
# captured the test exit code in a variable on one line and checked it on the next, which meant the
# check always saw an empty string and failed the job even though the tests had passed. One script
# file, run as a single command, keeps its own state.
set -uo pipefail

# The emulator's own launcher can ANR under a headless run and its dialog lands on top of the
# screenshot, which reads as a broken app. Suppress system error dialogs.
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put secure anr_show_background 0 || true

# Record the device's own audio and player state while the tests run: a silent emulator and a
# broken player look identical in a screenshot and completely different in the log.
adb logcat -c || true
adb logcat > logcat.txt 2>&1 &
LOGCAT_PID=$!

./gradlew :app:connectedDebugAndroidTest --stacktrace
TEST_EXIT=$?


echo "--- audio hosts from the runner ---"
curl -s -o /dev/null -w 'api.quran.com %{http_code}\n' 'https://api.quran.com/api/v4/verses/by_key/1:1?audio=7' || true
curl -s -o /dev/null -w 'audio.qurancdn.com %{http_code} %{content_type} %{size_download}\n' \
  'https://audio.qurancdn.com/Alafasy/mp3/001002.mp3' || true

echo "--- player and audio state from the device log ---"
grep -iE 'RamadanPlayback|MediaPlayer|ExoPlayer|AudioTrack|AudioFlinger|AudioSystem|qurancdn|NuPlayer' logcat.txt | tail -150 || true

if [ "$TEST_EXIT" -ne 0 ]; then
  echo "instrumented tests failed with exit $TEST_EXIT; not taking screenshots of a broken build"
  exit "$TEST_EXIT"
fi

# connectedDebugAndroidTest uninstalls the app when it finishes, which is why the first run's
# screenshots were of the launcher: reinstall before launching.
./gradlew :app:installDebug --stacktrace
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 8
echo "--- focused window (must be com.ramadanplus) ---"
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
adb exec-out screencap -p > screenshot-home.png

adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 6
adb exec-out screencap -p > screenshot-relaunch.png

adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 1
sleep 10
adb exec-out screencap -p > screenshot-quran-reader.png

# Open ayah 2 directly so the playing screenshot is not a gamble on a tap landing on a word.
# Ayah 1:2 is about 5.6 seconds, so the capture has to happen mid-ayah: a longer sleep catches the
# bar after the recitation has finished and returned to idle, which is honest but shows nothing.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 1 --ei openAyah 2
sleep 6
adb exec-out screencap -p > screenshot-quran-playing.png

# Ayat al-Kursi is long enough to show the progress line part way through with a real total.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 2 --ei openAyah 255
sleep 10
adb exec-out screencap -p > screenshot-quran-progress.png

# Follow the recitation past the first screen. Al-Baqara from ayah 1 played for most of a minute
# moves the playing ayah below the fold, so the after capture only shows the text in place if the
# reader actually followed it. Two captures, before and after, so the movement is visible rather
# than assumed: the deep link does not always start the recitation, so the play button is pressed
# between them.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 2 --ei openAyah 1
sleep 8
adb exec-out screencap -p > screenshot-quran-follow-before.png
# Play sits in the middle of the transport row under the text.
adb shell input tap 430 1319
sleep 45
adb exec-out screencap -p > screenshot-quran-follow.png

# Tapping the reciter line opens the picker; capture it too.
adb shell input tap 540 230
sleep 4
adb exec-out screencap -p > screenshot-reciter-picker.png

# The log stays on through the screenshot phase: the deep link and the play tap are part of what
# these captures are supposed to prove, and a silent player is invisible in a picture.
kill "$LOGCAT_PID" 2>/dev/null || true
echo "--- player state through the screenshots ---"
grep -iE 'RamadanPlayback' logcat.txt | tail -60 || true

echo "--- screenshots ---"
ls -l screenshot-*.png
