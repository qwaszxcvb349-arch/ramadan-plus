#!/usr/bin/env bash
# Take a GitHub Actions artifact and hand back the APK inside it.
#
# Every artifact the workflow uploads is a zip, and the APK sits one level down. Attaching the
# artifact itself produces a file that looks like an APK by name and is a zip by content, which no
# phone will install - that happened, and the rule here is that the file is checked before it is
# handed over.
#
#   scripts/take-apk.sh <artifact.zip> <output.apk>
#
# Exits non-zero when the result is not a real APK.
set -euo pipefail

ARTIFACT="${1:?usage: take-apk.sh <artifact.zip> <output.apk>}"
OUTPUT="${2:?usage: take-apk.sh <artifact.zip> <output.apk>}"

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
unzip -qo "$ARTIFACT" -d "$WORK"

INNER=$(find "$WORK" -maxdepth 2 -name '*.apk' -type f | head -1)
if [ -z "$INNER" ]; then
  echo "take-apk: no .apk inside $ARTIFACT" >&2
  exit 2
fi

# An APK is a zip whose first entries are AndroidManifest.xml, resources.arsc and classes*.dex. A
# wrapper around an APK has exactly one entry and it ends in .apk - that is the failure this catches.
LISTING=$(unzip -l "$INNER")
if ! grep -q 'AndroidManifest.xml' <<<"$LISTING" || ! grep -q 'resources.arsc' <<<"$LISTING" \
   || ! grep -qE 'classes[0-9]*\.dex' <<<"$LISTING"; then
  echo "take-apk: $INNER does not look like an APK" >&2
  echo "$LISTING" >&2
  exit 3
fi

cp "$INNER" "$OUTPUT"
echo "take-apk: $OUTPUT"
echo "take-apk: $(stat -c %s "$OUTPUT") bytes"
sha256sum "$OUTPUT"
echo "take-apk: entries $(unzip -l "$OUTPUT" | tail -1 | awk '{print $2}')"
