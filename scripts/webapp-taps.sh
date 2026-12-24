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

ask() {
  local inner="$1" script
  script="(function(){var out;try{out=String(($inner));}catch(e){out='ERR '+e.message;}
function paint(){var d=document.getElementById('harness-note');
if(!d){d=document.createElement('div');d.id='harness-note';d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483647;pointer-events:none;background:#000;color:#0f0;font:13px monospace;padding:6px;direction:ltr';document.body.appendChild(d);}
d.textContent='HN '+out;}
paint();setTimeout(paint,700);setTimeout(paint,1600);setTimeout(paint,2800);return out;})()"
  adb shell am start -n "$PKG/.MainActivity" --es runJsB64 "$(printf '%s' "$script" | base64 -w0)" >/dev/null 2>&1 || true
  sleep 4
  adb shell rm -f /sdcard/ui-taps.xml >/dev/null 2>&1 || true
  adb shell uiautomator dump /sdcard/ui-taps.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui-taps.xml 2>/dev/null > "$UI" || true
  local answer
  answer=$(grep -oE 'text="HN [^"]*"' "$UI" | head -1 | sed 's/^text="HN //; s/"$//')
  if [ -n "$answer" ]; then say "  الصفحة: $answer"; else say "  الصفحة: (مفيش جواب — الجسر مارجعش)"; fi
}

say "=== الضغطات الأربعة: الصلاة · العمل · الاسم · المساعد — نداء واحد ==="

adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
sleep 20

# The whole round trip in one script. Each line is a fact the page reports about itself, and the
# parts are labelled so a single line of evidence can still be read one press at a time.
ask "(function(){var r=[];
function go(n){if(typeof showScreen==='function'){showScreen(n);return true;}return false;}
r.push('prayer-screen '+go('worship'));
var pb=document.querySelectorAll('[data-action=toggle-prayer]');
r.push('prayer-buttons '+pb.length);
r.push('prayer-before '+JSON.stringify(state.today.prayers||{}));
if(pb.length){pb[0].click();r.push('prayer-after '+JSON.stringify(state.today.prayers||{}));}
r.push('deed-screen '+go('challenges'));
function done(){var d=state.today.deedsDoneById||{};return Object.keys(d).filter(function(k){return d[k]}).length;}
var db=document.querySelectorAll('[data-action=toggle-deed-id]');
r.push('deed-buttons '+db.length+' before '+done());
if(db.length){db[0].click();r.push('deed-after '+done());}
r.push('name-field '+(document.getElementById('name-ask-input')?'موجودة':'مفيش'));
r.push('name-value '+JSON.stringify(state.userName||''));
r.push('assist-screen '+go('assistant'));
var ai=document.getElementById('assist-input');
if(!ai){r.push('assist-input مفيش');}else{
ai.value='امتى الفجر النهاردة؟';ai.dispatchEvent(new Event('input',{bubbles:true}));
var sb=document.querySelector('[data-action=assist-send]');
if(!sb){r.push('assist-send مفيش');}else{sb.click();
var c=document.getElementById('assist-chat');
r.push('assist-reply '+(c?c.innerText.replace(/\\n+/g,' ').slice(-120):'مفيش شات'));}}
return r.join(' | ');})()"

say ""
say "=== خلاص ==="
