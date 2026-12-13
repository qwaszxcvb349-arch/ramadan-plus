#!/usr/bin/env bash
# Walk the verification manifest on a device: one row, one frame, one evidence file.
#
# scripts/verify/manifest.tsv maps a specification row number to the taps that reach the screen
# that proves it and the text that has to be on that screen. This script does the walking. Adding a
# row later is a line in the manifest, not a change here.
#
# What each row leaves behind, named after the row it proves:
#
#   verify-<row>.png       the frame
#   evidence-<row>.txt     every word on that frame, read off the device's own view hierarchy,
#                          plus which window had focus
#   summary.txt            one line per row: ok, FAIL with what was missing, or SKIP with why
#
# usage: bash scripts/verify-manifest.sh [manifest] [out-dir] [row-filter]
#        row-filter is a comma list, e.g. 9.1,9.2 - omit to walk every row
#
# environment:
#   PKG=com.ramadanplus     the package under test
#   DRY_RUN=1               print the plan and touch nothing; no device needed
#
# exit: 0 every row either passed or was skipped for a stated reason; 1 if any row failed.
set -uo pipefail

MANIFEST="${1:-scripts/verify/manifest.tsv}"
OUT="${2:-verify-$(date +%Y%m%d-%H%M%S)}"
ONLY="${3:-}"
PKG="${PKG:-com.ramadanplus}"

# What this run can offer a row. A row that needs a second phone or a signed-in device is skipped
# and said so, rather than run against a phone that cannot prove it.
HAS_SESSION="${HAS_SESSION:-0}"
HAS_TWO_ACCOUNTS="${HAS_TWO_ACCOUNTS:-0}"

if [ ! -f "$MANIFEST" ]; then
  echo "no manifest at $MANIFEST" >&2
  exit 1
fi
mkdir -p "$OUT" || exit 1

SUMMARY="$OUT/summary.txt"
: > "$SUMMARY"
PASSED=0
FAILED=0
SKIPPED=0

say() {
  echo "$1" | tee -a "$SUMMARY"
}

# Every word currently on the screen, one per line, read from the device's own hierarchy. The same
# dump-and-grep the emulator checks use, so a person reading both files reads the same thing.
screen_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null \
    | tr '<' '\n' \
    | grep -o 'text="[^"]\+"' \
    | sed -e 's/^text="//' -e 's/"$//'
}

tap_control() {
  KIND="$1"   # text or content-desc
  VALUE="$2"
  ATTRIBUTE="$KIND"
  for attempt in 1 2 3 4; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/verify_ui.xml || true
    BOUNDS=$(tr '<' '\n' < /tmp/verify_ui.xml | grep -F "$ATTRIBUTE=\"$VALUE\"" \
      | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | head -1 || true)
    if [ -n "$BOUNDS" ]; then
      set -- $(echo "$BOUNDS" | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/')
      adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 )) >/dev/null 2>&1 || true
      sleep 3
      return 0
    fi
    # Not on screen: it may be below the fold. Scroll once and look again.
    adb shell input swipe 540 1650 540 800 250 >/dev/null 2>&1 || true
    sleep 1
  done
  echo "  (no control with $KIND=\"$VALUE\" after scrolling)" >> "$SUMMARY"
  return 1
}

run_step() {
  STEP="$1"
  VERB="${STEP%%:*}"
  ARGUMENT="${STEP#*:}"
  case "$VERB" in
    launch)
      adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
      adb shell am start -W -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
      sleep 8
      ;;
    tap) tap_control "text" "$ARGUMENT" || STEP_FAILED=1 ;;
    desc) tap_control "content-desc" "$ARGUMENT" || STEP_FAILED=1 ;;
    swipe_up) adb shell input swipe 540 1650 540 800 250 >/dev/null 2>&1 || true; sleep 1 ;;
    swipe_down) adb shell input swipe 540 800 540 1650 250 >/dev/null 2>&1 || true; sleep 1 ;;
    back) adb shell input keyevent 4 >/dev/null 2>&1 || true; sleep 2 ;;
    wait) sleep "$ARGUMENT" ;;
    *) echo "  (unknown step '$VERB')" >> "$SUMMARY"; STEP_FAILED=1 ;;
  esac
}

# Which build these rows were verified against. The version name is read off the device, because
# that is what is actually installed; the commit is the one this run built, which is the closest the
# runner can get without the app embedding its own commit. A row verified against an old build is
# the same trap as a verdict read from an old frame, so both are written into every evidence file.
BUILD_VERSION="unknown"
if [ "${DRY_RUN:-0}" != "1" ]; then
  BUILD_VERSION=$(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 -o 'versionName=[^ ]*' | cut -d= -f2)
  [ -n "$BUILD_VERSION" ] || BUILD_VERSION="unknown"
fi
BUILD_COMMIT="${GITHUB_SHA:-$(git rev-parse HEAD 2>/dev/null || echo unknown)}"
BUILD_REF="${GITHUB_REF_NAME:-local}"

say "manifest: $MANIFEST"
say "evidence: $OUT"
say "package:  $PKG"
say "build:    versionName=$BUILD_VERSION commit=$BUILD_COMMIT ref=$BUILD_REF"
say ""

while IFS='|' read -r ROW AREA NEEDS STEPS EXPECT; do
  case "$ROW" in ''|\#*) continue ;; esac
  [ "$ROW" = "row" ] && continue
  ROW=$(echo "$ROW" | tr -d '\r')
  if [ -n "$ONLY" ] && ! echo ",$ONLY," | grep -q ",$ROW,"; then
    continue
  fi

  SKIP_REASON=""
  for NEED in $(echo "${NEEDS:-}" | tr ',' ' '); do
    case "$NEED" in
      two-accounts)
        [ "$HAS_TWO_ACCOUNTS" = "1" ] || SKIP_REASON="needs a second phone, and this run has one"
        ;;
      session)
        [ "$HAS_SESSION" = "1" ] || SKIP_REASON="reads the server, and this run has no signed-in account"
        ;;
      *) SKIP_REASON="needs '$NEED', which this runner does not know" ;;
    esac
    [ -n "$SKIP_REASON" ] && break
  done
  if [ -n "$SKIP_REASON" ]; then
    SKIPPED=$((SKIPPED + 1))
    say "SKIP $ROW ($AREA): $SKIP_REASON"
    continue
  fi

  if [ "${DRY_RUN:-0}" = "1" ]; then
    say "plan $ROW ($AREA): $STEPS  ->  must show: $EXPECT"
    continue
  fi

  STEP_FAILED=0
  IFS=';' read -ra STEP_LIST <<< "$STEPS"
  for STEP in "${STEP_LIST[@]}"; do
    STEP_TRIMMED=$(echo "$STEP" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')
    [ -z "$STEP_TRIMMED" ] && continue
    run_step "$STEP_TRIMMED"
  done

  adb exec-out screencap -p > "$OUT/verify-$ROW.png" 2>/dev/null || true
  # The words go to their own file first, and the checks read only that file. Grepping the evidence
  # file instead would match the row's own "must show:" header, so every row would pass - which is
  # exactly what the first version of this did until a deliberately absent string came back "ok".
  screen_text > "$OUT/screen-$ROW.txt" 2>/dev/null || true
  {
    echo "--- row $ROW ($AREA) ---"
    echo "steps: $STEPS"
    echo "must show: $EXPECT"
    echo "build: versionName=$BUILD_VERSION commit=$BUILD_COMMIT ref=$BUILD_REF"
    echo "focused window: $(adb shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus || echo unknown)"
    echo "--- every word on the screen ---"
    cat "$OUT/screen-$ROW.txt" 2>/dev/null || true
  } > "$OUT/evidence-$ROW.txt" 2>&1 || true

  MISSING=""
  IFS=';' read -ra WANTED <<< "$EXPECT"
  for WANT in "${WANTED[@]}"; do
    WANT_TRIMMED=$(echo "$WANT" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//')
    [ -z "$WANT_TRIMMED" ] && continue
    if ! grep -qF "$WANT_TRIMMED" "$OUT/screen-$ROW.txt" 2>/dev/null; then
      MISSING="$MISSING \"$WANT_TRIMMED\""
    fi
  done

  if [ "$STEP_FAILED" -ne 0 ]; then
    FAILED=$((FAILED + 1))
    say "FAIL $ROW ($AREA): a tap in the walk did not land; see evidence-$ROW.txt"
  elif [ -n "$MISSING" ]; then
    FAILED=$((FAILED + 1))
    say "FAIL $ROW ($AREA): not on the screen:$MISSING (see evidence-$ROW.txt)"
  else
    PASSED=$((PASSED + 1))
    say "ok   $ROW ($AREA): verify-$ROW.png, evidence-$ROW.txt"
  fi
done < "$MANIFEST"

say ""
say "rows: $PASSED passed, $FAILED failed, $SKIPPED skipped"
if [ "$FAILED" -ne 0 ]; then
  exit 1
fi
