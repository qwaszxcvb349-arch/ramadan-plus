#!/usr/bin/env python3
"""Read where the page's JavaScript is stuck, over the DevTools protocol.

The wrapper's WebView is hung after the kids card is tapped: the page keeps painting a little,
then stops, and `evaluateJavascript` never answers. Guessing at the cause has cost several
runs, so this asks V8 directly: attach to the WebView's own debugger socket, pause the isolate
(it answers even mid-loop), and print the call stack. Then sample the CPU profile, because a
loop that never calls anything shows up as a hot frame rather than a deep stack.

Standard library only: the CI image has python3 and no websocket package.
"""
import base64
import json
import os
import socket
import struct
import sys
import time
import urllib.request


def log(msg):
    print(msg, flush=True)


def targets(port):
    with urllib.request.urlopen("http://127.0.0.1:%d/json/list" % port, timeout=10) as r:
        return json.load(r)


class WS:
    def __init__(self, host, port, path, timeout=20):
        self.sock = socket.create_connection((host, port), timeout=timeout)
        self.sock.settimeout(timeout)
        key = base64.b64encode(os.urandom(16)).decode()
        req = (
            "GET %s HTTP/1.1\r\nHost: %s:%d\r\nUpgrade: websocket\r\n"
            "Connection: Upgrade\r\nSec-WebSocket-Key: %s\r\n"
            "Sec-WebSocket-Version: 13\r\n\r\n" % (path, host, port, key)
        )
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
        masked = bytes(b ^ mask[i % 4] for i, b in enumerate(data))
        self.sock.sendall(bytes(header) + masked)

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
            self.send({"__pong": True})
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


def frames_of(paused):
    out = []
    for f in paused.get("callFrames", [])[:25]:
        loc = f.get("location", {})
        fn = f.get("functionName") or "(anonymous)"
        url = (f.get("url") or "").split("/")[-1] or "?"
        out.append("  %s  @ %s:%s:%s" % (fn, url, loc.get("lineNumber"), loc.get("columnNumber")))
    return out


def main():
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 9222
    pause_after = float(sys.argv[2]) if len(sys.argv) > 2 else 12.0

    tl = targets(port)
    pages = [t for t in tl if t.get("type") == "page"]
    log("targets: %d, pages: %d" % (len(tl), len(pages)))
    for t in tl:
        log("  - %s %s %s" % (t.get("type"), t.get("url", "")[:70], t.get("title", "")[:30]))
    if not pages:
        log("no page target: nothing to attach to")
        return 2
    page = pages[0]
    ws_url = page["webSocketDebuggerUrl"]
    path = ws_url.split("//", 1)[1]
    path = "/" + path.split("/", 1)[1]

    ws = WS("127.0.0.1", port, path)
    log("attached to %s" % page.get("url", "")[:70])
    ws.send({"id": 1, "method": "Debugger.enable"})
    log("Debugger.enable: %s" % ("ok" if ws.wait_for(want_id=1) else "no answer"))
    ws.send({"id": 2, "method": "Runtime.evaluate", "params": {"expression": "1+1"}})
    log("liveness 1+1: %s" % ("answered" if ws.wait_for(want_id=2, timeout=8) else "NO ANSWER"))

    log("waiting %.0fs before pausing (the hang should be in place by then)" % pause_after)
    time.sleep(pause_after)

    # Five samples, not one: a single stack can land in a harmless helper. The frame that shows up
    # in every sample is the one burning the thread. Pause/resume works even mid-loop, because V8
    # interrupts the isolate for the debugger rather than waiting for it.
    seen = {}
    for i in range(5):
        mid = 10 + i * 3
        ws.send({"id": mid, "method": "Debugger.pause"})
        paused = ws.wait_for(want_method="Debugger.paused", timeout=20)
        if not paused:
            log("sample %d: Debugger.pause NO ANSWER - the isolate did not stop for the debugger" % (i + 1))
            break
        frames = paused.get("params", {}).get("callFrames", [])
        log("sample %d: reason=%s frames=%d" % (i + 1, paused.get("params", {}).get("reason"), len(frames)))
        for line in frames_of({"callFrames": frames})[:8]:
            log(line)
        for f in frames[:12]:
            cf = f.get("callFrame", f)
            key = "%s @ %s:%s" % (
                f.get("functionName") or "(anonymous)",
                (f.get("url") or "?").split("/")[-1],
                (f.get("location") or {}).get("lineNumber"),
            )
            seen[key] = seen.get(key, 0) + 1
        ws.send({"id": mid + 1, "method": "Debugger.resume"})
        ws.wait_for(want_id=mid + 1, timeout=8)
        time.sleep(0.6)

    if seen:
        log("frames seen across the samples (a frame in all five is the loop):")
        for key, n in sorted(seen.items(), key=lambda kv: -kv[1])[:15]:
            log("  %d/5  %s" % (n, key))
    return 0


if __name__ == "__main__":
    sys.exit(main())
