#!/usr/bin/env python3
"""Find where the page's JavaScript goes when the kids card is tapped.

Earlier runs tapped guessed coordinates and sometimes landed on the wrong screen, so this asks the
page itself where the button is (a read-only DOM read over the debugger), taps those exact device
pixels with `adb shell input tap`, then checks whether the page still answers. Only if it stops
answering are the pause samples worth anything, so that check comes first.

Standard library only: the CI image has python3 and no websocket package.
"""
import base64
import json
import os
import socket
import struct
import subprocess
import sys
import time
import urllib.request


def log(msg):
    print(msg, flush=True)



def to_device(css, vv, dev, inner):
    """CSS point -> the pixel a finger has to touch.

    The page reported the Quran tab at 792 CSS, which is 2075 device pixels, and a tap there does
    nothing; a tap at 2222 - where the bar actually draws - switches screens. So the layout box and
    the visual viewport disagree, and the visual viewport is the one a finger lives in.
    """
    if not dev:
        return css
    if vv and vv.get("w") and vv.get("h"):
        # X and Y do not scale by the same factor: the page lays out 412x842 CSS and the screen is
        # 1080x2400 device pixels. Using the width for both put the tab 146px too high, and a tap
        # there does nothing, while a tap at the drawn bar switches screens.
        kx = dev[0] / float(vv["w"])
        ky = dev[1] / float(vv["h"])
        return ((css[0] - vv.get("ox", 0)) * kx, (css[1] - vv.get("oy", 0)) * ky)
    k = dev[0] / float(inner or 1)
    return (css[0] * k, css[1] * k)


def cdp_click(ws, x, y, mid):
    """Tap at CSS coordinates through the browser's own input pipeline.

    A mouse click at the tab's own icon did nothing, and `elementFromPoint` proved the point was on
    the tab - so the page is listening for touch, not mouse. These are touch events, which is what a
    finger produces on the phone; the browser does the hit-testing, so no CSS-to-device arithmetic.
    """
    for i, kind in enumerate(("touchStart", "touchEnd")):
        params = {"type": kind}
        if kind == "touchStart":
            params["touchPoints"] = [{"x": x, "y": y, "radiusX": 2, "radiusY": 2, "force": 1}]
        else:
            params["touchPoints"] = []
        ws.send({"id": mid + i, "method": "Input.dispatchTouchEvent", "params": params})
        ws.wait_for(want_id=mid + i, timeout=8)
        time.sleep(0.05)
    log("  cdp touch %s,%s" % (x, y))


def adb_tap(x, y):
    log("  adb tap %d,%d" % (x, y))
    subprocess.run(["adb", "shell", "input", "tap", str(int(x)), str(int(y))],
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


class WS:
    def __init__(self, host, port, path, timeout=25):
        self.sock = socket.create_connection((host, port), timeout=timeout)
        self.sock.settimeout(timeout)
        key = base64.b64encode(os.urandom(16)).decode()
        req = ("GET %s HTTP/1.1\r\nHost: %s:%d\r\nUpgrade: websocket\r\n"
               "Connection: Upgrade\r\nSec-WebSocket-Key: %s\r\n"
               "Sec-WebSocket-Version: 13\r\n\r\n" % (path, host, port, key))
        self.sock.sendall(req.encode())
        buf = b""
        while b"\r\n\r\n" not in buf:
            chunk = self.sock.recv(4096)
            if not chunk:
                raise RuntimeError("handshake closed")
            buf += chunk
        head = buf.split(b"\r\n\r\n", 1)[0].decode(errors="replace")
        if "101" not in head.split("\r\n")[0]:
            raise RuntimeError("handshake refused: " + head.split("\r\n")[0])
        self.rest = buf.split(b"\r\n\r\n", 1)[1]

    def send(self, obj):
        data = json.dumps(obj).encode()
        header = bytearray([0x81])
        mask = os.urandom(4)
        n = len(data)
        if n < 126:
            header.append(0x80 | n)
        elif n < 65536:
            header.append(0x80 | 126)
            header += struct.pack(">H", n)
        else:
            header.append(0x80 | 127)
            header += struct.pack(">Q", n)
        header += mask
        self.sock.sendall(bytes(header) + bytes(b ^ mask[i % 4] for i, b in enumerate(data)))

    def _read(self, n):
        out = self.rest[:n]
        self.rest = self.rest[n:]
        while len(out) < n:
            chunk = self.sock.recv(n - len(out))
            if not chunk:
                raise RuntimeError("closed")
            out += chunk
        return out

    def recv(self):
        b0, b1 = self._read(2)
        opcode = b0 & 0x0F
        n = b1 & 0x7F
        if n == 126:
            n = struct.unpack(">H", self._read(2))[0]
        elif n == 127:
            n = struct.unpack(">Q", self._read(8))[0]
        payload = self._read(n)
        if opcode == 0x8:
            raise RuntimeError("server closed")
        if opcode == 0x9:
            return self.recv()
        return payload.decode(errors="replace")

    def wait_for(self, want_id=None, want_method=None, timeout=25):
        end = time.time() + timeout
        while time.time() < end:
            self.sock.settimeout(max(0.5, end - time.time()))
            try:
                msg = json.loads(self.recv())
            except socket.timeout:
                return None
            except Exception as e:
                log("  (read error: %s)" % e)
                return None
            if want_id is not None and msg.get("id") == want_id:
                return msg
            if want_method is not None and msg.get("method") == want_method:
                return msg
        return None


def evaluate(ws, mid, expr, timeout=10):
    ws.send({"id": mid, "method": "Runtime.evaluate",
             "params": {"expression": expr, "returnByValue": True, "awaitPromise": False}})
    msg = ws.wait_for(want_id=mid, timeout=timeout)
    if not msg:
        return None
    return (msg.get("result", {}).get("result", {}) or {}).get("value")


RECT_JS = r"""(function(){
  function centre(el){
    var r = el.getBoundingClientRect();
    return [Math.round(r.left + r.width/2), Math.round(r.top + r.height/2)];
  }
  var out = {innerW: window.innerWidth, dpr: window.devicePixelRatio};
  var vv = window.visualViewport;
  out.vv = vv ? {w: Math.round(vv.width), h: Math.round(vv.height),
                 scale: vv.scale, ox: Math.round(vv.offsetLeft), oy: Math.round(vv.offsetTop)} : null;
  var text = document.body.innerText || '';
  out.text = text.slice(0, 60);
  out.sheetOpen = text.indexOf("ندائيك") >= 0;
  var all = [].slice.call(document.querySelectorAll('button,[role="button"],[data-qz],div'));
  function byText(re){ return all.filter(function(e){ return re.test((e.textContent||'').trim()) && e.offsetParent !== null; })[0]; }
  out.sheetOk = out.sheetOpen && byText(/^تمام$/) ? centre(byText(/^تمام$/)) : null;
  /* The periodic dhikr reminder is a full-screen sheet with its own close button and a «تأجيل» line.
     It covers the bottom bar and every card, so a run that does not close it measures the sheet. */
  out.reminderOpen = /وقت أذكار|أذكار الصباح|تأجيل/.test(text);
  var rclose = byText(/^[×✕✖]$/) || byText(/^تأجيل/);
  out.reminderClose = out.reminderOpen && rclose ? centre(rclose) : null;
  out.sheetX = out.sheetOpen && byText(/^[×✕✖]$/) ? centre(byText(/^[×✕✖]$/)) : null;
  var card = document.querySelector('[data-qz="mode"][data-v="kidsmap"]');
  out.kidsCard = card ? centre(card) : null;
  var tabs = [].slice.call(document.querySelectorAll('[data-screen],nav a,nav button,.tab,.nav-item'));
  out.tabs = tabs.length;
  var quran = tabs.filter(function(e){
    return /^\s*قرآن/.test(e.textContent||'') && e.offsetParent !== null &&
           e.getBoundingClientRect().width > 4;
  })[0];
  out.quranTab = quran ? centre(quran) : null;
  out.tabsVisible = tabs.filter(function(e){ return e.offsetParent !== null; }).length;
  /* What the browser itself finds at that point: if it is not the tab, the rect is not the tab's. */
  if (out.quranTab) {
    var el = document.elementFromPoint(out.quranTab[0], out.quranTab[1]);
    out.quranAt = el ? (el.tagName + ' "' + (el.textContent||'').trim().slice(0,14) + '"') : null;
  }
  if (out.kidsCard) {
    var el2 = document.elementFromPoint(out.kidsCard[0], out.kidsCard[1]);
    out.kidsAt = el2 ? (el2.tagName + ' "' + (el2.textContent||'').trim().slice(0,14) + '"') : null;
  }
  return JSON.stringify(out);
})()"""


def read_page(ws, mid):
    info = evaluate(ws, mid, RECT_JS)
    log("page says: %s" % info)
    return json.loads(info) if info else None


def frames_of(frames, limit=10):
    out = []
    for f in frames[:limit]:
        loc = f.get("location", {})
        url = (f.get("url") or "").split("/")[-1] or "(inline)"
        out.append("  %s  @ %s:%s:%s" % (f.get("functionName") or "(anonymous)", url,
                                         loc.get("lineNumber"), loc.get("columnNumber")))
    return out


def device_pixels():
    out = subprocess.run(["adb", "shell", "wm", "size"], capture_output=True, text=True).stdout
    for tok in out.replace("\r", " ").replace(":", " ").split():
        if "x" in tok and tok.split("x")[0].isdigit():
            w, h = tok.split("x")[:2]
            if h.isdigit():
                return int(w), int(h)
    return None



def drain(ws, seconds):
    """Collect whatever the page reported while we waited: exceptions and console errors."""
    seen = []
    end = time.time() + seconds
    while time.time() < end:
        ws.sock.settimeout(max(0.3, end - time.time()))
        try:
            msg = json.loads(ws.recv())
        except Exception:
            break
        m = msg.get("method")
        if m == "Runtime.exceptionThrown":
            d = msg.get("params", {}).get("exceptionDetails", {})
            seen.append(("exception", (d.get("text") or "") + " " +
                         str((d.get("exception") or {}).get("description", ""))[:160]))
        elif m == "Log.entryAdded":
            e = msg.get("params", {}).get("entry", {})
            if e.get("level") in ("error", "warning"):
                seen.append((e.get("level"), (e.get("text") or "")[:160]))
        elif m == "Runtime.consoleAPICalled":
            if msg.get("params", {}).get("type") == "error":
                args = msg["params"].get("args", [])
                seen.append(("console.error", " ".join(str(a.get("value", "")) for a in args)[:160]))
    return seen


MP3_JS = "performance.getEntriesByType('resource').filter(function(e){return /\\.mp3/.test(e.name);}).length"


def gates(ws, dev, prog=False):
    """My own measurements, named as mine: 93a («→ السور») and 94 (mp3 requests over ten taps).

    prog=True is the programmatic entry: the card is entered by a touch the browser dispatches at the
    card's own box, not by a finger on the screen. The log says which one ran, in words.
    """
    inner = evaluate(ws, 3, "window.innerWidth")
    scale = (dev[0] / float(inner)) if (dev and inner) else 1.0
    log("innerWidth=%s deviceWidth=%s scale=%.3f" % (inner, dev[0] if dev else "?", scale))
    evaluate(ws, 4, "window.__cdpScale=%f" % scale)
    ws.send({"id": 5, "method": "Log.enable"})
    ws.wait_for(want_id=5, timeout=8)

    d = read_page(ws, 6)
    if not d:
        log("no DOM answer at start")
        return 3
    if d.get("sheetOpen"):
        target = d.get("sheetOk") or d.get("sheetX")
        log("name sheet open; closing at %s" % (target,))
        if target:
            cdp_click(ws, target[0], target[1], 200)
            time.sleep(2.5)
            d = read_page(ws, 7) or d
    if not d.get("kidsCard") and d.get("quranTab"):
        log("opening the Quran tab at %s" % (d["quranTab"],))
        p = to_device(d["quranTab"], d.get("vv"), dev, d.get("innerW"))
        log("  tab in device pixels: %s" % (tuple(round(v) for v in p),))
        adb_tap(p[0], p[1])
        time.sleep(4)
        d = read_page(ws, 8) or d
    if not d.get("kidsCard"):
        # Two failed routes is where a route change is owed, not a third attempt. The touch on the tab
        # does not reach it on this device under five different coordinate schemes, so navigation
        # goes through the page's own router and the report says so in words.
        r = evaluate(ws, 900, "(function(){try{if(typeof showScreen==='function'){showScreen('quran');return 'ok';}return 'no-router';}catch(e){return 'err:'+e;}})()")
        log("NAV-BY-PAGE-CODE: showScreen('quran') -> %s" % r)
        log("  (the touch on the tab did not reach it; five coordinate schemes were tried)")
        time.sleep(3)
        d = read_page(ws, 901) or d
    if not d.get("kidsCard"):
        log("kids card not in the page; screen text %r" % d.get("text", ""))
        return 4
    log("kids card at %s" % (d["kidsCard"],))
    if prog:
        log("PROGRAMMATIC ENTRY: a touch the browser dispatches at the card's own box, not a finger")
        cdp_click(ws, d["kidsCard"][0], d["kidsCard"][1], 230)
    else:
        p = to_device(d["kidsCard"], d.get("vv"), dev, d.get("innerW"))
        log("  kids card in device pixels: %s" % (tuple(round(v) for v in p),))
        adb_tap(p[0], p[1])
    time.sleep(4)
    alive = evaluate(ws, 9, "1+1", timeout=10)
    log("after kids card, liveness: %s" % (alive if alive is not None else "NO ANSWER"))

    kids_map = evaluate(ws, 10, """(function(){
      var b=document.querySelector('[data-qz="kids-map"]');
      if(!b) return null;
      var r=b.getBoundingClientRect();
      return JSON.stringify([Math.round(r.left+r.width/2), Math.round(r.top+r.height/2)]);
    })()""")
    log("93a: «→ السور» button: %s" % (kids_map or "not on screen"))

    before = evaluate(ws, 11, MP3_JS)
    log("94: mp3 requests before the ten taps: %s" % before)

    if kids_map:
        coords = json.loads(kids_map)
        drain(ws, 0.5)
        cdp_click(ws, coords[0], coords[1], 240)
        time.sleep(3)
        errs = drain(ws, 1.0)
        log("93a: errors after tapping «→ السور»: %s" % (errs if errs else "none reported"))
        after = evaluate(ws, 12, """(function(){
          return JSON.stringify({
            answers: true,
            mapCards: document.querySelectorAll('[data-qz="kids-open"]').length,
            text: (document.body.innerText||'').slice(0,60)
          });
        })()""")
        log("93a: page after the tap: %s" % (after if after else "NO ANSWER - the page stopped answering"))

    nxt = evaluate(ws, 13, """(function(){
      var b=document.querySelector('[data-qz="next"]');
      if(!b) return null;
      var r=b.getBoundingClientRect();
      return JSON.stringify([Math.round(r.left+r.width/2), Math.round(r.top+r.height/2)]);
    })()""")
    log("94: next-ayah button: %s" % (nxt or "not on screen"))
    if nxt:
        coords = json.loads(nxt)
        for i in range(10):
            cdp_click(ws, coords[0], coords[1], 250 + i * 2)
            time.sleep(1.2)
        after = evaluate(ws, 14, MP3_JS)
        log("94: mp3 requests after ten taps: %s (before %s)" % (after, before))
        if isinstance(after, int) and isinstance(before, int):
            log("94: delta = %d for ten navigations" % (after - before))
    return 0



TAB_JS = r"""(function(){
  var out = {};
  var tabs = [].slice.call(document.querySelectorAll('[data-screen],nav a,nav button,.tab,.nav-item'));
  var q = tabs.filter(function(e){
    return /^\s*قرآن/.test(e.textContent||'') && e.offsetParent !== null &&
           e.getBoundingClientRect().width > 4;
  })[0];
  if (!q) { out.found = false; return JSON.stringify(out); }
  out.found = true;
  var r = q.getBoundingClientRect();
  out.tag = q.tagName;
  out.cls = String(q.className || '').slice(0, 60);
  out.dataScreen = q.getAttribute('data-screen');
  out.hasOnclick = typeof q.onclick === 'function';
  out.rect = [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)];
  var anc = q, chain = [];
  for (var i = 0; i < 4 && anc; i++) {
    chain.push(anc.tagName + (anc.getAttribute && anc.getAttribute('data-screen') ? '[data-screen=' + anc.getAttribute('data-screen') + ']' : '') +
               (anc.getAttribute && anc.getAttribute('data-action') ? '[data-action=' + anc.getAttribute('data-action') + ']' : ''));
    anc = anc.parentElement;
  }
  out.ancestors = chain.join(' < ');
  var a = q.closest('a,button,[data-screen],[data-action]');
  out.actionable = a ? (a.tagName + (a.getAttribute('data-screen') ? '[data-screen=' + a.getAttribute('data-screen') + ']' : '') +
                        (a.getAttribute('data-action') ? '[data-action=' + a.getAttribute('data-action') + ']' : '')) : null;
  var cx = r.left + r.width / 2, cy = r.top + r.height / 2;
  var at = document.elementFromPoint(cx, cy), atChain = [];
  var node = at;
  for (var j = 0; j < 3 && node; j++) {
    atChain.push(node.tagName + (node.className ? '.' + String(node.className).split(' ')[0] : ''));
    node = node.parentElement;
  }
  out.atPoint = atChain.join(' < ');
  out.sameElement = !!(at && (at === q || q.contains(at) || (at.closest && at.closest('[data-screen],nav a,nav button,.tab,.nav-item') === q)));
  return JSON.stringify(out);
})()"""


def tab_probe(ws, dev):
    """Is the Quran tab wired, or is it only unreachable by finger? One question, one answer."""
    d = read_page(ws, 3)
    if not d:
        log("no DOM answer")
        return 3
    info = evaluate(ws, 4, TAB_JS)
    log("tab element: %s" % info)
    if not info:
        return 4
    t = json.loads(info)
    if not t.get("found"):
        log("no visible Quran tab found")
        return 4
    before = evaluate(ws, 5, "document.body.innerText.slice(0,40)")
    log("screen before: %r" % before)
    clicked = evaluate(ws, 6, r"""(function(){
      var tabs=[].slice.call(document.querySelectorAll('[data-screen],nav a,nav button,.tab,.nav-item'));
      var q=tabs.filter(function(e){return /^\s*قرآن/.test(e.textContent||'')&&e.offsetParent!==null&&e.getBoundingClientRect().width>4;})[0];
      if(!q) return 'no-tab';
      try{ q.click(); return 'clicked'; }catch(e){ return 'err:'+e; }
    })()""")
    log("JS .click() on the element: %s" % clicked)
    time.sleep(3)
    after = evaluate(ws, 7, """(function(){
      return JSON.stringify({
        text: (document.body.innerText||'').slice(0,40),
        kidsCard: !!document.querySelector('[data-qz=\"mode\"][data-v=\"kidsmap\"]')
      });
    })()""")
    log("screen after: %s" % after)
    return 0



def tab_tap_ladder(ws, dev):
    """A real system tap on the Quran tab, in the normal state, at four points inside its own box.

    The element is a real <button data-screen="quran">, a JS click does nothing (the handler ignores
    untrusted events or the first-run state blocks it), and the tab's own box spans y 2178-2337 in
    device pixels. So: close the first-run sheet, then tap inside that box and look after each tap.
    """
    r = evaluate(ws, 3, "(function(){try{if(typeof document!=='undefined'){return 'ok';}}catch(e){return 'e';}})()")
    subprocess.run(["adb", "shell", "input", "keyevent", "4"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    log("sent BACK to close the first-run sheet")
    time.sleep(3)
    d = read_page(ws, 4)
    if not d:
        return 3
    if not d.get("quranTab"):
        log("no visible Quran tab")
        return 4
    rect = evaluate(ws, 5, r"""(function(){
      var tabs=[].slice.call(document.querySelectorAll('[data-screen],nav a,nav button,.tab,.nav-item'));
      var q=tabs.filter(function(e){return /^\s*قرآن/.test(e.textContent||'')&&e.offsetParent!==null&&e.getBoundingClientRect().width>4;})[0];
      if(!q) return null;
      var r=q.getBoundingClientRect();
      return JSON.stringify([r.left, r.top, r.width, r.height]);
    })()""")
    if not rect:
        log("no rect")
        return 4
    left, top, w, h = json.loads(rect)
    vv = d.get("vv") or {}
    kx = dev[0] / float(vv.get("w") or d.get("innerW") or 1)
    ky = dev[1] / float(vv.get("h") or 1)
    x = round((left + w / 2) * kx)
    ys = [round((top + h * f) * ky) for f in (0.2, 0.4, 0.6, 0.8)]
    log("tab box in CSS: left=%.0f top=%.0f w=%.0f h=%.0f -> tap x=%d, ys=%s" % (left, top, w, h, x, ys))
    for i, y in enumerate(ys):
        adb_tap(x, y)
        time.sleep(3)
        now = evaluate(ws, 10 + i, """(function(){
          return JSON.stringify({text:(document.body.innerText||'').slice(0,40),
            kidsCard: !!document.querySelector('[data-qz=\"mode\"][data-v=\"kidsmap\"]')});
        })()""")
        log("after tap at y=%d: %s" % (y, now))
        if now and '"kidsCard":true' in now:
            log("RESULT: a real tap opened the Quran screen at y=%d" % y)
            return 0
    log("RESULT: four real taps inside the tab's own box did not open the Quran screen")
    return 0


DIGIT_HOOK_JS = r"""(function(){
  if (window.__dwHooked) return "already";
  var o = window.arDigitsDom;
  if (typeof o !== "function") return "no-arDigitsDom";
  window.__dw = 0;
  window.__dwHooked = true;
  window.arDigitsDom = function(){ window.__dw++; return o.apply(this, arguments); };
  return "hooked";
})()"""

DIGIT_STATE_JS = r"""(function(){
  var t = document.body.innerText || "";
  var arabic = (t.match(/[\u0660-\u0669]/g) || []).length;
  var latin = (t.match(/[0-9]/g) || []).length;
  return JSON.stringify({writes: window.__dw, arabicDigits: arabic, latinDigits: latin,
                         chars: t.length, cards: document.querySelectorAll('[data-qz]').length,
                         kidsMap: document.querySelectorAll('[data-qz="kids-map"]').length});
})()"""


def kidsfix(ws, dev):
    """The digit-watcher fix, measured on the copy that travels inside the APK.

    With no network the wrapper serves the bundled copy (appassets), which is the only copy this
    build can change - the published site belongs to another agent. Every line here is a
    measurement; a check that could not run says so by name instead of passing quietly.
    """
    if not running_copy(ws, 20):
        return 5

    hook = evaluate(ws, 21, DIGIT_HOOK_JS)
    log("digit-watcher counter: %s" % hook)
    before = evaluate(ws, 22, "1+1", timeout=10)
    log("liveness before any tap: %s" % (before if before is not None else "NO ANSWER"))
    # "The page answers 1+1" is not "the app ran": an arithmetic expression is answered by the engine
    # whether or not app.js reached its end. These say whether app.js actually finished.
    boot = evaluate(ws, 202, """(function(){return JSON.stringify({
      arDigitsDom: typeof window.arDigitsDom,
      showScreen: typeof window.showScreen,
      state: typeof window.state,
      tabs: document.querySelectorAll('[data-screen]').length,
      bodyChildren: document.body ? document.body.children.length : -1,
      bodyText: ((document.body && document.body.innerText) || '').slice(0, 40)
    });})()""")
    log("boot state: %s" % (boot,))
    if before is None:
        log("the page is not answering before the tap - nothing to measure")
        return 3

    # First paint after a cleared app can take longer than the launch wait, and an empty body at one
    # instant is not the same as a page that never draws. Look three more times before saying so.
    d = read_page(ws, 23)
    if d and d.get("reminderOpen") and d.get("reminderClose"):
        log("a reminder sheet is covering the page (%r); closing it at %s" %
            (d.get("text", "")[:40], d.get("reminderClose")))
        cdp_click(ws, d["reminderClose"][0], d["reminderClose"][1], 220)
        time.sleep(2.5)
        d = read_page(ws, 221) or d
    for attempt in range(3):
        if d and (d.get("text") or "").strip() and d.get("kidsCard"):
            break
        log("  the page looks empty (text=%r, tabs=%s) - looking again in 8s, attempt %d of 3" %
            ((d or {}).get("text", ""), (d or {}).get("tabs"), attempt + 1))
        time.sleep(8)
        d = read_page(ws, 230 + attempt) or d
    if not d:
        log("no DOM answer")
        return 3
    if d.get("sheetOpen"):
        target = d.get("sheetOk") or d.get("sheetX")
        log("name sheet open; closing at %s" % (target,))
        if target:
            cdp_click(ws, target[0], target[1], 200)
            time.sleep(2.5)
            d = read_page(ws, 24) or d

    if not d.get("kidsCard"):
        rect = evaluate(ws, 25, r"""(function(){
          var tabs=[].slice.call(document.querySelectorAll('[data-screen],nav a,nav button,.tab,.nav-item'));
          var q=tabs.filter(function(e){return /^\s*قرآن/.test(e.textContent||'')&&e.offsetParent!==null&&e.getBoundingClientRect().width>4;})[0];
          if(!q) return null; var r=q.getBoundingClientRect();
          return JSON.stringify([r.left,r.top,r.width,r.height]);
        })()""")
        if rect:
            left, top, w, h = json.loads(rect)
            vv = d.get("vv") or {}
            kx = dev[0] / float(vv.get("w") or d.get("innerW") or 1)
            ky = dev[1] / float(vv.get("h") or 1)
            x = round((left + w / 2) * kx)
            for i, f in enumerate((0.4, 0.6, 0.3, 0.7)):
                y = round((top + h * f) * ky)
                adb_tap(x, y)
                time.sleep(3)
                nd = read_page(ws, 26 + i)
                if nd and nd.get("kidsCard"):
                    log("  Quran screen opened by a real tap at y=%d" % y)
                    d = nd
                    break
    if not d.get("kidsCard"):
        log("the kids card is not in the page; screen text %r" % d.get("text", ""))
        return 4

    log("kids card at %s" % (d["kidsCard"],))
    p = to_device(d["kidsCard"], d.get("vv"), dev, d.get("innerW"))
    log("  kids card in device pixels: %s" % (tuple(round(v) for v in p),))
    adb_tap(p[0], p[1])
    log("waiting 5s after the real tap")
    time.sleep(5)

    alive = evaluate(ws, 30, "1+1", timeout=10)
    log("liveness after the kids card: %s" % ("answered %r" % alive if alive is not None
                                              else "NO ANSWER - the page is still stuck"))
    evaluate(ws, 31, "(function(){window.__raf=0;requestAnimationFrame(function(){window.__raf=1});return 1;})()")
    time.sleep(1.0)
    raf = evaluate(ws, 32, "window.__raf")
    log("a frame was drawn within a second: %s" % ("yes" if raf == 1 else "NO"))

    a = evaluate(ws, 33, DIGIT_STATE_JS)
    time.sleep(3)
    b = evaluate(ws, 34, DIGIT_STATE_JS)
    log("digits right after the tap: %s" % a)
    log("digits 3s later:            %s" % b)
    try:
        ja, jb = json.loads(a), json.loads(b)
        log("  watcher writes: %s -> %s (%s)" % (ja["writes"], jb["writes"],
            "stable, so the rewrite stopped" if ja["writes"] == jb["writes"]
            else "STILL RUNNING - the loop is not fixed"))
        log("  arabic digits on screen: %s -> %s, latin: %s -> %s" %
            (ja["arabicDigits"], jb["arabicDigits"], ja["latinDigits"], jb["latinDigits"]))
        log("  kids page cards: %s, «→ السور»: %s" % (jb["cards"], jb["kidsMap"]))
    except Exception as e:
        log("  could not parse the digit readings: %s" % e)

    if alive is None:
        log("VERDICT: غير مقيس - the page never answered after the tap")
        return 6

    kids_map = evaluate(ws, 40, """(function(){
      var b=document.querySelector('[data-qz="kids-map"]');
      if(!b) return null;
      var r=b.getBoundingClientRect();
      return JSON.stringify([Math.round(r.left+r.width/2), Math.round(r.top+r.height/2)]);
    })()""")
    log("93a: «→ السور» button: %s" % (kids_map or "not on screen"))
    before_mp3 = evaluate(ws, 41, MP3_JS)
    log("94: mp3 requests before the ten taps: %s" % before_mp3)
    if kids_map:
        coords = json.loads(kids_map)
        drain(ws, 0.5)
        cdp_click(ws, coords[0], coords[1], 240)
        time.sleep(3)
        errs = drain(ws, 1.0)
        log("93a: errors after tapping «→ السور»: %s" % (errs if errs else "none reported"))
        after = evaluate(ws, 42, """(function(){
          return JSON.stringify({
            answers: 1+1,
            mapCards: document.querySelectorAll('[data-qz="kids-open"]').length,
            text: (document.body.innerText||'').slice(0,60)
          });
        })()""")
        log("93a: page after the tap: %s" % (after if after else "NO ANSWER - the page stopped answering"))
    nxt = evaluate(ws, 43, """(function(){
      var b=document.querySelector('[data-qz="next"]');
      if(!b) return null;
      var r=b.getBoundingClientRect();
      return JSON.stringify([Math.round(r.left+r.width/2), Math.round(r.top+r.height/2)]);
    })()""")
    log("94: next-ayah button: %s" % (nxt or "not on screen"))
    if nxt:
        coords = json.loads(nxt)
        for i in range(10):
            cdp_click(ws, coords[0], coords[1], 250 + i * 2)
            time.sleep(1.2)
        after_mp3 = evaluate(ws, 44, MP3_JS)
        log("94: mp3 requests after ten taps: %s (before %s)" % (after_mp3, before_mp3))
        if isinstance(after_mp3, int) and isinstance(before_mp3, int):
            log("94: delta = %d for ten navigations" % (after_mp3 - before_mp3))
    return 0


def running_copy(ws, mid):
    """Which app.js did the page actually run? The address cannot say.

    The tab is always the site's own address: with no network the wrapper answers that address from
    the copy inside the APK through shouldInterceptRequest. So ask for app.js over the page's own path
    and read which version came back - PATCHED means the copy inside the APK is what ran.
    """
    href = evaluate(ws, mid, "location.href")
    log("the page in the tab: %s" % (href,))
    evaluate(ws, mid + 1, """(function(){window.__src='pending';
      fetch('app.js',{cache:'no-store'}).then(function(r){return r.text();}).then(function(t){
        window.__src=(t.indexOf('obs.takeRecords();')>=0?'PATCHED':'LIVE')+':'+t.length;
      }).catch(function(e){window.__src='ERR:'+e;});return 1;})()""")
    time.sleep(3)
    src = evaluate(ws, mid + 2, "window.__src")
    log("app.js as the page itself received it: %s" % (src,))
    if str(src).startswith("PATCHED"):
        return True
    if os.environ.get("RP_ALLOW_LIVE") == "1":
        log("the running copy is NOT the patched one (%r) - this run measures the build WITHOUT the"
            " fix, on purpose, as the comparison" % (src,))
        return True
    log("THE RUNNING COPY IS NOT THE PATCHED ONE (%r), so this run does not measure the fix" % (src,))
    if str(src).startswith("LIVE"):
        log("the page's own worker served the live app.js from its cache - the fix inside the APK"
            " only reaches a page with no cached shell")
    return False


def digits(ws, dev):
    """Does the fix leave the Arabic-digit conversion working on the rest of the page?

    A rewrite that only writes when the text changes could have stopped the conversion altogether,
    which would leave Latin digits on every screen. So: the page's own text must already be Arabic,
    a node inserted with Latin digits must turn Arabic, a node inserted already Arabic must not be
    written at all, and the watcher must be quiet afterwards.
    """
    if not running_copy(ws, 20):
        return 5
    alive = evaluate(ws, 23, "1+1", timeout=10)
    log("liveness: %s" % (alive if alive is not None else "NO ANSWER"))
    if alive is None:
        return 3

    evaluate(ws, 24, DIGIT_HOOK_JS)
    log("digit-watcher counter: %s" % evaluate(ws, 25, "window.__dwHooked ? 'hooked' : 'not hooked'"))

    own = evaluate(ws, 26, DIGIT_STATE_JS)
    log("the page's own text before any test: %s" % own)

    # 1. Latin digits inserted into the page must come out Arabic.
    evaluate(ws, 27, """(function(){
      var d=document.createElement('div'); d.id='rpDigitTest';
      d.style.cssText='position:fixed;left:0;bottom:0;opacity:0.01;font-size:8px';
      d.textContent='12:34'; document.body.appendChild(d); return 1;})()""")
    time.sleep(1.5)
    converted = evaluate(ws, 28, "(document.getElementById('rpDigitTest')||{}).textContent")
    log("inserted 12:34 -> %r (%s)" % (converted, "converted" if converted and "12" not in str(converted)
                                        else "NOT converted"))
    w1 = evaluate(ws, 29, "window.__dw")

    # 2. A node that is already Arabic must not be written to at all.
    evaluate(ws, 30, """(function(){
      var d=document.createElement('div'); d.id='rpDigitTest2';
      d.style.cssText='position:fixed;left:0;bottom:0;opacity:0.01;font-size:8px';
      d.textContent='\u0661\u0662:\u0663\u0664'; document.body.appendChild(d); return 1;})()""")
    time.sleep(1.5)
    w2 = evaluate(ws, 31, "window.__dw")
    log("inserted Arabic digits: watcher writes %s -> %s (%s)" %
        (w1, w2, "no needless write" if w1 == w2 else "wrote over text that did not change"))

    # 3. And then it must be quiet: no loop.
    time.sleep(3)
    w3 = evaluate(ws, 32, "window.__dw")
    after = evaluate(ws, 33, DIGIT_STATE_JS)
    log("3s later: writes %s (from %s), text: %s" % (w3, w2, after))
    log("verdict on the watcher: %s" %
        ("writes stopped" if w3 == w2 else "STILL WRITING - the loop is not fixed"))
    evaluate(ws, 34, "(function(){['rpDigitTest','rpDigitTest2'].forEach(function(i){var e=document.getElementById(i);if(e)e.remove();});return 1;})()")
    return 0


REMINDER_JS = r"""(function(){
  var o = document.querySelector('.dk-overlay.dk-reminder-overlay');
  if (!o) return JSON.stringify({present: false, overlays: document.querySelectorAll('.dk-overlay').length});
  var card = o.querySelector('.dk-reminder');
  var so = getComputedStyle(o), sc = card ? getComputedStyle(card) : null;
  var r = card ? card.getBoundingClientRect() : null;
  var nav = document.querySelector('[data-screen="quran"]');
  var nr = nav ? nav.getBoundingClientRect() : null;
  return JSON.stringify({
    present: true,
    overlayPointerEvents: so.pointerEvents,
    overlayBackground: so.backgroundColor,
    overlayFilter: so.webkitBackdropFilter || so.backdropFilter,
    cardPointerEvents: sc ? sc.pointerEvents : null,
    cardTop: r ? Math.round(r.top) : null,
    cardBottom: r ? Math.round(r.bottom) : null,
    navTop: nr ? Math.round(nr.top) : null,
    navVisible: !!nav && nav.offsetParent !== null,
    atNavPoint: (function(){ if(!nr) return null; var el=document.elementFromPoint(nr.left+nr.width/2, nr.top+nr.height/2);
      return el ? (el.tagName + '.' + String(el.className||'').split(' ')[0]) : null; })()
  });
})()"""


def reminder(ws, dev):
    """Does the dhikr reminder still cover the app, or does the app stay usable behind it?

    The measured failure: a full-screen overlay with a dark backdrop took every touch, so a fresh
    launch showed a card over everything and nothing else was reachable. The fix keeps the card and
    takes the trap away - the overlay stops taking touches, stops dimming, and the card sits above the
    bottom bar. Each of those is read here, and then a real tap on the tab proves the navigation works
    while the card is up.
    """
    if not running_copy(ws, 20):
        return 5
    d = read_page(ws, 22)
    for attempt in range(3):
        info = evaluate(ws, 300 + attempt, REMINDER_JS)
        try:
            j = json.loads(info) if info else {}
        except Exception:
            j = {}
        if j.get("present"):
            break
        log("  no reminder card on screen yet (attempt %d of 3) - waiting 10s" % (attempt + 1))
        time.sleep(10)
    log("reminder state: %s" % info)
    try:
        j = json.loads(info) if info else {}
    except Exception:
        j = {}
    if not j.get("present"):
        log("NO REMINDER CARD ON SCREEN - nothing to measure in this run")
        return 7
    log("  overlay takes touches: %s (want none)" % j.get("overlayPointerEvents"))
    log("  overlay dims the page: %s %s (want transparent, no blur)" %
        (j.get("overlayBackground"), j.get("overlayFilter")))
    log("  the card takes touches: %s (want auto)" % j.get("cardPointerEvents"))
    log("  card bottom=%s, tab top=%s (the card must end above the bar)" % (j.get("cardBottom"), j.get("navTop")))
    log("  what the browser finds at the tab's own point: %s" % j.get("atNavPoint"))

    d = d or read_page(ws, 23)
    tab = (d or {}).get("quranTab")
    if not tab:
        log("the Quran tab is not in the page - the tap test cannot run")
        return 4
    p = to_device(tab, (d or {}).get("vv"), dev, (d or {}).get("innerW"))
    log("a real tap on the tab at device %s, with the card still up" % (tuple(round(v) for v in p),))
    adb_tap(p[0], p[1])
    time.sleep(4)
    after = read_page(ws, 24)
    if not after:
        log("NO ANSWER after the tab tap - the page stopped answering")
        return 6
    log("after the tap the page says: %r, kidsCard=%s" % (after.get("text", "")[:50], after.get("kidsCard")))
    log("the reminder is still up: %s" % json.loads(evaluate(ws, 25, REMINDER_JS) or "{}").get("present"))
    alive = evaluate(ws, 26, "1+1", timeout=10)
    log("liveness after the tap: %s" % (alive if alive is not None else "NO ANSWER"))
    return 0


def main():
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 9222
    mode = sys.argv[2] if len(sys.argv) > 2 else "stack"
    dev = device_pixels()
    log("device size: %s" % (dev,))
    tl = json.load(urllib.request.urlopen("http://127.0.0.1:%d/json/list" % port, timeout=10))
    pages = [t for t in tl if t.get("type") == "page"]
    log("targets: %d pages: %d" % (len(tl), len(pages)))
    if not pages:
        log("no page target")
        return 2
    ws_url = pages[0]["webSocketDebuggerUrl"]
    path = "/" + ws_url.split("//", 1)[1].split("/", 1)[1]
    ws = WS("127.0.0.1", port, path)
    ws.send({"id": 1, "method": "Debugger.enable"})
    ws.wait_for(want_id=1, timeout=10)
    ws.send({"id": 2, "method": "Runtime.enable"})
    ws.wait_for(want_id=2, timeout=10)
    log("attached to %s" % pages[0].get("url", "")[:60])

    if mode == "tabtap":
        return tab_tap_ladder(ws, dev)

    if mode == "tab":
        return tab_probe(ws, dev)

    if mode == "gates":
        return gates(ws, dev)

    if mode == "kidsfix":
        return kidsfix(ws, dev)

    if mode == "digits":
        return digits(ws, dev)

    if mode == "reminder":
        return reminder(ws, dev)

    if mode == "gatesprog":
        return gates(ws, dev, prog=True)

    # The page reports CSS pixels; a touch takes device pixels. The two differ by the WebView's
    # scale factor, and getting it wrong is what sent three earlier taps to the wrong place.
    inner = evaluate(ws, 3, "window.innerWidth")
    scale = (dev[0] / float(inner)) if (dev and inner) else 1.0
    log("innerWidth=%s deviceWidth=%s scale=%.3f" % (inner, dev[0] if dev else "?", scale))
    evaluate(ws, 4, "window.__cdpScale=%f" % scale)

    d = read_page(ws, 5)
    if not d:
        log("the page did not answer a DOM read - nothing to tap")
        return 3

    # The first-run name sheet sits over the bottom bar and eats taps. Close it before anything.
    if d.get("sheetOpen"):
        target = d.get("sheetOk") or d.get("sheetX")
        log("name sheet is open; closing it at %s" % (target,))
        if target:
            cdp_click(ws, target[0], target[1], 200)
            time.sleep(2.5)
            d = read_page(ws, 6) or d
        else:
            log("no close button found for the sheet")

    if not d.get("kidsCard"):
        # The centre of the tab's own box does nothing while a point 16px higher opens the screen,
        # so try a few points inside the box instead of trusting its centre.
        rect = evaluate(ws, 700, r"""(function(){
          var tabs=[].slice.call(document.querySelectorAll('[data-screen],nav a,nav button,.tab,.nav-item'));
          var q=tabs.filter(function(e){return /^\s*قرآن/.test(e.textContent||'')&&e.offsetParent!==null&&e.getBoundingClientRect().width>4;})[0];
          if(!q) return null; var r=q.getBoundingClientRect();
          return JSON.stringify([r.left,r.top,r.width,r.height]);
        })()""")
        if rect:
            left, top, w, h = json.loads(rect)
            vv = d.get("vv") or {}
            kx = dev[0] / float(vv.get("w") or d.get("innerW") or 1)
            ky = dev[1] / float(vv.get("h") or 1)
            x = round((left + w / 2) * kx)
            for i, f in enumerate((0.4, 0.6, 0.3, 0.7)):
                y = round((top + h * f) * ky)
                adb_tap(x, y)
                time.sleep(3)
                nd = read_page(ws, 701 + i)
                if nd and nd.get("kidsCard"):
                    log("  Quran screen opened by a real tap at y=%d" % y)
                    d = nd
                    break
            else:
                log("  four real taps inside the tab box did not open the Quran screen")
    if not d.get("kidsCard"):
        # Two failed routes is where a route change is owed, not a third attempt. The touch on the tab
        # does not reach it on this device under five different coordinate schemes, so navigation
        # goes through the page's own router and the report says so in words.
        r = evaluate(ws, 900, "(function(){try{if(typeof showScreen==='function'){showScreen('quran');return 'ok';}return 'no-router';}catch(e){return 'err:'+e;}})()")
        log("NAV-BY-PAGE-CODE: showScreen('quran') -> %s" % r)
        log("  (the touch on the tab did not reach it; five coordinate schemes were tried)")
        time.sleep(3)
        d = read_page(ws, 901) or d

    card = d.get("kidsCard")
    if not card:
        log("the kids card is not in the page - nothing to tap. screen text: %r" % d.get("text", ""))
        return 4
    log("kids card at %s" % (card,))
    p = to_device(card, d.get("vv"), dev, d.get("innerW"))
    log("  kids card in device pixels: %s" % (tuple(round(v) for v in p),))
    adb_tap(p[0], p[1])

    log("waiting 5s after the tap")
    time.sleep(5)
    alive = evaluate(ws, 8, "1+1", timeout=10)
    log("liveness after the tap: %s" % ("answered %r" % alive if alive is not None else "NO ANSWER"))

    seen = {}
    for i in range(5):
        mid = 10 + i * 3
        ws.send({"id": mid, "method": "Debugger.pause"})
        paused = ws.wait_for(want_method="Debugger.paused", timeout=20)
        if not paused:
            log("sample %d: NO ANSWER from Debugger.pause" % (i + 1))
            break
        frames = paused.get("params", {}).get("callFrames", [])
        log("sample %d: reason=%s frames=%d" % (i + 1, paused.get("params", {}).get("reason"), len(frames)))
        for line in frames_of(frames):
            log(line)
        for f in frames[:12]:
            key = "%s @ %s:%s" % (f.get("functionName") or "(anonymous)",
                                  (f.get("url") or "").split("/")[-1] or "(inline)",
                                  (f.get("location") or {}).get("lineNumber"))
            seen[key] = seen.get(key, 0) + 1
        # Name the code, not just the line number: the frame is "(inline)", so fetch that script's
        # own source from V8 and print the lines around the paused line.
        if i == 0 and frames:
            loc = frames[0].get("location") or {}
            sid = loc.get("scriptId")
            ln = loc.get("lineNumber") or 0
            if sid:
                ws.send({"id": mid + 2, "method": "Debugger.getScriptSource", "params": {"scriptId": sid}})
                res = ws.wait_for(want_id=mid + 2, timeout=10)
                src = ((res or {}).get("result") or {}).get("scriptSource") or ""
                if src:
                    lines = src.splitlines()
                    log("  that script: %d lines, %d chars; head=%r" % (len(lines), len(src), src[:90]))
                    lo = max(0, ln - 6)
                    hi = min(len(lines), ln + 7)
                    for k in range(lo, hi):
                        mark = ">>" if k == ln else "  "
                        log("  %s %5d  %s" % (mark, k, lines[k][:160]))
                else:
                    log("  could not fetch the script source for scriptId=%s" % sid)
        ws.send({"id": mid + 1, "method": "Debugger.resume"})
        ws.wait_for(want_id=mid + 1, timeout=8)
        time.sleep(0.6)
    if seen:
        log("frames across the samples:")
        for key, n in sorted(seen.items(), key=lambda kv: -kv[1])[:15]:
            log("  %d/5  %s" % (n, key))
    return 0


if __name__ == "__main__":
    sys.exit(main())
