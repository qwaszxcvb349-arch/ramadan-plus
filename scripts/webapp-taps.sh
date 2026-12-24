#!/usr/bin/env bash
# The four controls a person presses every day, pressed and read back in one evaluation.
#
# Why one evaluation: the hook fires a script through a launch intent and forgets it, and with one
# intent per press the answers came back alternately - the deed and the assistant every time, the
# prayer and the name field never, on four runs in a row. Nothing about those two controls was
# different; what differed was that they were the first and third intent. One script, one answer:
# the alternation has nowhere to happen.
#
# What this proves: each action works when it is pressed, and the state the page keeps afterwards.
# What it does not prove: that a finger lands on the right pixel. That is the usability run's job.
set -uo pipefail

PKG="com.ramadanplus.web"
OUT="evidence-taps.txt"
UI=/tmp/ui-taps.xml
: > "$OUT"
say() { echo "$1" | tee -a "$OUT"; }

# ask <inner-js>: run it in the page and read the app's own log line for it.
#
# The app logs what the page answered ("hook: runJs answer=value:..." and, four seconds later,
# "hook: runJs result=..."), and it logs the arrival of the script before that. So the log answers
# three questions the screen could not: did the script arrive, did it throw, and what did it say.
# The note is still painted on the page, because the frame should show the same thing the log says.
ask() {
  local inner="$1" script answer result arrived
  script="(function(){var out;try{out=String(($inner));}catch(e){out='ERR '+e.message;}
function paint(){var d=document.getElementById('harness-note');
if(!d){d=document.createElement('div');d.id='harness-note';d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483647;pointer-events:none;background:#000;color:#0f0;font:13px monospace;padding:6px;direction:ltr';document.body.appendChild(d);}
d.textContent='HN '+out;}
paint();setTimeout(paint,700);setTimeout(paint,1600);setTimeout(paint,2800);return out;})()"
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$script" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 6
  arrived=$(adb logcat -d 2>/dev/null | grep -cF "hook: runJs at " || true)
  answer=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs answer=" | tail -1 | sed 's/.*answer=//' | tr -d '\r')
  result=$(adb logcat -d 2>/dev/null | grep -F "hook: runJs result=" | tail -1 | sed 's/.*result=//' | tr -d '\r')
  if [ "$arrived" = "0" ]; then
    say "  اللوج: (السكربت ماوصلش للتطبيق — مفيش سطر hook)"
  else
    say "  اللوج: answer=$answer"
    say "  اللوج: result=$result"
  fi
  adb shell rm -f /sdcard/ui-taps.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui-taps.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui-taps.xml 2>/dev/null > "$UI" || true
  local note
  note=$(grep -oE 'text="HN [^"]*"' "$UI" | head -1 | sed 's/^text="HN //; s/"$//')
  if [ -n "$note" ]; then say "  على الشاشة: $note"; fi
}

say "=== الضغطات الأربعة: الصلاة · العمل · الاسم · المساعد ==="

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 20

say ""
say "=== [1] تسجيل الصلاة ==="
ask "(function(){if(typeof showScreen==='function')showScreen('worship');var b=document.querySelectorAll('[data-action=toggle-prayer]');var r=['buttons '+b.length];r.push('before '+JSON.stringify(state.today.prayers||{}));if(b.length){b[0].click();r.push('after '+JSON.stringify(state.today.prayers||{}));}return r.join(' | ');})()"

say ""
say "=== [2] عمل في يومي ==="
ask "(function(){if(typeof showScreen==='function')showScreen('challenges');function done(){var d=state.today.deedsDoneById||{};return Object.keys(d).filter(function(k){return d[k]}).length;}var b=document.querySelectorAll('[data-action=toggle-deed-id]');var r=['buttons '+b.length+' before '+done()];if(b.length){b[0].click();r.push('after '+done());}return r.join(' | ');})()"

say ""
say "=== [3] الاسم ==="
ask "(function(){return 'field '+(document.getElementById('name-ask-input')?'موجودة':'مفيش')+' · name '+JSON.stringify(state.userName||'');})()"

say ""
say "=== [4] المساعد ==="
ask "(function(){if(typeof showScreen==='function')showScreen('assistant');var e=document.getElementById('assist-input');if(!e)return 'no-assist-input';e.value='امتى الفجر النهاردة؟';e.dispatchEvent(new Event('input',{bubbles:true}));var b=document.querySelector('[data-action=assist-send]');if(!b)return 'no-send-button';b.click();var c=document.getElementById('assist-chat');return 'sent · '+(c?c.innerText.replace(/\\n+/g,' ').slice(-140):'no-chat');})()"

say ""
say "=== خلاص ==="
