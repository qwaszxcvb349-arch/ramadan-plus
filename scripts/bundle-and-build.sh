#!/usr/bin/env bash
# Puts a pinned snapshot of the published site inside the APK, builds both wrappers, and proves the
# copy inside the APK is that snapshot file for file.
#
# Why a snapshot and not the live site: the site is published by another agent every few minutes, and
# on 24 Dec a build chased it three times in a row and shipped nothing while the person waited. The
# copy inside the APK is what the app opens with no network; whenever there is a network the wrapper
# opens the live page, so a publish that lands after this snapshot reaches the person by itself. The
# snapshot is taken once, kept at $SITE_SNAPSHOT, and every check below compares the APK to it.
set -uo pipefail

APK="webapp/build/outputs/apk/release/webapp-release.apk"
SNAP="${SITE_SNAPSHOT:-/tmp/site-snapshot}"
BASE="${SITE_BASE:-https://ramadan-plus.hmoo-al-king.workers.dev}"

if [ ! -f "$SNAP/BUILD" ]; then
  echo "bundle-and-build: taking the snapshot at $SNAP"
  bash scripts/bundle-site.sh "$SNAP" || exit 1
else
  echo "bundle-and-build: using the snapshot already at $SNAP (build $(tr -d '[:space:]' < "$SNAP/BUILD"))"
fi

# The bundled shell carries one fix the published site does not have yet: the digit watcher in app.js
# called itself forever after a mutation it made itself, and the page stopped answering. Measured on
# the device (five samples, one frame).
#
# It is applied to the SNAPSHOT, not to the copied folder: the check at the end compares the copy
# inside the APK to the snapshot byte for byte, so patching only the copy made the build fail its own
# check ("does not match its own snapshot") - the check was right and the patch was in the wrong place.
# Idempotent, and it fails the build if the site's code moved instead of passing quietly.
# The digit fix is OFF by default until it is understood: on 29 Dec two builds carrying it drew an
# empty page while the same scripts on a build without it drew the whole app (runs 52468910751 and
# 52473708393). A build that blanks the app must not be the default. PATCH_SITE_DIGITS=1 turns it on
# for the diagnostic run.
if [ "${PATCH_SITE_DIGITS:-0}" = "1" ]; then
  python3 scripts/patch-site-digits.py "$SNAP/app.js" || exit 1
else
  echo "patch-site-digits: NOT APPLIED - the digit fix is under suspicion, see docs/DEFECTS-BY-OWNER.md"
fi

# The dhikr reminder covers the whole screen and takes every touch; measured on the device. Same rule
# as above: patched in the snapshot so the byte-for-byte check at the end stays honest.
if [ "${PATCH_SITE_REMINDER:-1}" = "1" ]; then
  python3 scripts/patch-site-reminder.py "$SNAP/dhikr.js" "$SNAP/dhikr.css" || exit 1
else
  echo "patch-site-reminder: skipped on purpose"
fi

SITE_FROM="$SNAP" bash scripts/bundle-site.sh || exit 1
bash scripts/gradle-retry.sh ./gradlew :webapp:assembleDebug :webapp:assembleRelease --stacktrace || exit 1
[ -f "$APK" ] || { echo "bundle-and-build: no release APK at $APK"; exit 1; }

inside=$(unzip -p "$APK" assets/site/BUILD | tr -d '[:space:]')
meta=$(unzip -p "$APK" assets/site/index.html | grep -oE '<meta name="build" content="[0-9]+"' | grep -oE '[0-9]+' | head -1 || true)
snap=$(tr -d '[:space:]' < "$SNAP/BUILD")
live=$(curl -fsS -H "Cache-Control: no-cache" "$BASE/sw.js" | sed -n 's/^const BUILD = "\([0-9]*\)";.*/\1/p' | head -1 || true)
echo "site build inside the APK: ${inside:-none}"
echo "the page's own meta inside the APK: ${meta:-no meta tag}"
echo "the snapshot this build started from: ${snap:-none}"
echo "the build published now: ${live:-unknown}"

[ -n "$inside" ] || { echo "bundle-and-build: the APK carries no assets/site/BUILD"; exit 1; }
if [ "$inside" != "$snap" ]; then
  echo "bundle-and-build: the APK carries $inside but the snapshot is $snap"
  exit 1
fi
if [ -n "$meta" ] && [ "$meta" != "$inside" ]; then
  echo "bundle-and-build: the copy's page says $meta but its BUILD says $inside"
  exit 1
fi
if [ -n "$live" ] && [ "$live" != "$inside" ]; then
  echo "bundle-and-build: the site has published $live since this snapshot; that is recorded and does not stop the build"
fi

if SITE_SNAPSHOT="$SNAP" bash scripts/check-site-copy.sh "$APK"; then
  echo "bundle-and-build: the copy inside the APK is the snapshot $inside, byte for byte"
  exit 0
fi
echo "bundle-and-build: the copy inside the APK does not match its own snapshot; that is a build defect, not a moving site"
exit 1
