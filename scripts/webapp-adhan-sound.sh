#!/usr/bin/env bash
# Does the adhan actually make a sound, for each of the five prayers, and what happens when there is
# nothing to play?
#
# The question is not "did the app build an element" or "did a notification appear". It is whether the
# phone's own sound system was playing at the moment the prayer's adhan rang, and which recording it
# was playing. So every ringing is read from two places at once: the app's own log line for the prayer,
# and `dumpsys audio` at that same moment, which lists the players the sound system has started.
#
# Nothing about the times is faked. The place is moved until the app's own computed prayer is about a
# minute away, so what rings is the app's own schedule, with the screen off and the app closed.
#
# The three cases asked for, one after another:
#   1. each of the five prayers: a sound starts, and it is the chosen file
#   2. the file is gone: what happens (measured, not assumed)
#   3. «من غير صوت»: silence - per prayer, and for the whole app
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhan-sound.txt"
VOICE="adhan_makkah_2013.mp3"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }
N=0
shot() { N=$((N + 1)); local f="screenshot-adhansound-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

LAT="21.4225"

en_of() {
  python3 - "$1" <<'PY'
import sys
ar = {"الفجر": "Fajr", "الظهر": "Dhuhr", "العصر": "Asr", "المغرب": "Maghrib", "العشاء": "Isha"}
print(ar.get(sys.argv[1], sys.argv[1]))
PY
}

device_now_ms() {
  adb shell date +%s 2>/dev/null | tr -d '\r' | awk 'NF { print $1 * 1000; exit }'
}

# Plant a place and hand back the app's own five times for it, as `الفجر@1798...` tokens.
plant() {
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es seedPlaceAt "$LAT,$1" --ez dumpTimes true --ez rearmNow true >/dev/null 2>&1 || true
  sleep 14
  adb logcat -d 2>/dev/null | grep -F "times: " | tail -1 | sed 's/.*times: //'
}

# How far the wanted prayer is from now, in seconds, on the device's own clock.
seconds_to() {
  python3 - "$1" "$2" "$3" <<'PY'
import sys
times, now, want = sys.argv[1], int(sys.argv[2]), sys.argv[3]
DAY = 86400000
for item in times.split():
    if "@" not in item:
        continue
    name, at = item.split("@", 1)
    if name != want:
        continue
    try:
        at = int(at)
    except ValueError:
        print("none")
        break
    while at <= now:
        at += DAY
    print((at - now) // 1000)
    break
else:
    print("none")
PY
}

# The sun crosses a degree of longitude in four minutes, so moving east by (delta - aim)/240 degrees
# brings that prayer to `aim` seconds from now.
shift_lon() {
  python3 - "$1" "$2" "$3" <<'PY'
import sys
lon, delta, aim = float(sys.argv[1]), int(sys.argv[2]), int(sys.argv[3])
lon += (delta - aim) / 240.0
while lon > 180:
    lon -= 360
while lon < -180:
    lon += 360
print(f"{lon:.4f}")
PY
}

# What the sound system was playing at this instant, and what the notification said.
capture() {
  local tag="$1"
  adb shell dumpsys audio > "/tmp/sound-$tag-audio.txt" 2>/dev/null || true
  adb shell dumpsys notification --noredact > "/tmp/sound-$tag-notif.txt" 2>/dev/null || true
  adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan" | tail -16 > "/tmp/sound-$tag-log.txt" || true
}

# Read the three files back and say, in one line each, what they prove.
verdict() {
  local tag="$1" prayer="$2" ring notif_ok started usage volume
  ring=$(grep -F "adhan for $prayer posted" "/tmp/sound-$tag-log.txt" | tail -1)
  notif_ok=$(grep -c -F "حان وقت" "/tmp/sound-$tag-notif.txt" 2>/dev/null || true)
  started=$(grep -cE "state: ?started" "/tmp/sound-$tag-audio.txt" 2>/dev/null || true)
  usage=$(grep -oE "USAGE_(ALARM|NOTIFICATION_EVENT|NOTIFICATION|MEDIA)" "/tmp/sound-$tag-audio.txt" 2>/dev/null | sort -u | tr '\n' ' ')
  volume=$(adb shell cmd media_session volume --stream 5 --get 2>/dev/null | tr -d '\r')
  say "    rang: ${ring:-NO RING LINE}"
  say "    notifications saying «حان وقت»: ${notif_ok:-0}"
  say "    players started, at that moment: ${started:-0}   usages: ${usage:-none}"
  say "    notification volume: ${volume:-unknown}"
  grep -E "state: ?started" "/tmp/sound-$tag-audio.txt" 2>/dev/null | head -4 | sed 's/^ */      /' >> "$OUT"
  if [ "${started:-0}" -eq 0 ]; then
    # The format of this section is Android's, not mine: if nothing matched, the whole block is the
    # evidence, so it goes in rather than a line saying "no sound" that could just be a bad grep.
    say "    (no line matched; the players block as the device printed it:)"
    sed -n '/players:/,/^ *$/p' "/tmp/sound-$tag-audio.txt" 2>/dev/null | head -14 | sed 's/^/      /' >> "$OUT"
  fi
  grep -F "carries content://" "/tmp/sound-$tag-log.txt" 2>/dev/null | tail -1 | sed 's/^/      /' >> "$OUT"
}

say "=== صوت الأذان: هل بيطلع فعلًا من سماعة الجهاز؟ ==="

# The permission a person taps allow on, and the one Android needs before it will ring on time.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell cmd media_session volume --stream 5 --set 15 >/dev/null 2>&1 || true
say "  إذن الإشعارات: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 -o 'POST_NOTIFICATIONS: granted=[a-z]*' | tr -d '\r')"
say "  صوت الإشعارات: $(adb shell cmd media_session volume --stream 5 --get 2>/dev/null | tr -d '\r')"

say ""
say "--- ٠) اختيار ملف أذان، والقناة اللي هترن ---"
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es adhanVoice "$VOICE" >/dev/null 2>&1 || true
sleep 10
grep -F "RamadanPlusAdhan" <(adb logcat -d 2>/dev/null) | grep -E "adhan voice is now|carries content" | sed 's/^/  /' | tee -a "$OUT"

PRAYERS="الفجر الظهر العصر المغرب العشاء"
INDEX=0
for AR in $PRAYERS; do
  INDEX=$((INDEX + 1))
  P=$(en_of "$AR")
  say ""
  say "--- $INDEX) $AR ($P) ---"

  LON="34.3708"
  SECONDS_TO="none"
  for attempt in 1 2 3; do
    TIMES=$(plant "$LON")
    if [ -z "$TIMES" ]; then
      say "  the app printed no times for longitude $LON"
      break
    fi
    NOW=$(device_now_ms)
    SECONDS_TO=$(seconds_to "$TIMES" "$NOW" "$AR")
    say "  attempt $attempt: longitude $LON -> $AR in ${SECONDS_TO}s"
    if [ "$SECONDS_TO" = "none" ]; then
      break
    fi
    if [ "$SECONDS_TO" -ge 40 ] && [ "$SECONDS_TO" -le 150 ]; then
      break
    fi
    LON=$(shift_lon "$LON" "$SECONDS_TO" 75)
  done
  if [ "$SECONDS_TO" = "none" ] || [ -z "${TIMES:-}" ]; then
    say "  $P: the app never printed a time for it, so it cannot be rung from the schedule"
    continue
  fi

  # «من غير صوت» for one prayer, on the page: the phone must stay quiet for it. Asr is the one that
  # carries this case, so the two answers (does it silence, does it still ring) come from one ringing.
  if [ "$P" = "Asr" ]; then
    say "  setting «من غير صوت» for Asr on the page, then ringing it anyway"
    b64=$(printf '%s' "(function(){try{state.adhanSoundByPrayer=state.adhanSoundByPrayer||{};state.adhanSoundByPrayer.Asr='off';saveState();if(window.RPBridge&&RPBridge.pushSchedule)RPBridge.pushSchedule(true);return 'asr-off saved';}catch(e){return 'err:'+e;}})()" | base64 -w0)
    adb logcat -c >/dev/null 2>&1 || true
    adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
    sleep 8
    adb logcat -d 2>/dev/null | grep -F "adhan: the schedule has a place" | tail -1 | sed 's/^/    /' | tee -a "$OUT"
    say "    (that line lists the prayers the phone still arms)"
  fi

  adb shell dumpsys audio > "/tmp/sound-$P-before.txt" 2>/dev/null || true
  say "  players started before the ring: $(grep -cE "state: ?started" "/tmp/sound-$P-before.txt" 2>/dev/null || echo 0)"
  say "  the app's own alarms armed: $(adb shell dumpsys alarm 2>/dev/null | grep -i ramadanplus | grep -cE "adhan|Adhan" | tr -d '\r')"
  say "  app closed, screen off; waiting for $P"
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
  sleep 2
  adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true

  WAITED=0
  RANG=""
  while [ "$WAITED" -lt 240 ]; do
    sleep 5
    WAITED=$((WAITED + 5))
    RANG=$(adb logcat -d 2>/dev/null | grep -F "adhan for $P posted" | tail -1)
    if [ -n "$RANG" ]; then
      break
    fi
  done

  capture "$P"
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  sleep 1
  shot "$P"
  verdict "$P" "$P"

  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  sleep 2
done

say ""
say "--- ٦) الملف ضايع: إيه اللي بيحصل فعلًا ---"
say "  الطريقة: نختار الصوت، الملف بيتنسخ لمجلد التطبيق، وبعدين نمسحه من جوه الجهاز."
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es adhanVoice "$VOICE" >/dev/null 2>&1 || true
sleep 10
FILES=$(adb shell su 0 ls -l "/data/data/$PKG/files/adhan" 2>/dev/null | tr -d '\r' | tr '\n' ' ')
say "  الملفات قبل المسح: ${FILES:-none}"
DELETED=$(adb shell su 0 rm -f "/data/data/$PKG/files/adhan/$VOICE" 2>&1 | tr -d '\r')
AFTER=$(adb shell su 0 ls -l "/data/data/$PKG/files/adhan" 2>/dev/null | tr -d '\r' | tr '\n' ' ')
say "  بعد المسح: ${AFTER:-none} ${DELETED:-}"
adb logcat -c >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --ei adhanInSeconds 40 >/dev/null 2>&1 || true
sleep 55
capture "missing"
adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan" | grep -E "playing the adhan|adhan for Test|channel|voice" | tail -8 | sed 's/^/  /' | tee -a "$OUT"
started=$(grep -cE "state: ?started" /tmp/sound-missing-audio.txt 2>/dev/null || true)
say "  players started at that moment: ${started:-0}"
grep -E "state: ?started" /tmp/sound-missing-audio.txt 2>/dev/null | head -4 | sed 's/^/    /' >> "$OUT"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true

say ""
say "--- ٧) «من غير صوت» للتطبيق كله: لازم مفيش منبه يتسلح ---"
b64=$(printf '%s' "(function(){try{state.adhanSound=false;saveState();if(window.RPBridge&&RPBridge.pushSchedule)RPBridge.pushSchedule(true);return 'adhan off';}catch(e){return 'err:'+e;}})()" | base64 -w0)
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
sleep 12
adb logcat -d 2>/dev/null | grep -F "adhan: the schedule has a place" | tail -1 | sed 's/^/  /' | tee -a "$OUT"
say "  منبهات رمضان بلس المسلّحة: $(adb shell dumpsys alarm 2>/dev/null | grep -ci "ramadanplus" | tr -d '\r')"

say ""
say "--- ٨) وبعد ما نرجّع الصوت: المنبهات ترجع ---"
b64=$(printf '%s' "(function(){try{state.adhanSound=true;state.adhanSoundByPrayer={Fajr:'',Dhuhr:'',Asr:'',Maghrib:'',Isha:''};saveState();if(window.RPBridge&&RPBridge.pushSchedule)RPBridge.pushSchedule(true);return 'adhan on';}catch(e){return 'err:'+e;}})()" | base64 -w0)
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
sleep 12
adb logcat -d 2>/dev/null | grep -F "adhan: the schedule has a place" | tail -1 | sed 's/^/  /' | tee -a "$OUT"
say "  منبهات رمضان بلس المسلّحة: $(adb shell dumpsys alarm 2>/dev/null | grep -ci "ramadanplus" | tr -d '\r')"

say ""
say "=== خلاص ==="
