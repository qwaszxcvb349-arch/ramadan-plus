#!/usr/bin/env python3
"""Feed the RAMADAN+ live page (docs/live/).

Two things the page reads, both under docs/live/:

  frames/<file>.png   the screenshots themselves
  frames.json         manifest, newest frame first
  status.jsonl        activity log, one JSON object per line, append-only

This script writes those files. It never touches the app source.

  # publish one or more screenshots (a capture step does this after a device run)
  scripts/live/publish.py frame shot1.png shot2.png \
      --commit 1bed75d --version 0.4.0-preview --run 49111150297 \
      --branch nav/screens

  # append an activity line
  scripts/live/publish.py log "تم بناء APK لنسخة 0.4.0" \
      --event compiled --state running --commit 1bed75d

  # append a code line (a file that changed, or a command that ran)
  scripts/live/publish.py code --file ui/calls/CallInfo.kt --kind edited \
      --add 180 --del 12 --say "كتب شاشة تفاصيل المكالمة" --commit a61b8d8 \
      --diff-file /tmp/callinfo.patch

  # add --push to commit and push the change (needs a token with contents:write)
  scripts/live/publish.py log "..." --push

Times are written in UTC (ISO 8601, trailing Z). The page shows them in Cairo time.
"""

from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import tempfile
import sys
from datetime import datetime, timezone

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import policy as policy_mod

LIVE_DIR = os.path.join("docs", "live")
FRAMES_DIR = os.path.join(LIVE_DIR, "frames")
MANIFEST = os.path.join(LIVE_DIR, "frames.json")
STATUS = os.path.join(LIVE_DIR, "status.jsonl")
CODE = os.path.join(LIVE_DIR, "code.jsonl")

MAX_FRAMES = 40       # frames kept in the manifest (and on disk)
MAX_LOG_LINES = 500   # status lines kept
MAX_CODE_LINES = 400  # code lines kept

# Arabic labels for the names scripts/emulator-checks.sh writes.
LABELS = {
    "screenshot-home.png": "الشاشة الرئيسية",
    "screenshot-home-bottom.png": "الرئيسية — الشريط السفلي",
    "screenshot-home-return.png": "العودة إلى الرئيسية",
    "screenshot-relaunch.png": "بعد إعادة التشغيل",
    "screenshot-quran-modes.png": "القرآن — الأوضاع الثلاثة",
    "screenshot-quran-khatma.png": "القرآن — الختمة",
    "screenshot-quran-juz.png": "القرآن — الجزء",
    "screenshot-quran-advance.png": "القرآن — الانتقال",
    "screenshot-quran-follow-baqarah.png": "القرآن — متابعة البقرة",
    "screenshot-mushaf-page.png": "المصحف — الصفحة",
    "screenshot-mushaf-page1.png": "المصحف — الصفحة الأولى",
    "screenshot-mushaf-after-page1.png": "المصحف — بعد الصفحة الأولى",
    "screenshot-mushaf-page-later.png": "المصحف — صفحة تالية",
    "screenshot-mushaf-surah-start.png": "المصحف — بداية سورة",
    "screenshot-mushaf-word-tap.png": "المصحف — لمس كلمة",
    "screenshot-prayer-times.png": "مواقيت الصلاة",
    "screenshot-prayer-times-bottom.png": "مواقيت الصلاة — الأسفل",
    "screenshot-prayer-cities.png": "اختيار المدينة",
    "screenshot-prayer-qena.png": "المواقيت في قنا",
    "screenshot-prayer-large-font.png": "المواقيت — خط كبير",
    "screenshot-prayer-large-font-long-city.png": "المواقيت — خط كبير ومدينة طويلة",
    "screenshot-prayer-exact-denied.png": "الموقع الدقيق — مرفوض",
    "screenshot-prayer-notifications-denied.png": "الإشعارات — مرفوضة",
    "screenshot-adhan-settings.png": "إعدادات الأذان",
    "screenshot-adhan-picker-fresh.png": "اختيار الأذان",
    "screenshot-adhan-picker-selected.png": "الأذان المختار",
    "screenshot-adhan-picker-bottom.png": "اختيار الأذان — الأسفل",
    "screenshot-adhkar-morning.png": "أذكار الصباح",
    "screenshot-adhkar-sections.png": "أقسام الأذكار",
    "screenshot-adhkar-counter.png": "عدّاد الأذكار",
    "screenshot-adhkar-after-prayer.png": "أذكار بعد الصلاة",
    "screenshot-deeds.png": "الأعمال اليومية",
    "screenshot-deeds-bottom.png": "الأعمال اليومية — الأسفل",
    "screenshot-points-history.png": "سجل النقاط",
    "screenshot-rewards-hub.png": "المكافآت",
    "screenshot-rewards-badges.png": "الشارات",
    "screenshot-rewards-certificates.png": "الشهادات",
    "screenshot-rewards-frames.png": "إطارات الملف",
    "screenshot-rewards-titles.png": "عناوين المكافآت",
    "screenshot-greeting-cards.png": "بطاقات التهنئة",
    "screenshot-family-hub.png": "العائلة",
    "screenshot-friends-empty.png": "الأصدقاء — فارغ",
    "screenshot-friends-offline.png": "الأصدقاء",
    "screenshot-groups-empty.png": "المجموعات — فارغة",
    "screenshot-gifts-empty.png": "الهدايا — فارغة",
    "screenshot-chat-list-empty.png": "المحادثات — فارغة",
    "screenshot-chats-signed-in.png": "المحادثات — مسجّل الدخول",
    # The composer in its three states. Each label names the state, because a frame called
    # "the thread" cannot answer the question the frame was taken to answer.
    "screenshot-chat-thread-idle.png": "المحادثة — الكومپوزر خامل، مفيش حاجة فوقه",
    "screenshot-chat-sticker-panel.png": "المحادثة — شيت الستيكر مفتوح",
    "screenshot-chat-thread-recording.png": "المحادثة — بيسجّل رسالة صوتية",
    "screenshot-session-signin.png": "تسجيل الدخول",
    "screenshot-account-tab.png": "تبويب الحساب",
    "screenshot-account-tab-bottom.png": "تبويب الحساب — الأسفل",
    "screenshot-account-email.png": "الحساب — البريد",
    "screenshot-account-signed-in.png": "الحساب — مسجّل الدخول",
    "screenshot-identity.png": "الهوية",
    "screenshot-identity-signed-in.png": "الهوية — مسجّل الدخول",
    "screenshot-assistant-no-session.png": "المساعد",
    "screenshot-kids-page.png": "وضع الأطفال",
    "screenshot-kids-reciter.png": "وضع الأطفال — القارئ",
    "screenshot-kids-repeat-after-me.png": "وضع الأطفال — ردد معي",
    "screenshot-listening.png": "الاستماع",
    "screenshot-backup.png": "النسخ الاحتياطي",
    "screenshot-about-credits.png": "عن التطبيق والمصادر",
    "screenshot-location-before.png": "الموقع — قبل",
    "screenshot-location-after.png": "الموقع — بعد",
    "screenshot-fixed-clock-home.png": "الرئيسية — ساعة ثابتة",
    "screenshot-fixed-clock-home-qena.png": "الرئيسية — ساعة ثابتة في قنا",
    "screenshot-fixed-clock-prayer-qena.png": "المواقيت — ساعة ثابتة في قنا",
    "screenshot-push-poll-notification.png": "إشعار الاستفتاء",
    # وضع واتساب: a label per screen, because "mode chats" and "mode wa_tab_you" are file names,
    # and the page is what he opens to judge the build.
    "screenshot-mode-chats.png": "وضع واتساب — المحادثات",
    "screenshot-mode-wa_tab_updates.png": "وضع واتساب — التحديثات",
    "screenshot-mode-wa_tab_calls.png": "وضع واتساب — المكالمات",
    "screenshot-mode-wa_tab_contacts.png": "وضع واتساب — جهات الاتصال",
    "screenshot-mode-wa_tab_you.png": "وضع واتساب — حسابي",
    "screenshot-mode-exit.png": "وضع واتساب — خروج رجع للجانب الديني",
}


def utc_now() -> str:
    return datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


def norm_ts(value: str | None) -> str:
    """Accept an ISO stamp (with or without zone) or epoch seconds; return UTC ISO."""
    if not value:
        return utc_now()
    v = str(value).strip()
    if v.isdigit():
        return datetime.fromtimestamp(int(v), timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")
    d = datetime.fromisoformat(v.replace("Z", "+00:00"))
    if d.tzinfo is None:
        d = d.replace(tzinfo=timezone.utc)
    return d.astimezone(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


def label_for(path: str) -> str:
    name = os.path.basename(path).lower()
    if name in LABELS:
        return LABELS[name]
    # A resized or prefixed copy (seed-screenshot-home.png, home.png) still matches.
    for key in sorted(LABELS, key=len, reverse=True):
        if name.endswith(key) or key in name:
            return LABELS[key]
    return os.path.splitext(name)[0].replace("screenshot-", "").replace("-", " ")


def load_manifest() -> list[dict]:
    if not os.path.exists(MANIFEST):
        return []
    try:
        with open(MANIFEST, encoding="utf-8") as fh:
            data = json.load(fh)
    except (json.JSONDecodeError, OSError):
        return []
    frames = data.get("frames") if isinstance(data, dict) else data
    return frames if isinstance(frames, list) else []


def write_manifest(frames: list[dict]) -> None:
    os.makedirs(LIVE_DIR, exist_ok=True)
    payload = {"updated": utc_now(), "note": "newest frame first", "frames": frames}
    with open(MANIFEST, "w", encoding="utf-8") as fh:
        json.dump(payload, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


def image_size(tool: str, src: str):
    try:
        out = subprocess.check_output([tool.replace("magick", "identify").replace("convert", "identify"),
                                       "-format", "%w %h", src], text=True,
                                      stderr=subprocess.DEVNULL).split()
        return int(out[0]), int(out[1])
    except Exception:
        return None


def redact_image(src: str, dest: str, spec: dict) -> int:
    """Draw the redaction boxes over a copy of the image.

    Blur mode builds a mask of the boxes, blurs the whole picture once, and
    composites the blurred copy through the mask - so the boxes land exactly
    where the policy says and nothing outside them changes. Black mode just draws.
    Returns the number of boxes drawn, or -1 when it could not be done.
    """
    boxes = (spec or {}).get("boxes") or []
    mode = (spec or {}).get("mode") or "black"
    if not boxes:
        shutil.copyfile(src, dest)
        return 0
    tool = shutil.which("magick") or shutil.which("convert")
    if not tool:
        return -1
    size = image_size(tool, src)
    if not size:
        return -1
    w, h = size

    rects = []
    for box in boxes:
        x1, y1, x2, y2 = [float(v) for v in box]
        if max(x1, y1, x2, y2) <= 1.0:          # fractions of the picture
            x1, x2 = x1 * w, x2 * w
            y1, y2 = y1 * h, y2 * h
        x1, y1, x2, y2 = [max(0, int(round(v))) for v in (x1, y1, x2, y2)]
        x2, y2 = min(w, x2), min(h, y2)
        if x2 - x1 > 0 and y2 - y1 > 0:
            rects.append((x1, y1, x2, y2))
    if not rects:
        shutil.copyfile(src, dest)
        return 0

    if mode != "blur":
        cmd = [tool, src, "-fill", "black"]
        for x1, y1, x2, y2 in rects:
            cmd += ["-draw", f"rectangle {x1},{y1} {x2},{y2}"]
        cmd += ["-strip", dest]
        return len(rects) if subprocess.call(cmd, stdout=subprocess.DEVNULL,
                                             stderr=subprocess.DEVNULL) == 0 else -1

    blurred = tempfile.mktemp(suffix=".png")
    mask = tempfile.mktemp(suffix=".png")
    try:
        if subprocess.call([tool, src, "-blur", "0x20", blurred],
                           stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL) != 0:
            return -1
        draw = [tool, "-size", f"{w}x{h}", "xc:black", "-fill", "white"]
        for x1, y1, x2, y2 in rects:
            draw += ["-draw", f"rectangle {x1},{y1} {x2},{y2}"]
        draw += [mask]
        if subprocess.call(draw, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL) != 0:
            return -1
        if subprocess.call([tool, src, blurred, mask, "-composite", "-strip", dest],
                           stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL) != 0:
            return -1
        return len(rects)
    finally:
        for t in (blurred, mask):
            try:
                os.remove(t)
            except OSError:
                pass


def ocr_words(tool: str, src: str, langs: str) -> list:
    """Words on the picture with their boxes, via tesseract's TSV output."""
    tesseract = shutil.which("tesseract")
    if not tesseract:
        return []
    try:
        out = subprocess.check_output([tesseract, src, "stdout", "-l", langs, "tsv"],
                                      text=True, stderr=subprocess.DEVNULL, timeout=120)
    except Exception:
        return []
    words = []
    for line in out.splitlines()[1:]:
        parts = line.split("\t")
        if len(parts) < 12:
            continue
        try:
            left, top, width, height = (int(parts[6]), int(parts[7]), int(parts[8]), int(parts[9]))
            conf = float(parts[10])
        except ValueError:
            continue
        text = parts[11].strip()
        if text:
            words.append((text, left, top, width, height, conf))
    return words


def load_declarations(paths: list) -> dict:
    """Merge synthetic-content declarations: {"files": {...}, "all": bool}."""
    merged = {"files": {}}
    for path in paths:
        if not path or not os.path.exists(path):
            continue
        try:
            with open(path, encoding="utf-8") as fh:
                data = json.load(fh)
        except (json.JSONDecodeError, OSError):
            continue
        if not isinstance(data, dict):
            continue
        if isinstance(data.get("files"), dict):
            merged["files"].update(data["files"])
        if data.get("all") is True:
            merged["all"] = True
        for key, value in data.items():
            if key in ("files", "all", "note"):
                continue
            if isinstance(value, (bool, dict)):
                merged["files"].setdefault(key, value)
    return merged


def cmd_frame(args: argparse.Namespace) -> int:
    os.makedirs(FRAMES_DIR, exist_ok=True)
    pol = policy_mod.load(".")
    frames = load_manifest()
    added = 0
    dropped = 0
    boxes_drawn = 0
    dropped_names = []
    declarations = load_declarations(args.synthetic or [])
    for src in args.images:
        if not os.path.exists(src):
            print(f"skip (missing): {src}", file=sys.stderr)
            continue
        name = os.path.basename(src)
        if not policy_mod.frame_allowed(name, pol):
            dropped += 1
            print(f"dropped (not on the capture allowlist): {name}", file=sys.stderr)
            continue
        ts = norm_ts(args.ts) if args.ts else datetime.fromtimestamp(
            os.path.getmtime(src), timezone.utc
        ).replace(microsecond=0).isoformat().replace("+00:00", "Z")
        sha = (args.commit or "").strip()
        tag = (sha[:7] if sha else "nosha")
        stamp = ts.replace("-", "").replace(":", "")
        name = f"{stamp}-{tag}-{os.path.basename(src)}"
        dest = os.path.join(FRAMES_DIR, name)
        # Already on the page, file and all? Leave it exactly as it is. (Re-running
        # the publisher on the same capture set must never delete a published file:
        # that leaves the manifest pointing at a picture the site no longer has.)
        new_label = args.label or label_for(src)
        existing = next((f for f in frames if f.get("file") == f"frames/{name}"), None)
        if existing and existing.get("label") == new_label and os.path.isfile(dest):
            print(f"already published: {new_label} ({ts})")
            continue
        if policy_mod.needs_synthetic(name, pol) and not policy_mod.synthetic_declared(name, declarations):
            dropped += 1
            dropped_names.append(name)
            print(f"dropped (needs a synthetic-content declaration): {name}", file=sys.stderr)
            continue

        spec = policy_mod.redact_boxes(name, pol)
        boxes = list((spec or {}).get("boxes") or [])
        mode = (spec or {}).get("mode") or "blur"

        # Look for genuinely identifying text: emails, phone numbers, URLs, long
        # tokens, and configured real names. Only those words get blurred.
        if args.scan:
            langs = args.ocr_langs
            words = ocr_words(None, src, langs)
            if not words and policy_mod.needs_synthetic(name, pol):
                dropped += 1
                dropped_names.append(name)
                print(f"dropped (no OCR available to check for identifiers): {name}", file=sys.stderr)
                continue
            hits = policy_mod.identifier_hits(words, pol)
            if hits:
                boxes.extend(hits)
                print(f"{name}: {len(hits)} identifier(s) found, blurred", file=sys.stderr)

        if not boxes:
            shutil.copyfile(src, dest)
            drawn = 0
        else:
            drawn = redact_image(src, dest, {"boxes": boxes, "mode": mode})
            if drawn < 0:
                dropped += 1
                dropped_names.append(name)
                print(f"dropped (redaction could not be applied): {name}", file=sys.stderr)
                continue
        boxes_drawn += drawn
        entry = {
            "file": f"frames/{name}",
            "ts": ts,
            "label": args.label or label_for(src),
            "commit": sha[:7] if sha else "",
            "version": args.version or "",
            "run": args.run or "",
            "run_url": args.run_url or (
                f"https://github.com/qwaszxcvb349-arch/ramadan-plus/actions/runs/{args.run}" if args.run else ""
            ),
            "branch": args.branch or "",
        }
        # Same capture, same build, same label: it is already there, don't add a second copy.
        dup = [f for f in frames
               if f.get("ts") == entry["ts"] and f.get("commit") == entry["commit"]
               and f.get("label") == entry["label"]]
        if dup:
            # Same capture already listed: keep the file on disk, it is the one the
            # manifest points at.
            print(f"already listed: {entry['label']} ({entry['ts']})")
            continue
        frames = [f for f in frames if f.get("file") != entry["file"]]
        frames.append(entry)
        added += 1

    frames.sort(key=lambda f: f.get("ts", ""), reverse=True)
    keep, drop = frames[:MAX_FRAMES], frames[MAX_FRAMES:]
    for f in drop:
        p = os.path.join(LIVE_DIR, f.get("file", ""))
        if os.path.isfile(p):
            os.remove(p)
    write_manifest(keep)
    note = f"لقطات: اتنشر {added} واتشال {dropped}"
    if boxes_drawn:
        note += f" · رُسم {boxes_drawn} صندوق على كلام معرّف"
    if dropped_names:
        note += " · اتشال: " + "، ".join(dropped_names[:4]) + ("…" if len(dropped_names) > 4 else "")
    policy_mod.record_filter(".", added, dropped, note)
    print(f"published {added} frame(s), dropped {dropped}; manifest holds {len(keep)}")
    if not any(f.get("commit") for f in keep):
        print("warning: no frame carries a commit, the page will flag them as بدون إصدار", file=sys.stderr)
    return 0


def cmd_code(args: argparse.Namespace) -> int:
    os.makedirs(LIVE_DIR, exist_ok=True)
    if not args.file and not args.cmd:
        print("need --file or --cmd", file=sys.stderr)
        return 2

    pol = policy_mod.load(".")
    # Provenance is required: a line without a branch it can name is dropped.
    branch = args.branch or ""
    if not branch:
        try:
            branch = subprocess.check_output(["git", "rev-parse", "--abbrev-ref", "HEAD"],
                                             text=True, stderr=subprocess.DEVNULL).strip()
        except Exception:
            branch = ""
    if not branch or branch == "HEAD":
        policy_mod.record_filter(".", 0, 1, "سطر كود من غير فرع معروف")
        print("dropped: no branch given and none could be read from git (pass --branch)", file=sys.stderr)
        return 0
    if not policy_mod.branch_allowed(branch, pol):
        policy_mod.record_filter(".", 0, 1, f"فرع مش على القائمة: {branch}")
        print(f"dropped: branch {branch} is not on the allowlist", file=sys.stderr)
        return 0
    args.branch = branch
    if args.file and not policy_mod.path_allowed(args.file, pol):
        policy_mod.record_filter(".", 0, 1, f"مسار مش على القائمة: {args.file}")
        print(f"dropped: path {args.file} is not on the allowlist", file=sys.stderr)
        return 0
    entry = {
        "ts": norm_ts(args.ts),
        "kind": args.kind,
        "ar": args.say,
    }
    if args.file:
        entry["file"] = args.file
    if args.cmd:
        entry["cmd"] = args.cmd
    if args.add is not None:
        entry["add"] = args.add
    if args.del_ is not None:
        entry["del"] = args.del_
    if args.commit:
        entry["commit"] = args.commit[:7]
    if args.branch:
        entry["branch"] = args.branch
    if args.msg:
        entry["msg"] = args.msg
    diff = args.diff or ""
    if args.diff_file:
        with open(args.diff_file, encoding="utf-8", errors="replace") as fh:
            diff = fh.read()
    if diff:
        clean, dropped_lines = policy_mod.scrub_diff(diff, args.file, pol)
        if clean:
            entry["diff"] = "\n".join(clean.splitlines()[:40])
        elif dropped_lines:
            entry["diff_omitted"] = True
            print(f"diff dropped: {dropped_lines} suspect line(s) in {args.file}", file=sys.stderr)

    rows = []
    if os.path.exists(CODE):
        with open(CODE, encoding="utf-8") as fh:
            rows = [ln for ln in fh.read().splitlines() if ln.strip()]
    rows.append(json.dumps(entry, ensure_ascii=False))
    rows = rows[-MAX_CODE_LINES:]
    with open(CODE, "w", encoding="utf-8") as fh:
        fh.write("\n".join(rows) + "\n")
    policy_mod.record_filter(".", 1, 1 if entry.get("diff_omitted") else 0,
                             "كود: " + ("اتشال الفرق" if entry.get("diff_omitted") else "كله على القائمة"))
    print(f"coded: {entry['kind']} {entry.get('file') or entry.get('cmd')}")
    return 0


def cmd_log(args: argparse.Namespace) -> int:
    os.makedirs(LIVE_DIR, exist_ok=True)
    entry = {
        "ts": norm_ts(args.ts),
        "state": args.state,
        "event": args.event,
        "ar": args.text,
    }
    if args.commit:
        entry["commit"] = args.commit[:7]
    if args.version:
        entry["version"] = args.version
    if args.run:
        entry["run"] = args.run
    lines = []
    if os.path.exists(STATUS):
        with open(STATUS, encoding="utf-8") as fh:
            lines = [ln for ln in fh.read().splitlines() if ln.strip()]
    lines.append(json.dumps(entry, ensure_ascii=False))
    lines = lines[-MAX_LOG_LINES:]
    with open(STATUS, "w", encoding="utf-8") as fh:
        fh.write("\n".join(lines) + "\n")
    print(f"logged: {entry['event']} / {entry['state']} — {args.text}")
    return 0


def git(args: list[str]) -> int:
    return subprocess.call(["git", *args])


def push(message: str) -> int:
    git(["add", LIVE_DIR])
    if git(["diff", "--cached", "--quiet"]) == 0:
        print("nothing to commit")
        return 0
    if git(["commit", "-m", message]) != 0:
        return 1
    # [skip ci] keeps this commit from starting a build of its own.
    for attempt in range(3):
        if git(["push"]) == 0:
            return 0
        git(["pull", "--rebase", "--autostash"])
    return 1


def main() -> int:
    ap = argparse.ArgumentParser(description="Feed the RAMADAN+ live page (docs/live/).")
    ap.add_argument("--push", action="store_true", help="git commit + push docs/live afterwards")
    ap.add_argument("--message", default="", help="commit message when --push is used")
    sub = ap.add_subparsers(dest="cmd", required=True)

    f = sub.add_parser("frame", help="publish one or more screenshots")
    f.add_argument("images", nargs="+")
    f.add_argument("--label", default="", help="Arabic label (defaults to the built-in name map)")
    f.add_argument("--commit", default="")
    f.add_argument("--version", default="")
    f.add_argument("--run", default="")
    f.add_argument("--run-url", dest="run_url", default="")
    f.add_argument("--branch", default="")
    f.add_argument("--ts", default="", help="capture time (ISO 8601); defaults to the file's mtime")
    f.add_argument("--synthetic", action="append", default=[],
                   help="JSON file declaring which captures show invented content (repeatable)")
    f.add_argument("--no-scan", dest="scan", action="store_false",
                   help="skip the identifier scan (only for already-vetted captures)")
    f.add_argument("--ocr-langs", dest="ocr_langs", default="eng")
    f.set_defaults(func=cmd_frame, scan=True)

    cd = sub.add_parser("code", help="append one code line (file changed / command ran)")
    cd.add_argument("--file", default="")
    cd.add_argument("--cmd", default="")
    cd.add_argument("--kind", default="edited",
                    choices=["created", "edited", "deleted", "renamed", "committed", "command", "test", "note"])
    cd.add_argument("--say", default="", help="the sentence the page prints, in Arabic")
    cd.add_argument("--add", type=int, default=None)
    cd.add_argument("--del", dest="del_", type=int, default=None)
    cd.add_argument("--commit", default="")
    cd.add_argument("--branch", default="")
    cd.add_argument("--msg", default="", help="the commit subject, shown small")
    cd.add_argument("--diff", default="")
    cd.add_argument("--diff-file", dest="diff_file", default="")
    cd.add_argument("--ts", default="")
    cd.set_defaults(func=cmd_code)

    lg = sub.add_parser("log", help="append one activity line")
    lg.add_argument("text")
    lg.add_argument("--event", default="note")
    lg.add_argument("--state", default="running", choices=["running", "idle"])
    lg.add_argument("--commit", default="")
    lg.add_argument("--version", default="")
    lg.add_argument("--run", default="")
    lg.add_argument("--ts", default="")
    lg.set_defaults(func=cmd_log)

    args = ap.parse_args()
    rc = args.func(args)
    if rc == 0 and args.push:
        rc = push(args.message or f"live: {args.cmd} update [skip ci]")
    return rc


if __name__ == "__main__":
    raise SystemExit(main())
