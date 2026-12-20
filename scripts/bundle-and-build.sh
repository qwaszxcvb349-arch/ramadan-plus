#!/usr/bin/env bash
# Puts the published site inside the APK, builds both wrappers, and proves the copy is the published
# build - trying again if the site moved while the build was running.
#
# Why the loop: the site is published by someone else, and on 19 Dec a build bundled 1797722400 and
# found 1797726000 published by the time it finished. Refusing to ship an older copy is right; but a
# person waiting for the APK should not have to wait for the next run because of a publish that landed
# thirty seconds into this one. So: bundle, build, compare, and if the site moved, bundle again.
set -uo pipefail

APK="webapp/build/outputs/apk/release/webapp-release.apk"
attempts="${BUNDLE_ATTEMPTS:-3}"
BASE="${SITE_BASE:-https://ramadan-plus.hmoo-al-king.workers.dev}"

n=1
while [ "$n" -le "$attempts" ]; do
  echo "bundle-and-build: attempt $n of $attempts"
  bash scripts/bundle-site.sh || exit 1
  bash scripts/gradle-retry.sh ./gradlew :webapp:assembleDebug :webapp:assembleRelease --stacktrace || exit 1
  [ -f "$APK" ] || { echo "bundle-and-build: no release APK at $APK"; exit 1; }
  inside=$(unzip -p "$APK" assets/site/BUILD | tr -d '[:space:]')
  meta=$(unzip -p "$APK" assets/site/index.html | grep -oE '<meta name="build" content="[0-9]+"' | grep -oE '[0-9]+' | head -1 || true)
  live=$(curl -fsS -H "Cache-Control: no-cache" "$BASE/sw.js" | sed -n 's/^const BUILD = "\([0-9]*\)";.*/\1/p' | head -1)
  echo "site build inside the APK: ${inside:-none}"
  echo "the page's own meta inside the APK: ${meta:-no meta tag}"
  echo "the build published now: ${live:-unknown}"
  if [ -z "$inside" ]; then echo "bundle-and-build: the APK carries no assets/site/BUILD"; exit 1; fi
  if [ -n "$meta" ] && [ "$meta" != "$inside" ]; then
    echo "bundle-and-build: the copy's page says $meta but its BUILD says $inside"
    exit 1
  fi
  if [ -z "$live" ] || [ "$live" = "$inside" ]; then
    # The number matching is not enough: a single stale file inside a copy that otherwise looks right
    # is the person getting last hour's app with no network and never knowing. So every file is
    # compared against the live site, and a difference sends the loop round again.
    if bash scripts/check-site-copy.sh "$APK"; then
      echo "bundle-and-build: the copy inside the APK is build $inside, byte for byte what the site publishes"
      exit 0
    fi
    echo "bundle-and-build: the copy inside the APK does not match the site file for file; bundling again"
    n=$((n + 1))
    continue
  fi
  echo "bundle-and-build: the site moved to $live while this build ran (the APK has $inside); bundling again"
  n=$((n + 1))
done
echo "bundle-and-build: the site kept moving; gave up after $attempts attempts"
exit 1
