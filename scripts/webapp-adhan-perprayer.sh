#!/usr/bin/env bash
# A different adhan for each prayer, on the phone, with the app closed.
#
# The page has offered one recording per prayer for a while; the phone rang one voice for all five.
# This is the run that would have caught it: every prayer is given a different choice - a named
# recording, a second named recording, «من غير صوت», a third recording, and a recording from the
# person's own phone - and then each one is rung at its own computed time. What proves it is the app's
# own line naming the prayer, the channel and the choice, plus the sound system's own list of players
# at that instant, plus the channel's sound as the notification service has it.
#
# Two answers are failures, not noise: a silent prayer that made a sound, and a prayer whose own file
# is missing that rang something else instead.
set -uo pipefail
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-adhan-perprayer.txt"
VOICE="adhan_makkah_2013.mp3"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }
N=0
shot() { N=$((N + 1)); local f="screenshot-adhanper-$(printf %02d "$N")-$1.png"; adb exec-out screencap -p > "$f" 2>/dev/null || true; say "  frame: $f"; }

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
    # No day is added on purpose. An instant that is already past is a negative number, and a
    # negative shift moves the place west until that prayer is still ahead today - which is the only
    # thing the app will arm. Adding a day made the script wait for a prayer that was 24 hours off.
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
  # A second look a few seconds later: the first run caught one prayer's player still idle at the
  # instant its notification appeared, which says nothing about whether it then played.
  sleep 7
  adb shell dumpsys audio > "/tmp/sound-$tag-audio2.txt" 2>/dev/null || true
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


say "=== أذان لكل صلاة: كل صلاة بصوت مختلف، على التليفون ==="

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true
adb shell cmd media_session volume --stream 5 --set 15 >/dev/null 2>&1 || true
say "  إذن الإشعارات: $(adb shell dumpsys package "$PKG" 2>/dev/null | grep -m1 -o 'POST_NOTIFICATIONS: granted=[a-z]*' | tr -d '\r')"

# What each prayer is given. The channel the app must ring on is derived from the same choice.
assign_for() {
  case "$1" in
    الفجر) echo "adhan_default.mp3" ;;
    الظهر) echo "adhan_makkah_maghrib.mp3" ;;
    العصر) echo "off" ;;
    المغرب) echo "adhan_cc0_beautiful.mp3" ;;
    العشاء) echo "file" ;;
  esac
}
expected_channel_for() {
  case "$1" in
    الفجر) echo "adhan_v_adhan_default_mp3" ;;
    الظهر) echo "adhan_v_adhan_makkah_maghrib_mp3" ;;
    العصر) echo "adhan_silent" ;;
    المغرب) echo "adhan_v_adhan_cc0_beautiful_mp3" ;;
    العشاء) echo "adhan_v_user_Isha_mp3" ;;
  esac
}
expected_choice_for() {
  case "$1" in
    العصر) echo "SILENT" ;;
    العشاء) echo "OWN" ;;
    *) echo "NAMED" ;;
  esac
}

# The page's own storage for a recording from the phone: a blob, saved the way the person's pick
# saves it, then the same key the page writes when a file is chosen.
say ""
say "--- ٠) «ملف من جهازك» للعشاء: نبني الملف في الصفحة زي ما اختيار المستخدم بيعمله ---"
b64=$(printf '%s' "(function(){try{
  if(!window.RPAdhanFile||!RPAdhanFile.set){return 'no RPAdhanFile';}
  fetch('sounds/adhan_makkah_2013.mp3').then(function(r){return r.blob();}).then(function(b){
    var f=new File([b],'mine.mp3',{type:'audio/mpeg'});
    return RPAdhanFile.set('Isha', f);
  }).then(function(ok){ window.__rpPick='set:'+ok; }).catch(function(e){ window.__rpPick='err:'+e; });
  return 'started';}catch(e){return 'err:'+e;}})()" | base64 -w0)
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
sleep 12
adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/^/  /' | tee -a "$OUT"

PRAYERS="الفجر الظهر العصر المغرب العشاء"
INDEX=0
for AR in $PRAYERS; do
  INDEX=$((INDEX + 1))
  P=$(en_of "$AR")
  VALUE=$(assign_for "$AR")
  WANT_CHANNEL=$(expected_channel_for "$AR")
  WANT_CHOICE=$(expected_choice_for "$AR")
  say ""
  say "--- $INDEX) $AR ($P) = $VALUE ---"

  # The choice, made on the page while the app is open: no restart, the next push carries it. The
  # first run of this script lost four of the five choices because the script was run against an app
  # that had just been force-stopped, so the page was still loading and `state` did not exist yet.
  # The page is given time to be there, and the wrapper's own reading is what confirms it landed.
  LANDED=""
  for setting in 1 2 3; do
    adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
    sleep 18
    b64=$(printf '%s' "(function(){try{if(typeof state!=='object'||!state){return 'no page yet';}
      state.adhanSoundByPrayer=state.adhanSoundByPrayer||{};
      state.adhanSoundByPrayer['$P']='$VALUE';saveState();
      if(window.RPBridge&&RPBridge.pushSchedule){RPBridge.pushSchedule(true);}
      return 'set $P=$VALUE';}catch(e){return 'err:'+e;}})()" | base64 -w0)
    adb logcat -c >/dev/null 2>&1 || true
    adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
    sleep 12
    say "  setting attempt $setting: $(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*result=//')"
    LINE=$(adb logcat -d 2>/dev/null | grep -F "per prayer sounds from the page" | tail -1)
    say "  $(echo "$LINE" | sed 's/.*RamadanPlusApp: //')"
    case "$LINE" in
      *"$P=$WANT_CHOICE"*) LANDED="yes"; break ;;
    esac
  done
  if [ -z "$LANDED" ]; then
    say "  ✗ the choice for $P never reached the wrapper, so this prayer cannot be judged"
    adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
    continue
  fi
  adb logcat -d 2>/dev/null | grep -F "own recording for" | tail -2 | sed 's/^/  /' | tee -a "$OUT"

  # The prayer, at its own computed time, with the app closed and the screen off.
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

  say "  times the app computed: ${TIMES}"
  say "  the app's alarm entries naming $P:"
  adb shell dumpsys alarm 2>/dev/null | grep -iE "ramadanplus" | grep -i "$P" | head -4 | sed 's/^/    /' >> "$OUT"
  adb shell dumpsys audio > "/tmp/per-$P-before.txt" 2>/dev/null || true
  say "  players started before the ring: $(grep -cE "state: ?started" "/tmp/per-$P-before.txt" 2>/dev/null || echo 0)"
  say "  app closed, screen off; waiting for $P"
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
  sleep 2
  adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true

  RANG=""
  for chance in 1 2; do
    WAITED=0
    while [ "$WAITED" -lt 200 ]; do
      sleep 5
      WAITED=$((WAITED + 5))
      RANG=$(adb logcat -d 2>/dev/null | grep -F "adhan for $P rings on" | tail -1)
      if [ -n "$RANG" ]; then
        break
      fi
    done
    if [ -n "$RANG" ] || [ "$chance" -eq 2 ]; then
      break
    fi
    # One planting can land with the prayer's instant already behind the arming, and then nothing is
    # set for it at all. A second planting, with the app open again, gives it a fresh chance.
    say "  $P did not ring on the first planting; planting again"
    adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
    adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
    LON="34.3708"
    SECONDS_TO="none"
    for attempt in 1 2 3; do
      TIMES=$(plant "$LON")
      if [ -z "$TIMES" ]; then break; fi
      NOW=$(device_now_ms)
      SECONDS_TO=$(seconds_to "$TIMES" "$NOW" "$AR")
      say "  attempt $attempt: longitude $LON -> $AR in ${SECONDS_TO}s"
      if [ "$SECONDS_TO" = "none" ]; then break; fi
      if [ "$SECONDS_TO" -ge 40 ] && [ "$SECONDS_TO" -le 150 ]; then break; fi
      LON=$(shift_lon "$LON" "$SECONDS_TO" 75)
    done
    if [ "$SECONDS_TO" = "none" ]; then break; fi
    adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
    sleep 2
    adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
  done

  capture "$P"
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  sleep 1
  shot "$P"

  # The verdict, from the app's line and from the sound system, not from either alone.
  RING_LINE=$(grep -F "adhan for $P rings on" "/tmp/sound-$P-log.txt" | tail -1)
  say "  rang: ${RING_LINE:-NO RING LINE}"
  case "$RING_LINE" in
    *"rings on $WANT_CHANNEL (choice=$WANT_CHOICE)"*) say "  ✓ $P rang on its own channel ($WANT_CHANNEL) with choice $WANT_CHOICE" ;;
    "") say "  ✗ $P never rang" ;;
    *) say "  ✗ $P rang on the wrong channel or with the wrong choice (wanted $WANT_CHANNEL / $WANT_CHOICE)" ;;
  esac
  say "  channel as the notification service has it:"
  grep -oE "$WANT_CHANNEL[^]]*sound=[^ ]*" "/tmp/sound-$P-notif.txt" 2>/dev/null | head -1 | sed 's/^/    /' >> "$OUT"
  STARTED=$(grep -cE "state: ?started" "/tmp/sound-$P-audio.txt" 2>/dev/null || true)
  LATER=$(grep -cE "state: ?started" "/tmp/sound-$P-audio2.txt" 2>/dev/null || true)
  say "  players started at that moment: ${STARTED:-0}, seven seconds later: ${LATER:-0}"
  grep -E "state: ?started" "/tmp/sound-$P-audio.txt" "/tmp/sound-$P-audio2.txt" 2>/dev/null | head -4 | sed 's/^/    /' >> "$OUT"
  if [ "${LATER:-0}" -gt "${STARTED:-0}" ]; then STARTED="$LATER"; fi
  RANG_PLAYERS=$(grep -E "state: ?started" "/tmp/sound-$P-audio.txt" "/tmp/sound-$P-audio2.txt" 2>/dev/null | grep -cE "USAGE_NOTIFICATION_EVENT|USAGE_NOTIFICATION|USAGE_ALARM" || true)
  say "  started players that are a ring (notification or alarm): ${RANG_PLAYERS:-0}"
  if [ "$WANT_CHOICE" = "SILENT" ]; then
    if [ "${RANG_PLAYERS:-0}" -eq 0 ]; then
      say "  ✓ $P stayed quiet, as asked (the channel's sound is null and no ring player started)"
    else
      say "  ✗ $P was supposed to stay quiet and a ring was playing"
    fi
  else
    if [ "${STARTED:-0}" -gt 0 ]; then
      say "  ✓ $P made a sound"
    else
      say "  ✗ $P made no sound"
      sed -n '/players:/,/^ *$/p' "/tmp/sound-$P-audio.txt" 2>/dev/null | head -12 | sed 's/^/    /' >> "$OUT"
    fi
  fi

  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  sleep 2
done

say ""
say "--- ٦) الملف ضايع لصلاة اختارت ملفها: لازم تسكت، مش ترجع للصوت العام ---"
say "  العشاء مختارة «ملف من جهازك»، والملف اللي التطبيق نسخه بيتشال من الجهاز."
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 18
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "(function(){try{if(typeof state!=='object'||!state){return 'no page yet';}state.adhanSoundByPrayer=state.adhanSoundByPrayer||{};state.adhanSoundByPrayer['Isha']='file';saveState();if(window.RPBridge&&RPBridge.pushSchedule){RPBridge.pushSchedule(true);}return 'isha=file';}catch(e){return 'err:'+e;}})()" | base64 -w0)" >/dev/null 2>&1 || true
sleep 14
say "  setting: $(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*result=//')"
adb logcat -d 2>/dev/null | grep -F "own recording for Isha" | tail -2 | sed 's/^/  /' | tee -a "$OUT"
adb logcat -d 2>/dev/null | grep -F "per prayer sounds from the page" | tail -1 | sed 's/.*RamadanPlusApp: //' | tee -a "$OUT"
say "  ملفات الأذان على الجهاز: $(adb shell su 0 ls -l "/data/data/$PKG/files/adhan" 2>/dev/null | tr -d '\r' | tr '\n' ' ')"
say "  وبنمسح نسخة الصفحة كمان، لأن الغلاف بيرجّع نسخته من الصفحة وده سلوكه الصح."
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "(function(){try{if(!window.RPAdhanFile||!RPAdhanFile.clear){return 'no RPAdhanFile';}RPAdhanFile.clear('Isha').then(function(ok){window.__rpCleared=ok;}).catch(function(e){window.__rpCleared='err';});return 'clearing';}catch(e){return 'err:'+e;}})()" | base64 -w0)" >/dev/null 2>&1 || true
sleep 10
say "  clear answer: $(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*result=//')"
adb shell su 0 rm -f "/data/data/$PKG/files/adhan/user_Isha.mp3" >/dev/null 2>&1 || true
say "  بعد المسح: $(adb shell su 0 ls -l "/data/data/$PKG/files/adhan" 2>/dev/null | tr -d '\r' | tr '\n' ' ')"

LON="34.3708"
SECONDS_TO="none"
for attempt in 1 2 3; do
  TIMES=$(plant "$LON")
  if [ -z "$TIMES" ]; then break; fi
  NOW=$(device_now_ms)
  SECONDS_TO=$(seconds_to "$TIMES" "$NOW" "العشاء")
  say "  attempt $attempt: longitude $LON -> العشاء in ${SECONDS_TO}s"
  if [ "$SECONDS_TO" = "none" ]; then break; fi
  if [ "$SECONDS_TO" -ge 40 ] && [ "$SECONDS_TO" -le 150 ]; then break; fi
  LON=$(shift_lon "$LON" "$SECONDS_TO" 75)
done
if [ "$SECONDS_TO" != "none" ]; then
  adb shell dumpsys audio > /tmp/per-missing-before.txt 2>/dev/null || true
  say "  players started before the ring: $(grep -cE "state: ?started" /tmp/per-missing-before.txt 2>/dev/null || echo 0)"
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
  sleep 2
  adb shell input keyevent KEYCODE_SLEEP >/dev/null 2>&1 || true
  WAITED=0
  RANG=""
  while [ "$WAITED" -lt 240 ]; do
    sleep 5
    WAITED=$((WAITED + 5))
    RANG=$(adb logcat -d 2>/dev/null | grep -F "adhan for Isha rings on" | tail -1)
    if [ -n "$RANG" ]; then break; fi
  done
  adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
  sleep 1
  adb shell dumpsys audio > /tmp/per-missing-audio.txt 2>/dev/null || true
  adb logcat -d 2>/dev/null | grep -E "RamadanPlusAdhan" | tail -6 | sed 's/^/  /' | tee -a "$OUT"
  STARTED=$(grep -cE "state: ?started" /tmp/per-missing-audio.txt 2>/dev/null || true)
  RING_PLAYERS=$(grep -E "state: ?started" /tmp/per-missing-audio.txt 2>/dev/null | grep -cE "USAGE_NOTIFICATION_EVENT|USAGE_NOTIFICATION|USAGE_ALARM" || true)
  say "  players started at that moment: ${STARTED:-0}, of which a ring: ${RING_PLAYERS:-0}"
  case "$RANG" in
    *"adhan_silent (choice=MISSING)"*)
      if [ "${RING_PLAYERS:-0}" -eq 0 ]; then say "  ✓ العشاء سكتت لأن ملفها مش موجود، ومرجعتش لصوت عام"
      else say "  ✗ العشاء كان المفروض تسكت وفي رن كان شغال"; fi ;;
    "") say "  ✗ العشاء ما رنّتش خالص، فالحالة مش مقاسة" ;;
    *) say "  ✗ العشاء رنّت على قناة تانية: $RANG" ;;
  esac
fi
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true

say "=== خلاص ==="
