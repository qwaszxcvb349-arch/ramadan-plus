#!/usr/bin/env bash
# The two things 2.1.69 left unproven, measured on the phone.
#
# 1) «من غير صوت» for the whole app. The count of armed adhan alarms is the proof: the app arms
#    thirty-odd of them with the adhan on, and it has to arm none with it off. Then the phone is left
#    alone for three minutes with the app closed to show nothing rings.
#
# 2) «ملف من جهازك» with a real recording. The first run used a blob the page fetched into 61 KB, so it
#    proved the pipe and nothing about the recording. This one fetches the site's own 2.2 MB file, then
#    compares the copy on the phone with the file the site serves - same size, same sha256 - and rings
#    the prayer from it, twice: through the channel, and through the service that names the URI it
#    plays.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhan-off-own.txt"
SITE="https://ramadan-plus.hmoo-al-king.workers.dev"
FILE="sounds/adhan_makkah_2013.mp3"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }
N=0
shot() { N=$((N + 1)); local f="screenshot-adhanoff-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

set_js() {
  local js="$1" b64
  b64=$(printf '%s' "$js" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  sleep 10
  adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*result=//'
}

open_and_settle() {
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  sleep 2
  adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
  sleep 22
}

say "=== الحاجتين اللي ٢.١.٦٩ سابهم مش متحققين ==="
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell cmd media_session volume --stream 5 --set 15 >/dev/null 2>&1 || true

say ""
say "--- ١) «من غير صوت» للتطبيق كله ---"
open_and_settle
armed_adhan() {
  # Only real alarm entries: an `Alarm{` line for this package, whose own tag lines name the adhan
  # receiver. The same tag also appears in dumpsys alarm's statistics section, where it says nothing
  # about what is set - counting those lines was why five stats lines read as five armed alarms.
  adb shell dumpsys alarm 2>/dev/null | tr -d '\r' | awk '
    /Alarm\{/ { win = 4; pkg = ($0 ~ /com\.ramadanplus\.web/); next }
    win > 0 && pkg && /AdhanReceiver/ { count++; win = 0; next }
    win > 0 { win-- }
    END { print count + 0 }'
}
BEFORE=$(armed_adhan)
say "  منبهات أذان مسلّحة قبل: ${BEFORE:-0}"
say "  سطر الجدول قبل: $(adb logcat -d 2>/dev/null | grep -F 'adhan: the schedule has a place' | tail -1 | sed 's/.*RamadanPlusApp: //')"

say "  بنقفل الصوت من الصفحة"
ANSWER=$(set_js "(function(){try{if(typeof state!=='object'||!state){return 'no page yet';}
  state.adhanSound=false;saveState();
  if(window.RPBridge&&RPBridge.pushSchedule){RPBridge.pushSchedule(true);}
  return 'adhanSound=false saved';}catch(e){return 'err:'+e;}})()")
say "  الرد: ${ANSWER:-NO ANSWER}"
sleep 8
LINE=$(adb logcat -d 2>/dev/null | grep -F "adhan: the schedule has a place" | tail -1 | sed 's/.*RamadanPlusApp: //')
say "  سطر الجدول بعد: ${LINE:-NONE}"
case "$LINE" in
  *"adhan=false"*) say "  ✓ الغلاف استلم adhan=false" ;;
  "") say "  ✗ مفيش سطر جدول بعد التغيير، فالغلاف ماوصلوش حاجة" ;;
  *) say "  ✗ الغلاف استلم حاجة تانية" ;;
esac

# A forced re-arm is what turns the switch into alarms or into none.
adb shell am start -n "$PKG/.MainActivity" --ez rearmNow true >/dev/null 2>&1 || true
sleep 12
AFTER=$(armed_adhan)
say "  منبهات أذان مسلّحة بعد: ${AFTER:-0}"
if [ "${AFTER:-0}" -gt 0 ]; then
  adb shell dumpsys alarm 2>/dev/null | tr -d '\r' | grep -A 2 "Alarm{.*com.ramadanplus.web" | head -12 | sed 's/^/    /' >> "$OUT"
fi
adb logcat -d 2>/dev/null | grep -E "rearm: the adhan is off|rearm: [0-9]+ adhan alarms" | tail -2 | sed 's/^/    /' | tee -a "$OUT"

say "  التطبيق مقفول والشاشة مقفولة ٣ دقايق: مفيش رن"
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
sleep 180
RANGED=$(adb logcat -d 2>/dev/null | grep -cE "adhan for [A-Za-z]+ posted|rings on" || true)
say "  أسطر رن في الـ٣ دقايق: ${RANGED:-0}"
STILL=$(armed_adhan)
say "  منبهات أذان مسلّحة بعد الـ٣ دقايق: ${STILL:-0}"
if [ "${STILL:-0}" -gt 0 ]; then
  say "  السطور اللي فضلت (عشان نعرف هي أذان ولا تنبيه قبل الأذان ولا إقامة):"
  adb shell dumpsys alarm 2>/dev/null | tr -d '\r' | grep -A 2 "Alarm{.*com.ramadanplus.web" | head -12 | sed 's/^/    /' >> "$OUT"
fi
if [ "${AFTER:-0}" -eq 0 ] && [ "${STILL:-0}" -eq 0 ] && [ "${RANGED:-0}" -eq 0 ]; then
  say "  ✓ صفر منبهات وصفر رن"
else
  say "  ✗ لسه فيه منبهات أو رن"
fi
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
shot "off"

say "  وبنرجّع الصوت: لازم المنبهات ترجع"
open_and_settle
ANSWER=$(set_js "(function(){try{if(typeof state!=='object'||!state){return 'no page yet';}
  state.adhanSound=true;saveState();
  if(window.RPBridge&&RPBridge.pushSchedule){RPBridge.pushSchedule(true);}
  return 'adhanSound=true saved';}catch(e){return 'err:'+e;}})()")
say "  الرد: ${ANSWER:-NO ANSWER}"
sleep 8
say "  سطر الجدول: $(adb logcat -d 2>/dev/null | grep -F 'adhan: the schedule has a place' | tail -1 | sed 's/.*RamadanPlusApp: //')"
adb shell am start -n "$PKG/.MainActivity" --ez rearmNow true >/dev/null 2>&1 || true
sleep 12
BACK=$(armed_adhan)
adb shell am start -n "$PKG/.MainActivity" --ez rearmNow true >/dev/null 2>&1 || true
sleep 12
BACK=$(armed_adhan)
say "  منبهات أذان بعد الرجوع: ${BACK:-0}"

say ""
say "--- ٢) «ملف من جهازك» بملف حقيقي ٢.٢ ميجا ---"
open_and_settle
say "  حجم الملف اللي الموقع بيقدّمه: $(curl -s -o /tmp/site-adhan.mp3 "$SITE/$FILE" && stat -c %s /tmp/site-adhan.mp3) بايت، sha256 $(sha256sum /tmp/site-adhan.mp3 | cut -d' ' -f1)"

# The page fetches the site's own file, reports what it got, and saves it the way a person's pick does.
ANSWER=$(set_js "(function(){try{
  if(!window.RPAdhanFile||!RPAdhanFile.set){return 'no RPAdhanFile';}
  window.__rpFetch='start';window.__rpBlobSize=-1;
  fetch('$SITE/$FILE',{cache:'no-store'}).then(function(r){
    window.__rpFetch=r.status+':'+r.ok;return r.blob();
  }).then(function(b){
    window.__rpBlobSize=b.size;
    var f=new File([b],'mine.mp3',{type:'audio/mpeg'});
    return RPAdhanFile.set('Isha', f);
  }).then(function(ok){window.__rpPick='set:'+ok;}).catch(function(e){window.__rpPick='err:'+e;});
  return 'started';}catch(e){return 'err:'+e;}})()")
say "  بدء التحميل: ${ANSWER:-NO ANSWER}"
sleep 14
say "  الرد من الموقع: $(set_js "(function(){try{return String(window.__rpFetch)+' size='+String(window.__rpBlobSize)+' pick='+String(window.__rpPick);}catch(e){return 'err:'+e;}})()")"

ANSWER=$(set_js "(function(){try{if(typeof state!=='object'||!state){return 'no page yet';}
  state.adhanSoundByPrayer=state.adhanSoundByPrayer||{};
  state.adhanSoundByPrayer['Isha']='file';saveState();
  if(window.RPBridge&&RPBridge.pushSchedule){RPBridge.pushSchedule(true);}
  return 'isha=file';}catch(e){return 'err:'+e;}})()")
say "  الاختيار: ${ANSWER:-NO ANSWER}"
sleep 14
adb logcat -d 2>/dev/null | grep -F "own recording for Isha" | tail -3 | sed 's/^/  /' | tee -a "$OUT"
adb logcat -d 2>/dev/null | grep -F "per prayer sounds from the page" | tail -1 | sed 's/.*RamadanPlusApp: //' | tee -a "$OUT"

ON_PHONE=$(adb shell su 0 ls -l "/data/data/$PKG/files/adhan/user_Isha.mp3" 2>/dev/null | tr -d '\r')
say "  الملف على الجهاز: ${ON_PHONE:-none}"
PHONE_SIZE=$(adb shell su 0 stat -c %s "/data/data/$PKG/files/adhan/user_Isha.mp3" 2>/dev/null | tr -d '\r')
PHONE_SHA=$(adb shell su 0 sha256sum "/data/data/$PKG/files/adhan/user_Isha.mp3" 2>/dev/null | tr -d '\r' | cut -d' ' -f1)
SITE_SHA=$(sha256sum /tmp/site-adhan.mp3 | cut -d' ' -f1)
SITE_SIZE=$(stat -c %s /tmp/site-adhan.mp3)
say "  حجم على الجهاز: ${PHONE_SIZE:-?} · حجم الموقع: ${SITE_SIZE}"
say "  sha على الجهاز: ${PHONE_SHA:-?}"
say "  sha الموقع:     ${SITE_SHA}"
if [ "${PHONE_SHA:-x}" = "${SITE_SHA:-y}" ] && [ "${PHONE_SIZE:-0}" = "${SITE_SIZE:-1}" ]; then
  say "  ✓ نفس الملف بالبايت"
else
  say "  ✗ الملف اللي على الجهاز مش نفس ملف الموقع"
fi

# The ring through the channel, then through the service that says which URI it plays.
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 40 --es prayer Isha >/dev/null 2>&1 || true
sleep 8
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
WAITED=0
while [ "$WAITED" -lt 100 ]; do
  sleep 5
  WAITED=$((WAITED + 5))
  if adb logcat -d 2>/dev/null | grep -qF "adhan for Isha rings on"; then break; fi
done
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell dumpsys audio > /tmp/own-channel-audio.txt 2>/dev/null || true
sleep 6
adb shell dumpsys audio > /tmp/own-channel-audio2.txt 2>/dev/null || true
say "  رنّت على: $(adb logcat -d 2>/dev/null | grep -F 'adhan for Isha rings on' | tail -1 | sed 's/.*RamadanPlusAdhan: //')"
say "  players رن: $(grep -E "state: ?started" /tmp/own-channel-audio.txt /tmp/own-channel-audio2.txt 2>/dev/null | grep -cE "USAGE_NOTIFICATION_EVENT|USAGE_NOTIFICATION|USAGE_ALARM" || echo 0)"
shot "own-channel"

say "  وبعدين من غير إذن إشعارات، عشان الخدمة تقول الملف اللي بتشغّله بنفسها:"
adb shell pm revoke "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 35 --es prayer Isha >/dev/null 2>&1 || true
sleep 6
adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
sleep 2
adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
WAITED=0
while [ "$WAITED" -lt 100 ]; do
  sleep 5
  WAITED=$((WAITED + 5))
  if adb logcat -d 2>/dev/null | grep -qF "playing the adhan for Isha"; then break; fi
done
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell dumpsys audio > /tmp/own-service-audio.txt 2>/dev/null || true
sleep 6
adb shell dumpsys audio > /tmp/own-service-audio2.txt 2>/dev/null || true
say "  سطر الخدمة: $(adb logcat -d 2>/dev/null | grep -F 'playing the adhan for Isha' | tail -1 | sed 's/.*RamadanPlusAdhan: //')"
say "  players رن: $(grep -E "state: ?started" /tmp/own-service-audio.txt /tmp/own-service-audio2.txt 2>/dev/null | grep -cE "USAGE_NOTIFICATION_EVENT|USAGE_NOTIFICATION|USAGE_ALARM" || echo 0)"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
shot "own-service"

say ""
say "=== خلاص ==="
