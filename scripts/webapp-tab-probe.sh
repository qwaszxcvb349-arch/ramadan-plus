#!/usr/bin/env bash
# هل تاب «قرآن» بيفتح الشاشة بدُسّة حقيقية في الحالة العادية؟
# الرن السابق أثبت إن العنصر <button data-screen="quran"> حقيقي وإن .click() عليه مابيفتحش
# (الماركب بيتجاهل الحدث الصناعي). فدلوقتي: نقفل حالة أول تشغيل (BACK)، وبعدها دُسّات adb
# حقيقية على أربع نقط جوه صندوق الزرار نفسه، وبعد كل واحدة بنقرا الصفحة.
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

python3 scripts/cdp-stack.py 9222 tabtap > cdp-tab.txt 2>&1 || true
cat cdp-tab.txt | tee -a "$OUT" || true
adb exec-out screencap -p > tab-1-after.png 2>/dev/null || true
say "  frame: tab-1-after.png"
say "=== خلاص ==="
