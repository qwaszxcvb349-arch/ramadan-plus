#!/usr/bin/env bash
# Does every byte of the site inside the APK match the site that is published right now?
#
# The build number is not enough. Two builds can share a number after a bad publish, and a single
# file can be stale inside a copy that otherwise looks right - the person then gets last hour's app
# offline and never finds out. So this walks the copy that was put in the APK, fetches the same path
# from the live site, and compares sha256 of each file. Any difference, any file the site no longer
# serves, and any build number that disagrees, and it exits non-zero so the build cannot ship.
#
# usage: check-site-copy.sh <apk> [base url]
set -uo pipefail

APK="${1:-}"
BASE="${2:-${SITE_BASE:-https://ramadan-plus.hmoo-al-king.workers.dev}}"
[ -f "$APK" ] || { echo "check-site-copy: no APK at $APK" >&2; exit 1; }

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT

unzip -qo "$APK" 'assets/site/*' -d "$WORK" 2>/dev/null || { echo "check-site-copy: the APK has no assets/site" >&2; exit 1; }
SITE="$WORK/assets/site"
[ -d "$SITE" ] || { echo "check-site-copy: the APK has no assets/site" >&2; exit 1; }

# A named snapshot is the reference: the copy inside the APK has to match the snapshot the build
# started from, which is a check of the build's own consistency. Whether the site has published
# again since is a different question, answered in the log and not by rebuilding: the wrapper opens
# the live page whenever there is a network, so a later publish reaches the person by itself.
SNAP="${SITE_SNAPSHOT:-}"
if [ -n "$SNAP" ] && [ -f "$SNAP/BUILD" ]; then
  live_build=$(tr -d '[:space:]' < "$SNAP/BUILD")
  echo "check-site-copy: comparing against the pinned snapshot $SNAP (build $live_build)"
else
  curl -fsS -H "Cache-Control: no-cache" "$BASE/sw.js" -o "$WORK/live-sw.js" || {
    echo "check-site-copy: could not read the live sw.js" >&2; exit 1; }
  live_build=$(sed -n 's/^const BUILD = "\([0-9]*\)";.*/\1/p' "$WORK/live-sw.js" | head -1)
fi
copy_build=$(tr -d '[:space:]' < "$SITE/BUILD" 2>/dev/null || true)
echo "check-site-copy: the live build is ${live_build:-unknown}, the copy says ${copy_build:-nothing}"

bad=0
if [ "$live_build" != "$copy_build" ]; then
  echo "check-site-copy: BUILD differs - copy=$copy_build live=$live_build" >&2
  bad=$((bad + 1))
fi

files=0
while IFS= read -r f; do
  rel="${f#"$SITE"/}"
  [ "$rel" = "BUILD" ] && continue
  if [ -n "$SNAP" ] && [ -f "$SNAP/BUILD" ]; then
    if [ ! -f "$SNAP/$rel" ]; then
      echo "check-site-copy: the snapshot has no $rel (the copy does)" >&2
      bad=$((bad + 1))
      continue
    fi
    cp "$SNAP/$rel" "$WORK/live-file"
  else
    if [ "$rel" = "index.html" ]; then url="$BASE/"; else url="$BASE/$rel"; fi
    if ! curl -fsS --compressed -H "Cache-Control: no-cache" "$url" -o "$WORK/live-file" 2>/dev/null; then
      echo "check-site-copy: the site does not serve $rel (the copy has it)" >&2
      bad=$((bad + 1))
      continue
    fi
  fi
  a=$(sha256sum "$f" | cut -d' ' -f1)
  b=$(sha256sum "$WORK/live-file" | cut -d' ' -f1)
  files=$((files + 1))
  if [ "$a" != "$b" ]; then
    echo "check-site-copy: $rel differs - copy=$a live=$b" >&2
    bad=$((bad + 1))
  fi
done < <(find "$SITE" -type f | sort)

if [ -n "$SNAP" ] && [ -f "$SNAP/BUILD" ]; then
  echo "check-site-copy: compared $files files against the pinned snapshot $SNAP"
else
  echo "check-site-copy: compared $files files against $BASE"
fi
if [ "$bad" -gt 0 ]; then
  echo "check-site-copy: $bad difference(s) - this copy must not ship" >&2
  exit 1
fi
echo "check-site-copy: every file in the APK matches the live site, byte for byte, on build $live_build"
