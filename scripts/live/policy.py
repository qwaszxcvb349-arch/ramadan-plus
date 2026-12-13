#!/usr/bin/env python3
"""Publication policy for the live page.

Everything the page can publish passes through here first, and the default is
DROP: a branch, a file path, a capture name or a diff line that is not on the
allowlist never reaches the repository, and the repository is public.

Policy file: docs/live/policy.json (next to the page).

  branches   branch names/globs allowed to appear at all
  paths      file paths/globs allowed in the code feed
  deny_paths files that are always dropped, whatever else says otherwise
  frames     capture file names/globs allowed as pictures
  redact     { "capture-name": [[x1,y1,x2,y2], ...] } blacked out before publish
  max_dropped_lines  a diff with more removed lines than this is dropped whole

Used by scripts/live/publish.py and scripts/live/record_commit.py.
"""

from __future__ import annotations

import json
import os
import re
from datetime import datetime, timezone

LIVE_DIR = os.path.join("docs", "live")
POLICY = os.path.join(LIVE_DIR, "policy.json")
FILTER_LOG = os.path.join(LIVE_DIR, "filter.json")
MAX_FILTER_EVENTS = 20

DEFAULT_POLICY = {
    "branches": [],
    "synthetic_required": [],
    "identifiers": {},
    "paths": [],
    "deny_paths": [],
    "frames": [],
    "redact": {},
    "max_dropped_lines": 3,
}

# Anything that smells like a credential, in an added line.
SECRET_PATTERNS = [
    r"(?i)\b(api[_-]?key|apikey|secret|client[_-]?secret|access[_-]?key|private[_-]?key|auth[_-]?token|access[_-]?token|refresh[_-]?token|bearer|password|passwd|pwd|passphrase)\b\s*[:=]",
    r"(?i)\b(token)\b\s*[:=]\s*\S",
    r"-----BEGIN [A-Z ]*PRIVATE KEY-----",
    r"\bghp_[A-Za-z0-9]{20,}",
    r"\bgithub_pat_[A-Za-z0-9_]{20,}",
    r"\bsk-[A-Za-z0-9]{16,}",
    r"\bAIza[0-9A-Za-z_\-]{30,}",
    r"\bxox[baprs]-[A-Za-z0-9-]{10,}",
    r"\bAKIA[0-9A-Z]{12,}",
    r"\beyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}",
    r"(?i)\b[a-z][a-z0-9+.-]*://[^/\s:@]+:[^/\s@]+@",       # scheme://user:pass@host
    r"\b[0-9a-fA-F]{32,}\b",                                 # long hex (keys, hashes)
    r"\b[A-Za-z0-9+/]{40,}={0,2}\b",                         # long base64
    r"(?i)\b(service[_-]?account|firebase|fcm|smtp)\b.*[:=].*\S{12,}",
]


def _glob_to_re(pattern: str) -> re.Pattern:
    """gitignore-ish glob: ** crosses directories, * does not."""
    out = []
    i = 0
    while i < len(pattern):
        c = pattern[i]
        if c == "*":
            if pattern[i:i + 2] == "**":
                out.append(".*")
                i += 2
                if i < len(pattern) and pattern[i] == "/":
                    i += 1
                continue
            out.append("[^/]*")
        elif c == "?":
            out.append("[^/]")
        else:
            out.append(re.escape(c))
        i += 1
    return re.compile("^" + "".join(out) + "$")


_CACHE: dict[str, re.Pattern] = {}


def matches(value: str, patterns: list[str]) -> bool:
    for p in patterns or []:
        rx = _CACHE.get(p) or _glob_to_re(p)
        _CACHE[p] = rx
        if rx.match(value):
            return True
    return False


def load(root: str = ".") -> dict:
    path = os.path.join(root, POLICY)
    policy = dict(DEFAULT_POLICY)
    if os.path.exists(path):
        try:
            with open(path, encoding="utf-8") as fh:
                data = json.load(fh)
            if isinstance(data, dict):
                policy.update({k: v for k, v in data.items() if v is not None})
        except (json.JSONDecodeError, OSError):
            pass
    return policy


def branch_allowed(branch: str, policy: dict) -> bool:
    if not policy.get("branches"):
        return False            # no list configured means nothing is allowed
    return matches(branch or "", policy["branches"])


def path_allowed(path: str, policy: dict) -> bool:
    path = (path or "").lstrip("./")
    if not path:
        return False
    if matches(path, policy.get("deny_paths") or []):
        return False
    if "/." in path or path.startswith("."):
        return False            # any dotfile or dot-directory
    return matches(path, policy.get("paths") or [])


PREFIX = re.compile(r"^\d{8}T\d{6}Z-[0-9a-f]{7}-")


def _capture_names(name: str) -> list[str]:
    """A published picture is <stamp>-<sha>-<capture>.png; match the capture too."""
    base = os.path.basename(name or "")
    names = [base]
    stripped = PREFIX.sub("", base)
    if stripped != base:
        names.append(stripped)
    return names


def frame_allowed(name: str, policy: dict) -> bool:
    patterns = policy.get("frames") or []
    return any(matches(n, patterns) for n in _capture_names(name))


def redact_boxes(name: str, policy: dict) -> dict:
    """What must be drawn over this capture: {"boxes": [[x1,y1,x2,y2], ...], "mode": "blur"|"black"}.

    Boxes may be fractions of the image (all four values <= 1) or pixels. A
    profile that matches but has no boxes means nothing to redact; no profile
    means nothing to redact either, and the capture allowlist already decided
    whether it may be published at all.
    """
    red = policy.get("redact") or {}
    for key, spec in red.items():
        if not any(matches(n, [key]) for n in _capture_names(name)):
            continue
        if isinstance(spec, dict):
            return {"boxes": spec.get("boxes") or [], "mode": spec.get("mode", "black")}
        return {"boxes": spec or [], "mode": "black"}      # old list form: black boxes
    return {"boxes": [], "mode": "black"}


def line_is_secret(line: str) -> bool:
    body = line[1:] if line[:1] in "+-" else line
    for pat in SECRET_PATTERNS:
        if re.search(pat, body):
            return True
    return False


def scrub_diff(diff: str, path: str, policy: dict) -> tuple[str | None, int]:
    """Return (clean_diff_or_None, dropped_line_count).

    None means the whole diff goes: a secret line, too many suspect lines, or a
    path that must never be shown.
    """
    if not diff:
        return None, 0
    if not path_allowed(path, policy):
        return None, len(diff.splitlines())

    kept, dropped = [], 0
    for line in diff.splitlines():
        if line[:1] in ("+", "-") and line[1:].strip() and line_is_secret(line):
            dropped += 1
            continue
        kept.append(line)
    if dropped:
        return None, dropped      # when in doubt, drop the whole hunk
    return "\n".join(kept), 0


def record_filter(root: str, kept: int, dropped: int, note: str) -> None:
    """Leave a visible trace that filtering ran, even when it dropped nothing."""
    path = os.path.join(root, FILTER_LOG)
    events = []
    if os.path.exists(path):
        try:
            with open(path, encoding="utf-8") as fh:
                data = json.load(fh)
            if isinstance(data, dict):
                events = data.get("events") or []
        except (json.JSONDecodeError, OSError):
            events = []
    event = {
        "ts": datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z"),
        "kept": int(kept),
        "dropped": int(dropped),
        "note": note,
    }
    # A publisher that lost a push race retries from the fresh main and filters the
    # same capture set again. That must not stack duplicate lines in the record.
    if events and events[-1].get("note") == note and events[-1].get("kept") == int(kept) \
            and events[-1].get("dropped") == int(dropped):
        events[-1] = event
    else:
        events.append(event)
    events = events[-MAX_FILTER_EVENTS:]
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        json.dump({"updated": events[-1]["ts"], "events": events}, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


# ---- synthetic content and identifiers --------------------------------------

def needs_synthetic(name: str, policy: dict) -> bool:
    """True when this capture may only be published if it is declared synthetic."""
    return any(matches(n, policy.get("synthetic_required") or []) for n in _capture_names(name))


def synthetic_declared(name: str, declarations: dict) -> bool:
    """A declaration says: this capture shows invented people and content.

    Accepts {"files": {"capture.png": {...}}, "all": true} or a plain
    {"capture.png": true}.
    """
    if not declarations:
        return False
    base = os.path.basename(name)
    stripped = PREFIX.sub("", base)
    files = declarations.get("files") if isinstance(declarations.get("files"), dict) else declarations
    for key, value in (files or {}).items():
        if key in ("all", "*"):
            continue
        if any(matches(n, [key]) for n in (base, stripped)):
            return bool(value) if not isinstance(value, dict) else bool(value.get("synthetic", True))
    if declarations.get("all") is True:
        return True
    return False


def identifier_hits(words: list, policy: dict) -> list:
    """words: [(text, x, y, w, h, conf)] from OCR. Returns boxes around identifiers."""
    spec = policy.get("identifiers") or {}
    patterns = [re.compile(p) for p in (spec.get("patterns") or [])]
    names = [n.lower() for n in (spec.get("names") or [])]
    pad = int(spec.get("pad") or 8)
    boxes = []
    for text, x, y, w, h, conf in words:
        if not text or conf < 35:
            continue
        low = text.lower()
        if any(rx.search(text) for rx in patterns) or any(n and n in low for n in names):
            boxes.append([max(0, x - pad), max(0, y - pad), x + w + pad, y + h + pad])
    return boxes
