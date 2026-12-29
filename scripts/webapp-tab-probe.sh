#!/usr/bin/env bash
# هل تاب «قرآن» مربوط أصلًا، ولا هو مربوط ومش بيوصلّه صباع؟
# سؤال واحد: .click() على العنصر نفسه. لو فتح الشاشة ⇒ العنصر والـhandler سليمين، والمشكلة في
# استقبال اللمس. لو مافتحهاش ⇒ الـhandler مش مربوط، وده باج في الكود.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-tab-probe.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30

SOCK=$(adb shell cat /proc/net/unix 2>/dev/null | grep -o 'webview_devtools_remote_[0-9]*' | head -1 | tr -d '\r')
say "  devtools socket: ${SOCK:-NONE}"
[ -z "$SOCK" ] && exit 0
adb forward --remove-all >/dev/null 2>&1 || true
adb forward tcp:9222 localabstract:"$SOCK" >/dev/null 2>&1 || true

python3 scripts/cdp-stack.py 9222 tab > cdp-tab.txt 2>&1 || true
cat cdp-tab.txt | tee -a "$OUT" || true
adb exec-out screencap -p > tab-1-after.png 2>/dev/null || true
say "  frame: tab-1-after.png"
say "=== خلاص ==="
