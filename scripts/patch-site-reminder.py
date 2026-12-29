#!/usr/bin/env python3
"""Stop the dhikr reminder from covering the app and swallowing every tap.

Measured on the device (run 52463943754): a fresh launch drew «أذكار الصباح / تأجيل ٥» over everything,
with no tab and no card in reach. The overlay is `position:fixed; inset:0` with a dark backdrop, so it
covers the whole screen and takes every touch - a person who does not spot «تأجيل» is stuck.

The fix keeps the reminder and removes the trap: the overlay stops taking touches (the card still
does), its backdrop stops dimming the page, and the card sits above the bottom bar instead of on it.

The site is published by another agent, so this is applied to the copy that travels inside the APK at
bundle time. Idempotent; fails the build if the site's code moved.
"""
import sys

JS_OLD = '''      var box = document.createElement("div");
      box.className = "dk-overlay";
      box.innerHTML = '<div class="dk-reminder">' +'''
JS_NEW = '''      var box = document.createElement("div");
      box.className = "dk-overlay dk-reminder-overlay";
      box.innerHTML = '<div class="dk-reminder">' +'''

CSS_ANCHOR = ".dk-reminder-hint{ font-size:10.5px; opacity:.55; line-height:1.8; margin-top:12px; }\n"
CSS_ADD = """
/* تذكير الأذكار: كارت عايم مش طبقة بتغطي الشاشة. الطبقة كانت `inset:0` بتاخد كل لمسة وبتعتم الصفحة،
   فمين ما يشوفش «تأجيل» يقعد محبوس. دلوقتي اللمس بيعدّي للصفحة، والكارت لوحده اللي بياخد اللمس،
   ومقاعده فوق الشريط السفلي مش عليه. */
.dk-overlay.dk-reminder-overlay{ pointer-events:none; background:transparent;
  -webkit-backdrop-filter:none; backdrop-filter:none;
  padding-bottom:calc(96px + env(safe-area-inset-bottom)); }
.dk-overlay.dk-reminder-overlay .dk-reminder{ pointer-events:auto; }
"""


def main(js_path, css_path):
    js = open(js_path, encoding="utf-8").read()
    css = open(css_path, encoding="utf-8").read()
    if "dk-reminder-overlay" in js and "dk-reminder-overlay" in css:
        print("patch-site-reminder: already applied")
        return 0
    if JS_OLD not in js:
        print("patch-site-reminder: the reminder's own code moved in dhikr.js - not patching",
              file=sys.stderr)
        return 1
    if CSS_ANCHOR not in css:
        print("patch-site-reminder: the reminder's own styles moved in dhikr.css - not patching",
              file=sys.stderr)
        return 1
    js = js.replace(JS_OLD, JS_NEW, 1)
    css = css.replace(CSS_ANCHOR, CSS_ANCHOR + CSS_ADD, 1)
    open(js_path, "w", encoding="utf-8").write(js)
    open(css_path, "w", encoding="utf-8").write(css)
    print("patch-site-reminder: applied to dhikr.js and dhikr.css")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "webapp/src/main/assets/site/dhikr.js",
                  sys.argv[2] if len(sys.argv) > 2 else "webapp/src/main/assets/site/dhikr.css"))
