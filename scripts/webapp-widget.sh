#!/usr/bin/env bash
# The prayer widget: the four shapes a launcher can ask for, in both themes.
#
# The widget is one of the pieces Ahmed asked for by name, and until now nothing had ever looked at
# it. The launcher cannot be driven from a shell, so the app carries a shell-only screen that renders
# the exact RemoteViews the widget host receives - same builder, same times - at the sizes Android
# hands a 2x2, a 4x1, a 4x2 and a 4x4. This photographs both themes and reads the text back, so the
# claim is "these are the words on it" and not "the code builds views".
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-widget.txt"
UI=/tmp/ui-widget.xml
SHOT=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

shot() {
  SHOT=$((SHOT + 1))
  local f="screenshot-widget-$(printf %02d "$SHOT")-$1.png"
  adb exec-out screencap -p > "$f" 2>/dev/null || true
  say "  frame: $f"
}

# Every word the widget put on screen, in order.
words() {
  adb shell rm -f /sdcard/ui-widget.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui-widget.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui-widget.xml 2>/dev/null > "$UI" || true
  grep -oE 'text="[^"]{1,40}"' "$UI" 2>/dev/null | sed 's/^text="//; s/"$//' | tr '\n' '·'
}

# The app's own times, so the widget's numbers can be compared with the screen the person reads.
app_times() {
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 \
    "$(printf '%s' "(function(){try{var t=(state.times||state.prayerTimes||null);return t?JSON.stringify(t):'no-times-in-state';}catch(e){return 'ERR '+e.message;}})()" | base64 -w0)" \
    >/dev/null 2>&1 || true
  sleep 6
  adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*result=//' | tr -d '\r'
}

say "=== ودجت الصلاة: أربع أشكال × نايت ونهار ==="
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
# The preview screen is not exported, and should not be: another app has no business photographing
# this person's prayer times. The app forwards the extra from its own activity instead, which is how
# the first attempt at this run photographed a permission dialog over the home screen.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
# The launcher itself threw an ANR dialog over the first two runs and its grey scrim dimmed the whole
# frame, which is a picture of a dialog rather than a picture of the widget.
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true

say ""
say "  مواقيت التطبيق نفسه: $(app_times)"

say ""
say "=== [1] نايت ==="
adb shell am start -n "$PKG/.MainActivity" --ez widgetPreview true --es widgetTheme night >/dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" --ez widgetPreview true --es widgetTheme night >/dev/null 2>&1 || true
sleep 3
say "  على الشاشة: $(words)"
shot "night"

say ""
say "=== [1ب] التقويم اللي التطبيق بيقرا منه، واللي الويب فيو بيقرا منه ==="
say "  لوج الودجت (التاريخ): $(adb logcat -d 2>/dev/null | grep -F "RamadanPlusWidget: date" | tail -1 | sed 's/.*RamadanPlusWidget: //' | tr -d '\r')"
say "  سطر التطبيق (times-page): $(adb logcat -d 2>/dev/null | grep -F "times-page:" | tail -1 | sed 's/.*times-page: //' | tr -d '\r')"
say "  لوج الودجت (الأوقات الخمسة): $(adb logcat -d 2>/dev/null | grep -F "RamadanPlusWidget: times" | tail -1 | sed 's/.*RamadanPlusWidget: //' | tr -d '\r')"

# The same question to the WebView's own ICU, so a wrong day can be blamed on the right side.
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 \
  "$(printf '%s' "(function(){try{return new Intl.DateTimeFormat('ar-SA-u-ca-islamic-umalqura',{day:'numeric',month:'long',year:'numeric'}).format(new Date());}catch(e){return 'ERR '+e.message;}})()" | base64 -w0)" \
  >/dev/null 2>&1 || true
sleep 6
say "  الويب فيو بيقول: $(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*result=//' | tr -d '\r')"

# The page's own five times, asked in the same run: the widget computes them natively, the page
# computes them itself, and the only way to know whether the two agree is to print both.
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 \
  "$(printf '%s' "(function(){try{var a=window.RamadanApp;var t=state.times||{};var at=t.at||{};var keys=Object.keys(at);var bad=keys.filter(function(k){return typeof at[k]!=='number'||!isFinite(at[k]);});var out={shim:typeof a,schedule:typeof (a&&a.getSchedule),source:t.source||'',asr:(t.today&&t.today.Asr)||'',atAsr:at.Asr||null,atFajr:at.Fajr||null,atCount:keys.length,atBad:bad.length};out.atSample=keys.slice(0,3).map(function(k){return k+'='+at[k];}).join(' ');if(bad.length){out.atBadKeys=bad.join(',');}if(a&&typeof a.getSchedule==='function'){try{var r=a.getSchedule();out.raw=typeof r==='string'?r.slice(0,90):JSON.stringify(r).slice(0,120);}catch(e){out.raw='ERR '+e.message;}}return JSON.stringify(out);}catch(e){return 'ERR '+e.message;}})()" | base64 -w0)" \
  >/dev/null 2>&1 || true
sleep 6
say "  أوقات الصفحة: $(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*result=//' | tr -d '\r')"

say ""
say "=== [2] نهار ==="
adb shell am start -n "$PKG/.MainActivity" --ez widgetPreview true --es widgetTheme day >/dev/null 2>&1 || true
sleep 4
say "  على الشاشة: $(words)"
shot "day"

say ""
say "=== خلاص ==="
say "  عدد الصور: $SHOT"
