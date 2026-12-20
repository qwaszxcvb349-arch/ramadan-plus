#!/usr/bin/env bash
# Is the copy of the site inside the APK the one that is published right now?
#
# The wrapper carries the whole site so the app opens with no network. That copy is only useful if it
# is the current build: an old one means the person sees last hour's app offline and never knows. This
# run asks the page itself, twice - once online and once with the network cut - which build it thinks
# it is, and which caches it is holding.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-offlinebuild.txt"
UI=/tmp/ui-ob.xml
N=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

dump_ui() {
  local i
  for i in 1 2 3 4 5; do
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml 2>/dev/null > "$UI" || true
    if grep -q 'text="[^"]' "$UI" 2>/dev/null; then return 0; fi
    sleep 2
  done
  return 1
}

words() { grep -oE 'text="[^"]{1,30}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | head -18 | tr '\n' '·'; }

shot() { N=$((N + 1)); local f="screenshot-offlinebuild-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

bridge() {
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$1" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
}

# The page's own answer: which build it is, what its title says, and the caches it holds. The hook
# writes its answer four seconds after the call, so the read waits for it.
probe() {
  adb logcat -c >/dev/null 2>&1 || true
  bridge '(function(){var m=document.querySelector("meta[name=build]");var k=(window.caches&&caches.keys)?caches.keys():Promise.resolve([]);return k.then(function(list){return JSON.stringify({meta:m?m.content:"none",title:(document.title||"").slice(0,40),caches:list,ctrl:!!(navigator.serviceWorker&&navigator.serviceWorker.controller)});});})()'
  sleep 5
  local line
  line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*hook: runJs result=//')
  [ -n "$line" ] || line=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*hook: runJs answer=//')
  echo "$line"
}

net_on()  { adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true; adb shell svc wifi enable >/dev/null 2>&1 || true; adb shell svc data enable >/dev/null 2>&1 || true; }
net_off() { adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true; adb shell svc wifi disable >/dev/null 2>&1 || true; adb shell svc data disable >/dev/null 2>&1 || true; }

say "=== النسخة اللي جوه الـAPK: هي اللي منشورة دلوقتي؟ ==="
say "  نسخة التطبيق: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 versionName | tr -d '\r')"
say "  اللي جوه الـAPK (assets/site/BUILD): غير مقروء من الجهاز — بيتقارن بره، في تقرير البناء"

adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION >/dev/null 2>&1 || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1 || true

say ""
say "--- ١) أونلاين ---"
net_on
sleep 3
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 30
dump_ui || true
say "  على الشاشة: $(words)"
say "  الصفحة بتقول: $(probe)"
say "  اللوج: $(adb logcat -d 2>/dev/null | grep -F 'page build=' | tail -1 | sed 's/.*page build=//')"
shot "online"

say ""
say "--- ٢) النت اتقفل والتطبيق اتقفل واتفتح تاني ---"
net_off
sleep 3
say "  الطيران: $(adb shell settings get global airplane_mode_on 2>/dev/null | tr -d '\r')"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 32
dump_ui || true
say "  على الشاشة: $(words)"
say "  الصفحة بتقول: $(probe)"
say "  اللوج: $(adb logcat -d 2>/dev/null | grep -E 'offline:|page build=' | tail -3 | tr '\n' ' ')"
shot "offline"

say ""
say "--- ٣) النت رجع ---"
net_on
sleep 2
say "  الطيران: $(adb shell settings get global airplane_mode_on 2>/dev/null | tr -d '\r')"

say ""
say "=== خلاص ==="
say "  الصور: $N"
