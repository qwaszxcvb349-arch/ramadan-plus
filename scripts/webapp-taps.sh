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
  script="(function(){var out;try{out=String(($inner));}catch(e){out='ERR '+e.message;}
var d=document.getElementById('harness-note');
if(!d){d=document.createElement('div');d.id='harness-note';d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483647;pointer-events:none;background:#000;color:#0f0;font:13px monospace;padding:6px;direction:ltr';document.body.appendChild(d);}
d.textContent='HN '+out;return out;})()"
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
# One script, one answer: the state before the press and the state after it, side by side.
ask "(function(){var r=[];var b=document.querySelector('[data-action=toggle-prayer][data-key=Fajr]');r.push('before '+JSON.stringify(state.today.prayers||{}));if(!b){r.push('no-prayer-button');return r.join(' | ');}b.click();r.push('after '+JSON.stringify(state.today.prayers||{}));return r.join(' | ');})()"
shot "prayer-pressed"
say "  شاشة الرئيسية بعد الضغط: $(grep -oE 'text="[^"]{1,30}"' "$UI" | sed 's/^text="//; s/"$//' | grep -E "الفجر|سجّل" | head -3 | tr '\n' '·')"

say ""
say "=== [2] عمل في يومي: الصف بيتسجل ولا لأ ==="
ask "(function(){var n=document.querySelector('.nav-btn[data-screen=challenges]');if(!n)return 'no-challenges-tab';n.click();return 'on challenges';})()"
sleep 3
shot "challenges"
ask "(function(){var r=[];function done(){var d=state.today.deedsDoneById||{};return Object.keys(d).filter(function(k){return d[k]}).length;}r.push('before '+done());var b=document.querySelector('[data-action=toggle-deed-id]');if(!b){r.push('no-deed-button');return r.join(' | ');}r.push('pressed '+b.dataset.id);b.click();r.push('after '+done());return r.join(' | ');})()"
shot "deed-pressed"

say ""
say "=== [3] الاسم: الخانة اللي uiautomator مابيشوفهاش ==="
ask "(function(){var e=document.getElementById('name-ask-input');var b=document.querySelector('[data-action=name-ask-save]');return 'field '+(e?'موجودة':'مفيش')+' · button '+(b?'موجود':'مفيش')+' · name '+JSON.stringify(state.userName||'');})()"

say ""
say "=== [4] المساعد: سؤال حقيقي ورد حقيقي ==="
# The keyboard covers the send button, so this presses the page's own button. The reply is the
# page's own words, cut to the last line so the evidence file stays readable.
ask "(function(){var n=document.querySelector('.nav-btn[data-screen=journey]');if(n)n.click();var hit=null;[].slice.call(document.querySelectorAll('button,div[data-action],span[data-action]')).forEach(function(b){var t=(b.textContent||'').trim();if(!hit&&t.indexOf('اسأل المساعد')>=0)hit=b;});if(hit)hit.click();return 'opened '+(document.getElementById('assist-input')?'yes':'no');})()"
sleep 2
ask "(function(){var e=document.getElementById('assist-input');if(!e)return 'no-assist-input';e.value='امتى الفجر النهاردة؟';e.dispatchEvent(new Event('input',{bubbles:true}));var b=document.querySelector('[data-action=assist-send]');if(!b)return 'no-send-button';b.click();var c=document.getElementById('assist-chat');return 'sent · '+(c?c.innerText.replace(/\n+/g,' | ').slice(-180):'no-chat');})()"
shot "assistant-answer"

say ""
say "=== خلاص ==="
say "  عدد الصور: $SHOT"
