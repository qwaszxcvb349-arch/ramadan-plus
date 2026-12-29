#!/usr/bin/env python3
"""Stop the site's digit watcher from calling itself forever.

`app.js` watches the DOM for Latin digits and rewrites them in place. The rewrite is itself a
mutation, so the observer fires again, and again: the page keeps running, never repaints, and stops
answering. Measured on the device: five pause samples, all in the same frame, and the frame's own
source printed from V8 named `watchDigits`.

The site is published by another agent, so this patch is applied to the copy that travels inside the
APK (offline shell) at bundle time. It is idempotent: running it twice changes nothing.
"""
import sys

WRITE_OLD = "  for (let i = 0; i < nodes.length; i++) nodes[i].nodeValue = arabicDigits(nodes[i].nodeValue);"
WRITE_NEW = """  /* بيكتب بس لو النص اتغيّر فعلًا: كتابة نفس النص بتولّد mutation بلا داعي، والـobserver
     اللي تحت بيراقب نفس العقد — فالكتابة بلا تغيير كانت بتخلي الحلقة تلف على الفاضي. */
  for (let i = 0; i < nodes.length; i++) {
    const next = arabicDigits(nodes[i].nodeValue);
    if (next !== nodes[i].nodeValue) nodes[i].nodeValue = next;
  }"""

WATCH_OLD_HEAD = "function watchDigits() {\n  if (typeof MutationObserver !== \"function\") return;\n  const obs = new MutationObserver(function (muts) {\n    for (let i = 0; i < muts.length; i++) {"
WATCH_NEW_HEAD = """function watchDigits() {
  if (typeof MutationObserver !== "function") return;
  /* الحلقة اللي كانت بتجمّد الصفحة: الجسم ده بيكتب في الـDOM (arDigitsDom)، والكتابة بتولّد
     mutation جديد للـobserver نفسه — فالصفحة تفضل شغالة على طول ومابتترسمش ومابتردش.
     الحماية: علم busy بيمنع إعادة الدخول، وtakeRecords() بيرمي السجلات اللي كتبناها إحنا. */
  let busy = false;
  const obs = new MutationObserver(function (muts) {
    if (busy) return;
    busy = true;
    try {
      for (let i = 0; i < muts.length; i++) {"""

WATCH_OLD_TAIL = """      }
    }
  });
  obs.observe(document.body, { childList: true, subtree: true, characterData: true });
}"""
WATCH_NEW_TAIL = """      }
    } finally {
      obs.takeRecords();
      busy = false;
    }
  });
  obs.observe(document.body, { childList: true, subtree: true, characterData: true });
}"""


def main(path):
    src = open(path, encoding="utf-8").read()
    if "obs.takeRecords();" in src and "if (next !== nodes[i].nodeValue)" in src:
        print("patch-site-digits: already applied")
        return 0
    changed = 0
    if WRITE_OLD in src:
        src = src.replace(WRITE_OLD, WRITE_NEW, 1)
        changed += 1
    if WATCH_OLD_HEAD in src:
        src = src.replace(WATCH_OLD_HEAD, WATCH_NEW_HEAD, 1)
        changed += 1
    if WATCH_OLD_TAIL in src:
        src = src.replace(WATCH_OLD_TAIL, WATCH_NEW_TAIL, 1)
        changed += 1
    if changed != 3:
        print("patch-site-digits: %d of 3 edits matched in %s - the site's code moved, not patching"
              % (changed, path), file=sys.stderr)
        return 1
    open(path, "w", encoding="utf-8").write(src)
    print("patch-site-digits: applied to %s" % path)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else "webapp/src/main/assets/site/app.js"))
