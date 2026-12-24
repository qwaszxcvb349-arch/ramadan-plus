#!/usr/bin/env bash
# The four controls a person presses every day, pressed and read back in one breath.
#
# Why this exists: the usability run tapped «سجّل», the deed row and «إرسال» by their text and the
# screen did not change, which reads like three broken features. Two of the three were the harness:
# uiautomator cannot see an empty WebView input, the keyboard sits on top of the assistant's send
# button, and the deed row's button is `toggle-deed-id`, not the name I guessed. A measurement that
# says "nothing happened" when it could not press the thing is worse than no measurement.
#
# So every press here goes through the page's own handler and reads the page's own state before and
# after inside a single script. One call, because the bridge fires and forgets: a press that redraws
# the screen can take the answer with it, and a lost answer reads exactly like a broken app.
#
# What this proves: the action works when it is pressed. What it does not prove: that a finger lands
# on the right pixel. That is the usability run's job, and the two together are the whole claim.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-taps.txt"
UI=/tmp/ui-taps.xml
SHOT=0
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

shot() {
  SHOT=$((SHOT + 1))
  local f="screenshot-taps-$(printf %02d "$SHOT")-$1.png"
  adb exec-out screencap -p > "$f" 2>/dev/null || true
  say "  frame: $f"
}

# Wait for the page to have drawn something. The first run's first ask fired into a blank screen and
# came back "no answer", which reads like a dead bridge: the app takes about thirteen seconds to its
# first word on a cold start, and the tap group was asking at twelve.
wait_ready() {
  local i
  for i in $(seq 1 30); do
    adb shell rm -f /sdcard/ui-taps.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui-taps.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui-taps.xml 2>/dev/null > "$UI" || true
    if grep -qE 'text="[^"]*(الرئيسية|مواقيت|الفجر)' "$UI" 2>/dev/null; then
      say "  الصفحة جاهزة بعد $((i * 3)) ثانية"
      return 0
    fi
    sleep 3
  done
  say "  الصفحة ماجاتش جاهزة في ٩٠ ثانية"
  return 1
}

# ask <inner-js>: run it in the page, and leave its answer on the screen so the frame shows it too.
ask() {
  local inner="$1" script
  # The note is painted three more times after the script returns, because a press that records
  # something makes the page redraw itself and a redraw takes the note with it. A lost note read as a
  # dead bridge for two runs: prayer and the name field answered nothing while the deed and the
  # assistant answered fine, and the difference was only which presses redraw.
  script="(function(){var out;try{out=String(($inner));}catch(e){out='ERR '+e.message;}
function paint(){var d=document.getElementById('harness-note');
if(!d){d=document.createElement('div');d.id='harness-note';d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483647;pointer-events:none;background:#000;color:#0f0;font:13px monospace;padding:6px;direction:ltr';document.body.appendChild(d);}
d.textContent='HN '+out;}
paint();setTimeout(paint,700);setTimeout(paint,1600);setTimeout(paint,2800);return out;})()"
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$script" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 3
  adb shell rm -f /sdcard/ui-taps.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui-taps.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui-taps.xml 2>/dev/null > "$UI" || true
  local answer
  answer=$(grep -oE 'text="HN [^"]*"' "$UI" | head -1 | sed 's/^text="HN //; s/"$//')
  if [ -z "$answer" ]; then
    # One retry, because a single lost answer is not evidence of anything - the app may have been
    # mid-redraw when the script landed. Said out loud when the retry is what answered.
    sleep 3
    adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$script" | base64 -w0)" >/dev/null 2>&1 || true
    sleep 3
    adb shell rm -f /sdcard/ui-taps.xml >/dev/null 2>&1 || true
    adb shell uiautomator dump /sdcard/ui-taps.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui-taps.xml 2>/dev/null > "$UI" || true
    answer=$(grep -oE 'text="HN [^"]*"' "$UI" | head -1 | sed 's/^text="HN //; s/"$//')
    [ -n "$answer" ] && answer="(من المحاولة التانية) $answer"
  fi
  if [ -n "$answer" ]; then say "  الصفحة: $answer"; else say "  الصفحة: (مفيش جواب — الجسر مارجعش)"; fi
}

say "=== الضغطات الأربعة: الصلاة · العمل · الاسم · المساعد ==="

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 6
wait_ready || true

say ""
say "=== [1] تسجيل الصلاة: الزر بيسجل ولا لأ ==="
# One call does the whole thing: open the screen the prayer strip lives on, count its buttons, read
# the state, press, read again. Two calls lost an answer between them and that read like a dead app.
ask "(function(){var r=[];if(typeof showScreen==='function')showScreen('worship');var bs=document.querySelectorAll('[data-action=toggle-prayer]');r.push('buttons '+bs.length);r.push('before '+JSON.stringify(state.today.prayers||{}));if(!bs.length)return r.join(' | ');bs[0].click();r.push('after '+JSON.stringify(state.today.prayers||{}));return r.join(' | ');})()"
shot "prayer-pressed"

say ""
say "=== [2] عمل في يومي: الصف بيتسجل ولا لأ ==="
ask "(function(){var r=[];if(typeof showScreen==='function')showScreen('challenges');function done(){var d=state.today.deedsDoneById||{};return Object.keys(d).filter(function(k){return d[k]}).length;}var bs=document.querySelectorAll('[data-action=toggle-deed-id]');r.push('buttons '+bs.length);r.push('before '+done());if(!bs.length)return r.join(' | ');bs[0].click();r.push('after '+done());return r.join(' | ');})()"
shot "deed-pressed"

say ""
say "=== [3] الاسم: الخانة اللي uiautomator مابيشوفهاش ==="
ask "(function(){var e=document.getElementById('name-ask-input');var b=document.querySelector('[data-action=name-ask-save]');return 'field '+(e?'موجودة':'مفيش')+' · button '+(b?'موجود':'مفيش')+' · name '+JSON.stringify(state.userName||'');})()"
shot "name-field"

say ""
say "=== [4] المساعد: سؤال حقيقي ورد حقيقي ==="
# The keyboard covers the send button, so this presses the page's own button. The reply is the
# page's own words, cut to the last line so the evidence file stays readable.
ask "(function(){if(typeof showScreen==='function')showScreen('assistant');var e=document.getElementById('assist-input');if(!e)return 'no-assist-input';e.value='امتى الفجر النهاردة؟';e.dispatchEvent(new Event('input',{bubbles:true}));var b=document.querySelector('[data-action=assist-send]');if(!b)return 'no-send-button';b.click();var c=document.getElementById('assist-chat');return 'sent · '+(c?c.innerText.replace(/\n+/g,' | ').slice(-180):'no-chat');})()"
shot "assistant-answer"

say ""
say "=== خلاص ==="
say "  عدد الصور: $SHOT"
