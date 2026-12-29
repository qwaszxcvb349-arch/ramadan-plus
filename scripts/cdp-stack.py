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


def gates(ws, dev):
    """My own measurements, named as mine: 93a («→ السور») and 94 (mp3 requests over ten taps)."""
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
    if not d.get("kidsCard"):
        d, how = open_quran(ws, dev, d, 400)
        log("quran screen: %s" % how)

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
