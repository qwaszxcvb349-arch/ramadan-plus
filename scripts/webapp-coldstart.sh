#!/usr/bin/env bash
# How long the app takes to its first word, and which of the two copies it painted.
#
# The usability run says thirteen seconds from launch to the first text a person can read. That
# number is a whole impression of the app - a dark screen for thirteen seconds reads as a phone that
# did not open the app - and it is also what made the taps run ask into a blank screen. But a number
# from a screenshot poll is coarse, so this measures the same thing three ways and names the copy:
#
#   online    - the app loads the site's own address, and answers from the copy only with no network
#   offline   - airplane mode, so the copy in the APK answers at the same address
#
# If online is slow and offline is fast, the cost is the network-first choice, not the page.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-coldstart.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# The activity's own report: WaitTime is how long the launch call took, TotalTime how long the app
# took to its first frame. Both come from the system, not from me polling a screenshot.
launch_timed() {
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  sleep 2
  adb logcat -c >/dev/null 2>&1 || true
  local out
  out=$(adb shell am start -W -n "$PKG/.MainActivity" 2>&1 | tr -d '\r')
  say "$out" | sed 's/^/    /'
}

# The first moment a person can read something: the page's own header, asked of the page.
first_word() {
  local i start
  start=$(date +%s%3N)
  for i in $(seq 1 40); do
    adb shell rm -f /sdcard/ui-cold.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui-cold.xml >/dev/null 2>&1 || true
    if adb shell cat /sdcard/ui-cold.xml 2>/dev/null | grep -qE 'text="[^"]*(رمضان|الرئيسية|مواقيت)'; then
      echo "$(( ($(date +%s%3N) - start) / 100 ))"
      return 0
    fi
    sleep 1
  done
  echo "أكتر من ٤٠ ثانية"
}

say "=== فتحة باردة على نت: من الدوسة لأول كلمة ==="
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
sleep 3
launch_timed
say "  أول كلمة ظهرت بعد: $(first_word) ثانية (من لحظة القياس)"
say "  اللوج:"
adb logcat -d 2>/dev/null | grep -E "RamadanPlusApp: load|RamadanPlusApp: page|onPageFinished" | tail -6 | sed 's/^/    /' | tee -a "$OUT"

say ""
say "=== فتحة تانية على نت (سخنة: التطبيق كان مقفول بس الكاش موجود) ==="
launch_timed
say "  أول كلمة ظهرت بعد: $(first_word) ثانية"

say ""
say "=== فتحة باردة بلا نت: النسخة اللي جوه الـAPK ==="
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 4
launch_timed
say "  أول كلمة ظهرت بعد: $(first_word) ثانية"
say "  اللوج:"
adb logcat -d 2>/dev/null | grep -E "RamadanPlusApp: load|RamadanPlusApp: page" | tail -6 | sed 's/^/    /' | tee -a "$OUT"

adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
say ""
say "=== خلاص ==="
say "  الرقم اللي يهم: الفرق بين اللي فوق واللي تحت. لو بلا نت أسرع بكتير، فالثمن هو إن التطبيق"
say "  بيستنى النت الأول بدل ما يرسم النسخة اللي معاه."
