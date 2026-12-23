#!/usr/bin/env bash
# Puts a copy of the published site inside the APK.
#
# Why: the wrapper opens the live address, and with no network the WebView on a phone that has just
# been updated would not even start the navigation - the device run of 19 Dec showed the call being
# accepted and never started, with the page's own worker ready and 66 files on the phone. A copy of
# the shell inside the APK is the one answer that does not depend on the WebView's network stack: the
# app opens the copy when there is no network, and the live site when there is.
#
# The file list is the site's own precache list, read from its `sw.js`, so the copy is exactly the
# shell the worker keeps - not a hand-written list that drifts. The build number is written next to it
# so the log can say which build is inside.
#
# usage: bundle-site.sh [output dir]
set -euo pipefail

BASE="${SITE_BASE:-https://ramadan-plus.hmoo-al-king.workers.dev}"
OUT="${1:-webapp/src/main/assets/site}"

rm -rf "$OUT"
mkdir -p "$OUT"

# A pinned snapshot is the whole point of the snapshot: the site is published by another agent every
# few minutes, and a build that chases it never finishes. When SITE_FROM names a directory that
# already holds a copy, that copy is what goes in - no network, no second build.
if [ -n "${SITE_FROM:-}" ] && [ -f "$SITE_FROM/BUILD" ]; then
  echo "bundle-site: copying the pinned snapshot at $SITE_FROM"
  cp -a "$SITE_FROM/." "$OUT/"
  echo "bundle-site: the snapshot is build $(tr -d '[:space:]' < "$OUT/BUILD")"
  exit 0
fi

echo "bundle-site: reading the shell list from $BASE/sw.js"
curl -fsS -H "Cache-Control: no-cache" "$BASE/sw.js" -o /tmp/sw-bundle.js
BUILD=$(sed -n 's/^const BUILD = "\([0-9]*\)";.*/\1/p' /tmp/sw-bundle.js | head -1)
[ -n "$BUILD" ] || { echo "bundle-site: no BUILD in sw.js" >&2; exit 1; }
echo "bundle-site: the published build is $BUILD"

# The list lives between `const SHELL = [` and the closing `];`.
python3 - <<'PY' > /tmp/shell-list.txt
import re
text = open('/tmp/sw-bundle.js', encoding='utf-8').read()
block = re.search(r'const SHELL = \[(.*?)\];', text, re.S)
if not block:
    raise SystemExit('no SHELL list in sw.js')
for item in re.findall(r'"([^"]+)"', block.group(1)):
    print(item)
PY

files=0
missing=0
while read -r path; do
  [ -n "$path" ] || continue
  rel="${path#./}"
  url="$BASE/${path#./}"
  # "./" is the site's root, which is index.html - and the list carries both names, so both are read
  # from the root. Asking for /index.html directly comes back empty, which cost a build once.
  if [ -z "$rel" ] || [ "$rel" = "index.html" ]; then
    rel="index.html"
    url="$BASE/"
  fi
  mkdir -p "$OUT/$(dirname "$rel")"
  if ! curl -fsS -H "Cache-Control: no-cache" "$url" -o "$OUT/$rel"; then
    echo "bundle-site: could not fetch $path" >&2
    missing=$((missing + 1))
    continue
  fi
  if [ ! -s "$OUT/$rel" ]; then
    echo "bundle-site: $path came back empty" >&2
    missing=$((missing + 1))
    continue
  fi
  files=$((files + 1))
done < /tmp/shell-list.txt

# The adhan voices the page offers, which the worker keeps out of its own precache list.
#
# `sounds/adhan-voices.json` names four recordings and the worker precaches one of them. The other
# three are bundled here anyway: the product is offline-first, and a voice that has to be downloaded
# cannot be chosen with no network. `AdhanVoice.set` copies the chosen one out of `assets` into the
# app's own folder, which is where the notification channel can read it from.
for voice in adhan_makkah_maghrib.mp3 adhan_makkah_2013.mp3 adhan_cc0_beautiful.mp3; do
  if [ ! -s "$OUT/sounds/$voice" ]; then
    mkdir -p "$OUT/sounds"
    if ! curl -fsS -H "Cache-Control: no-cache" "$BASE/sounds/$voice" -o "$OUT/sounds/$voice"; then
      echo "bundle-site: could not fetch the adhan voice $voice" >&2
      exit 1
    fi
    [ -s "$OUT/sounds/$voice" ] || { echo "bundle-site: $voice came back empty" >&2; exit 1; }
    files=$((files + 1))
  fi
done

# The page registers `sw.js` on load. The copy carries it as well, so the registration resolves
# instead of failing against a file the copy does not have.
curl -fsS -H "Cache-Control: no-cache" "$BASE/sw.js" -o "$OUT/sw.js" || { echo "bundle-site: could not fetch sw.js" >&2; exit 1; }

echo "$BUILD" > "$OUT/BUILD"

# The copy has to be the build it says it is. The page carries its own number in
# `<meta name="build">`, and that is the number the app and the report compare against the live site -
# so a page whose meta disagrees with the sw.js it was fetched with is a bundle that must not ship.
page_build=$(grep -oE '<meta name="build" content="[0-9]+"' "$OUT/index.html" 2>/dev/null | grep -oE '[0-9]+' | head -1 || true)
if [ -n "$page_build" ] && [ "$page_build" != "$BUILD" ]; then
  echo "bundle-site: the page says build $page_build but sw.js says $BUILD" >&2
  exit 1
fi
echo "bundle-site: the page inside the copy says build ${page_build:-no meta tag}"
size=$(du -sh "$OUT" | cut -f1)
echo "bundle-site: $files files, $size, build $BUILD"
if [ "$missing" -gt 0 ]; then
  echo "bundle-site: $missing files could not be fetched" >&2
  exit 1
fi
