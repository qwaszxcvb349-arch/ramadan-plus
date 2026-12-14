#!/usr/bin/env bash
# How many colour literals the app's screens carry, against a baseline that only ever goes down.
#
# Hex belongs in the files that are *about* colour: the skins, the theme packages, the palettes and the
# two files that define the chat surface's token table. Everywhere else a `Color(0xFF…)` is a colour
# that was decided at the call site, which is how an app ends up with four almost-identical greens and
# nobody able to say which one is the accent. This counts the ones outside those files and refuses to
# let the number grow; lowering the baseline is part of any commit that replaces one with a token.
set -euo pipefail
cd "$(dirname "$0")/.."

BASE_LINE="$(cat scripts/raw-hex-baseline.txt 2>/dev/null || echo 0)"
COUNT="$(grep -rn 'Color(0x' --include='*.kt' app/src/main/java \
  | grep -v 'Skin\.kt\|/theme/\|StatusBackgrounds\.kt\|ChatWallpaper\.kt\|ChatSurface\.kt\|ChatModeTheme\.kt' \
  | wc -l | tr -d ' ')"

echo "raw colour literals outside the palette files: $COUNT (baseline $BASE_LINE)"
if [ "$COUNT" -gt "$BASE_LINE" ]; then
  echo "FAIL - $((COUNT - BASE_LINE)) more than the baseline. Put the colour in a palette file or reuse a token."
  grep -rn 'Color(0x' --include='*.kt' app/src/main/java \
    | grep -v 'Skin\.kt\|/theme/\|StatusBackgrounds\.kt\|ChatWallpaper\.kt\|ChatSurface\.kt\|ChatModeTheme\.kt' \
    | sed -e 's/:.*Color(/ -> Color(/'
  exit 1
fi
if [ "$COUNT" -lt "$BASE_LINE" ]; then
  echo "OK - and lower than the baseline: write $COUNT into scripts/raw-hex-baseline.txt in this commit."
fi
echo "OK"
