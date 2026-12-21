#!/usr/bin/env bash
# Can a person choose another adhan voice with no network, and does it really become the ringing one?
#
# The three extra recordings are inside the APK but the notification channel reads its sound from the
# app's own folder, so bundling alone is not enough: `AdhanVoice.set` has to copy the file out. This
# run cuts the network first, picks a voice the way the page does, and then reads the app's own log
# for the copy and the channel - the two things that have to be true for the adhan to ring offline.
#
# A name that is not bundled is picked last, as a control: it must fail without changing the voice,
# because a choice that cannot be honoured must never silence the adhan.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhanvoices.txt"
N=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

shot() { N=$((N + 1)); local f="screenshot-adhanvoices-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

pick() {
  # `--es adhanVoice` is the same door the page uses: onNewIntent hands the name to AdhanVoice.set.
  adb shell am start -n "$PKG/.MainActivity" --es adhanVoice "$1" >/dev/null 2>&1 || true
  sleep 8
}

say "=== اختيار صوت أذان من غير نت ==="
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true
adb shell pm clear "$PKG" >/dev/null 2>&1 || true
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25
say "  التطبيق فتح: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"

say ""
say "--- ١) النت مقطوع فعلًا ---"
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
sleep 6
say "  طيران: $(adb shell settings get global airplane_mode_on 2>/dev/null | tr -d '\r')"
say "  شبكة نشطة: $(adb shell dumpsys connectivity 2>/dev/null | grep -m1 -iE 'Active default network' | tr -d '\r')"
shot "airplane-on"

say ""
say "--- ٢) اختيار التلاتة واحد ورا التاني، والتطبيق من غير نت ---"
for voice in adhan_makkah_2013.mp3 adhan_makkah_maghrib.mp3 adhan_cc0_beautiful.mp3; do
  say "  › $voice"
  adb logcat -c >/dev/null 2>&1 || true
  pick "$voice"
  adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan" | sed 's/^/    /' | tee -a "$OUT"
done

say ""
say "--- ٣) الملف بقى في مجلد التطبيق؟ ---"
say "  من اللوج (المقاس اللي اتكتب): $(adb logcat -d 2>/dev/null | grep -F 'adhan voice is now' | tail -1 | sed 's/.*RamadanPlusAdhan: //')"
say "  من الـdumpsys: $(adb shell dumpsys notification --noredact 2>/dev/null | grep -iE "adhan_v_|adhan_makkah" | head -4 | tr -d '\r' | tr '\n' ' ')"
say "  ملفات /data (لو الجهاز بيرضي): $(adb shell su 0 ls -l /data/data/$PKG/files/adhan 2>/dev/null | tr -d '\r' | tr '\n' ' ')"

say ""
say "--- ٤) القناة اللي هترن ---"
say "  القنوات: $(adb shell dumpsys notification --noredact 2>/dev/null | grep -oE 'adhan_v_[A-Za-z0-9_]+' | sort -u | tr '\n' ' ')"
say "  صوت القناة: $(adb shell dumpsys notification --noredact 2>/dev/null | grep -A3 'adhan_v_' | grep -iE 'sound|content://' | head -3 | tr -d '\r' | tr '\n' ' ')"

say ""
say "--- ٥) الملفات في مجلد التطبيق والقنوات اللي اتعملت ---"
say "  ملفات files/adhan: $(adb shell su 0 ls -l /data/data/$PKG/files/adhan 2>/dev/null | tr -d '\r' | tr '\n' ' ')"

say ""
say "--- ٦) تحكم: اسم مش موجود — لازم يفشل ومايغيّرش الصوت ---"
adb logcat -c >/dev/null 2>&1 || true
pick "adhan_not_bundled.mp3"
adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan" | sed 's/^/    /' | tee -a "$OUT"
say "  الصوت بعد المحاولة الفاشلة: $(adb shell dumpsys notification --noredact 2>/dev/null | grep -oE 'adhan_v_[A-Za-z0-9_]+' | sort -u | tr '\n' ' ')"

say ""
say "--- ٧) التطبيق لسه شغال والنت رجع ---"
say "  PID: $(adb shell pidof "$PKG" 2>/dev/null | tr -d '\r')"
say "  وقوع: $(adb logcat -d 2>/dev/null | grep -cF 'FATAL EXCEPTION')"
shot "after-pick"
adb shell cmd connectivity airplane-mode disable >/dev/null 2>&1 || true

say ""
say "=== خلاص ==="
say "  الصور: $N"
