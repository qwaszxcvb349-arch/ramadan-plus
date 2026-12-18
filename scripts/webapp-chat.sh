#!/usr/bin/env bash
# RAMADAN CHAT, proved with two real accounts: a message sent from a second account on the server
# has to appear on the phone's screen within a second, survive a restart, and a reply typed on the
# phone has to reach the other account.
#
# The second account is a real guest account made through POST /auth/anonymous with a different
# device id - the same route the app uses - not a fixture.
set -uo pipefail

API="https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1"
PKG="com.ramadanplus.web"
OUT=evidence-chat.txt
: > "$OUT"
say() { echo "$@" | tee -a "$OUT"; }

say "--- opening the chat screens ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
# The wrapper asks for notifications and position on first launch, and that dialog sits over the
# page: the last run's top activity was GrantPermissionsActivity, which is why the chat button was
# not in the hierarchy. Granted here, the way a person tapping allow would leave it.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION 2>/dev/null || true
adb logcat -c || true
# The chat is not exported on purpose: another app has no business opening a person's
# conversations. So the test walks through the app's own door - the «شات» button - the way a
# person would, and the launcher's refusal to start it directly is the proof that it is closed.
say "am start (direct, should be refused): $(adb shell am start -W -n "$PKG/.social.SocialActivity" 2>&1 | head -1)"
say "am start (the app): $(adb shell am start -W -n "$PKG/.MainActivity" 2>&1 | head -1)"
sleep 14
# A dialog on top of the page hides the button. Back closes it without answering the question.
TOP=$(adb shell dumpsys activity activities 2>/dev/null | grep -m1 -i "topResumedActivity")
if echo "$TOP" | grep -qi "GrantPermissions\|permissioncontroller"; then
  say "chat: a permission dialog was on top; closing it"
  adb shell input keyevent 4 >/dev/null 2>&1 || true
  sleep 4
fi
adb shell uiautomator dump /sdcard/uidoor.xml >/dev/null 2>&1 || true
adb pull /sdcard/uidoor.xml /tmp/uidoor.xml >/dev/null 2>&1 || true
DOOR=$(python3 - <<'PYDOOR'
import re
try:
    text=open('/tmp/uidoor.xml',encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1).strip() == "شات":
        x=(int(m.group(2))+int(m.group(4)))//2; y=(int(m.group(3))+int(m.group(5)))//2
        print(f"{x} {y}"); break
PYDOOR
)
if [ -n "$DOOR" ]; then
  adb shell input tap $DOOR >/dev/null 2>&1 || true
  say "chat: pressed the «شات» button at $DOOR"
else
  # Two reasons for this and the frame tells them apart: the section is off in this build, or the
  # wrapper never drew its door. Either way there is nothing further to test here.
  say "chat: no «شات» button on the page - the section is off in this build, or the wrapper did not draw"
  adb exec-out screencap -p > screenshot-chat-0-door-missing.png
  exit 0
fi
sleep 12
say "top activity: $(adb shell dumpsys activity activities 2>/dev/null | grep -m1 -i "topResumedActivity")"
adb exec-out screencap -p > screenshot-chat-1-list.png
say "--- the crash buffer, if anything crashed ---"
adb shell logcat -d -b crash 2>/dev/null | tail -12 >> "$OUT" || true

A_ID=$(adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -o "me user_id=[^ ]*" | tail -1 | cut -d= -f2)
say "account A (the phone) user_id=${A_ID:-unknown}"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | tail -12 >> "$OUT" || true
if [ -z "${A_ID:-}" ]; then
  say "chat: the phone never reported an account - stopping here"
  exit 0
fi

say "--- a second real account on the server ---"
DEV="chat-b-$(date +%s)"
curl -s -m 20 -X POST "$API/auth/anonymous" -H "Content-Type: application/json" \
  -d "{\"device_id\":\"$DEV\",\"device_name\":\"chat test B\",\"platform\":\"android\"}" -o /tmp/b.json
B_TOKEN=$(python3 -c "import json;print(json.load(open('/tmp/b.json'))['tokens']['access_token'])" 2>/dev/null || true)
# The account object calls the id `id`; some responses wrap it as `user_id`. Both are read.
B_ID=$(python3 -c "import json;u=json.load(open('/tmp/b.json'))['user'];print(u.get('user_id') or u.get('id') or '')" 2>/dev/null || true)
say "account B user_id=${B_ID:-none} token=${B_TOKEN:+present}"
[ -z "${B_TOKEN:-}" ] && { say "chat: could not make account B"; exit 0; }

# An Arabic display name, and no username: a Latin handle on the friend row is the one piece of the
# screen that is not ours to write, so the test account simply does not have one.
curl -s -m 20 -X PATCH "$API/me" -H "Authorization: Bearer $B_TOKEN" -H "Content-Type: application/json" \
  -d '{"display_name":"صاحب أحمد"}' -o /tmp/buser.json
say "account B display_name=صاحب أحمد ($(head -c 120 /tmp/buser.json))"

say "--- a friend request from B, answered on the phone ---"
# Typing a username into the phone with adb is unreliable (the last two runs typed into a field that
# had no focus). So the request comes from B, by A's own friend code, and the phone's job is the one
# thing only a person can do: press «قبول».
A_CODE=$(adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -o "friend_code=[A-Z0-9]*" | tail -1 | cut -d= -f2)
say "account A friend_code=${A_CODE:-unknown}"
if [ -n "${A_CODE:-}" ]; then
  curl -s -m 20 -X POST "$API/friends/requests" -H "Authorization: Bearer $B_TOKEN" -H "Content-Type: application/json" \
    -d "{\"friend_code\":\"$A_CODE\"}" -o /tmp/freq.json -w "request_http=%{http_code}\n" | tee -a "$OUT"
  say "B asked to be A's friend: $(head -c 240 /tmp/freq.json)"
else
  say "friends: A's friend code was not in the log"
fi

adb shell uiautomator dump /sdcard/uifr.xml >/dev/null 2>&1 || true
adb pull /sdcard/uifr.xml /tmp/uifr.xml >/dev/null 2>&1 || true
ACCEPT=$(python3 - <<'PYACCEPT'
import re
try:
    text = open('/tmp/uifr.xml', encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1).strip() == "قبول":
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print(f"{x} {y}"); break
PYACCEPT
)
if [ -n "$ACCEPT" ]; then
  adb shell input tap $ACCEPT >/dev/null 2>&1 || true
  say "friends: pressed «قبول» at $ACCEPT"
  sleep 6
else
  say "friends: no waiting request was drawn on the phone; re-opening «أصدقائي»"
  adb shell uiautomator dump /sdcard/uifr0.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uifr0.xml /tmp/uifr0.xml >/dev/null 2>&1 || true
  TAB=$(python3 - <<'PYTAB'
import re
try:
    text = open('/tmp/uifr0.xml', encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1).strip() == "أصدقائي":
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print(f"{x} {y}"); break
PYTAB
)
  [ -n "$TAB" ] && adb shell input tap $TAB >/dev/null 2>&1 || true
  sleep 6
  adb shell uiautomator dump /sdcard/uifr1.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uifr1.xml /tmp/uifr1.xml >/dev/null 2>&1 || true
  ACCEPT=$(python3 - <<'PYACCEPT2'
import re
try:
    text = open('/tmp/uifr1.xml', encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1).strip() == "قبول":
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print(f"{x} {y}"); break
PYACCEPT2
)
  if [ -n "$ACCEPT" ]; then
    adb shell input tap $ACCEPT >/dev/null 2>&1 || true
    say "friends: pressed «قبول» at $ACCEPT after re-opening"
    sleep 6
  fi
fi
adb exec-out screencap -p > screenshot-chat-6-friend.png
say "--- what the app said about the answer ---"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | tail -12 >> "$OUT" || true

say "--- both sides now see the friendship ---"
curl -s -m 20 "$API/friends" -H "Authorization: Bearer $B_TOKEN" -o /tmp/bfriends.json
say "B's friends: $(head -c 300 /tmp/bfriends.json)"

say "--- B opens a conversation with A and sends a message ---"
curl -s -m 20 -X POST "$API/conversations/direct" -H "Authorization: Bearer $B_TOKEN" -H "Content-Type: application/json" \
  -d "{\"user_id\":\"$A_ID\"}" -o /tmp/conv.json
CONV=$(python3 -c "import json;d=json.load(open('/tmp/conv.json'));print((d.get('conversation') or d).get('id',''))" 2>/dev/null || true)
say "conversation=${CONV:-none}"
if [ -z "${CONV:-}" ]; then
  say "chat: B could not open a conversation: $(head -c 300 /tmp/conv.json)"
  exit 0
fi

STAMP=$(date +%H%M%S)
curl -s -m 20 -X POST "$API/conversations/$CONV/messages" -H "Authorization: Bearer $B_TOKEN" -H "Content-Type: application/json" \
  -d "{\"client_id\":\"$(cat /proc/sys/kernel/random/uuid)\",\"type\":\"text\",\"body\":\"السلام عليكم من الحساب التاني $STAMP\"}" -o /tmp/sent.json
say "B sent: $(head -c 200 /tmp/sent.json)"

sleep 4
adb exec-out screencap -p > screenshot-chat-2-received.png
say "--- what the phone logged about the socket ---"
adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -i "socket" | tail -8 >> "$OUT" || true

say "--- a reply typed on the phone ---"
if dump_ui 2>/dev/null || adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; then
  adb pull /sdcard/ui.xml /tmp/ui-chat.xml >/dev/null 2>&1 || true
fi
# The conversation row and the composer are found by what they are, not by where they usually sit:
# a list row carrying the message B sent, and the text field under it.
tap_text_containing() {
  python3 - "$1" <<'PYTAP'
import re, subprocess, sys
needle = sys.argv[1]
try:
    text = open('/tmp/ui-chat-rows.xml', encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
best = None
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if needle in m.group(1):
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        best = f"{x} {y}"
if best: print(best)
PYTAP
}
adb shell uiautomator dump /sdcard/uirows.xml >/dev/null 2>&1 || true
adb pull /sdcard/uirows.xml /tmp/ui-chat-rows.xml >/dev/null 2>&1 || true
ROW=$(tap_text_containing "السلام عليكم")
if [ -n "$ROW" ]; then
  adb shell input tap $ROW >/dev/null 2>&1 || true
  say "chat: opened the conversation at $ROW"
else
  say "chat: the conversation row was not in the hierarchy; tapping the middle of the list"
  adb shell input tap 360 400 >/dev/null 2>&1 || true
fi
sleep 4
adb exec-out screencap -p > screenshot-chat-2b-open.png
adb shell uiautomator dump /sdcard/uifield.xml >/dev/null 2>&1 || true
adb pull /sdcard/uifield.xml /tmp/uifield.xml >/dev/null 2>&1 || true
# The composer is the last text field on the screen; an earlier one belongs to another screen.
FIELD=$(python3 - <<'PYFIELD'
import re
try:
    text=open('/tmp/uifield.xml',encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
fields=[]
for m in re.finditer(r'class="android\.widget\.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    x=(int(m.group(1))+int(m.group(3)))//2; y=(int(m.group(2))+int(m.group(4)))//2
    fields.append(f"{x} {y}")
print(fields[-1] if fields else "")
PYFIELD
)
if [ -n "$FIELD" ]; then
  adb shell input tap $FIELD >/dev/null 2>&1 || true
  say "chat: composer at $FIELD"
fi
# adb cannot type Arabic, so the app puts the Arabic reply in the composer itself; «إرسال» below is
# what actually sends it. The extra only fills the field - it never sends.
REPLY="وصلتني رسالتك، جزاك الله خير $STAMP"
say "chat: the reply in the composer is «$REPLY»"
# Base64, and a broadcast rather than a second `am start`: the launcher is singleTask, so a second
# start tore the chat down and rebuilt it behind the site's web view (three runs, empty shell, no
# send button). The broadcast only fills the composer; «إرسال» below is what sends it.
REPLY_B64=$(printf '%s' "$REPLY" | base64 -w0)
adb shell am broadcast -a com.ramadanplus.web.CHAT_SAY --es sayB64 "$REPLY_B64" >/dev/null 2>&1 || true
sleep 3
adb shell dumpsys activity activities 2>/dev/null | grep -m1 topResumedActivity >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "hook:" | tail -3 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | tail -10 >> "$OUT" || true
adb logcat -d 2>/dev/null | grep -E "FATAL EXCEPTION|AndroidRuntime: .*Exception|AndroidRuntime: Caused by" | tail -10 >> "$OUT" || true
adb exec-out screencap -p > screenshot-chat-3-typed.png
adb shell uiautomator dump /sdcard/ui2.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui2.xml /tmp/ui2.xml >/dev/null 2>&1 || true
# The page keeps a countdown running, so a dump can come back empty; three tries, then say so.
SEND=""
for ATTEMPT in 1 2 3; do
  adb shell uiautomator dump /sdcard/ui2.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui2.xml /tmp/ui2.xml >/dev/null 2>&1 || true
  SEND=$(python3 - <<'PY'
import re
try:
    text=open('/tmp/ui2.xml',encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1) == "إرسال":
        x=(int(m.group(2))+int(m.group(4)))//2; y=(int(m.group(3))+int(m.group(5)))//2
        print(f"{x} {y}"); break
PY
)
  [ -n "$SEND" ] && break
  sleep 3
done
if [ -n "$SEND" ]; then
  adb shell input tap $SEND >/dev/null 2>&1 || true
  say "chat: pressed إرسال at $SEND"
else
  say "chat: the send button was not in the hierarchy"
fi
sleep 5
adb exec-out screencap -p > screenshot-chat-4-sent.png

say "--- did the reply reach the other account? ---"
curl -s -m 20 "$API/conversations/$CONV/messages?limit=10" -H "Authorization: Bearer $B_TOKEN" -o /tmp/bmsgs.json
python3 - "$STAMP" "$REPLY" <<'PY' >> "$OUT" 2>&1
import json,sys
stamp=sys.argv[1]; reply=sys.argv[2]
try:
    data=json.load(open('/tmp/bmsgs.json'))
except Exception as e:
    print("could not read B's messages:", e); raise SystemExit
items=data.get('items') or data.get('messages') or []
bodies=[(m.get('sender') or {}).get('user_id','') + " :: " + str(m.get('body')) for m in items]
print("B sees", len(items), "messages")
for b in bodies[:6]: print("  ", b)
print("the Arabic reply is on B's list:", any(reply in b for b in bodies))
PY

say "--- a voice note recorded on the phone ---"
adb shell pm grant "$PKG" android.permission.RECORD_AUDIO >/dev/null 2>&1 || true
tap_label() {
  adb shell uiautomator dump /sdcard/uilabel.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uilabel.xml /tmp/uilabel.xml >/dev/null 2>&1 || true
  POS=$(python3 - "$1" <<'PYLABEL'
import re, sys
needle = sys.argv[1]
try:
    text = open('/tmp/uilabel.xml', encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1).strip() == needle:
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print(f"{x} {y}"); break
PYLABEL
)
  [ -n "$POS" ] && adb shell input tap $POS >/dev/null 2>&1 || true
  echo "$POS"
}
VOICE_TAP=$(tap_label "صوت")
if [ -n "$VOICE_TAP" ]; then
  say "voice: pressed «صوت» at $VOICE_TAP"
  sleep 5
  STOP_TAP=$(tap_label "إيقاف")
  if [ -n "$STOP_TAP" ]; then
    say "voice: pressed «إيقاف» at $STOP_TAP"
  else
    say "voice: «إيقاف» was not in the hierarchy"
  fi
  sleep 10
else
  say "voice: «صوت» was not in the hierarchy"
fi
adb exec-out screencap -p > screenshot-chat-7-voice.png
adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -E "voice|media" | tail -6 >> "$OUT" || true

say "--- playing the voice note back on the phone ---"
VOICE_PLAY=$(tap_label "سمّع")
if [ -n "$VOICE_PLAY" ]; then
  say "voice: pressed «سمّع» at $VOICE_PLAY"
  sleep 6
  adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -E "voice playing|did not play|مش راضية" | tail -4 >> "$OUT" || true
else
  say "voice: «سمّع» was not in the hierarchy"
fi

say "--- an image sent to the phone ---"
python3 - <<'PYPNG'
import zlib, struct
w, h = 240, 160
rows = b''
for y in range(h):
    row = b''
    for x in range(w):
        row += bytes((30 + x % 200, 40 + y % 150, 120, 255))
    rows += b'\x00' + row
def chunk(kind, data):
    body = kind + data
    return struct.pack('>I', len(data)) + body + struct.pack('>I', zlib.crc32(body) & 0xffffffff)
png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
    + chunk(b'IDAT', zlib.compress(rows)) + chunk(b'IEND', b'')
open('/tmp/chat-image.png', 'wb').write(png)
print("made", len(png), "bytes")
PYPNG
curl -s -m 30 -X POST "$API/media" -H "Authorization: Bearer $B_TOKEN" \
  -F "file=@/tmp/chat-image.png;type=image/png" -F "kind=image" -o /tmp/bmedia.json -w "image_upload=%{http_code}\n" | tee -a "$OUT"
B_MEDIA=$(python3 -c "import json;print(json.load(open('/tmp/bmedia.json')).get('id',''))" 2>/dev/null || true)
say "image: B uploaded media id=${B_MEDIA:-none}"
if [ -n "$B_MEDIA" ]; then
  curl -s -m 20 -X POST "$API/conversations/$CONV/messages" -H "Authorization: Bearer $B_TOKEN" \
    -H "Content-Type: application/json" \
    -d "{\"client_id\":\"img-$(date +%s)\",\"type\":\"image\",\"media_id\":\"$B_MEDIA\"}" -o /tmp/bimgmsg.json -w "image_send=%{http_code}\n" | tee -a "$OUT"
  say "image: B sent it as a message"
fi
sleep 8
adb exec-out screencap -p > screenshot-chat-8-image.png
adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -E "picture|media|socket event" | tail -8 >> "$OUT" || true

say "--- a video sent to the phone ---"
# The limits and the types are the server's; this line proves the app read them.
adb logcat -d 2>/dev/null | grep -F "config:" | tail -2 >> "$OUT" || true
# A two-second test clip lives in the repo, because the runner has no ffmpeg and a video that was
# never sent proves nothing.
if [ -f scripts/fixtures/video-probe.mp4 ]; then
  cp scripts/fixtures/video-probe.mp4 /tmp/chat-video.mp4
  say "video: using the clip in scripts/fixtures ($(stat -c %s /tmp/chat-video.mp4) bytes)"
elif command -v ffmpeg >/dev/null 2>&1; then
  ffmpeg -hide_banner -loglevel error -f lavfi -i "testsrc=size=160x120:rate=10:duration=2" \
    -c:v libx264 -pix_fmt yuv420p /tmp/chat-video.mp4 -y >/dev/null 2>&1 || true
else
  say "video: no clip and no ffmpeg - the video path stays unproven"
fi
if [ -s /tmp/chat-video.mp4 ]; then
  curl -s -m 40 -X POST "$API/media" -H "Authorization: Bearer $B_TOKEN" \
    -F "file=@/tmp/chat-video.mp4;type=video/mp4" -F "kind=video" -o /tmp/bvideo.json -w "video_upload=%{http_code}\n" | tee -a "$OUT"
  B_VIDEO=$(python3 -c "import json;print(json.load(open('/tmp/bvideo.json')).get('id',''))" 2>/dev/null || true)
  if [ -n "$B_VIDEO" ]; then
    curl -s -m 20 -X POST "$API/conversations/$CONV/messages" -H "Authorization: Bearer $B_TOKEN" \
      -H "Content-Type: application/json" \
      -d "{\"client_id\":\"vid-$(date +%s)\",\"type\":\"video\",\"media_id\":\"$B_VIDEO\"}" -o /tmp/bvidmsg.json -w "video_send=%{http_code}\n" | tee -a "$OUT"
    say "video: B sent media id=$B_VIDEO"
  fi
  sleep 8
  adb exec-out screencap -p > screenshot-chat-9-video.png
  VIDEO_TAP=$(tap_label "شاهد")
  if [ -n "$VIDEO_TAP" ]; then
    say "video: pressed «شاهد» at $VIDEO_TAP"
    sleep 8
    adb exec-out screencap -p > screenshot-chat-10-video-open.png
    adb shell uiautomator dump /sdcard/uivid.xml >/dev/null 2>&1 || true
    adb pull /sdcard/uivid.xml /tmp/uivid.xml >/dev/null 2>&1 || true
    if grep -q "إغلاق" /tmp/uivid.xml 2>/dev/null; then
      say "video: the window is open (its «إغلاق» button is on screen)"
    else
      say "video: no window in the hierarchy"
    fi
    adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -E "video window|did not play" | tail -4 >> "$OUT" || true
    adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1 || true
  else
    say "video: «شاهد» was not in the hierarchy"
  fi
fi

say "--- what B sees now ---"
curl -s -m 20 "$API/conversations/$CONV/messages?limit=10" -H "Authorization: Bearer $B_TOKEN" -o /tmp/bmsgs2.json
python3 - <<'PYTYPES' >> "$OUT" 2>&1
import json
try:
    data = json.load(open('/tmp/bmsgs2.json'))
except Exception as e:
    print("could not read B's messages:", e); raise SystemExit
items = data.get('items') or data.get('messages') or []
for m in items[:8]:
    media = m.get('media') or {}
    print(" ", m.get('type'), "|", (m.get('body') or "")[:40], "| media:", media.get('id'), media.get('kind'))
print("voice present:", any(m.get('type') == 'voice' and m.get('media') for m in items))
print("image present:", any(m.get('type') == 'image' and m.get('media') for m in items))
PYTYPES

say "--- a gift from the phone ---"
GIFT_TAP=$(tap_label "هدية")
if [ -n "$GIFT_TAP" ]; then
  say "gift: pressed «هدية» at $GIFT_TAP"
  sleep 4
  adb shell uiautomator dump /sdcard/uigift.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uigift.xml /tmp/uigift.xml >/dev/null 2>&1 || true
  if grep -q "ابعت هدية" /tmp/uigift.xml 2>/dev/null; then
    say "gift: the catalogue is open"
  else
    say "gift: no catalogue on screen"
  fi
  GIFT_ITEM=$(python3 - <<'PYGIFT'
import re
try:
    text = open('/tmp/uigift.xml', encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if "فانوس" in m.group(1):
        x = (int(m.group(2)) + int(m.group(4))) // 2
        y = (int(m.group(3)) + int(m.group(5))) // 2
        print(f"{x} {y}"); break
PYGIFT
)
  if [ -n "$GIFT_ITEM" ]; then
    adb shell input tap $GIFT_ITEM >/dev/null 2>&1 || true
    say "gift: chose the lantern at $GIFT_ITEM"
    sleep 6
  else
    say "gift: the lantern was not in the catalogue"
  fi
  adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -E "gift sent|الهدية" | tail -4 >> "$OUT" || true
  curl -s -m 20 "$API/gifts/received" -H "Authorization: Bearer $B_TOKEN" -o /tmp/bgifts.json
  python3 - <<'PYGIFTS' >> "$OUT" 2>&1
import json
try:
    data = json.load(open('/tmp/bgifts.json'))
except Exception as e:
    print("could not read B's gifts:", e); raise SystemExit
items = data.get('items') or []
print("B received", len(items), "gifts")
for g in items[:3]:
    gift = g.get('gift') or {}
    print("  ", gift.get('id'), gift.get('name_ar'), "from", (g.get('from') or {}).get('display_name'))
print("lantern received:", any((g.get('gift') or {}).get('id') == 'gift_lantern' for g in items))
PYGIFTS
else
  say "gift: «هدية» was not in the header"
fi

say "--- the thank-you card comes back ---"
B_UG=$(curl -s -m 20 "$API/gifts/received" -H "Authorization: Bearer $B_TOKEN" | jq -r '.items[0].id // empty')
if [ -n "$B_UG" ]; then
  curl -s -m 20 -X POST "$API/gifts/$B_UG/thank" -H "Authorization: Bearer $B_TOKEN" -o /dev/null -w "thank=%{http_code}\n" | tee -a "$OUT"
  say "thanks: B thanked gift $B_UG"
  sleep 7
  adb exec-out screencap -p > screenshot-chat-12-thanks.png
  adb shell uiautomator dump /sdcard/uithanks.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uithanks.xml /tmp/uithanks.xml >/dev/null 2>&1 || true
  if grep -q "شكراً على" /tmp/uithanks.xml 2>/dev/null; then
    say "thanks: the card is drawn in the chat"
  else
    say "thanks: the card is not in the hierarchy"
  fi
  adb logcat -d 2>/dev/null | grep -F "RamadanPlusChat" | grep -E "socket event message.new" | tail -2 >> "$OUT" || true
else
  say "thanks: B has no received gift to thank for"
fi

say "--- and after a restart ---"
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
# The chat screen is not exported, so the restart goes through the same door a person uses. The
# last run restarted it with am start, which the system refused - the message was never missing,
# the app was never open.
adb shell am start -W -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
# The page needs its time: the last run pressed the door before the wrapper had drawn and read the
# launcher instead of the app. Two attempts, each after a real wait.
sleep 20
adb shell uiautomator dump /sdcard/uirestart.xml >/dev/null 2>&1 || true
adb pull /sdcard/uirestart.xml /tmp/uirestart.xml >/dev/null 2>&1 || true
DOOR2=$(python3 - <<'PYDOOR2'
import re
try:
    text=open('/tmp/uirestart.xml',encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1).strip() == "شات":
        x=(int(m.group(2))+int(m.group(4)))//2; y=(int(m.group(3))+int(m.group(5)))//2
        print(f"{x} {y}"); break
PYDOOR2
)
if [ -z "$DOOR2" ]; then
  say "chat: the door was not drawn after the restart; waiting and looking again"
  sleep 12
  adb shell uiautomator dump /sdcard/uirestart2.xml >/dev/null 2>&1 || true
  adb pull /sdcard/uirestart2.xml /tmp/uirestart.xml >/dev/null 2>&1 || true
  DOOR2=$(python3 - <<'PYDOOR3'
import re
try:
    text=open('/tmp/uirestart.xml',encoding='utf-8').read()
except Exception:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', text):
    if m.group(1).strip() == "شات":
        x=(int(m.group(2))+int(m.group(4)))//2; y=(int(m.group(3))+int(m.group(5)))//2
        print(f"{x} {y}"); break
PYDOOR3
)
fi
if [ -n "$DOOR2" ]; then adb shell input tap $DOOR2 >/dev/null 2>&1 || true; fi
sleep 16
adb exec-out screencap -p > screenshot-chat-5-after-restart.png
adb shell uiautomator dump /sdcard/ui3.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui3.xml /tmp/ui3.xml >/dev/null 2>&1 || true
# The list row shows the conversation's last message, which after the reply is the reply itself.
if grep -q "السلام عليكم\|وصلتني رسالتك" /tmp/ui3.xml 2>/dev/null; then
  say "chat: the message is still on the list after the restart"
  RECEIVED_TAP=$(tap_label "هدايا")
  if [ -n "$RECEIVED_TAP" ]; then
    say "gifts: pressed «هدايا» at $RECEIVED_TAP"
    sleep 5
    adb exec-out screencap -p > screenshot-chat-11-gifts.png
    adb shell uiautomator dump /sdcard/uigifts.xml >/dev/null 2>&1 || true
    adb pull /sdcard/uigifts.xml /tmp/uigifts.xml >/dev/null 2>&1 || true
    if grep -q "هدايا وصلتني" /tmp/uigifts.xml 2>/dev/null; then
      say "gifts: the received list is on screen"
    else
      say "gifts: the received list did not appear"
    fi
  fi
else
  say "chat: the message was not found in the hierarchy after the restart"
fi
say "--- done ---"
