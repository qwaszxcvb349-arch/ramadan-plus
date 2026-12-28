#!/usr/bin/env bash
# البند ٧٨ بدُسّات حقيقية (adb input tap) — لأن الحقن بيقف بعد ما وضع الاستماع يترسم.
#
# الرنات اللي فاتت أثبتت إن الصفحة بتعيش لكن الحقن بيسكت بعد فتح وضع الاستماع،
# فأي قياس بيعتمد على evaluateJavascript بعد كده بيرجع فاضي. هنا بناخد إحداثيات
# الشريط وزر التشغيل في نفس النداء اللي بيفتح الوضع، وبعدها بندوس بلمس حقيقي
# ونصوّر: الأرقام اللي على الشاشة هي الدليل.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-seek-tap.txt"
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

run_js() {
  local script="$1" b64 waited answer
  b64=$(printf '%s' "$script" | base64 -w0)
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$b64" >/dev/null 2>&1 || true
  waited=0; answer=""
  while [ "$waited" -lt 32 ]; do
    sleep 4; waited=$((waited + 4))
    answer=$(adb logcat -d 2>/dev/null | grep -F 'hook: runJs result=' | tail -1 | sed 's/.*hook: runJs result=//')
    [ -n "$answer" ] && break
  done
  echo "$answer"
}

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 25

SCREEN_W=$(adb shell wm size | sed -n 's/.*: \([0-9]*\)x.*/\1/p' | head -1)
SCREEN_H=$(adb shell wm size | sed -n 's/.*x\([0-9]*\).*/\1/p' | head -1)
say "screen: ${SCREEN_W}x${SCREEN_H}"

say ""
say "--- نفتح القرآن، نستنى الموديول، وناخد إحداثيات الشريط وزر التشغيل في نفس النداء ---"
ANSWER=$(run_js "(function(){try{
  if(typeof showScreen==='function') showScreen('quran');
  if(!window.DKQuran) return JSON.stringify({ready:false, why:'no DKQuran'});
  DKQuran.state.mode='audio'; DKQuran.render();
  var bar=document.querySelector('[data-qz=\"seek\"]');
  var play=document.querySelector('[data-qz=\"play\"]');
  if(!bar) return JSON.stringify({ready:false, why:'no bar after render', mode:DKQuran.state.mode});
  var scale=window.innerWidth? (window.screen.width/window.innerWidth) : 1;
  var rb=bar.getBoundingClientRect();
  var rp=play?play.getBoundingClientRect():null;
  return JSON.stringify({ready:true, mode:DKQuran.state.mode,
    scale:Math.round(scale*1000)/1000, innerWidth:window.innerWidth,
    bar:{left:Math.round(rb.left),top:Math.round(rb.top),w:Math.round(rb.width),h:Math.round(rb.height),
         devY:Math.round((rb.top+rb.height/2)*scale), devLeft:Math.round(rb.left*scale), devW:Math.round(rb.width*scale)},
    play:rp?{x:Math.round((rp.left+rp.width/2)*scale), y:Math.round((rp.top+rp.height/2)*scale)}:null});
}catch(e){return 'err:'+e;}})()")
say "  ${ANSWER:-NO ANSWER}"

BAR_Y=$(echo "$ANSWER" | sed -n 's/.*"devY":\([0-9]*\).*/\1/p')
BAR_LEFT=$(echo "$ANSWER" | sed -n 's/.*"devLeft":\([0-9]*\).*/\1/p')
BAR_W=$(echo "$ANSWER" | sed -n 's/.*"devW":\([0-9]*\).*/\1/p')
PLAY_X=$(echo "$ANSWER" | sed -n 's/.*"play":{"x":\([0-9]*\).*/\1/p')
PLAY_Y=$(echo "$ANSWER" | sed -n 's/.*"play":{"x":[0-9]*,"y":\([0-9]*\).*/\1/p')
say "  coords: bar y=$BAR_Y left=$BAR_LEFT w=$BAR_W | play x=$PLAY_X y=$PLAY_Y"

adb exec-out screencap -p > screenshot-seektap-0-before.png 2>/dev/null || true

if [ -n "$PLAY_X" ] && [ -n "$PLAY_Y" ]; then
  say ""
  say "--- نشغّل بلمس حقيقي ---"
  adb shell input tap "$PLAY_X" "$PLAY_Y" >/dev/null 2>&1 || true
  sleep 10
  adb exec-out screencap -p > screenshot-seektap-1-playing.png 2>/dev/null || true
  say "  frame: screenshot-seektap-1-playing.png"
fi

if [ -n "$BAR_Y" ] && [ -n "$BAR_LEFT" ] && [ -n "$BAR_W" ]; then
  for RATIO in 0.2 0.5 0.8; do
    X=$(python3 -c "print(int($BAR_LEFT + $BAR_W * $RATIO))")
    say ""
    say "--- دُسّة حقيقية عند $RATIO → x=$X y=$BAR_Y ---"
    adb shell input tap "$X" "$BAR_Y" >/dev/null 2>&1 || true
    sleep 3
    adb exec-out screencap -p > "screenshot-seektap-ratio-$RATIO.png" 2>/dev/null || true
    say "  frame: screenshot-seektap-ratio-$RATIO.png"
  done
fi

say ""
say "=== خلاص ==="
