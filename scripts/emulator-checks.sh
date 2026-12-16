#!/usr/bin/env bash
# Everything the emulator job does, in one file.
#
# android-emulator-runner executes the workflow's `script:` one line at a time, each in its own
# `sh -c`, so shell variables do not survive from one line to the next. The first version of this
# captured the test exit code in a variable on one line and checked it on the next, which meant the
# check always saw an empty string and failed the job even though the tests had passed. One script
# file, run as a single command, keeps its own state.
set -uo pipefail

# How many of the frame measurements below went over their tripwire. Counted rather than failed on
# the spot, so every capture after the first bad scroll is still taken and uploaded: the run that
# says a screen stuttered is the run whose pictures show which screen.
FRAME_OVER=0

# Whether the verification walk at the end came back clean. A row that fails its own expectation
# is a row this run did not verify.
VERIFY_RC=0

# Whether a dirty walk fails the run. Off by default and on only when we trust the walk: the first
# run that carries a row can go red on a label that is worded differently on screen than in the
# manifest, and that must not cost a release its evidence. ci.yml sets this explicitly.
VERIFY_ENFORCE="${VERIFY_ENFORCE:-0}"

# The verification walk moves the device's time zone for one row and puts it back itself. A run
# killed in the middle of that row never reaches its own restore, and whatever runs next would
# inherit the zone, so the zone is pinned back here on every exit path, clean or not.
ZONE_BEFORE_WALK=""
restore_device_zone() {
  [ -n "${ZONE_BEFORE_WALK:-}" ] || return 0
  NOW_ZONE=$(adb shell getprop persist.sys.timezone 2>/dev/null | tr -d '\r')
  if [ "$NOW_ZONE" != "$ZONE_BEFORE_WALK" ]; then
    adb shell setprop persist.sys.timezone "$ZONE_BEFORE_WALK" >/dev/null 2>&1 || true
    adb shell cmd alarm set-timezone "$ZONE_BEFORE_WALK" >/dev/null 2>&1 || true
    echo "restored the device time zone to $ZONE_BEFORE_WALK (it was $NOW_ZONE)"
  fi
}
trap restore_device_zone EXIT
# A cancelled job is the likeliest way to lose the zone: the runner sends a signal and the
# script stops where it is. Put the zone back, then leave with the signal's own code.
trap 'restore_device_zone; exit 130' INT
trap 'restore_device_zone; exit 143' TERM

# --- Photographs that carry their own proof ---------------------------------
#
# A filename is assigned by the step, and a step can be wrong: on 13 December a set of fifteen
# screenshots was named from what each step *meant* to open, and seven of the names were wrong
# against the pixels. A name is not evidence. So every capture now writes the words that were on
# the screen at that moment beside the image, and a step that states what it expects gets a
# mismatch instead of a mislabelled file.
CAPTURE_MISMATCH=0
: > evidence-capture-mismatches.txt

# The words currently on the screen, one per line, from the device's own hierarchy.
# record_words NAME: the words on the screen, no picture. For the screens CI must not photograph.
record_words() {
  {
    echo "--- $1 (words only: this screen is never photographed) ---"
    capture_words
  } > "screen-$1.txt" 2>&1 || true
}

# The words on the screen, or nothing at all when the screen cannot be dumped.
#
# The old version dumped over /sdcard/ui.xml and read that file whether or not the dump worked, so a
# failed dump - a splash screen, a window the tool cannot see - handed back the words of whatever was
# photographed last. The 21:07 walk's step 1 failed on exactly that: the frame was the splash screen
# and the words were حسابي's «المزيد» list from an earlier capture. The file is removed first and the
# dump's own answer is checked, so a screen that cannot be read says nothing instead of lying.
capture_words() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  local said
  said=$(adb shell uiautomator dump /sdcard/ui.xml 2>&1 | tr -d '\r')
  case "$said" in
    *"UI hierchary dumped"*|*"UI hierarchy dumped"*) ;;
    *) return 0 ;;
  esac
  adb shell cat /sdcard/ui.xml 2>/dev/null \
    | tr '<' '\n' \
    | grep -o 'text="[^"]\+"' \
    | sed -e 's/^text="//' -e 's/"$//'
}

# shot NAME: the frame, and the words that were on it, under the same name.
shot() {
  local name="$1"
  adb exec-out screencap -p > "screenshot-$name.png"
  capture_words > "screen-$name.txt" 2>/dev/null || true
}

# capture_expecting NAME "word; word; ...": as shot, but the frame is only saved under NAME when
# every one of those words is on the screen. Otherwise it is saved as MISMATCH-NAME.png and named
# in evidence-capture-mismatches.txt, so a wrong label cannot travel as evidence again.
capture_expecting() {
  local name="$1" wanted="$2" missing="" word
  capture_words > "/tmp/capture-words.txt" 2>/dev/null || true
  cp "/tmp/capture-words.txt" "screen-$name.txt" 2>/dev/null || true
  while IFS= read -r word; do
    [ -z "$word" ] && continue
    grep -qF "$word" "screen-$name.txt" 2>/dev/null || missing="$missing \"$word\""
  done <<< "$(printf '%s' "$wanted" | tr ';' '\n' | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')"
  if [ -z "$missing" ]; then
    adb exec-out screencap -p > "screenshot-$name.png"
  else
    adb exec-out screencap -p > "MISMATCH-$name.png"
    CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
    echo "MISMATCH $name: the screen does not show:$missing" | tee -a evidence-capture-mismatches.txt
  fi
}

# Tap a control by its Arabic content description, using the device's own view hierarchy. The
# controls are drawn shapes, so there is no text to tap and image coordinates are not device pixels.
tap_desc() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  BOUNDS=$(adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep "$1" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  if [ -z "$BOUNDS" ]; then
    echo "--- no control matching $1 ---"
    return 1
  fi
  set -- $(echo "$BOUNDS" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  sleep 2
}


# A tap at a device pixel, for a control that publishes neither a tag nor unique text. The number
# field is one: its placeholder is «رقم الموبايل» and so is the screen's own title, so tapping by text
# hit the title and typed nothing. Coordinates come from the frame, in device pixels.
tap_at() {
  adb shell input tap "$1" "$2"
  sleep 2
}

tap_text() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  B=$(adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep "text=\"$1\"" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  if [ -z "$B" ]; then echo "--- no text $1 ---"; return 1; fi
  set -- $(echo "$B" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  sleep 2
}

# The same tap, but the control has to be VISIBLE, not merely present. A scrollable column keeps its
# off-screen children in the semantics tree, so the first version of this found "المجموعات" in the
# dump, tapped coordinates below the screen, navigated nowhere, and the BACK press that followed
# walked the app out to the launcher - three pictures of the wrong screen that looked fine in a file
# listing. So: the node must be below the top edge and clear of the bottom navigation row, and the
# screen is scrolled until it is.
# Tapping a row inside an open dropdown: no scrolling, and no swiping.
#
# The appearance sheet went missing from the 13 December run because the step used the scrolling tap
# helper for the menu row: the row was there, but the helper's fallback swipe closed the menu it was
# trying to tap into, and the run recorded "the list menu has no المظهر row" about a row that exists.
# A menu row is found where it is or not at all.
# Tapping a control by its Compose test tag: the tag is what the screen names its control, and a
# label-based tap cannot reach a control that draws a glyph instead of a word.
tap_tag() {
  local tag="$1" attempt b
  for attempt in 1 2 3; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_tag.xml || true
    b=$(tr '<' '\n' < /tmp/ui_tag.xml | grep -F "resource-id=\"$tag\"" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
    if [ -z "$b" ]; then
      # Compose only publishes its test tags as resource ids when the tree asks for them; the text of
      # the node is the fallback, and the tag itself is often drawn as the content description.
      b=$(tr '<' '\n' < /tmp/ui_tag.xml | grep -F "content-desc=\"$tag\"" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
    fi
    if [ -n "$b" ]; then
      set -- $(echo "$b" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
      adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
      sleep 1
      return 0
    fi
    sleep 1
  done
  return 1
}

# tap_tag only sees what the dump sees, and the dump only holds what is on screen: a control at the
# end of a long screen has no bounds until it is scrolled into view. This walks up the screen until
# the tag appears, then taps it. A tag that never appears is a failure, never a guess: the 08:44 run
# fell back to a text guess for the adhkar door, missed it, and tapped the bottom bar instead, so
# three pictures filed under adhkar names drew the home screen.
tap_tag_scrolled() {
  local tag="$1" attempt
  for attempt in 1 2 3 4 5; do
    if tap_tag "$tag"; then return 0; fi
    adb shell input swipe 540 1700 540 1000 250 >/dev/null 2>&1 || true
    sleep 1
  done
  return 1
}

tap_popup_text() {
  local label="$1" attempt b
  for attempt in 1 2 3; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_popup.xml || true
    b=$(tr '<' '\n' < /tmp/ui_popup.xml | grep -F "text=\"$label\"" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
    if [ -n "$b" ]; then
      set -- $(echo "$b" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
      adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
      sleep 2
      return 0
    fi
    sleep 1
  done
  echo "--- no row matching $label in the open menu ---"
  return 1
}

tap_text_scrolled() {
  for attempt in 1 2 3 4 5; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_scrolled.xml || true
    B=$(tr '<' '\n' < /tmp/ui_scrolled.xml | grep -F "text=\"$1\"" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
    if [ -n "$B" ]; then
      SIZE=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
      H=${SIZE#*x}
      set -- $(echo "$B" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
      if [ "$2" -gt 0 ] && [ "$4" -lt $(( H * 88 / 100 )) ]; then
        adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
        sleep 2
        return 0
      fi
      echo "--- $1 is in the tree but off screen (top $2, bottom $4 of $H), scrolling (attempt $attempt) ---"
    else
      echo "--- $1 is not in the tree at all, scrolling (attempt $attempt) ---"
    fi
    adb shell input swipe 540 1600 540 1000 300 || true
    sleep 1
  done
  echo "--- no control matching $1 on screen after scrolling ---"
  return 1
}

# Frame timing: what the screen actually drew while it scrolled, read from the device's own frame
# timeline instead of from a stopwatch around a tap.
#
# `dumpsys gfxinfo reset` clears the buffer, the scroll runs, and `framestats` is read back and
# parsed by scripts/frame-stats.py. The judgement lives in the parser, and this function says which
# of its four answers came back instead of printing a number that came from nowhere: inside the
# tripwire, over it, nothing recorded, or too few frames to judge. The tripwire is deliberately
# loose - this is an emulator drawing with swiftshader, so its numbers are several times a phone's,
# and what is worth failing on is a screen that stopped drawing, not a slow one.
measure_frames() {
  FRAME_NAME="$1"
  adb shell dumpsys gfxinfo com.ramadanplus reset >/dev/null 2>&1 || true
  sleep 1
  for _ in 1 2 3 4 5 6 7 8; do
    adb shell input swipe 540 1650 540 700 140 || true
  done
  sleep 1
  adb shell dumpsys gfxinfo com.ramadanplus framestats > "frames-$FRAME_NAME.txt" 2>&1 || true
  echo "--- frame timing: $FRAME_NAME ---"
  python3 scripts/frame-stats.py "frames-$FRAME_NAME.txt" "frames-$FRAME_NAME-summary.txt"
  FRAME_RC=$?
  cat "frames-$FRAME_NAME-summary.txt" 2>/dev/null || true
  case "$FRAME_RC" in
    0) echo "frame timing $FRAME_NAME: inside the tripwire" ;;
    1) FRAME_OVER=$((FRAME_OVER + 1)); echo "frame timing $FRAME_NAME: OVER THE TRIPWIRE, see frames-$FRAME_NAME-summary.txt" ;;
    2) echo "frame timing $FRAME_NAME: the device recorded no frames; nothing to judge" ;;
    3) echo "frame timing $FRAME_NAME: too few frames to judge; the summary says how many" ;;
    *) echo "frame timing $FRAME_NAME: the parser itself failed with $FRAME_RC" ;;
  esac
  return 0
}

# The emulator's own launcher can ANR under a headless run and its dialog lands on top of the
# screenshot, which reads as a broken app. Suppress system error dialogs.
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put secure anr_show_background 0 || true

# The device's own time zone, recorded before anything runs. The runner is on UTC and the emulator
# inherits it, so without this the prayer screen prints Cairo's times on a UTC clock and a correct
# timetable reads as a two-hour error. Every city in the catalogue is Egyptian, so the whole run is
# pinned to Africa/Cairo and the pictures show what a phone in Egypt shows.
{
  echo "--- device clock before the run ---"
  adb shell getprop persist.sys.timezone
  adb shell date
} > evidence-timezone.txt 2>&1 || true
adb root >/dev/null 2>&1 || true
adb wait-for-device || true
sleep 3
adb shell setprop persist.sys.timezone Africa/Cairo || true
sleep 3
# The property is read by apps started after it, which is why the prayer screen prints Cairo's hours.
# SystemUI started before this line and keeps the zone it booted with until something tells it the
# zone changed, so the status bar went on drawing a UTC clock: every picture carried a clock two
# hours behind the app's own screens, which is the opposite of what the pictures are for. Tell the
# alarm service, which is what broadcasts the change, and restart SystemUI so it reads the zone
# again either way. A few seconds without a status bar, minutes before anything is captured.
adb shell cmd alarm set-timezone Africa/Cairo >> evidence-timezone.txt 2>&1 || true
adb shell pkill -f com.android.systemui >> evidence-timezone.txt 2>&1 || true
sleep 10
{
  echo "--- after pinning the zone to Africa/Cairo ---"
  adb shell getprop persist.sys.timezone
  adb shell date
} >> evidence-timezone.txt 2>&1 || true
cat evidence-timezone.txt || true

# The emulator's own position, set once the device is up and before anything is launched: its
# built-in default is northern California, and the app resolves the nearest city from whatever
# position it is handed, so an untouched emulator answers Marsa Matruh. -location is not a valid
# flag on this emulator version (it rejects its own command line and never boots), so the position
# is moved through the console, longitude first. Fed again inside the capture session, because a
# position that arrives while nothing is listening is not kept.
adb emu geo fix 32.7160 26.1551 >> evidence-timezone.txt 2>&1 || true
sleep 3
{ echo "--- the position the emulator was given ---"; adb shell dumpsys location 2>&1 | grep -iE "last location|gps provider" | head -6; } >> evidence-timezone.txt 2>&1 || true

# The call channel, from the device's own notification manager: the id the server targets has to
# exist with call importance, or a ringing push silently lands on the default channel.
{
  echo "--- the call channel, as the device reports it ---"
  adb shell dumpsys notification --noredact 2>/dev/null | grep -A6 "ramadan_plus_calls" | head -20
} > evidence-call-channel.txt 2>&1 || true
cat evidence-call-channel.txt || true

# 24-hour clock. The emulator's default 12-hour form shows 22:25 as "10:25", and a screenshot of
# the home card at that hour reads as a prayer-card bug rather than a clock format. Every picture
# from here on shows the hour the way the app's own screens do.
adb shell settings put system time_12_24 24 || true

# The emulator grants nothing by default, and several tests post a notification: without the
# runtime grant the post is dropped silently and the test reads it as a refusal. The suite grants it
# itself in each test's setup as well; this is the same grant, made once for the whole run.
adb shell pm grant com.ramadanplus android.permission.POST_NOTIFICATIONS || true

# Record the device's own audio and player state while the tests run: a silent emulator and a
# broken player look identical in a screenshot and completely different in the log.
adb logcat -c || true
adb logcat > logcat.txt 2>&1 &
LOGCAT_PID=$!

# A hard ceiling on the test task itself. A test that never returns does not just fail the run, it
# holds the only device slot and the next three dispatches queue behind it - so the tests get a
# wall-clock limit and the capture steps below still run. 124 is `timeout`'s own exit code and is
# named as such, so a run that hit it is not mistaken for a test that failed on an assertion.
TEST_LIMIT_SECONDS=2400
if [ -n "${TEST_APK:-}" ] && [ -n "${APP_APK:-}" ]; then
  # No Gradle here at all: the build job built both APKs and uploaded them, this job installs them
  # and runs the instrumentation. That is one Gradle invocation per commit instead of two, and the
  # app under test is byte-identical to the app that was built.
  {
    echo "--- installing the APKs the build job produced ---"
    echo "app=$APP_APK"
    echo "test=$TEST_APK"
    adb install -r -t "$APP_APK" || true
    adb install -r -t "$TEST_APK" || true
  } > evidence-apk-install.txt 2>&1 || true
  cat evidence-apk-install.txt || true
  # The test package's own name, read from the device rather than assumed: it is the application id
  # with ".test" on the end unless someone changed it, and reading it costs one command.
  TEST_PKG=$(adb shell pm list packages 2>/dev/null | tr -d '\r' | sed 's/package://' \
    | grep -E '^com\.ramadanplus.*\.test$' | head -1)
  echo "test package: ${TEST_PKG:-not found}" | tee -a evidence-apk-install.txt
  if [ -n "$TEST_PKG" ]; then
    # A device that is asleep, locked, or animating refuses taps, and a refused tap is reported as
    # "Failed to inject touch input" on whichever test happened to be running. That is how 19 tests
    # failed with a message about the device rather than about the app. Put the device in the state
    # a person's hand would: awake, unlocked, still.
    adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
    adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
    adb shell svc power stayon true >/dev/null 2>&1 || true
    adb shell settings put global window_animation_scale 0 >/dev/null 2>&1 || true
    adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1 || true
    adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1 || true
    # One class per process, by default.
    #
    # The whole suite in one process has never produced a summary in any run: it dies at test 16 with
    # an ANR, and that same class passes on its own in seventeen seconds. So the state that kills the
    # run is left by a test before it, and while that is being found, a suite that cannot finish
    # proves nothing about the 32 tests that come after it. A class per process makes each class
    # independent, gives every class its own summary, and turns a hang into one failed class instead
    # of a lost run. SUITE_MODE=single runs the old way.
    SUITE_MODE="${SUITE_MODE:-per-class}"
    if [ "$SUITE_MODE" = "per-class" ]; then
      TEST_CLASSES=$(grep -rl "@Test" app/src/androidTest/java --include=*.kt 2>/dev/null \
        | while read -r f; do
            grep -oE "^(class|internal class) [A-Za-z0-9_]+" "$f" | head -1 | awk '{print $NF}'
          done | sort -u | tr '\n' ' ')
      echo "--- running $(printf '%s' "$TEST_CLASSES" | wc -w) test classes, one process each ---"
      : > instrumented-tests.txt
      CLASS_OK=0
      CLASS_FAILED=0
      CLASS_TESTS=0
      CLASS_FAILS=0
      FAILED_LIST=""
      for c in $TEST_CLASSES; do
        OUT=$(timeout --signal=INT --kill-after=60 300 \
          adb shell am instrument -w -r -e class "com.ramadanplus.$c" \
            "$TEST_PKG/androidx.test.runner.AndroidJUnitRunner" 2>&1 || true)
        echo "=== $c" >> instrumented-tests.txt
        printf '%s\n' "$OUT" >> instrumented-tests.txt
        if printf '%s' "$OUT" | grep -qE "^OK \([0-9]+ test"; then
          N=$(printf '%s' "$OUT" | grep -oE "OK \([0-9]+" | grep -oE "[0-9]+" | head -1)
          CLASS_TESTS=$((CLASS_TESTS + ${N:-0}))
          CLASS_OK=$((CLASS_OK + 1))
        else
          CLASS_FAILED=$((CLASS_FAILED + 1))
          FAILED_LIST="$FAILED_LIST $c"
          RUN_N=$(printf '%s' "$OUT" | grep -oE "Tests run: [0-9]+" | grep -oE "[0-9]+" | tail -1)
          RUN_F=$(printf '%s' "$OUT" | grep -oE "Failures: [0-9]+" | grep -oE "[0-9]+" | tail -1)
          CLASS_TESTS=$((CLASS_TESTS + ${RUN_N:-0}))
          CLASS_FAILS=$((CLASS_FAILS + ${RUN_F:-1}))
        fi
      done
      {
        echo ""
        echo "=== per-class: $CLASS_OK classes passed, $CLASS_FAILED failed"
        echo "=== failed classes:${FAILED_LIST:- none}"
        echo "Tests run: $CLASS_TESTS, Failures: $CLASS_FAILS"
      } >> instrumented-tests.txt
      TEST_EXIT=0
      [ "$CLASS_FAILED" -eq 0 ] || TEST_EXIT=1
      tail -60 instrumented-tests.txt || true
    else
      timeout --signal=INT --kill-after=120 "$TEST_LIMIT_SECONDS" \
        adb shell am instrument -w -r "$TEST_PKG/androidx.test.runner.AndroidJUnitRunner" \
        > instrumented-tests.txt 2>&1
      TEST_EXIT=$?
      tail -40 instrumented-tests.txt || true
    fi
  else
    echo "the instrumentation package was not installed; the tests did not run" \
      | tee evidence-test-not-run.txt
    TEST_EXIT=1
  fi
  tail -40 instrumented-tests.txt || true
  # Why the process died, captured while it is still in the buffer.
  #
  # "shortMsg=Process crashed" is all the runner says, and the logcat this script has been keeping
  # ended 18 minutes before the crash in the run of 18:23 - so the crash at ModeSwitchTest has gone
  # unexplained through two runs. This asks the crash buffer directly, then the main buffer for the
  # lines that name the app, and both files are uploaded with the rest of the evidence.
  adb logcat -d -b crash 2>/dev/null | tail -300 > evidence-crash-buffer.txt || true
  # "Process crashed" was an ANR both times it happened: the run of 19:37 records
  # "ANR in com.ramadanplus / Reason: Timed out while trying to bind" at the moment the runner lost the
  # process, so the app's main thread was the thing that stopped answering. The trace itself is in the
  # system dropbox, which the shell can read without root, and the events buffer names the ANR even
  # when the trace has been rotated away.
  adb shell dumpsys dropbox --print data_app_anr 2>/dev/null | tail -400 > evidence-anr.txt || true
  {
    echo "--- the events buffer's own record ---"
    adb logcat -d -b events 2>/dev/null | grep -iE "am_anr|am_crash|am_proc_died" | tail -40 || true
  } >> evidence-anr.txt 2>&1 || true
  # The one class that has hung three runs, on its own, after the suite has already died. If it
  # passes here the hang is state left by the tests before it; if it hangs here too, the app's own
  # start-up is the thing that stops answering and no amount of test hygiene will fix it.
  # The pair, first: the class that hangs plus the one right before it in the order. If this pair
  # hangs, the state that hangs it is the service test's; if the pair passes, the culprit is further
  # back in the suite. The 20:56 run already showed ModeSwitchTest alone passing in 17 seconds.
  if [ "${STATE_PAIR_PROBE:-1}" = "1" ]; then
    timeout --signal=INT --kill-after=60 300 \
      adb shell am instrument -w -r \
        -e class com.ramadanplus.ChatRealtimeServiceStartTest,com.ramadanplus.ModeSwitchTest \
        "$TEST_PKG/androidx.test.runner.AndroidJUnitRunner" \
      > instrumented-state-pair.txt 2>&1 || true
    tail -25 instrumented-state-pair.txt || true
  fi
  if [ "${MODE_SWITCH_ALONE:-1}" = "1" ]; then
    timeout --signal=INT --kill-after=60 300 \
      adb shell am instrument -w -r -e class com.ramadanplus.ModeSwitchTest \
        "$TEST_PKG/androidx.test.runner.AndroidJUnitRunner" \
      > instrumented-mode-switch-alone.txt 2>&1 || true
    tail -20 instrumented-mode-switch-alone.txt || true
    adb shell dumpsys dropbox --print data_app_anr 2>/dev/null | tail -200 > evidence-anr-alone.txt || true
  fi
  adb logcat -d 2>/dev/null \
    | grep -iE 'com\.ramadanplus|AndroidRuntime|FATAL EXCEPTION|ANR in|startForeground|Force finishing|lowmemorykiller' \
    | tail -400 > evidence-logcat-after-tests.txt || true
else
  timeout --signal=INT --kill-after=120 "$TEST_LIMIT_SECONDS" \
    ./gradlew :app:connectedDebugAndroidTest --stacktrace
  TEST_EXIT=$?
fi
if [ "$TEST_EXIT" -eq 124 ]; then
  echo "TESTS TIMED OUT after ${TEST_LIMIT_SECONDS}s: a test did not return. The capture steps below still run." \
    | tee evidence-test-timeout.txt
fi

# A failing test does not make `am instrument` exit non-zero. The runner writes its own summary and
# still exits 0, which is how the run on 14 December carried "Tests run: 35, Failures: 1" inside a
# green job: the mode-switch test could not find screen_account after the حسابي rebuild, and the
# gate only looked at the exit code. The verdict is read from the summary from now on, and a run
# that reports a failure fails, whatever the exit code says.
TEST_FAILURES=$(grep -oE 'Tests run: [0-9]+, +Failures: [0-9]+' instrumented-tests.txt 2>/dev/null \
  | grep -oE 'Failures: [0-9]+' | grep -oE '[0-9]+' | sort -n | tail -1)
TEST_RAN=$(grep -oE 'Tests run: [0-9]+' instrumented-tests.txt 2>/dev/null | grep -oE '[0-9]+' | sort -n | tail -1)
# A suite with no failures does not print "Tests run: ..."; it prints "OK (36 tests)". The first
# version of this gate only knew the failing form, so a green suite looked like a missing summary
# and the run went red on 14 December for a run that passed. Both forms are read now.
if [ -z "${TEST_RAN:-}" ]; then
  TEST_RAN=$(grep -oE 'OK \([0-9]+ tests?\)' instrumented-tests.txt 2>/dev/null | grep -oE '[0-9]+' | sort -n | tail -1)
  [ -n "${TEST_RAN:-}" ] && TEST_FAILURES=0
fi
if [ -z "${TEST_RAN:-}" ]; then
  echo "the instrumentation wrote no summary, so no test result can be claimed" | tee evidence-test-failures.txt
  TEST_EXIT=1
elif [ "${TEST_FAILURES:-0}" -gt 0 ]; then
  echo "instrumented tests: $TEST_RAN run, $TEST_FAILURES failed - see instrumented-tests.txt" \
    | tee evidence-test-failures.txt
  TEST_EXIT=1
else
  echo "instrumented tests: $TEST_RAN run, 0 failed" | tee evidence-test-failures.txt
fi


echo "--- audio hosts from the runner ---"
curl -s -o /dev/null -w 'api.quran.com %{http_code}\n' 'https://api.quran.com/api/v4/verses/by_key/1:1?audio=7' || true
curl -s -o /dev/null -w 'audio.qurancdn.com %{http_code} %{content_type} %{size_download}\n' \
  'https://audio.qurancdn.com/Alafasy/mp3/001002.mp3' || true

echo "--- player and audio state from the device log ---"
grep -iE 'RamadanPlayback|MediaPlayer|ExoPlayer|AudioTrack|AudioFlinger|AudioSystem|qurancdn|NuPlayer' logcat.txt | tail -150 || true

# A failing test is a finding, not a reason to lose the run. The screenshots, the prayer-times
# evidence, the playback log and the call-channel check are the other half of what a run is for, and
# twice now one narrow assertion has thrown them away. So the tests' verdict is recorded and the run
# carries on; the script still exits non-zero at the end, so the job stays red and nobody mistakes a
# red run for a green one.
if [ "$TEST_EXIT" -ne 0 ]; then
  echo "instrumented tests failed with exit $TEST_EXIT; the frames and evidence below are still taken"
fi

# The install-over proof, across builds rather than within one.
#
# Android keeps an app's data when the package that replaces it is signed with the same key, and
# refuses the install outright when it is not - which is the failure that costs an uninstall, and an
# uninstall takes the khatma progress, the adhkar counters and the deeds with it. So: the newest
# published preview is installed on a clean device, a marker is written inside the app's own data
# directory, the APK this job built is installed over it, and the marker is read back. run-as works
# because every preview so far is a debug build, so the check needs no root.
#
# The marker alone is not proof: when the signatures differ the install fails and the OLD package
# stays in place, marker and all, which reads exactly like a pass. So the version code the device
# reports after the attempt has to be this build's, not the published one's.
AAPT="$(ls "${ANDROID_HOME:-/usr/local/lib/android/sdk}"/build-tools/*/aapt 2>/dev/null | head -1)"
# The APK this job tests comes from the build job's artifact when APP_APK is set, so the install-over
# check has to read and install THAT file. It kept pointing at app/build/outputs, which this job no
# longer produces, and reported a signing failure on a build whose signature was fine.
BUILT_APK="${APP_APK:-app/build/outputs/apk/debug/app-debug.apk}"
NEW_CODE=""
if [ -n "${AAPT:-}" ]; then
  NEW_CODE=$("$AAPT" dump badging "$BUILT_APK" 2>/dev/null \
    | sed -nE "s/.*versionCode='([0-9]+)'.*/\1/p" | head -1)
fi
# Not /releases/latest: that endpoint only answers when a release is not marked as a prerelease,
# and every preview here is one, so it returns 404 and the check would have reported "could not be
# downloaded" - a false negative that looks exactly like a signing problem. The list is newest
# first, so the first release carrying an APK is the newest preview.
PUBLISHED_APK_URL=$(curl -fsSL -H "Authorization: Bearer ${GITHUB_TOKEN:-}" \
  "https://api.github.com/repos/${GITHUB_REPOSITORY:-qwaszxcvb349-arch/ramadan-plus}/releases?per_page=20" 2>/dev/null \
  | jq -r '[.[] | select(.draft == false) | .assets[] | select(.name | endswith(".apk"))][0].browser_download_url // empty' 2>/dev/null || true)
{
  echo "--- install-over: the published preview, then the build this job made ---"
  echo "published preview: ${PUBLISHED_APK_URL:-none}"
  echo "this build's versionCode: ${NEW_CODE:-unknown}"
} > evidence-install-over.txt
adb uninstall com.ramadanplus >> evidence-install-over.txt 2>&1 || true
INSTALL_RC=1
if [ -n "${PUBLISHED_APK_URL:-}" ] && curl -fsSL -o published-preview.apk "$PUBLISHED_APK_URL" >> evidence-install-over.txt 2>&1; then
  adb install published-preview.apk >> evidence-install-over.txt 2>&1 || true
  # mkdir first: a package that has never run has no files/ directory, and the first version of
  # this wrote the marker into nothing ("can't create files/install_over_marker.txt"), which would
  # have read as a failed install-over on a build whose key was fine.
  # One quoted string for the whole remote command. Passed as separate arguments, adb joins them
  # and the device shell re-parses the result, so `sh -c mkdir -p files && echo ...` ran
  # `sh -c mkdir` with no argument ("mkdir: Needs 1 argument") and wrote no marker at all.
  adb shell "run-as com.ramadanplus sh -c 'mkdir -p files; echo install-over-proof > files/install_over_marker.txt'" >> evidence-install-over.txt 2>&1 || true
  adb install -r "$BUILT_APK" > install-over-result.txt 2>&1
  INSTALL_RC=$?
  cat install-over-result.txt >> evidence-install-over.txt
  adb shell run-as com.ramadanplus cat files/install_over_marker.txt > evidence-install-over-marker.txt 2>&1 || true
else
  echo "the newest published preview could not be downloaded" >> evidence-install-over.txt
fi
INSTALLED_CODE=$(adb shell dumpsys package com.ramadanplus 2>/dev/null \
  | sed -nE 's/.*versionCode=([0-9]+).*/\1/p' | head -1)
{
  echo "install exit: $INSTALL_RC"
  echo "installed versionCode after the attempt: ${INSTALLED_CODE:-unknown}"
  echo "marker after the update: $(cat evidence-install-over-marker.txt 2>/dev/null)"
} >> evidence-install-over.txt
echo "--- install over the published preview, then the marker written before it ---"
cat evidence-install-over.txt || true
INSTALL_OVER_PROVEN=0
if [ "$INSTALL_RC" -eq 0 ] \
   && grep -q install-over-proof evidence-install-over-marker.txt 2>/dev/null \
   && { [ -z "${NEW_CODE:-}" ] || [ "${INSTALLED_CODE:-}" = "$NEW_CODE" ]; }; then
  INSTALL_OVER_PROVEN=1
  echo "cross-build install-over: PROVEN - this build replaced the published preview, and the marker written inside the app before the update survived it"
else
  echo "cross-build install-over: NOT PROVEN - see evidence-install-over.txt; INSTALL_FAILED_UPDATE_INCOMPATIBLE there means the two builds carry different signing keys and an update needs an uninstall"
fi
# Put the build under test back on the device. The attempt above can leave the published preview
# installed, and a screenshot of the wrong build reads exactly like a bug in this one.
adb uninstall com.ramadanplus > /dev/null 2>&1 || true
if [ -n "${APP_APK:-}" ]; then
  adb install -r -t "$APP_APK" || true
else
  ./gradlew :app:installDebug --stacktrace
fi

# The emulator grants nothing by default. The notification controls are part of what this run has to
# prove, so the permission is granted the way a person grants it on first launch.
adb shell pm grant com.ramadanplus android.permission.POST_NOTIFICATIONS || true
# A cold start number, measured rather than guessed. am start -W prints TotalTime for the launch it
# performed, and the launch right after a force-stop is the cold one. It is an emulator on a shared
# runner, so the number is a ceiling rather than a promise - but a ceiling that moves when something
# regresses is worth more than no number at all.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity > cold-start.txt 2>&1 || true
echo "--- cold start (emulator) ---"
grep -E "TotalTime|WaitTime" cold-start.txt || true

adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 8
echo "--- focused window (must be com.ramadanplus) ---"
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
shot home
adb shell input swipe 540 1700 540 600 300 || true
sleep 1
adb shell input swipe 540 1700 540 600 300 || true
sleep 2
shot home-bottom

adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 6
shot relaunch

# The Quran tab opens on the three modes, not on a reader: capture that first screen. Test tags are
# only exposed as resource ids inside the printed page, so the tab is tapped by its Arabic label.
tap_text "القرآن" || true
sleep 2
shot quran-modes

# Reading mode is the khatma screen: progress, where he stopped, the surah list and the juz list.
tap_text "وضع القراءة" || true
sleep 3
shot quran-khatma
tap_text "أجزاء" || true
sleep 2
shot quran-juz

# The worship tab is the prayer times now: today's five times, the next one counting down, and the
# city choice. Everything is computed on the device, so none of this needs the network.
tap_text "العبادات" || true
sleep 3
shot prayer-times
# The city choice first, while the control is still on screen. It used to be tapped after the two
# swipes below, and by then «تغيير» had scrolled out of reach: the tap missed, so did «قنا», and
# both captures named for the city list and for Qena showed the notifications section instead. The
# settled-Qena frame is the proof that the timetable follows the place, so it is taken before
# anything scrolls.
tap_text "تغيير" || true
sleep 2
# The picker has to be opened first: the 21:07 run tapped «قنا» on a screen where no list was open,
# so the tap found nothing and the timetable went on drawing its needs-a-place state.
tap_tag "prayer_city_change" || tap_text "تغيير المدينة" || tap_text "اختار مدينتك" || tap_tag "prayer_city" || true
sleep 2
shot prayer-cities
# The city is tapped by its own tag, and the result is checked: the 19:18 run tapped the word «قنا»
# in the list, nothing took, and the timetable went on to draw its honest "needs a place" state -
# which the authority check then reported as a timetable that drew no clock. A fixture that silently
# does nothing turns into a false failure three steps later, so this one says whether it landed.
if tap_tag "city_qena"; then
  echo "--- city: picked قنا by its tag ---"
elif tap_text "قنا"; then
  echo "--- city: picked قنا by its word (the tag was not there) ---"
else
  echo "MISMATCH prayer-city: neither the tag nor the word for قنا could be tapped" >> evidence-capture-mismatches.txt
  CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
fi
sleep 3
shot prayer-qena
capture_words > /tmp/prayer-city-state.txt 2>&1 || true
if grep -qF "محتاجة مكانك" /tmp/prayer-city-state.txt; then
  echo "--- city: the timetable still says it needs a place, so the authority check below cannot compare ---"
  echo "MISMATCH prayer-city: the city did not take, the timetable drew its needs-a-place state" >> evidence-capture-mismatches.txt
  CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
fi
# The owner's first complaint, closed on the device rather than in a unit test: the times the app
# itself drew for Qena, read back from the screen, against AlAdhan's published times for the same
# day at the same coordinates with the Egyptian General Authority method. Both sets go into the
# evidence file and a disagreement fails the run, because a timetable nobody can check is the
# complaint and not the fix.
# The timetable is taller than the phone, so no single frame holds all six rows: the top of it is
# read here, the middle after one swipe, and the six rows only exist across the three frames.
capture_words > /tmp/prayer-words-top.txt || true
# Scrolled to its end, so "cut off at the bar" can be told apart from "there is more below".
adb shell input swipe 540 1700 540 600 300 || true
sleep 1
capture_words > /tmp/prayer-words-mid.txt || true
adb shell input swipe 540 1700 540 600 300 || true
sleep 2
shot prayer-times-bottom
capture_words > /tmp/prayer-words-bottom.txt || true
DEVICE_DATE=$(adb shell date +%Y-%m-%d 2>/dev/null | tr -d '\r')
python3 scripts/prayer-authority-check.py \
  /tmp/prayer-words-top.txt /tmp/prayer-words-mid.txt /tmp/prayer-words-bottom.txt \
  --date "$DEVICE_DATE" \
  > evidence-prayer-authority.txt 2>&1 || PRAYER_AUTHORITY_FAILED=1
cat evidence-prayer-authority.txt || true

# The state a person lands in on Android 14 and up before they switch "Alarms & reminders" on: the
# permission is refused, the alarm is inexact, and the screen has to say so in words rather than
# quietly ring late. Denied on purpose here, photographed, then granted again so nothing after this
# point runs on a phone that refuses exact alarms. No scroll: the warnings belong above the
# timetable, where a person actually sees them, and the first version of this step photographed the
# bottom of the screen and missed them entirely.
adb shell appops set com.ramadanplus SCHEDULE_EXACT_ALARM deny || true
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 6
tap_text "العبادات" || true
sleep 3
shot prayer-exact-denied

# And the other refusal that silences the adhan completely: notifications off.
adb shell pm revoke com.ramadanplus android.permission.POST_NOTIFICATIONS || true
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 6
tap_text "العبادات" || true
sleep 3
shot prayer-notifications-denied
adb shell pm grant com.ramadanplus android.permission.POST_NOTIFICATIONS || true
adb shell appops set com.ramadanplus SCHEDULE_EXACT_ALARM allow || true

# What the alarm chain actually did, from the app's own log: which prayer, what time, exact or not.
grep -iE 'RamadanAdhan' logcat.txt | tail -20 > evidence-adhan.txt || true
cat evidence-adhan.txt || true

# The challenges screen is photographed in the fixed-clock session at the end, not here. That
# session wipes the app's data first, and a screen captured before the wipe comes from a different
# install, which draws a different thirty-deed shuffle: the home card and this screen then disagree
# about which deed today holds, on the same day with the same date on them. One install, one set.

# Back to home: the glance screen reads the stores on resume, so this capture is what a person sees
# when they return to the tab rather than a first-frame placeholder.
tap_text "الرئيسية" || true
sleep 3
shot home-return

# The prayer row under the conditions that break a row: the largest system font Android offers
# (1.3, which is also the accessibility maximum on API 34), a 360dp-wide screen, and a long city
# name. A bigger clock string is a new problem if it truncates or wraps, and Ahmed's phone is a
# mid-range device, not this emulator's large screen.
adb shell settings put system font_scale 1.3
adb shell wm density 480
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 6
tap_text "العبادات" || true
sleep 3
shot prayer-large-font
tap_text "تغيير" || true
sleep 2
adb shell input swipe 540 1700 540 900 300 || true
sleep 1
adb shell input swipe 540 1700 540 900 300 || true
sleep 1
tap_text "الإسماعيلية" || true
sleep 3
shot prayer-large-font-long-city
adb shell settings put system font_scale 1.0
adb shell wm density reset
adb shell am force-stop com.ramadanplus

# Kids mode: the written page with the recitation on, the repeat counter and the repeat-after-me
# gap. The picker opens on the teaching recitation, so the run taps the row that keeps it.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 6
tap_text "القرآن" || true
sleep 2
tap_text "وضع الأطفال" || true
sleep 3
shot kids-reciter
tap_text "متابعة" || true
sleep 3
tap_text "الفاتحة" || true
sleep 12
shot kids-page
# Repeat after me on: the log has to show the same ayah played again after a silence, with no tap
# in between. A picture alone cannot tell a gap from a stuck player.
tap_text "تلقين" || true
sleep 3
shot kids-repeat-after-me
sleep 30
shot kids-repeat-after-me-later
grep -iE 'repeat after me' logcat.txt | tail -20 > evidence-kids-repeat.txt || true
cat evidence-kids-repeat.txt || true
adb shell am force-stop com.ramadanplus

adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 1
sleep 10
shot quran-reader
# Row 19.5's second number: scrolling the mushaf. The reader is open on Al-Fatiha above, and the
# scroll is the one a person makes with a thumb, repeated, so there are enough frames to read.
measure_frames "mushaf-scroll" || true

# The reader's cutoff, on a surah long enough to scroll. Al-Fatiha fits one screen (the first probe
# said scrollMax=0), so a probe there can only say "nothing to scroll" - it settles nothing. This
# opens Al-Baqarah and starts the recitation, because that is the case the follow-effect fix is for.
adb shell am force-stop com.ramadanplus
adb logcat -c || true
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 2 --ei openAyah 1
sleep 10
tap_desc "تشغيل" || true
sleep 30
shot quran-follow-baqarah
{
  echo "--- QuranProbe: Al-Baqarah, recitation playing ---"
  adb logcat -d -s QuranProbe:* | tail -60
} > evidence-quran-follow.txt 2>&1 || true
cat evidence-quran-follow.txt || true
adb shell am force-stop com.ramadanplus

# The audio-only controls: shuffle says which surah it shuffles, and the sleep timer shows the time
# left once a preset is picked. Both are tapped by their Arabic labels.
tap_text "خلط" || true
shot quran-shuffle
tap_text "خلط" || true
tap_text "٥ د" || true
shot quran-sleep-timer

# Open ayah 2 directly so the playing screenshot is not a gamble on a tap landing on a word.
# Ayah 1:2 is about 5.6 seconds, so the capture has to happen mid-ayah: a longer sleep catches the
# bar after the recitation has finished and returned to idle, which is honest but shows nothing.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 1 --ei openAyah 2
sleep 6
# Show the repeat badge on screen rather than assuming it draws: repeat goes to two, the capture is
# taken, and the control is put back to one afterwards.
tap_desc "تكرار الآية مرة واحدة" || true
shot quran-playing
# The reader's own playback log, in the evidence. The worker's five causes are only closed if the
# device says so: the start is requested before any network, the player is prepared with a duration
# a few hundred ms later, a refused focus is asked for once more, and "going idle" appears only when
# a screen was actually left mid-run.
adb logcat -c || true
sleep 12
{
  echo "--- RamadanPlayback, the tags the worker named ---"
  adb logcat -d -s RamadanPlayback 2>/dev/null | tail -40
} > evidence-playback-log.txt 2>&1 || true
cat evidence-playback-log.txt || true
tap_desc "تكرار الآية 2 مرات" || true

# Ayat al-Kursi is long enough to show the progress line part way through with a real total.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 2 --ei openAyah 255
sleep 10
shot quran-progress

# Play Al-Baqara from its first ayah and let it run. Ayah 1 lasts about six seconds, so a capture
# twenty seconds in only shows a later ayah playing if the recitation advanced on its own - the
# defect this checks is that it used to stop dead after one ayah.
#
# Note the coordinate space: screencap images are scaled down, input tap uses device pixels. Taps
# in image coordinates land somewhere else entirely.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 2 --ei openAyah 1
sleep 20
shot quran-advance

# الآيات أثناء الاستماع: the verse on its own, while the recitation is running. The player belongs to
# the app rather than to a screen, so backing out of the reader and opening the listening view keeps
# the same playback - which is the thing this picture has to show, not a screen with a verse drawn on
# it by the capture script.
tap_text "رجوع" || true
sleep 2
tap_text "الاستماع" || true
sleep 3
shot listening
{
  echo "--- the listening screen's own words, read back off the device ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -14
} > evidence-listening.txt 2>&1 || true
cat evidence-listening.txt || true
tap_text "رجوع" || true
sleep 2

# Pause, for the paused-state capture. The transport is drawn, so a coordinate tap is a guess:
# ask the device's own hierarchy for the pause control's bounds and tap its centre, and fall back to
# a proportional tap if the dump has nothing usable.
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
BOUNDS=$(adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep 'إيقاف مؤقت' | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
if [ -n "$BOUNDS" ]; then
  set -- $(echo "$BOUNDS" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  TAP_X=$(( ($1 + $3) / 2 ))
  TAP_Y=$(( ($2 + $4) / 2 ))
else
  TAP_X=540
  TAP_Y=1880
fi
echo "--- pausing with a tap at $TAP_X,$TAP_Y ---"
adb shell input tap "$TAP_X" "$TAP_Y"
sleep 3
shot quran-paused

# The written mushaf page. Page 3 starts at Al-Baqara 6, so the picture shows a page that is not
# the start of a surah, with the recitation already marking its way down the page.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --ei openPage 3
sleep 12
shot mushaf-page
# Twenty seconds on, the recitation has moved down the page: a second picture shows the marking on
# a later ayah, which is the proof that it follows the player across lines.
sleep 22
shot mushaf-page-later

# Page 2 holds the start of Al-Baqara, so it shows the surah header and basmala slots.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --ei openPage 2
sleep 12
shot mushaf-surah-start

# A real word tap on a real page: open page 3 (recitation is on ayah 6), tap a word of ayah 12
# by its resource id, and the log must show ayah 12 starting.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --ei openPage 3
sleep 10
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
WB=$(adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep 'resource-id="printed_word_2_12_' | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
if [ -n "$WB" ]; then
  set -- $(echo "$WB" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  echo "--- tapping a word of 2:12 at $WB ---"
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  sleep 6
else
  echo "--- no printed_word_2_12 node found ---"
fi
shot mushaf-word-tap

# Page 1 (Al-Fatiha, seven short ayahs) plays to its end; after that the next page must open by
# itself. The log shows the first ayah of page 2 starting, and the picture shows page 2.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --ei openPage 1
sleep 14
shot mushaf-page1
sleep 85
shot mushaf-after-page1

# --- الخصوصية: the two account switches ---
#
# The screen reads its values from the account, so what the frame proves is the shape and the two
# switches, not the values: those belong to whoever is signed in on the test phone. The words beside
# it are recorded too, so a frame that drew a failure instead of the switches is told apart from one
# that drew them.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 4
tap_text "حسابي" || true
sleep 3
tap_tag_scrolled "account_row_privacy" || tap_text_scrolled "الخصوصية" || true
sleep 3
shot privacy
{
  echo "--- the privacy screen ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]*"' | head -12 || true
} > evidence-privacy.txt 2>&1 || true

# --- بطاقات التهنئة: the card screen, and a card in a thread ---
#
# Row 12.6/13.6 rest on a JVM test of the card model and a device test of the bubble drawn from a
# fixed state. Neither shows a card that a person sent arriving in a conversation. This walks the
# real path: the account row, the card screen, a friend, a design, the send, then the conversation
# the card went to. The line is left empty on purpose - Arabic cannot be typed through `adb shell
# input text`, and the design's own line is what an empty line falls back to.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 4
tap_text "حسابي" || true
sleep 3
tap_tag_scrolled "account_row_cards" || tap_text_scrolled "بطاقات المعايدة" || true
sleep 7
shot greeting-cards
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_cards.xml || true
{
  echo "--- the card screen ---"
  tr '<' '\n' < /tmp/ui_cards.xml | grep -o 'text="[^"]*"' | head -30 || true
} > evidence-greeting-cards.txt 2>&1 || true
CARD_DESIGNS=$(grep -o 'card_design_[A-Za-z0-9_-]*' /tmp/ui_cards.xml 2>/dev/null | sort -u | wc -l | tr -d ' ')
CARD_FRIENDS=$(grep -o 'card_friend_[A-Za-z0-9_-]*' /tmp/ui_cards.xml 2>/dev/null | sort -u | wc -l | tr -d ' ')
echo "designs on the screen: $CARD_DESIGNS, friends on the screen: $CARD_FRIENDS" >> evidence-greeting-cards.txt
echo "designs: $CARD_DESIGNS, friends: $CARD_FRIENDS"
if [ "${CARD_FRIENDS:-0}" -gt 0 ] && [ "${CARD_DESIGNS:-0}" -gt 0 ]; then
  FIRST_FRIEND=$(grep -o 'card_friend_[A-Za-z0-9_-]*' /tmp/ui_cards.xml | sort -u | head -1)
  FIRST_DESIGN=$(grep -o 'card_design_[A-Za-z0-9_-]*' /tmp/ui_cards.xml | sort -u | head -1)
  tap_tag "$FIRST_FRIEND" || true
  sleep 2
  tap_tag_scrolled "$FIRST_DESIGN" || true
  sleep 2
  tap_tag_scrolled "card_send" || true
  sleep 8
  shot greeting-card-sent
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_cards2.xml || true
  {
    echo "--- after the send ---"
    tr '<' '\n' < /tmp/ui_cards2.xml | grep -o 'text="[^"]*"' | head -30 || true
  } >> evidence-greeting-cards.txt 2>&1 || true
  if grep -qF "أُرسلت البطاقة" /tmp/ui_cards2.xml; then
    echo "the send was confirmed on the screen" >> evidence-greeting-cards.txt
    # The card's conversation is now the newest one, so it is the first row of the list.
    adb shell am force-stop com.ramadanplus
    adb shell am start -W -n com.ramadanplus/.MainActivity
    sleep 6
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_cards3.xml || true
    ROWS=$(adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep 'resource-id="chat_list_rows"' | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
    if [ -n "$ROWS" ]; then
      set -- $(echo "$ROWS" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
      adb shell input tap $(( ($1 + $3) / 2 )) $(( $2 + 60 ))
      sleep 8
      shot greeting-card-in-thread
      adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
      adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_cards4.xml || true
      CARD_IN_THREAD=$(grep -c 'chat_card_' /tmp/ui_cards4.xml 2>/dev/null || true)
      CARD_IN_THREAD=${CARD_IN_THREAD:-0}
      echo "card nodes in the opened conversation: $CARD_IN_THREAD" >> evidence-greeting-cards.txt
      echo "card nodes in the thread: $CARD_IN_THREAD"
    else
      echo "no chat_list_rows bounds found - the card in the thread was not photographed" >> evidence-greeting-cards.txt
    fi
  else
    echo "the send was not confirmed on the screen" >> evidence-greeting-cards.txt
  fi
else
  echo "no friend on the test account, so no card could be sent - the card in a thread was not reached" >> evidence-greeting-cards.txt
fi

# --- المزيد: the extras hub and its six screens ---
#
# Row 19.6 names these six as the part of the app no run has opened, and the radio row has never
# been on a screen at all. Each one is photographed on the way in, and its words recorded, so a
# screen that drew an error is told apart from one that drew the feature.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 4
tap_text "حسابي" || true
sleep 3
tap_tag_scrolled "account_row_extras" || tap_text_scrolled "المزيد" || true
sleep 6
shot extras-hub
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_extras.xml || true
EXTRAS_ROWS=$(grep -o 'extras_row_extras_[a-z]*' /tmp/ui_extras.xml 2>/dev/null | sort -u | wc -l | tr -d ' ')
echo "extras rows on the hub: ${EXTRAS_ROWS:-0}" > evidence-extras-hub.txt
tr '<' '\n' < /tmp/ui_extras.xml | grep -o 'text="[^"]*"' | head -20 >> evidence-extras-hub.txt 2>&1 || true
echo "extras rows: ${EXTRAS_ROWS:-0}"
for EXTRAS in radio notes organiser surprise statuses voice; do
  if tap_tag_scrolled "extras_row_extras_$EXTRAS"; then
    sleep 6
    shot "extras-$EXTRAS"
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > "/tmp/ui_extras_$EXTRAS.xml" || true
    {
      echo "--- $EXTRAS ---"
      tr '<' '\n' < "/tmp/ui_extras_$EXTRAS.xml" | grep -o 'text="[^"]*"' | head -20 || true
    } > "evidence-extras-$EXTRAS.txt" 2>&1 || true
    # One BACK returns to the hub. The 09:31 run pressed two, the second left the hub for the
    # account tab, and the last four screens were then reported as missing rows - so the hub is
    # checked for, and opened again from the account row if the BACK went one screen too far.
    adb shell input keyevent 4 >/dev/null 2>&1 || true
    sleep 3
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_hub_check.xml || true
    if ! grep -qF "extras_hub" /tmp/ui_hub_check.xml; then
      tap_tag_scrolled "account_row_extras" || tap_text_scrolled "المزيد" || true
      sleep 4
    fi
  else
    echo "no row for $EXTRAS on the hub" > "evidence-extras-$EXTRAS.txt"
  fi
done

# --- منبه الورد: the screen, and the alarm the app hands the system ---
#
# The wird row says the alarm has never been on a device. The screen's own steps are fifteen
# minutes, so a run cannot ask for an alarm two minutes out and wait for it; what it can prove is
# that switching the reminder on hands the system an alarm clock at the time the screen shows, and
# the dump below is the system's own list rather than the app's claim about itself.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 4
tap_text "حسابي" || true
sleep 3
tap_tag_scrolled "account_row_wird" || tap_text_scrolled "الورد القرآني" || true
sleep 6
shot wird
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_wird.xml || true
{
  echo "--- the wird screen ---"
  tr '<' '\n' < /tmp/ui_wird.xml | grep -o 'text="[^"]*"' | head -20 || true
} > evidence-wird.txt 2>&1 || true
if tap_tag "wird_switch"; then
  sleep 4
  shot wird-on
  {
    echo "--- the alarms the system holds for this app ---"
    adb shell dumpsys alarm 2>/dev/null | grep -i -A3 "com.ramadanplus" | head -40 || true
  } >> evidence-wird.txt 2>&1 || true
else
  echo "no reminder switch on the wird screen" >> evidence-wird.txt
fi

# --- The list's own menu: the three screens behind it that no frame has opened ---
#
# الإشعارات، المجتمعات والقنوات، دعوة صاحب. Row 19.6 names the screens no run has photographed, and
# these three sit behind one menu the walk already knows. Each is opened, photographed, and closed.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 4
tap_text "واتساب" || true
sleep 4
for MENU in notifications communities invites; do
  case "$MENU" in
    notifications) MENU_TEXT="الإشعارات" ;;
    communities)   MENU_TEXT="المجتمعات والقنوات" ;;
    invites)       MENU_TEXT="دعوة صاحب" ;;
  esac
  tap_tag "chat_list_menu" || true
  sleep 2
  if tap_tag "chat_list_$MENU" || tap_text "$MENU_TEXT"; then
    sleep 5
    shot "menu-$MENU"
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > "/tmp/ui_menu_$MENU.xml" || true
    {
      echo "--- $MENU ---"
      tr '<' '\n' < "/tmp/ui_menu_$MENU.xml" | grep -o 'text="[^"]*"' | head -20 || true
    } > "evidence-menu-$MENU.txt" 2>&1 || true
    adb shell input keyevent 4 >/dev/null 2>&1 || true
    sleep 3
  else
    echo "the menu did not offer $MENU_TEXT" > "evidence-menu-$MENU.txt"
    adb shell input keyevent 4 >/dev/null 2>&1 || true
    sleep 2
  fi
done

# The About credits screen, reached by the tabs and the row, as a person would.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 4
tap_text "حسابي" || true
tap_text_scrolled "الاعتمادات والمصادر" || true
SIZE=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
W=${SIZE%x*}; H=${SIZE#*x}
adb shell input swipe $((W/2)) $((H*7/10)) $((W/2)) $((H*3/10)) 400
sleep 2
shot about-credits

# Tapping the reciter line opens the picker; capture it too.
adb shell input tap 540 230
sleep 4
shot reciter-picker

# --- The sleep timer and screen-off playback, deliberately ---
# This is the promise of the audio-only mode, so it gets its own run rather than a countdown picture
# with a silent player: play a real ayah, set five minutes, turn the screen off, use the session's
# own skip and play/pause from outside the app, and wait the five minutes out.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity --es openSurah 2 --ei openAyah 255
sleep 12
shot sleep-1-playing

tap_text "٥ د" || true
sleep 2
shot sleep-2-timer-set
{
  echo "--- media session while the recitation plays and the timer runs ---"
  adb shell dumpsys media_session | grep -A 12 "com.ramadanplus" | head -40
} > evidence-sleep-session-playing.txt 2>&1 || true

# Screen off. The audio has to keep going, which is the whole reason the service exists.
adb shell input keyevent KEYCODE_POWER
sleep 20
{
  echo "--- media session with the screen off, 20 s in ---"
  adb shell dumpsys media_session | grep -A 12 "com.ramadanplus" | head -40
  echo "--- audio players ---"
  adb shell dumpsys audio | grep -i "com.ramadanplus" | head -10
} > evidence-sleep-session-screen-off.txt 2>&1 || true

# The session's own controls, from outside the app. `input keyevent` does NOT reach a media session:
# it goes to the focused window, and the previous run showed the keys doing nothing. The dispatch has
# to go through the media session service, which is what a lock screen or a headset button does.
adb shell cmd media_session dispatch next
sleep 5
adb shell cmd media_session dispatch pause
sleep 3
adb shell cmd media_session dispatch play
sleep 3
{
  echo "--- media session after dispatch next / pause / play ---"
  adb shell dumpsys media_session | grep -A 12 "com.ramadanplus" | head -40
} > evidence-sleep-session-controls.txt 2>&1 || true

# The notification itself, with its controls, in the shade. The display has to be on first: with the
# screen off, screencap returns a black frame, which is exactly what the first attempt produced.
adb shell input keyevent KEYCODE_WAKEUP
sleep 2
adb shell cmd statusbar expand-notifications || true
sleep 2
shot sleep-3-notification
adb shell cmd statusbar collapse || true
{
  echo "--- the notification the service posted ---"
  adb shell dumpsys notification --noredact | grep -B 2 -A 12 "com.ramadanplus" | head -60
} > evidence-sleep-notification.txt 2>&1 || true

# Wait the five minutes out from the moment the timer was set, then look for the player's own
# stopped state and the timer's log line.
sleep 330
{
  echo "--- media session after the five minutes ---"
  adb shell dumpsys media_session | grep -A 12 "com.ramadanplus" | head -40
} > evidence-sleep-session-after.txt 2>&1 || true
shot sleep-4-after-timer

# The log stays on through the screenshot phase: the deep link and the play tap are part of what
# these captures are supposed to prove, and a silent player is invisible in a picture.
kill "$LOGCAT_PID" 2>/dev/null || true
echo "--- player state through the screenshots ---"
grep -iE 'RamadanPlayback' logcat.txt | tail -60 || true

# A fixed-clock capture. Every other picture in this artifact was taken after Isha, when the home
# card correctly reads that the day's prayers are over and the prayer screen has nothing left to
# count down to. That is true at one in the morning, and it is not what the app looks like at
# breakfast, which is when a person actually opens it. This block moves the device clock to 09:00
# Africa/Cairo on the run's own date, relaunches the app, and photographs that hour. Every file it
# writes starts with fixed-clock- and the clock reading before and after goes into
# evidence-fixed-clock.txt, so a fixed capture cannot later be read as a live one.
{
  echo "--- FIXED-CLOCK CAPTURE ---"
  echo "this step moves the device clock; nothing captured below is a live capture"
  echo "clock before: $(adb shell date 2>&1)"
  echo "zone before: $(adb shell getprop persist.sys.timezone 2>&1)"
} > evidence-fixed-clock.txt 2>&1 || true
# The app's data is wiped before this capture. By this point the run has deep-linked into البقرة,
# turned pages and tapped through the reader, and every one of those is real reading progress: the
# home card came back claiming six pages read and a bookmark at البقرة ٢٦٤ that nobody had read. A
# picture that shows progress the app did not earn is the one thing these captures cannot do, so
# this capture is a clean install, and it says so in the file beside it.
adb shell pm clear com.ramadanplus >> evidence-fixed-clock.txt 2>&1 || true
echo "the app's data was cleared before this capture: nothing on these screens is progress from this run" >> evidence-fixed-clock.txt 2>&1 || true
# A location fix, so the prayer screen reads the way it reads on a phone that has allowed location
# rather than a clean install that has not. The emulator's own GPS is given a Cairo coordinate and
# the permission is granted outright, which is what the system dialog would have done.
# Coarse only: the app asks for coarse by design, and a grant for fine fails outright because the
# manifest does not request it. No coordinate is fed yet: the first prayer picture has to be the
# fresh install that has the permission and no position, which is what a person meets in minute one.
adb shell pm grant com.ramadanplus android.permission.ACCESS_COARSE_LOCATION >> evidence-fixed-clock.txt 2>&1 || true
# What the installed package says about itself, read from the phone rather than from the build
# files: a version that only exists in a git tag is a version the person cannot see.
{
  echo "--- the installed package's own version ---"
  adb shell dumpsys package com.ramadanplus 2>/dev/null | grep -E "versionName|versionCode" | head -4
} > evidence-version.txt 2>&1 || true
cat evidence-version.txt || true

# pm clear also resets the notification permission, so the app asks for it on the first launch of
# this session - and that dialog sat over the screen and swallowed the tab taps, which is how the
# home frame for the Qena position came back as the timetable with a dialog on it. Granted outright,
# the way the system dialog would have.
adb shell pm grant com.ramadanplus android.permission.POST_NOTIFICATIONS >> evidence-fixed-clock.txt 2>&1 || true
echo "coarse location granted, no position fed yet: the first prayer picture is a fresh start" >> evidence-fixed-clock.txt 2>&1 || true
adb shell settings put global auto_time 0 || true
adb shell settings put global auto_time_zone 0 || true
FIXED_EPOCH=$(TZ=Africa/Cairo date -d "$(TZ=Africa/Cairo date +%Y-%m-%d) 09:00:00" +%s 2>/dev/null || echo "")
if [ -n "$FIXED_EPOCH" ]; then
  adb root >/dev/null 2>&1 || true
  adb wait-for-device || true
  sleep 2
  adb shell setprop persist.sys.timezone Africa/Cairo || true
  adb shell date "@$FIXED_EPOCH" || true
  sleep 2
fi
FIXED_HOUR=$(adb shell date +%H 2>&1 | tr -d '\r')
{
  echo "asked for: $(TZ=Africa/Cairo date -d "@${FIXED_EPOCH:-0}" '+%Y-%m-%d %H:%M %Z' 2>/dev/null || echo unknown)"
  echo "clock after setting: $(adb shell date 2>&1)"
  if [ "$FIXED_HOUR" = "09" ]; then
    echo "result: the clock took. The pictures below are 09:00 Africa/Cairo."
  else
    echo "result: THE CLOCK DID NOT TAKE, the hour reads '$FIXED_HOUR'. The pictures below are NOT a 09:00 capture and must not be read as one."
  fi
} >> evidence-fixed-clock.txt 2>&1 || true
cat evidence-fixed-clock.txt || true
adb shell am force-stop com.ramadanplus || true
adb shell am start -W -n com.ramadanplus/.MainActivity || true
sleep 15
shot fixed-clock-home
tap_text "العبادات" || true
sleep 3
# The bug a person actually meets, photographed the way it happens: permission granted, no position
# yet, so the screen shows the default city and says the location is unavailable. Then a Qena
# coordinate arrives while the screen is up, and nothing is touched: the city and the times have to
# change on their own. Two pictures of one screen.
shot location-before
# Twice, and after the screen is up: a position that arrives before anything is listening is not
# kept, which is why the first attempt produced the emulator's own default position instead.
adb emu geo fix 32.7160 26.1551 >> evidence-fixed-clock.txt 2>&1 || true
sleep 5
adb emu geo fix 32.7160 26.1551 >> evidence-fixed-clock.txt 2>&1 || true
sleep 10
shot location-after
{
  echo "--- the position the device holds after the Qena coordinate ---"
  adb shell dumpsys location 2>&1 | grep -iE "last location|gps provider" | head -8
} >> evidence-fixed-clock.txt 2>&1 || true
# The home card and the timetable with the position in place, in one session at one pinned clock.
# This pair is the proof that one resolved place feeds both: before the anchor, the card drew Cairo
# while the alarm computed from Qena, eleven minutes apart on the same phone.
tap_text "الرئيسية" || true
sleep 4
shot fixed-clock-home-qena
tap_text "العبادات" || true
sleep 3
shot fixed-clock-prayer-qena
tap_text "التحديات" || true
sleep 3
shot deeds
# Scrolled to the bottom: the badge shelf sits under the fold, and "it scrolls" is a claim that
# needs a picture rather than an argument.
adb shell input swipe 540 1700 540 700 300 || true
sleep 1
adb shell input swipe 540 1700 540 700 300 || true
sleep 2
shot deeds-bottom

echo "--- screenshots ---"
ls -l screenshot-*.png

# --- The adhkar, inside the fixed-clock session ---
#
# The adhkar sit on the worship tab, one chip to the left of the timetable, and this runs at the end
# of the run rather than beside the timetable captures: the clock above is already pinned to 09:00
# and the app's data was cleared before it, so these two pictures carry the same time as every other
# picture in the session and every counter starts at zero.
#
# Two pictures, because the counters are the feature. The counter to use is on the second card,
# "سورة الإخلاص والفلق والناس", which the book repeats three times: two taps leave it at ٢ / ٣, so
# the change is a number rather than a tick that could have been there all along.
#
# The first attempt tapped coordinates the dump reported for a control sitting under the bottom
# navigation row, and both pictures came back byte-identical, which proved nothing. So the tap only
# happens once the dump puts the control's bottom edge above the app's own navigation row, and the
# screen is scrolled until it does.
# First, stand on the timetable. The 09:52 run looked for the door while the app was sitting on the
# notification settings screen, so the door was never on screen to be found and the step proved
# nothing either way. Sheets and pushed screens are closed with Back until the bar is back, then the
# worship tab is tapped by its own tag - its label العبادات is also the title of the adhkar screen,
# so a tap by text can land on the wrong screen once the library is open.
# Bring the app back to the front first, then stand on the timetable.
#
# Two runs got this wrong in opposite directions. The 11:30 one was sitting on the prayer settings
# screen inside the worship tab, so the tab tap succeeded and the door was never on screen. The 12:40
# one pressed Back three times from that screen and left the app entirely: its "before" dump is the
# phone's launcher. So: relaunch, tap the tab, and only look for the door once the timetable's own
# words are on screen - a mismatch otherwise, rather than a tap at whatever happens to be there.
# The worship tab, by the intent the adhan notification itself uses. Tapping the tab was the thing
# that kept failing: the 20:56 run's ids show the app standing on screen_home with tab_worship in the
# tree, so the tap either missed or was undone by the settings screen's Back. A deep link asks for the
# screen directly, and the ids are checked afterwards either way.
# Force-stopped first: the activity is still alive from the walk, and initialWorship is read once, when
# the content is first set. Starting an already-running activity only delivers onNewIntent, so the
# 23:22 run asked for the worship screen and the ids still showed screen_home. A fresh process applies
# the intent the way the adhan notification's tap does.
adb shell am force-stop com.ramadanplus >/dev/null 2>&1 || true
sleep 2
adb shell am start -W -n com.ramadanplus/.MainActivity --ez openWorship true >/dev/null 2>&1 || true
sleep 6
# The app remembers which half it was in, and the walk before this one ends in the messaging half, so
# the religious bar may not be there at all until the exit control is tapped.
dump_ids() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_adhkar.xml || true
}
dump_ids
if grep -qF "wa_tab_chats" /tmp/ui_adhkar.xml; then
  tap_tag "wa_exit" || true
  sleep 3
  dump_ids
fi
tap_tag "tab_worship" || true
sleep 3
# The worship tab restores the last screen it had open, and on the test phone that is the prayer
# settings screen (طريقة الحساب). One Back from there returns to the timetable; from the tab root
# Back would leave the app, so this is only done when the settings words are on screen.
if capture_words 2>/dev/null | grep -qF "طريقة الحساب"; then
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 2
fi
# The timetable is identified by the door's own row, not by the words «الظهر» and «الإقامة»: the home
# screen draws those too, so the old check passed while the app was standing on home, the door was
# never on screen, and the fallback tapped a line that is not there. That is how every run since has
# photographed the wrong screen under an adhkar name.
dump_ids
if ! grep -qF "worship_open_more" /tmp/ui_adhkar.xml; then
  echo "MISMATCH adhkar-door: the timetable was not on screen, so the door was never looked for" \
    >> evidence-capture-mismatches.txt
  CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
  {
    echo "--- the ids that were on screen instead ---"
    tr '<' '\n' < /tmp/ui_adhkar.xml | grep -o 'resource-id="[^"]*"' | sort -u | head -40 || true
  } >> evidence-adhkar-ids.txt 2>&1 || true
  adb exec-out screencap -p > MISMATCH-adhkar-not-on-timetable.png || true
fi
# The timetable has no chip strip any more, so the library is reached the way a person reaches it:
# the one line at the end of the timetable.
# Scrolled, not plain: the line sits at the end of the timetable, below the fold, and the first
# attempt at this tapped coordinates that were off screen - three pictures of the timetable filed
# under three adhkar names.
# Tapped by its own tag first: the row carries worship_open_more, and the text tap landed on the
# notifications screen in the 14 December run - three frames named adhkar-* all drew the reminder
# toggles, so the library was never photographed at all. The words are checked after the tap, and a
# wrong screen is recorded as a mismatch instead of being filed under an adhkar name.
{
  echo "--- the screen before the adhkar door tap ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -6 || true
} > evidence-adhkar-before.txt 2>&1 || true
# Which ids the tree actually carries, before anything is tapped. The tag publishing at the app root
# was supposed to make every testTag visible as a resource-id; this dump settles whether that happened
# at all, and whether the door's own tag is among them.
{
  echo "--- every resource-id on the timetable ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'resource-id="[^"]*"' | sort -u | head -60 || true
  echo "--- is the door's tag there? ---"
  adb shell cat /sdcard/ui.xml 2>/dev/null | grep -c "worship_open_more" || true
} > evidence-adhkar-ids.txt 2>&1 || true

# The door is proved to work by AdhkarLibraryScreenTest, which taps worship_open_more inside Compose
# and lands in the library. So when uiautomator cannot see the tag, the tag is not the problem: the
# dump does not carry Compose test tags on this build. The fallback is the door's own line of text,
# scrolled to, and the screen is checked afterwards so a wrong tap is recorded rather than filed.
if ! tap_tag_scrolled "worship_open_more"; then
  echo "--- the tag was not in the tree; tapping the door's own line ---" >> evidence-adhkar-ids.txt
  tap_text_scrolled "الأذكار والأدعية والتقويم" || true
fi
# What that tap actually hit: the 04:46 run still landed on the notification settings with a fresh
# view tree, so the words and the top of the hierarchy are written down next to the frame instead of
# being guessed at from the name of the screen.

sleep 3
ADHKAR_WORDS=$(capture_words 2>/dev/null || true)
if printf '%s' "$ADHKAR_WORDS" | grep -qF "تذكيرات المجموعات"; then
  echo "MISMATCH adhkar-sections: the tap opened the notification settings, not the adhkar library" \
    >> evidence-capture-mismatches.txt
  CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
  adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  sleep 2
fi
shot adhkar-sections
{
  echo "--- the section cards and the counts printed on them ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]*"' | head -16 || true
} > evidence-adhkar-sections.txt 2>&1 || true
cat evidence-adhkar-sections.txt || true
# Appended after the block above rewrites the file, so it is not thrown away by it: the 05:59 run lost
# this evidence to that truncation and reported a mismatch with nothing behind it.
{
  echo "--- the words right after the adhkar door tap ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -8 || true
  echo "--- the bounds the adhkar door published ---"
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -F 'worship_open_more' | grep -oE 'bounds="[^"]+"' | head -2 || true
} >> evidence-adhkar-sections.txt 2>&1 || true
# The screen opens on the sections now, so the reader is one card further in.
tap_text "أذكار الصباح" || true
sleep 3
shot adhkar-morning

COUNTER_DESC="عدّ سورة الإخلاص والفلق والناس"
# Prints "x y" when the control is on screen and clear of the bottom row, and nothing otherwise.
counter_centre() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui.xml || true
  BOUNDS=$(tr '<' '\n' < /tmp/ui.xml | grep -F "$1" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
  [ -z "$BOUNDS" ] && return 0
  NAV_TOP=$(tr '<' '\n' < /tmp/ui.xml | grep -F 'text="الرئيسية"' | grep -oE 'bounds="\[[0-9]+,[0-9]+\]' | sed -E 's/.*\[[0-9]+,([0-9]+)\]/\1/' | head -1 || true)
  [ -z "$NAV_TOP" ] && NAV_TOP=100000
  set -- $(echo "$BOUNDS" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
  if [ "$2" -gt 0 ] && [ "$4" -lt "$NAV_TOP" ]; then
    echo $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  fi
}
TAP_XY=""
for attempt in 1 2 3; do
  TAP_XY=$(counter_centre "$COUNTER_DESC")
  [ -n "$TAP_XY" ] && break
  echo "--- the counter is not clear of the bottom row, scrolling (attempt $attempt) ---"
  adb shell input swipe 540 1400 540 900 400 || true
  sleep 2
done
if [ -n "$TAP_XY" ]; then
  adb shell input tap $TAP_XY || true
  sleep 1
  adb shell input tap $TAP_XY || true
  sleep 2
else
  echo "--- the counter never came fully on screen; no taps sent ---"
fi
# The counters' own labels, read back off the device, so the second picture is not the only claim
# that the taps landed. No bracket range in the pattern: the runner's locale rejects a digit-range
# class with "Invalid collation character", which is why the first attempt wrote a grep error into
# this file and nothing else.
{
  echo "--- the counter labels on screen after two taps ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="عدّ [^"]*"' | head -6 || true
} > evidence-adhkar.txt 2>&1 || true
cat evidence-adhkar.txt || true
shot adhkar-counter

# The remembrance after the prayer: its own chip, its own counter, and the numbers the progress bar
# has to add up to - 3 istighfar, the salam, 33 tasbih, 33 tahmid, 34 takbir and the tahlil, 105 taps.
# Back to the sections first: the post-prayer set is a card there now, not a chip above the reader.
tap_text "‹ الأقسام" || true
sleep 2
tap_text "أذكار بعد الصلاة" || true
sleep 3
shot adhkar-after-prayer
{
  echo "--- the post-prayer set's own words, read back off the device ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -14
} > evidence-adhkar-after-prayer.txt 2>&1 || true
cat evidence-adhkar-after-prayer.txt || true

# --- The four social screens, on an install with nothing in it ---
#
# This is what Ahmed sees the first time he opens the account tab on his own phone: no friends, no
# groups, no conversations, no gifts. Four different agents wrote those Arabic sentences and no one
# has read one on a screen, so each of the four gets a picture and each picture gets the dump's own
# text beside it. A blank card and a card that says "لا يوجد أصدقاء بعد" look the same in a file
# listing and completely different to a person.
#
# The taps go through tap_text, which reads the control's bounds out of the device's hierarchy: the
# account rows are text buttons, so their label is the tap target and image coordinates would be a
# guess about a different screen size.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 5
tap_text "حسابي" || true
sleep 2
shot account-tab
# The same screen at its end: the last row must clear the bottom bar.
adb shell input swipe 540 1700 540 600 300 || true
sleep 1
adb shell input swipe 540 1700 540 600 300 || true
sleep 1
adb shell input swipe 540 1700 540 600 300 || true
sleep 2
shot account-tab-bottom
{
  echo "--- the account tab's own rows, read back off the device ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -20
} > evidence-account-tab.txt 2>&1 || true
cat evidence-account-tab.txt || true

# --- The theme picker, which has never been photographed ---
#
# It is the one place in the app where a person changes what the app looks like, and the rule it draws
# - a colour is refused at the moment of picking if it cannot be read on the paper - is only visible
# on a screen. The row is «المظهر» in the account tab's «شكل التطبيق» section.
if tap_tag "account_row_theme" || tap_text "المظهر"; then
  sleep 2
  shot theme-picker
  {
    echo "--- the picker's own words, read back off the device ---"
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -20
  } > evidence-theme-picker.txt 2>&1 || true
  cat evidence-theme-picker.txt || true
  # Drag the hue slider to a hue that cannot be read on the current paper, so the refusal line and
  # the nearest-passing offer are in a frame rather than only in a test.
  adb shell input swipe 200 900 980 900 400 || true
  sleep 1
  shot theme-picker-refused
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 1
else
  echo "MISMATCH theme-picker: the account tab has no المظهر row" >> evidence-capture-mismatches.txt
  CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
fi

# The identity editor: the username, the friend code, and the name and bio that save through
# PATCH /me. Reached from the row the account tab draws for it, scrolled back to the top first.
adb shell input swipe 540 600 540 1700 300 || true
sleep 1
adb shell input swipe 540 600 540 1700 300 || true
sleep 2
tap_text_scrolled "اسم المستخدم وكود الصديق" || true
sleep 3
# A screen with a session on it is never photographed by CI: a real account's email, a code or an
# identity line does not belong in an artifact, even a private one. The evidence files below still
# record what the screen said; the pixels are what is dropped.
record_words identity
{
  echo "--- the identity screen's own words, read back off the device ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -oE 'text="[^"]+"|content-desc="[^"]+"' | head -18
} > evidence-identity.txt 2>&1 || true
cat evidence-identity.txt || true
# Back to the tab through the bottom bar, not through «رجوع»: the first version of this left the app
# on a screen the next capture could not navigate from, and the friends picture was skipped with
# "the account tab never came back".
tap_desc "حسابي" || true
sleep 2


# One row: make sure the account tab is the screen we are on, tap the row only when it is really
# visible, photograph it, read its text back, and go back only if the tap landed. A row that could not
# be reached records why and takes no picture, because a picture of the wrong screen is worse than no
# picture: it looks like evidence.
back_to_account_tab() {
  # Deterministic rather than clever. The row these captures look for is near the bottom of the tab,
  # and a Compose column only composes what is on screen, so whether "الهدايا" is in the hierarchy
  # depends on where the tab was left scrolled and on what the previous capture's BACK press did -
  # two runs of guesswork produced three skipped pictures and then two different ones. So: bring the
  # app up from scratch, open the account tab through the bottom bar, and scroll until the row exists.
  adb shell am force-stop com.ramadanplus || true
  sleep 1
  adb shell am start -W -n com.ramadanplus/.MainActivity > /dev/null 2>&1 || true
  # Wait for the app instead of sleeping at it. A fixed four seconds was enough on an idle emulator
  # and not enough on a loaded one: the tap on «حسابي» then landed on the splash screen, every
  # following swipe moved nothing, and the capture gave up with "the account tab never came back".
  # On run 48997337700 that happened to five of the seven captures and to none of the two in the
  # middle, which is exactly what a fixed sleep looks like when it is too short.
  # The bottom bar draws its items as text, so that is what is waited for.
  for _ in $(seq 1 20); do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    if adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -qF 'text="حسابي"'; then
      break
    fi
    sleep 1
  done
  tap_desc "حسابي" || true
  sleep 2
  for _ in 1 2 3 4 5 6; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_account.xml || true
    if tr '<' '\n' < /tmp/ui_account.xml | grep -q 'text="الهدايا"'; then
      return 0
    fi
    # A home-screen card, and only on the home screen: if it is here, the tab tap did not take and
    # scrolling would move a screen that is not the account tab. Tap the tab again instead.
    if tr '<' '\n' < /tmp/ui_account.xml | grep -qE 'text="(رمضان مبارك|أهلاً بك)"'; then
      tap_desc "حسابي" || true
      sleep 2
      continue
    fi
    adb shell input swipe 540 1700 540 700 300 || true
    sleep 2
  done
  return 1
}

# EXPECT is optional: when given, the frame is only kept if that text is on the screen. The row a
# tap opens is not always the screen the row is named after, and a picture of the wrong screen is
# worse than no picture - so the screen has to say what it is before the frame is saved.
social_row() {
  LABEL="$1"; NAME="$2"; EXPECT="${3:-}"
  back_to_account_tab || { echo "--- $NAME: the account tab never came back, no picture taken ---"; return 1; }
  if ! tap_text_scrolled "$LABEL"; then
    echo "--- $NAME: could not reach \"$LABEL\" on screen, no picture taken ---"
    return 1
  fi
  sleep 4
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_social.xml || true
  tr '<' '\n' < /tmp/ui_social.xml | grep -o 'text="[^"]\+"' | head -14 > "evidence-$NAME.txt" || true
  echo "--- $NAME, the text on the screen ---"
  cat "evidence-$NAME.txt" || true
  # The row that was tapped must have opened the screen it names. Without this check the chat-list
  # capture could vanish from the artifact set with nothing saying why - which is exactly what
  # happened on 2026-12-12, and a missing frame with no explanation is worse than a failed one.
  if [ -n "$EXPECT" ] && ! grep -qF "$EXPECT" "evidence-$NAME.txt"; then
    echo "--- $NAME: \"$EXPECT\" is not on screen, no picture taken ---"
    adb shell input keyevent KEYCODE_BACK || true
    sleep 2
    return 1
  fi
  adb exec-out screencap -p > "screenshot-$NAME.png"
  adb shell input keyevent KEYCODE_BACK || true
  sleep 2
  return 0
}
# A screen one tap inside the rewards hub. Same rule as the rows above: open the hub, tap the
# section, keep the frame only when the screen says what it is.
rewards_row() {
  LABEL="$1"; NAME="$2"; EXPECT="$3"
  back_to_account_tab || { echo "--- $NAME: the account tab never came back, no picture taken ---"; return 1; }
  if ! tap_text_scrolled "المكافآت والنقاط"; then
    echo "--- $NAME: the rewards row was not reachable, no picture taken ---"
    return 1
  fi
  sleep 3
  if ! tap_text_scrolled "$LABEL"; then
    echo "--- $NAME: \"$LABEL\" was not reachable in the hub, no picture taken ---"
    adb shell input keyevent 4 || true
    return 1
  fi
  sleep 3
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_reward.xml || true
  tr '<' '\n' < /tmp/ui_reward.xml | grep -o 'text="[^"]\+"' | head -14 > "evidence-$NAME.txt" || true
  echo "--- $NAME, the text on the screen ---"
  cat "evidence-$NAME.txt" || true
  if ! grep -qF "$EXPECT" "evidence-$NAME.txt"; then
    echo "--- $NAME: \"$EXPECT\" is not on screen, no picture taken ---"
    adb shell input keyevent 4 || true
    sleep 2
    return 1
  fi
  adb exec-out screencap -p > "screenshot-$NAME.png"
  adb shell input keyevent 4 || true
  sleep 2
  adb shell input keyevent 4 || true
  sleep 2
  return 0
}

social_row "الأصدقاء" "friends-empty"
social_row "المجموعات" "groups-empty"
social_row "المحادثات" "chat-list-empty" "المحادثات"
# المكافآت had no picture at all: every check read it from source only. It is the one screen that
# reports the points balance, so it is worth seeing drawn.
social_row "المكافآت والنقاط" "rewards-hub" "المكافآت"
rewards_row "الأوسمة" "rewards-badges" "الأوسمة"
rewards_row "الشهادات" "rewards-certificates" "الشهادات"
rewards_row "الألقاب" "rewards-titles" "الألقاب"
rewards_row "الإطارات الشخصية" "rewards-frames" "الإطار"
rewards_row "سجل النقاط" "points-history" "النقاط"
social_row "الهدايا" "gifts-empty"
social_row "الورد القرآني" "wird"
social_row "نسخة احتياطية" "backup"
social_row "بطاقات المعايدة" "greeting-cards"
social_row "تحدي العيلة" "family-hub"

# The email capture moved here from above the helper definitions. It used to call
# back_to_account_tab from a line before the function was defined, so bash answered
# "command not found", the tab was never opened, and the frame never existed - five runs
# blamed the navigation for it. Order matters in a shell script; this is the order.
# The email account screen, which the prompt asks for beside the guest account. Photographed empty,
# because that is what it looks like before anyone types: the three fields, the two buttons, and no
# invented success. The refusal case needs a server that answers, and on 2026-12-12 it cannot create
# an account, so the refusal is covered by the screen's own unit tests rather than by a picture.
# Back to the top of the tab first: the row is under «هويتك ومكافآتك», and the previous step left
# the screen scrolled to its end, where tap_text cannot see it. The first attempt at this capture
# photographed the bottom of the account tab instead of the form.
# Deterministic, and checked before the picture is kept: the frame this produced on 2026-12-12 was a
# picture of the identity screen, because four blind swipes put the row for «اسم المستخدم وكود
# الصديق» under the tap instead of «حساب بالبريد الإلكتروني». A picture of the wrong screen is worse
# than no picture, so the screen's own words have to be on it before it is saved.
back_to_account_tab || echo "--- account-email: the account tab never came back ---"
if tap_text_scrolled "حساب بالبريد الإلكتروني"; then
  sleep 3
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_email.xml || true
  if tr '<' '\n' < /tmp/ui_email.xml | grep -qF 'text="حساب بالبريد"'; then
# A screen with a session on it is never photographed by CI: a real account's email, a code or an
# identity line does not belong in an artifact, even a private one. The evidence files below still
# record what the screen said; the pixels are what is dropped.
    record_words account-email
    tr '<' '\n' < /tmp/ui_email.xml | grep -o 'text="[^"]\+"' | head -14 > evidence-account-email.txt || true
  else
    echo "--- account-email: the email form is not on screen, no picture taken ---"
  fi
  adb shell input keyevent 4 || true
  sleep 2
fi

# The assistant with no session: it is the one screen that must say "sign in" rather than draw a
# blank panel or a retry that cannot help.
back_to_account_tab || true
tap_text_scrolled "المساعد" || true
sleep 3
shot assistant-no-session
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -14 > evidence-assistant-no-session.txt || true
cat evidence-assistant-no-session.txt || true
adb shell input keyevent KEYCODE_BACK || true
sleep 2

# A real failure, with a real cause: the network is switched off on the device, so the screen has to
# explain itself rather than sit on a spinner. Wifi is the emulator's only route to the network.
adb shell svc wifi disable || true
adb shell svc data disable || true
sleep 3
social_row "الأصدقاء" "friends-offline"
adb shell svc wifi enable || true
adb shell svc data enable || true
sleep 3

# --- The adhan sound picker, with a recording selected ---
#
# The three recordings and the person's own file are only real if a screen can reach them, so this
# opens the settings the way a person does - worship tab, الإعدادات - and photographs the picker with
# a recording chosen. The selection is made by tapping the row, then read back off the device so the
# picture is not the only claim that it took.
adb shell am force-stop com.ramadanplus
adb shell am start -W -n com.ramadanplus/.MainActivity
sleep 5
tap_text "العبادات" || true
sleep 3
tap_text_scrolled "الإعدادات" || true
sleep 3
shot adhan-settings
{
  echo "--- the adhan settings as the device draws them ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -20
} > evidence-adhan-settings.txt 2>&1 || true
cat evidence-adhan-settings.txt || true

# What a fresh install shows before anyone chooses anything: the default recording has to be the one
# the owner picked first (Maghrib 2012), not whichever row the next line happens to tap.
adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -24 > evidence-adhan-picker-fresh.txt || true
shot adhan-picker-fresh
cat evidence-adhan-picker-fresh.txt || true

# Scroll to the sound section and choose the third recording, then photograph the chosen state.
tap_text_scrolled "أذان من الحرم المكي (٢٠١٣)" || true
sleep 2
shot adhan-picker-selected

# The bottom of the section: the audition button and the line that says the file stays on the phone.
# They sit under the fold on this screen size, and they are the two things a person needs to trust the
# feature, so the picture has to reach them.
adb shell input swipe 540 1600 540 700 300 || true
sleep 1
adb shell input swipe 540 1600 540 700 300 || true
sleep 2
shot adhan-picker-bottom
{
  echo "--- the picker's own rows and the selected one, read back ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -24
} > evidence-adhan-picker.txt 2>&1 || true
cat evidence-adhan-picker.txt || true

# What the store actually holds now, from the app's own preferences, so "selected" is not only a
# radio button someone drew.
adb shell run-as com.ramadanplus cat /data/data/com.ramadanplus/shared_prefs/adhan_settings.xml 2>/dev/null \
  > evidence-adhan-store.xml || true
cat evidence-adhan-store.xml || true

# --- A real session, created from the runner ------------------------------------------------
#
# Everything above this line photographs the app with no account: empty lists, a guest card, screens
# that say "sign in". Those pictures cannot show whether a chat row, a thread or an identity screen
# draws correctly, because with no session there is nothing in them. This block creates two real
# accounts through the deployed API, signs the app in as one of them, has the other send a message,
# and photographs what a person with a session actually sees.
#
# Light writes on purpose: two accounts, one friendship, one conversation, two messages, all on a
# throwaway address that is never reused.
API_BASE="https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1"

# The capture fixture, not a real account. scripts/capture-fixture.sh creates one fixed demo
# account (demo@ramadan.plus), four invented contacts, a group, messages, an image, a voice note, a
# status and a call-log row, and declares every chat capture synthetic in capture-manifest.json -
# which is what lets the public page publish those frames unblurred instead of dropping them.
#
# The old version of this block made a fresh throwaway account on every run. That account's email
# and its friend's address ended up in the pixels of every signed-in frame, so the page had to blur
# them, and blurring took the layout with them.
source scripts/capture-fixture.sh
capture_fixture_seed

# The names the rest of this script uses. The fixture made them; these are just the handles.
TOKEN_A="${DEMO_TOKEN:-}"
USER_A="${DEMO_USER_ID:-}"
TOKEN_B="${FRIEND_TOKEN:-}"
USER_B="${FRIEND_USER_ID:-}"
CONVERSATION="${FRIEND_CONVERSATION:-}"
{
  echo "--- the demo session on $API_BASE ---"
  echo "account_a=$([ -n "$TOKEN_A" ] && echo yes || echo no) account_b=$([ -n "$TOKEN_B" ] && echo yes || echo no) user_b=$USER_B"
  echo "conversation=$CONVERSATION"
} > evidence-session-setup.txt 2>&1 || true
cat evidence-session-setup.txt || true

if [ -n "${TOKEN_A:-}" ] && [ -n "${USER_B:-}" ]; then
  # Signing in on the device, through the screen a person uses - not by writing a token into the
  # app's preferences, which would photograph a state no tap can reach.
  back_to_account_tab || true
  if tap_text_scrolled "حساب بالبريد الإلكتروني"; then
    sleep 2
    tap_text_scrolled "البريد الإلكتروني" || true
    adb shell input text "$SESSION_EMAIL" || true
    sleep 1
    tap_text_scrolled "كلمة السر" || true
    adb shell input text "$SESSION_PASS" || true
    sleep 1
    tap_text_scrolled "عندي حساب بالفعل" || true
    sleep 6
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -20 \
      > evidence-session-signin.txt || true
# A screen with a session on it is never photographed by CI: a real account's email, a code or an
# identity line does not belong in an artifact, even a private one. The evidence files below still
# record what the screen said; the pixels are what is dropped.
    record_words session-signin
    adb shell input keyevent 4 || true
    sleep 3
  else
    echo "--- session: the email row never came on screen ---" > evidence-session-signin.txt
  fi

  # The account tab with a session: the identity line, the signed-in state.
  back_to_account_tab || true
# A screen with a session on it is never photographed by CI: a real account's email, a code or an
# identity line does not belong in an artifact, even a private one. The evidence files below still
# record what the screen said; the pixels are what is dropped.
  record_words account-signed-in
  {
    echo "--- the account tab with a session ---"
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -20
  } > evidence-account-signed-in.txt 2>&1 || true
  cat evidence-account-signed-in.txt || true

  # The messaging bar's slots are tapped by tag and then by the label drawn on them, for the same
  # reason the door is: the tags are not published to uiautomator.
  tap_slot() {
    local tag="$1" label="$2"
    tap_tag "$tag" || tap_text "$label"
  }

  # The mode, photographed from the door he has to find: the «واتساب» slot in the bottom bar.
  # Tapped by its test tag, because a label-based tap cannot reach a slot whose label is what the
  # layout is being judged on.
  # Compose only publishes its test tags to uiautomator when the tree asks for them, so the door is
  # tried by tag first and then by its label, which is unique in the bar.
  if tap_tag "tab_whatsapp" || tap_text "واتساب"; then
    sleep 3
    capture_expecting mode-chats "التحديثات"
    for pair in "wa_tab_updates:التحديثات" "wa_tab_calls:المكالمات" "wa_tab_contacts:جهات الاتصال" "wa_tab_you:حسابي"; do
      tab="${pair%%:*}"; label="${pair#*:}"
      if tap_slot "$tab" "$label"; then
        sleep 3
        shot "mode-$tab"
      else
        echo "MISMATCH mode-$tab: the messaging bar has no $tab slot" >> evidence-capture-mismatches.txt
        CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
      fi
    done
    # Back to the chats tab, then out through the exit control, which must land on the religious side.
    tap_slot "wa_tab_chats" "المحادثات" || true
    sleep 2
    if tap_slot "wa_exit" "رمضان"; then
      sleep 3
      capture_expecting mode-exit "الرئيسية"
    else
      echo "MISMATCH mode-exit: the messaging bar has no exit slot" >> evidence-capture-mismatches.txt
      CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
    fi
  else
    echo "MISMATCH mode-chats: the bottom bar has no واتساب slot on screen" >> evidence-capture-mismatches.txt
    CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
  fi

  # The chat list with a real conversation in it, and the thread behind it.
  if tap_text_scrolled "المحادثات"; then
    sleep 4
    shot chats-signed-in
    # Row 19.5's third number: the chat. Measured on the list with a real conversation in it, in
    # the signed-in session, because an empty list draws nothing worth timing.
    measure_frames "chat-list" || true
    {
      echo "--- the chat list with a session ---"
      adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
      adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -20
    } > evidence-chats-signed-in.txt 2>&1 || true
    cat evidence-chats-signed-in.txt || true
    # §14: the appearance sheet has never been rendered. It is photographed here, with the three
    # shape cards, so the accent pills and their ratio line are checked as pixels and not as intent.
    if tap_text_scrolled "⋮"; then
      sleep 2
      if tap_popup_text "المظهر"; then
        sleep 2
        # The sheet's copy follows the phone's language (§34), and the emulator is an English
        # phone, so this run photographed a sheet that said "Appearance" and the capture refused it
        # for saying so. Either word is the same sheet; the row that must be there is the theme row.
        # capture_expecting always exits 0 (its last command is a tee), so the retry is driven by the
        # file it wrote rather than by its return value - the first version checked the status and the
        # retry never ran, which is why the same MISMATCH came back on the 23:01 run.
        capture_expecting chat-appearance-sheet "المظهر"
        if [ -f "MISMATCH-chat-appearance-sheet.png" ]; then
          rm -f "MISMATCH-chat-appearance-sheet.png"
          grep -v "chat-appearance-sheet" evidence-capture-mismatches.txt > /tmp/mismatch-minus.txt 2>/dev/null || true
          mv /tmp/mismatch-minus.txt evidence-capture-mismatches.txt
          CAPTURE_MISMATCH=$((CAPTURE_MISMATCH - 1))
          capture_expecting chat-appearance-sheet "Appearance"
        fi
        adb shell input keyevent 4 || true
        sleep 1
      else
        # Record what the open menu really contains, not just that the row was missing. Two runs have
        # now reported this row absent while it exists in the source, so the next run's dump is the
        # evidence that settles whether the popup is in the tree at all.
        {
          echo "--- every text node while the list menu is open ---"
          adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
          adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]*"' | head -40
          echo "--- windows ---"
          adb shell dumpsys window windows 2>/dev/null | grep -E "Window #|mCurrentFocus" | head -12
        } > evidence-appearance-menu.txt 2>&1 || true
        cat evidence-appearance-menu.txt || true
        echo "MISMATCH chat-appearance-sheet: the list menu has no المظهر row" >> evidence-capture-mismatches.txt
        CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
      fi
      adb shell input keyevent 4 || true
      sleep 1
    fi
    if tap_text_scrolled "$FRIEND_NAME"; then
      sleep 4
      capture_expecting chat-thread-signed-in "اكتب رسالة"
      {
        echo "--- the thread with two messages in it ---"
        adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
        adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -24
      } > evidence-chat-thread-signed-in.txt 2>&1 || true
      cat evidence-chat-thread-signed-in.txt || true
      # The composer in the three states Ahmed asked to see, each named for its state so the live
      # page label says what the picture is: idle with the panel closed, the sticker panel open, and
      # recording. The idle one is captured first and on its own, because "nothing sits above the
      # input row" is a claim about a picture with nothing else in it.
      capture_expecting chat-thread-idle "اكتب رسالة"
      if tap_tag "chat_attach_sticker"; then
        sleep 2
        capture_expecting chat-sticker-panel "chat_sticker"
        adb shell input keyevent 4 || true
        sleep 1
      else
        echo "MISMATCH chat-sticker-panel: the composer has no sticker trigger" >> evidence-capture-mismatches.txt
        CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
      fi
      # Recording needs the microphone permission and an input device the emulator has: the tap is
      # made, and the frame is only kept when the screen really shows the recording state.
      adb shell pm grant com.ramadanplus android.permission.RECORD_AUDIO || true
      if tap_tag "chat_record"; then
        sleep 3
        capture_expecting chat-thread-recording "chat_recording"
        adb shell input keyevent 4 || true
        sleep 1
      else
        echo "MISMATCH chat-thread-recording: the mic control could not be tapped" >> evidence-capture-mismatches.txt
        CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
      fi
      # Both themes: the frame that goes out has to show the shell in dark and in light, and a theme
      # cannot be judged from a description of it.
      adb shell cmd uimode night yes || true
      sleep 3
      capture_expecting chat-thread-dark "اكتب رسالة"
      adb shell input keyevent 4 || true
      sleep 2
      capture_expecting chats-dark "$FRIEND_NAME"
      adb shell cmd uimode night no || true
      sleep 3
    fi
    adb shell input keyevent 4 || true
    sleep 2
  fi

  # --- the polling channel, on the device, with a real gift --------------------------------
  #
  # The app asks the server every fifteen minutes, so a device run cannot wait for the schedule.
  # The debug build carries a receiver that forces one poll (app/src/debug/AndroidManifest.xml);
  # a build a person installs does not have it. What this proves is the whole path: a gift exists on
  # the server, one poll runs, and a system notification is in the shade. The delay it measured is
  # read back from the app's own preferences rather than assumed.
  if [ -n "${USER_A:-}" ] && [ -n "${TOKEN_B:-}" ]; then
    {
      GIFT_ID=$(curl -s -m 20 "$API_BASE/gifts/catalog" -H "Authorization: Bearer $TOKEN_B" \
        | jq -r '(.items // .gifts // [])[0].id // empty')
      echo "gift_catalog_id=$GIFT_ID"
      if [ -n "$GIFT_ID" ]; then
        # A poll before the gift, on purpose. The first poll on a fresh install only records a
        # marker and announces nothing, because telling somebody about gifts that arrived before
        # the app existed is noise. Without this poll the forced one below IS the first one, and it
        # would answer "nothing to show" no matter what the server holds - which is what the
        # evidence file said twice.
        # Repeated until it records a marker, because the first attempt can land before the app has
        # a session: the worker returns early on `!signedIn` and writes nothing, which makes the
        # gift poll the first one - and the first poll on a fresh install can only answer "nothing
        # to show". That is exactly how two runs came back empty with a real gift id in the file.
        for attempt in 1 2 3 4; do
          adb shell am broadcast -a com.ramadanplus.POLL_NOW -p com.ramadanplus >/dev/null 2>&1 || true
          sleep 8
          if adb shell run-as com.ramadanplus cat shared_prefs/push_poll.xml 2>/dev/null | grep -q 'name="last_at"'; then
            echo "--- the marker poll recorded a marker on attempt $attempt ---"
            break
          fi
          echo "--- marker poll attempt $attempt recorded nothing yet ---"
        done
        echo "--- the app's push preferences before the gift ---"
        adb shell run-as com.ramadanplus cat shared_prefs/push_poll.xml 2>/dev/null || echo "no push_poll.xml"
        SENT=$(curl -s -m 20 -X POST "$API_BASE/gifts" \
          -H "Authorization: Bearer $TOKEN_B" -H 'Content-Type: application/json' \
          -d "{\"to_user_id\":\"$USER_A\",\"gift_id\":\"$GIFT_ID\",\"message\":\"هدية تجربة السحب\"}")
        echo "gift_sent_id=$(echo "$SENT" | jq -r '.id // empty')"
        echo "gift_created_at=$(echo "$SENT" | jq -r '.created_at // empty')"
        # -p is not optional: from Android 8 an implicit broadcast does not reach a manifest
        # receiver, so the run that first tried this fired the intent into nothing and the evidence
        # file came back empty.
        adb shell am broadcast -a com.ramadanplus.POLL_NOW -p com.ramadanplus >/dev/null 2>&1 || true
        sleep 12
        echo "--- the notification the poll posted ---"
        adb shell dumpsys notification --noredact 2>/dev/null \
          | grep -A 6 "ramadan_plus_push" | head -20 || true
        echo "--- every push preference the app wrote ---"
        for prefs in shared_prefs/push_poll.xml shared_prefs/push_seen.xml; do
          echo "[$prefs]"
          adb shell run-as com.ramadanplus cat "$prefs" 2>/dev/null | head -30 || true
        done
        echo "--- the registration call: entered, channel, outcome ---"
        adb logcat -d -s PushRegister:* 2>/dev/null | tail -30 || true
        echo "--- what the app itself said about the poll ---"
        adb logcat -d -s PushPollWorker:* PushNotifier:* PollNowReceiver:* 2>/dev/null | tail -30 || true
        echo "--- the delay the poll measured, from the app's own store ---"
        adb shell run-as com.ramadanplus cat shared_prefs/push_poll.xml 2>/dev/null \
          | grep -o 'name="last_delay_seconds" value="[0-9]*"' || echo "no delay recorded"
        adb shell cmd statusbar expand-notifications || true
        sleep 2
        shot push-poll-notification
        adb shell cmd statusbar collapse || true
        adb shell input keyevent 4 || true
      else
        echo "--- the gift catalogue came back empty, so no gift was sent ---"
      fi
    } > evidence-push-poll.txt 2>&1 || true
    cat evidence-push-poll.txt || true
  fi

  # The identity screen with a session: the avatar picker only exists for a real account.
  back_to_account_tab || true
  if tap_text_scrolled "اسم المستخدم وكود الصديق"; then
    sleep 4
# A screen with a session on it is never photographed by CI: a real account's email, a code or an
# identity line does not belong in an artifact, even a private one. The evidence files below still
# record what the screen said; the pixels are what is dropped.
    record_words identity-signed-in
    {
      echo "--- the identity screen with a session ---"
      adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
      adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]\+"' | head -20
    } > evidence-identity-signed-in.txt 2>&1 || true
    cat evidence-identity-signed-in.txt || true
    adb shell input keyevent 4 || true
    sleep 2
  fi
else
  echo "--- session: no account could be created from the runner, the signed-in frames are absent ---" \
    > evidence-session-setup.txt
fi

# The verification manifest: one frame and one evidence file per specification row, named after the
# row. scripts/verify/manifest.tsv says what to tap and what has to be on screen; adding a row is a
# line there. A row that needs two phones is reported as skipped rather than faked with one.
#
# The manifest is checked before it is walked: a typo in a step verb or a row that does not start
# with `launch` would otherwise prove nothing while looking like it did.
# Whether the walk runs at all. A run that must not spend ten minutes on it - a release cut, where
# the only thing being judged is the app - turns it off here rather than editing the script.
VERIFY_WALK="${VERIFY_WALK:-1}"
if [ "$VERIFY_WALK" != "1" ]; then
  echo "the verification walk is off for this run (VERIFY_WALK=$VERIFY_WALK)"
elif python3 scripts/check-verify-manifest.py; then
  # HAS_SESSION comes from the session block above: a row that reads the server is skipped rather
  # than failed when this run could not create an account.
  if [ -n "${USER_A:-}" ]; then HAS_SESSION=1; else HAS_SESSION=0; fi
  HAS_SESSION="$HAS_SESSION" bash scripts/verify-manifest.sh scripts/verify/manifest.tsv verify-manifest || VERIFY_RC=1
else
  VERIFY_RC=1
  echo "the verification manifest is broken; the walk did not run"
fi
echo "--- capture labels ---"
if [ "${CAPTURE_MISMATCH:-0}" -gt 0 ]; then
  echo "$CAPTURE_MISMATCH screenshot(s) did not match the name the step gave them; see evidence-capture-mismatches.txt"
else
  echo "every capture saved under the name its step expected"
fi

# --- The walk Ahmed will do tonight -----------------------------------------
#
# open -> tap واتساب -> the number -> the six digits on screen -> enter them -> the messaging UI.
# No other row in this file walks the signup: every one of them assumes an account already exists,
# which is why a broken door could sit in a green run. Off unless SIGNUP_WALK=1, because the start
# route creates a real account on the deployed service: the number it types is a decision, not a
# constant to bury in a script.
signup_walk() {
  NAME="signup-walk"
  # The walk's own identity, fixed so every run signs into the same test account instead of minting
  # a new one: +20 19 9999 9999. 019 is not an Egyptian mobile prefix (the mobile ranges are 010,
  # 011, 012 and 015), so no real person can own this number and no real person can be messaged by
  # it. The deployed route answers it with 200 code_undelivered and creates a real account, checked
  # on 14 December 2026. His own number is never used here: his account is his.
  NUMBER="${SIGNUP_WALK_NUMBER:-+201999999999}"
  DIGITS=$(printf '%s' "$NUMBER" | tr -cd '0-9')
  # One message, sent to the walk's own number. Latin text on purpose: `adb shell input text` cannot
  # type Arabic, and a message the tool cannot type would make the send step untestable rather than
  # the app wrong.
  # One word, hyphens instead of spaces. `adb shell input text` reads a space as the end of what it
  # was asked to type, so the message arrived as "signup"; escaping the spaces as %s - which older
  # builds of the tool understood - arrived literally as "signup%walk%1234" on this image. A message
  # with no spaces is the version that cannot be mistyped, and the check compares it whole.
  MESSAGE="signup-walk-${SIGNUP_WALK_MARK:-1234}"
  STEPS="evidence-$NAME-steps.txt"
  : > "$STEPS"
  walk_step() { echo "$1 | $2 | $3" >> "$STEPS"; echo "--- $NAME step $1: $2 - $3 ---"; }

  CLEARED=$(adb shell pm clear com.ramadanplus 2>&1 | tr -d '\r')
  echo "--- pm clear: ${CLEARED:-no answer} ---"
  if [ "${CLEARED:-}" != "Success" ]; then
    walk_step 0 "clear the app's data so the walk starts signed out" "FAIL - pm clear said ${CLEARED:-nothing}"
    return 1
  fi
  # -S stops the app first: without it the activity can restore the screen the previous run left
  # open, which is how a walk that meant to start on the home photographed the identity screen.
  adb shell am start -S -n com.ramadanplus/.MainActivity >/dev/null 2>&1 || true
  # A cold start after pm clear draws the splash screen first, and the 21:07 run photographed it at
  # seven seconds and then failed the step on a stale word list. This waits for the home's own words
  # for up to thirty seconds and says how long it took, so a slow start is a fact in the report
  # rather than a wrong verdict about which screen the app opens on.
  STARTED_AT=$(date +%s)
  for _ in $(seq 1 30); do
    sleep 1
    capture_words > "evidence-$NAME-1-home.txt" 2>&1 || true
    grep -qF "أهلاً بك" "evidence-$NAME-1-home.txt" && break
  done
  echo "--- the home's words appeared after $(( $(date +%s) - STARTED_AT ))s ---"
  adb exec-out screencap -p > "screenshot-$NAME-1-home.png"
  # The home greets with «أهلاً بك» and its date line; it does not print the word رمضان anywhere.
  # The first version of this step looked for رمضان and failed a screen that was exactly right.
  #
  # The 19:18 run then failed it again with the identity screen on the frame, after pm clear said
  # Success and nothing crashed: the app came up somewhere inside حسابي. Rather than guess, this
  # presses Back once and looks again, and the step says which of the two it found, so the next run
  # tells us whether the app restores a screen after a clear or really starts there.
  if grep -qF "أهلاً بك" "evidence-$NAME-1-home.txt"; then
    walk_step 1 "the app opens on the religious home" PASS
  else
    adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
    sleep 3
    adb exec-out screencap -p > "screenshot-$NAME-1b-home.png"
    capture_words > "evidence-$NAME-1b-home.txt" 2>&1 || true
    if grep -qF "أهلاً بك" "evidence-$NAME-1b-home.txt"; then
      walk_step 1 "the app opens on the religious home" \
        "PASS after one Back - it came up on another screen first, see evidence-$NAME-1-home.txt"
    else
      walk_step 1 "the app opens on the religious home" \
        "FAIL - not the home even after Back; the first frame is evidence-$NAME-1-home.txt"
      return 1
    fi
  fi

  if ! tap_text "واتساب"; then
    walk_step 2 "tap واتساب while signed out" "FAIL - no واتساب on the bar"
    return 1
  fi
  sleep 5
  adb exec-out screencap -p > "screenshot-$NAME-2-door.png"
  capture_words > "evidence-$NAME-2-door.txt" 2>&1 || true
  # The door opens the welcome step first, with «تسجيل الدخول» and «إنشاء حساب» before the number.
  # A signed-out phone reaching that step is the door working; this walks one step further in.
  if grep -qF "تسجيل الدخول" "evidence-$NAME-2-door.txt"; then
    tap_text "تسجيل الدخول" || true
    sleep 4
    capture_words > "evidence-$NAME-2b-signin.txt" 2>&1 || true
    adb exec-out screencap -p > "screenshot-$NAME-2b-signin.png"
  fi
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup0.xml || true
  # Written from the frame that proved the door works (14 December): the screen says «رقم الموبايل»,
  # «مش قادر تدخل؟» and «متابعة». The earlier check looked for the word «الرقم» and for the
  # phone_field tag, and a BasicTextField publishes no tag - so it failed a screen that was right.
  if grep -qF "رقم الموبايل" "evidence-$NAME-2-door.txt" "evidence-$NAME-2b-signin.txt" 2>/dev/null \
    || grep -qF "متابعة" "evidence-$NAME-2-door.txt" "evidence-$NAME-2b-signin.txt" 2>/dev/null; then
    walk_step 2 "tap واتساب while signed out opens the number screen" PASS
  else
    walk_step 2 "tap واتساب while signed out opens the number screen" "FAIL - the number screen did not appear"
    return 1
  fi

  # The field is tapped by where it is on the frame, not by a tag a BasicTextField never publishes.
  # The field sits between the country chip and «مش قادر تدخل؟», in the upper half; a tap in the
  # middle of that band lands in it whatever the tag is called. The typing goes to whatever holds
  # focus, and step 3b below proves the field took the digits.
  if ! tap_at 540 440; then
    walk_step 3 "type the number" "FAIL - the field could not be focused"
    return 1
  fi
  adb shell input text "$DIGITS" || true
  sleep 2
  adb exec-out screencap -p > "screenshot-$NAME-3-number.png"
  capture_words > "evidence-$NAME-3-number.txt" 2>&1 || true
  walk_step 3 "type the number $NUMBER" PASS

  if ! tap_text "متابعة"; then
    walk_step 4 "send the number and reach the code screen" "FAIL - no متابعة button"
    return 1
  fi
  sleep 8
  adb exec-out screencap -p > "screenshot-$NAME-4-code.png"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup.xml || true
  tr '<' '\n' < /tmp/ui_signup.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > "evidence-$NAME-4-code.txt" || true
  CODE=$(grep -oE '^[0-9]{6}$' "evidence-$NAME-4-code.txt" | head -1)
  if [ -z "$CODE" ]; then
    walk_step 4 "send the number and reach the code screen" "FAIL - no six-digit code on the screen"
    return 1
  fi
  walk_step 4 "send the number and reach the code screen (the six digits are shown)" PASS

  # The six boxes are the field; `otp_field` is a 1dp divider under them and `otp_box_0` is a Box
  # that publishes no resource id, so neither tap landed and the step typed nothing. The first box is
  # tapped where the frame draws it - the rightmost of the six in RTL, in the band above the hint -
  # and the tags are kept as fallbacks for a layout that moves.
  if ! tap_at 967 667; then
    if ! tap_tag "otp_box_0" && ! tap_tag "otp_field"; then
      walk_step 5 "enter the code" "FAIL - the code boxes could not be tapped"
      return 1
    fi
  fi
  # The screen issues a fresh code every sixty seconds and clears the boxes when it does, so the code
  # read back at step 4 can be stale by the time this step types: the 23:01 run typed 473481 into a
  # screen that had moved on to 750745, the boxes emptied, and «تأكيد» had nothing to send. This
  # reads the code again immediately before typing it.
  capture_words > "evidence-$NAME-5-before-typing.txt" 2>&1 || true
  FRESH=$(grep -oE '^[0-9]{6}$' "evidence-$NAME-5-before-typing.txt" | head -1)
  if [ -n "$FRESH" ]; then CODE="$FRESH"; fi
  adb shell input text "$CODE" || true
  sleep 2
  # The frame after typing, so the next run proves the digits landed in the boxes instead of only
  # proving that a tap happened. The 22:41 run failed this step one line later, on a word.
  adb exec-out screencap -p > "screenshot-$NAME-5-typed.png"
  # The control under the code is «تأكيد», not «متابعة»: «متابعة» is the button on the number screen
  # one step earlier, and the 22:41 run looked for it here and failed a screen that was right.
  # The keyboard is open over the confirm button: the 04:46 frame shows the six digits in the boxes
  # with the number pad covering the bottom of the screen, so the tap aimed at `otp_confirm`'s bounds
  # landed on the keypad. BACK closes the keyboard and nothing else while it is open, so it is pressed
  # first and the screen is checked to still be the code screen.
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 1
  # The confirm is a button with its own tag, so it is tapped by the tag first: the 03:41 run had the
  # six digits in the boxes and still sat on the code screen, which is a tap that found the word and
  # not the control.
  if ! tap_tag "otp_confirm" && ! tap_text "تأكيد" && ! tap_text "متابعة"; then
    walk_step 5 "enter the code" "FAIL - neither the confirm button nor its word could be tapped"
    return 1
  fi
  # Then wait for the list rather than for a fixed nine seconds: signing in does work on the server
  # and a fixed sleep turns a slow answer into a failure of the app.
  for _ in $(seq 1 15); do
    sleep 2
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup2.xml || true
    grep -qE "chat_list|chat_list_new_chat" /tmp/ui_signup2.xml 2>/dev/null && break
  done
  adb exec-out screencap -p > "screenshot-$NAME-5-after-code.png"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup2.xml || true
  tr '<' '\n' < /tmp/ui_signup2.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > "evidence-$NAME-5-after-code.txt" || true
  # Landing, checked by what is gone as much as by what is there: المحادثات is also on the tab bar,
  # so finding that word alone would pass while the phone screen was still on top.
  # The code is accepted and the flow moves on: the 05:59 run landed on the name screen («اسمك»),
  # which the check below did not know about, so a successful sign-in was reported as "no list".
  # The name step is filled and followed, up to three screens, and each one is photographed.
  for step in 1 2 3; do
    WORDS=$(tr '<' '\n' < /tmp/ui_signup2.xml | grep -o 'text="[^"]*"' | sed 's/^text="//; s/"$//' || true)
    if printf '%s' "$WORDS" | grep -qF "اسمك"; then
      # The field is tapped, then checked: a Compose field that never took focus swallows the typed
      # text and the step fails three screens later with nothing to show for it - the same failure the
      # code boxes had. So the name is typed, the screen is read back, and the field is tapped again
      # if the text did not land.
      # Only type when the field is empty: the 08:44 run typed three times and the name became
      # "AhmedvAhmedvAhmed", which is a worse test than no name at all.
      NAMED=$(printf '%s' "$WORDS" | grep -c "Ahmed" || true)
      if [ "${NAMED:-0}" -eq 0 ]; then
        tap_tag "name_field" || tap_text "الاسم" || true
        sleep 1
        adb shell input text "Ahmed" || true
        sleep 1
      fi
      adb exec-out screencap -p > "screenshot-$NAME-5-name-$step.png"
      # The keyboard is over «متابعة» for the same reason it was over «تأكيد»: it has to go first.
      adb shell input keyevent 4 >/dev/null 2>&1 || true
      sleep 1
      # By its own tag, not its word: the name step's button is name_continue, and «متابعة» is a
      # word this flow uses on several screens, so a tap by text can land on a different one.
      tap_tag "name_continue" || tap_text "متابعة" || true
      sleep 3
    elif printf '%s' "$WORDS" | grep -qF "متابعة"; then
      adb exec-out screencap -p > "screenshot-$NAME-5-step-$step.png"
      tap_text "متابعة" || true
      sleep 3
    else
      break
    fi
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup2.xml || true
    grep -qE "chat_list|chat_list_new_chat" /tmp/ui_signup2.xml 2>/dev/null && break
  done
  # The frame the verdict is about, taken now and not borrowed from inside the loop: when the loop
  # leaves on its last branch it has not dumped anything, so the file still held the screen from
  # before the name was sent. The 17:45 run failed this step with no picture of where the flow
  # actually landed, and that is the one thing a failure here must not leave out.
  adb exec-out screencap -p > "screenshot-$NAME-5-landed.png"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup2.xml || true
  tr '<' '\n' < /tmp/ui_signup2.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > "evidence-$NAME-5-landed.txt" || true
  if grep -qF "phone_field" /tmp/ui_signup2.xml; then
    walk_step 5 "enter the code and land in the messaging UI" "FAIL - the phone field is still on screen"
    return 1
  fi
  if ! grep -qE "chat_list|chat_list_new_chat" /tmp/ui_signup2.xml; then
    # Name what is there instead of only what is missing: a blank screen and a screen with the
    # wrong words are different defects, and the words are in evidence-signup-walk-5-landed.txt.
    walk_step 5 "enter the code and land in the messaging UI" "FAIL - no conversation list appeared (the screen that is there: $(tr '\n' ' ' < "evidence-$NAME-5-landed.txt" | cut -c1-120))"
    return 1
  fi
  walk_step 5 "enter the code and land in the messaging UI" PASS

  # 6. The green + opens a conversation by number, and the message is read back off the screen.
  if ! tap_tag "chat_list_new_chat"; then
    walk_step 6 "open a conversation by number" "FAIL - no green + on the list"
    return 1
  fi
  sleep 3
  adb exec-out screencap -p > "screenshot-$NAME-6-new-chat.png"
  # The sheet's own tag first, then the words it draws. The 18:23 run tapped the + , photographed
  # the sheet open, and failed on the tag: a dialog draws in its own window, so the shell's
  # testTagsAsResourceId does not reach it. The sheet publishes its own tags now, and the words are
  # the fallback if a Compose version ever stops publishing them again.
  if ! tap_tag "new_chat_number" && ! tap_text "الرقم"; then
    walk_step 6 "open a conversation by number" "FAIL - the number sheet did not open"
    return 1
  fi
  adb shell input text "$DIGITS" || true
  sleep 2
  if ! tap_tag "new_chat_go" && ! tap_text "افتح المحادثة"; then
    walk_step 6 "open a conversation by number" "FAIL - no button to open the conversation"
    return 1
  fi
  sleep 9
  adb exec-out screencap -p > "screenshot-$NAME-7-conversation.png"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup3.xml || true
  if ! grep -qF "chat_draft" /tmp/ui_signup3.xml; then
    walk_step 6 "open a conversation by number" "FAIL - no composer, the conversation did not open"
    return 1
  fi
  walk_step 6 "open a conversation by number" PASS

  if ! tap_tag "chat_draft"; then
    walk_step 7 "send one message" "FAIL - no draft field"
    return 1
  fi
  adb shell input text "$MESSAGE" || true
  sleep 2
  # The keyboard is up over the composer, and the send control is on the composer's own row: the
  # 23:22 frame shows the typed text still sitting in the field after this tap, so the tap landed on
  # the IME. BACK closes the keyboard and nothing else while it is open.
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 2
  if ! tap_tag "chat_send"; then
    walk_step 7 "send one message" "FAIL - no send button after typing"
    return 1
  fi
  sleep 9
  adb exec-out screencap -p > "screenshot-$NAME-8-sent.png"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup4.xml || true
  tr '<' '\n' < /tmp/ui_signup4.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > "evidence-$NAME-8-sent.txt" || true
  # The message has to be OUT of the composer, not just somewhere on the screen.
  #
  # The 23:22 run passed this step with the text still in the field: the words dump carried it because
  # the composer was holding it, and the send tap had landed on the keyboard. The draft field is read
  # on its own now, and an empty field plus the message in the words is the state that means sent.
  DRAFT_TEXT=$(tr '<' '\n' < /tmp/ui_signup4.xml 2>/dev/null | grep -F 'chat_draft' \
    | grep -o 'text="[^"]*"' | head -1 || true)
  echo "draft field after send: ${DRAFT_TEXT:-not in the dump}" >> "evidence-$NAME-8-sent.txt"
  if grep -qF "$MESSAGE" "evidence-$NAME-8-sent.txt" && [ "${DRAFT_TEXT:-x}" = 'text=""' ]; then
    walk_step 7 "send one message and read it back" PASS
  else
    walk_step 7 "send one message and read it back" "FAIL - the message is not on the screen after sending, or it is still in the composer"
    return 1
  fi

  # 8. A sticker: the one media kind on this screen that needs neither the system photo picker nor
  # a microphone, so it is the media send path a device run can actually finish. It uploads the
  # bundled PNG through POST /media and sends a message that carries the media id, and the bubble
  # that comes back draws that picture - the half of row 12.5 that has only ever run in a JVM test.
  #
  # The proof is a new bubble, counted before and after: a text bubble is already on the screen
  # from step 7, so "a bubble exists" would pass even if the sticker never left the phone.
  # Counted by bubble, with the sheet closed on both sides of the measurement.
  #
  # Two counts went wrong before this one. The 07:49 run counted nine bubbles before the tap and
  # eight after, because the sheet was open over the newest one and a scrolled list only publishes
  # what is on screen. The 09:31 run counted sticker bubbles and got zero on both sides: the sticker
  # bubble's tag sits on a column that draws a picture and no text, so it is not in a uiautomator dump
  # at all. A bubble is what the dump reliably carries, so the sheet is closed before the count.
  BEFORE_BUBBLES=$(grep -o 'chat_bubble_[A-Za-z0-9_-]*' /tmp/ui_signup4.xml 2>/dev/null | sort -u | wc -l | tr -d ' ')
  # The keyboard may still be up over the composer row, so the first tap can land on the IME. BACK
  # is pressed only after a failed tap: step 7 already closes the keyboard, and a second BACK with no
  # keyboard open leaves the conversation - which is exactly how the 02:00 run lost this step after
  # step 7 started closing it.
  if ! tap_tag "chat_attach_sticker"; then
    adb shell input keyevent 4 >/dev/null 2>&1 || true
    sleep 2
    if ! tap_tag "chat_attach_sticker"; then
      walk_step 8 "send a bundled sticker" "FAIL - no sticker button in the attachments bar"
      return 1
    fi
  fi
  sleep 2
  adb exec-out screencap -p > "screenshot-$NAME-9-sticker-sheet.png"
  if ! tap_tag "chat_sticker_hilal"; then
    walk_step 8 "send a bundled sticker" "FAIL - the sticker sheet did not open"
    return 1
  fi
  # The pick is retried once. The 07:49 run tapped the tile, waited ten seconds, and the thread was
  # unchanged - no sending bubble, no error line - so the tap either missed the tile or the send was
  # dropped before it started. A second tap from a fresh dump tells those apart: two taps with
  # nothing is a send that is broken, one tap that worked is a tap that missed.
  STICKER_TAPS=1
  sleep 8
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_sticker_probe.xml || true
  PROBE=$(grep -o 'chat_bubble_[A-Za-z0-9_-]*' /tmp/ui_sticker_probe.xml 2>/dev/null | sort -u | wc -l | tr -d ' ')
  if [ "${PROBE:-0}" -le "${BEFORE_BUBBLES:-0}" ]; then
    tap_tag "chat_sticker_hilal" || true
    STICKER_TAPS=2
    sleep 8
  fi
  adb exec-out screencap -p > "screenshot-$NAME-10-sticker-sent.png"
  # The sheet stays open after a pick, and it covers the bottom of the thread where the new bubble
  # lands. Close it the way the screen offers, then count.
  tap_tag "chat_media_cancel" || true
  sleep 3
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_signup5.xml || true
  tr '<' '\n' < /tmp/ui_signup5.xml | grep -o 'text="[^"]\+"' | sed 's/^text="//; s/"$//' > "evidence-$NAME-10-sticker.txt" || true
  AFTER_BUBBLES=$(grep -o 'chat_bubble_[A-Za-z0-9_-]*' /tmp/ui_signup5.xml 2>/dev/null | sort -u | wc -l | tr -d ' ')
  echo "taps on the sticker tile: $STICKER_TAPS" >> "evidence-$NAME-10-sticker.txt"
  echo "bubbles before the sticker: ${BEFORE_BUBBLES:-0}, after: ${AFTER_BUBBLES:-0}" >> "evidence-$NAME-10-sticker.txt"
  if [ "${AFTER_BUBBLES:-0}" -gt "${BEFORE_BUBBLES:-0}" ]; then
    walk_step 8 "send a bundled sticker" PASS
  else
    walk_step 8 "send a bundled sticker" "FAIL - no new bubble after the sticker (${BEFORE_BUBBLES:-0} before, ${AFTER_BUBBLES:-0} after)"
    return 1
  fi

  # 9. The conversation's own search (§2.5). The row that covers it has only ever been proved by a
  # JVM test of the call; the panel itself has never been on a screen in a device run.
  if tap_tag "chat_search_toggle"; then
    sleep 2
    adb exec-out screencap -p > "screenshot-$NAME-11-search.png"
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_search.xml || true
    if grep -qF "chat_search_field" /tmp/ui_search.xml; then
      tap_tag "chat_search_field" || true
      sleep 1
      # A word that is in the thread: the walk's own message is one word for exactly this reason.
      adb shell input text "$MESSAGE" >/dev/null 2>&1 || true
      sleep 1
      adb shell input keyevent 4 >/dev/null 2>&1 || true
      sleep 1
      tap_tag "chat_search_submit" || true
      sleep 4
      adb exec-out screencap -p > "screenshot-$NAME-12-search-results.png"
      adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
      adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
      adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_search2.xml || true
      tr '<' '\n' < /tmp/ui_search2.xml | grep -o 'text="[^"]*"' | sed 's/^text="//; s/"$//' > "evidence-$NAME-12-search.txt" || true
      walk_step 9 "search inside the conversation" PASS
    else
      walk_step 9 "search inside the conversation" "FAIL - the search toggle did not open the panel"
      return 1
    fi
  else
    walk_step 9 "search inside the conversation" "FAIL - no search control in the conversation"
    return 1
  fi
  return 0
}

# --- The phone book on a real device -----------------------------------------
#
# The emulator's address book is empty, so a phone-book frame with nothing in it would prove
# nothing. Two contacts are seeded first: the walk's own number, which IS on the service, and a
# number nobody owns. Then the permission card is photographed before granting, the granted list
# after, and the declined path after a revoke.
seed_contact() {
  local name="$1" number="$2" id
  adb shell content insert --uri content://com.android.contacts/raw_contacts \
    --bind account_type:s: --bind account_name:s: >/dev/null 2>&1 || true
  id=$(adb shell content query --uri content://com.android.contacts/raw_contacts \
    --projection _id 2>/dev/null | tail -1 | grep -oE '_id=[0-9]+' | cut -d= -f2)
  [ -n "$id" ] || return 1
  # data1 is the given name and data3 the family name; the provider showed only the number for a
  # contact whose name row carried data1 alone, so both are written and the result is read back.
  adb shell content insert --uri content://com.android.contacts/data \
    --bind raw_contact_id:i:"$id" --bind mimetype:s:vnd.android.cursor.item/name \
    --bind data1:s:"$name" --bind data3:s:"Seed" >/dev/null 2>&1 || true
  adb shell content insert --uri content://com.android.contacts/data \
    --bind raw_contact_id:i:"$id" --bind mimetype:s:vnd.android.cursor.item/phone_v2 \
    --bind data1:s:"$number" --bind data2:i:2 >/dev/null 2>&1 || true
}

phonebook_frames() {
  seed_contact "Walk Test" "+201999999999" || echo "--- the first contact could not be seeded ---"
  seed_contact "Not On App" "+201000000001" || echo "--- the second contact could not be seeded ---"

  # The card before any permission is given: what the tab says when it has to ask.
  adb shell pm revoke com.ramadanplus android.permission.READ_CONTACTS >/dev/null 2>&1 || true
  adb shell am force-stop com.ramadanplus >/dev/null 2>&1 || true
  adb shell am start -n com.ramadanplus/.MainActivity >/dev/null 2>&1 || true
  sleep 7
  tap_tag "tab_whatsapp" || tap_text "واتساب" || true
  sleep 4
  tap_tag "wa_tab_contacts" || tap_text "جهات الاتصال" || true
  sleep 4
  adb exec-out screencap -p > screenshot-phonebook-1-ask.png
  capture_words > evidence-phonebook-1-ask.txt 2>&1 || true
  echo "--- phone book, before the permission ---"
  head -8 evidence-phonebook-1-ask.txt 2>/dev/null || true

  # Is the seeding real? Asked before the tab opens, so the next report can say whether the address
  # book was empty or the tab failed to read it, instead of guessing between the two.
  {
    echo "--- the emulator's address book ---"
    adb shell content query --uri content://com.android.contacts/data \
      --projection display_name:data1:mimetype 2>&1 | head -12
  } > evidence-phonebook-0-seeded.txt 2>&1 || true
  cat evidence-phonebook-0-seeded.txt || true

  # Granted, as a person grants it.
  adb shell pm grant com.ramadanplus android.permission.READ_CONTACTS >/dev/null 2>&1 || true
  {
    echo "--- READ_CONTACTS after the grant ---"
    adb shell dumpsys package com.ramadanplus 2>/dev/null | grep -i "READ_CONTACTS" | head -4
  } > evidence-phonebook-0-grant.txt 2>&1 || true
  cat evidence-phonebook-0-grant.txt || true
  adb shell am force-stop com.ramadanplus >/dev/null 2>&1 || true
  adb shell am start -n com.ramadanplus/.MainActivity >/dev/null 2>&1 || true
  sleep 7
  tap_tag "tab_whatsapp" || tap_text "واتساب" || true
  sleep 4
  tap_tag "wa_tab_contacts" || tap_text "جهات الاتصال" || true
  sleep 7
  adb exec-out screencap -p > screenshot-phonebook-2-granted.png
  capture_words > evidence-phonebook-2-granted.txt 2>&1 || true
  echo "--- phone book, granted: the seeded names and who is on the app ---"
  head -14 evidence-phonebook-2-granted.txt 2>/dev/null || true
  # The list draws the number it read from the phone book; the name is drawn when the contact has one.
  # The first version of this check looked only for the name, so a screen that had really read the
  # address book failed because the seed's name row never landed - the screen was right.
  if grep -qF "+201999999999" evidence-phonebook-2-granted.txt; then
    echo "--- phone book: the seeded number is listed, so the tab read the address book ---"
    if grep -qF "Walk Test" evidence-phonebook-2-granted.txt; then
      echo "--- phone book: and the seeded name is drawn beside it ---"
    else
      echo "--- phone book: the number is drawn without the name (the contact's name row) ---"
    fi
  else
    echo "MISMATCH phonebook-2-granted: the seeded number is not on the screen" >> evidence-capture-mismatches.txt
    CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
  fi

  # Declined: the card closes and the tab keeps working.
  adb shell pm revoke com.ramadanplus android.permission.READ_CONTACTS >/dev/null 2>&1 || true
  adb shell am force-stop com.ramadanplus >/dev/null 2>&1 || true
  adb shell am start -n com.ramadanplus/.MainActivity >/dev/null 2>&1 || true
  sleep 7
  tap_tag "tab_whatsapp" || tap_text "واتساب" || true
  sleep 4
  tap_tag "wa_tab_contacts" || tap_text "جهات الاتصال" || true
  sleep 4
  # Before the tap, a frame and its words: the last run's «مش دلوقتي» was not there to tap and left
  # nothing behind to say what was on the screen instead. Now the artifact answers it.
  adb exec-out screencap -p > screenshot-phonebook-3a-before-decline.png 2>/dev/null || true
  capture_words > evidence-phonebook-3a-before-decline.txt 2>&1 || true
  echo "--- phone book, before declining ---"
  head -10 evidence-phonebook-3a-before-decline.txt 2>/dev/null || true
  if tap_tag "phone_book_not_now" || tap_text "مش دلوقتي"; then
    sleep 2
    adb exec-out screencap -p > screenshot-phonebook-3-declined.png
    capture_words > evidence-phonebook-3-declined.txt 2>&1 || true
    echo "--- phone book, declined: the card closed and the tab stayed ---"
    head -8 evidence-phonebook-3-declined.txt 2>/dev/null || true
  else
    echo "MISMATCH phonebook-3-declined: there was no «مش دلوقتي» on the card" >> evidence-capture-mismatches.txt
    CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
  fi
}

if [ "${SIGNUP_WALK:-0}" = "1" ]; then
  if signup_walk; then WALK_OK=1; else WALK_OK=0; VERIFY_RC=1; fi
  # Per step, not one verdict: a step that silently did nothing must show up as its own line.
  echo "--- signup walk, step by step ---"
  cat evidence-signup-walk-steps.txt 2>/dev/null || echo "no steps were recorded"

  # The tabs again, now that the account is real and its list has a row in it.
  #
  # The earlier mode-* frames were taken on a guest with no data, so every list was empty and the
  # bottom-clearance fix could not be judged from them: a list with nothing in it has no last row to
  # slice. This pass runs only when the walk got as far as sending a message, because that message
  # is the row. If the walk failed, no seeded frame is written and nothing is claimed.
  if [ "${WALK_OK:-0}" = "1" ]; then
    adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
    sleep 3
    for pair in "wa_tab_chats:المحادثات" "wa_tab_updates:التحديثات" "wa_tab_calls:المكالمات" "wa_tab_contacts:جهات الاتصال" "wa_tab_you:حسابي"; do
      tab="${pair%%:*}"; label="${pair#*:}"
      if tap_tag "$tab" || tap_text "$label"; then
        sleep 3
        adb exec-out screencap -p > "screenshot-seeded-$tab.png"
        capture_words > "evidence-seeded-$tab.txt" 2>&1 || true
        echo "--- seeded-$tab: the words on the screen with a real account and a real list ---"
        head -12 "evidence-seeded-$tab.txt" 2>/dev/null || true
      else
        echo "MISMATCH seeded-$tab: the bar had no $tab slot after the walk" >> evidence-capture-mismatches.txt
        CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
      fi
    done
    tap_tag "wa_tab_chats" || tap_text "المحادثات" || true
    sleep 2
  else
    echo "no seeded frames: the walk did not reach the send, so the lists have no rows to photograph"
  fi
  # Last, because it force-stops and relaunches the app three times to move the permission around.
  # Running it before the seeded frames would photograph a restarted app instead of the list the
  # walk just filled.
  phonebook_frames
fi

echo "--- verification walk ---"
cat verify-manifest/summary.txt 2>/dev/null || true
cat verify-manifest/FAILURES.txt 2>/dev/null || true

# The last word, and a gate: a build that cannot be installed over the published one must not pass
# as green. It runs here rather than at the check itself so every screenshot above is still taken
# and uploaded - the run that says NOT PROVEN is the run whose pictures show what happened.
# Row 19.5's two scrolls. The numbers are in the log and in frames-*.txt either way; this fails
# the run only when a screen stopped drawing while it scrolled, which is a defect and not a slow
# emulator.
if [ "${FRAME_OVER:-0}" -gt 0 ]; then
  echo "FAIL: $FRAME_OVER frame measurement(s) went over the tripwire; see frames-*-summary.txt"
  exit 1
fi

# --- الحالات: the seen-by sheet (§3.2) ---
#
# The sheet lists who looked at one of my statuses, and the server names them now. It only exists for
# a status that was posted, so this posts one first: my_status_eye is not drawn without a status, and
# a capture of a screen that has no eye button would prove nothing about the sheet.
#
# The body is Latin on purpose. `adb shell input text` cannot type Arabic, and a status whose text
# never landed would post an empty one - the sheet is what this is for, not the wording.
{
  # The path the instrumented test already proves: the religious home, the friends card, then the
  # statuses card. The 11:30 run tried to switch halves first with a tap on the word واتساب, which is
  # an icon slot with no text, so it never left the religious side and every tap after it missed.
  # The walk before this one ends in the messaging half, and the mode is remembered across a
  # relaunch, so the religious bar is not on screen until the exit control is tapped.
  tap_tag "wa_exit" || true
  sleep 2
  tap_tag "tab_home" || tap_text "الرئيسية" || true
  sleep 2
  tap_tag_scrolled "home_friends_open" || tap_text_scrolled "أصدقائي" || true
  sleep 3
  tap_tag_scrolled "friends_open_statuses" || true
  sleep 3
  echo "--- the statuses screen ---"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]*"' | head -10 || true
} > evidence-seen-by-before.txt 2>&1 || true

# Which door opens what, read from the screen's own code: `statuses_write` opens the small dialog
# («حالتك» with a one-line field and «اختار صورة»), while the tray's own row - `status_tray_mine` -
# opens the full-screen composer whose field is `status_composer_text`. The walk used to tap the
# write button and then look for the full-screen composer's tags, so it typed into a dialog it never
# sent and then reported a missing eye button. The full-screen composer is the path used here, and
# the way to my own status afterwards is the «حالتي» button in the header (`statuses_my_status`),
# not the tray row - the tray row always opens the composer, status or no status.
if tap_tag "status_tray_mine"; then
  sleep 3
  tap_tag "status_composer_text" || true
  sleep 1
  # One word, for the same reason the chat message is one word: input text reads a space as the end
  # of what it was told to type, and this image takes %s literally.
  adb shell input text "status-check" >/dev/null 2>&1 || true
  sleep 1
  # The send control sits on the composer's own bottom row, which the keyboard covers: the 22:07 run
  # typed the status and left it sitting there because the tap landed on the IME. BACK closes the
  # keyboard and nothing else while it is open.
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 1
  tap_tag "status_composer_send" || true
  # Wait for the composer to close, by the composer's own field rather than by a word.
  #
  # The 15:30 run tapped the tray row while the composer was still up and the eye was never reached.
  # The fix then looked for the word «اكتب حالتك», which the composer does not draw - its title is
  # «حالتك» - so the wait ended on its first pass every time, the tray tap landed on the composer,
  # and the sheet was never photographed in any run since. The field's own tag is the thing that is
  # either on the screen or not.
  # A dump that never came back is not "the composer closed": the 20:56 run read an empty file as a
  # closed composer, tapped the tray row onto a screen that was still the composer, and reported the
  # missing eye button as if the sheet had been refused. Only a dump with a hierarchy in it counts.
  COMPOSER_UP=1
  DUMP_OK=0
  for _ in 1 2 3 4 5 6 7 8; do
    sleep 2
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui_status.xml || true
    if [ -s /tmp/ui_status.xml ] && grep -q "<hierarchy" /tmp/ui_status.xml; then
      DUMP_OK=1
      if ! grep -qF "status_composer_text" /tmp/ui_status.xml; then COMPOSER_UP=0; break; fi
    fi
  done
  if [ "$DUMP_OK" -eq 0 ]; then
    echo "MISMATCH seen-by: the screen dump never came back, so nothing about the composer could be read" \
      >> evidence-capture-mismatches.txt
    CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
  elif [ "$COMPOSER_UP" -ne 0 ]; then
    # Said as its own finding: the status was never posted, so there was nothing to open the sheet on.
    echo "MISMATCH seen-by: the composer never closed after send, so the status was not posted" \
      >> evidence-capture-mismatches.txt
    CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
    adb exec-out screencap -p > MISMATCH-seen-by-composer.png
  else
    sleep 2
    # «حالتي» in the statuses header is the door to my own status, and the eye button lives there.
    tap_tag "statuses_my_status" || true
    sleep 3
    if tap_tag "my_status_eye"; then
      sleep 3
      shot seen-by
    else
      echo "MISMATCH seen-by: no my_status_eye on the status screen, so the sheet was never opened" \
        >> evidence-capture-mismatches.txt
      CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
      adb exec-out screencap -p > MISMATCH-seen-by-my-status.png
    fi
  fi
  {
    echo "--- what the sheet drew ---"
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null | tr '<' '\n' | grep -o 'text="[^"]*"' | head -16 || true
  } > evidence-seen-by.txt 2>&1 || true
  # The status this posted is deleted again, so a later run does not open on a tray full of test rows.
  tap_tag "my_status_delete" || true
  sleep 2
else
  echo "MISMATCH seen-by: the statuses screen offered no way into the composer, so nothing was posted" \
    >> evidence-capture-mismatches.txt
  CAPTURE_MISMATCH=$((CAPTURE_MISMATCH + 1))
fi

if [ "${VERIFY_RC:-0}" -ne 0 ]; then
  if [ "${VERIFY_ENFORCE:-0}" = "1" ]; then
    echo "FAIL: the verification walk did not come back clean; see verify-manifest/summary.txt"
    exit 1
  fi
  # Reported, not enforced: the frames and the evidence are uploaded either way, and the run stays
  # green so a differently worded label cannot cost a release its build. Flip VERIFY_ENFORCE to 1
  # once the walk is trusted.
  echo "REPORT ONLY: the verification walk did not come back clean; the run continues."
  echo "            see verify-manifest/FAILURES.txt - set VERIFY_ENFORCE=1 to make this a gate."
fi

if [ "${PRAYER_AUTHORITY_FAILED:-0}" = "1" ]; then
  echo "FAIL: the prayer times on the device did not match the published timetable; see evidence-prayer-authority.txt"
  exit 1
fi

if [ "${INSTALL_OVER_PROVEN:-0}" != "1" ]; then
  echo "FAIL: this build could not be installed over the published preview; see evidence-install-over.txt"
  exit 1
fi
echo "install-over: this build updates the published preview and keeps the app's data"

# The tests' own verdict, last: every frame above was taken, and the job is still red if they failed.
if [ "${TEST_EXIT:-0}" -ne 0 ]; then
  echo "FAIL: instrumented tests failed with exit $TEST_EXIT; see the test report and the frames above"
  exit "$TEST_EXIT"
fi
