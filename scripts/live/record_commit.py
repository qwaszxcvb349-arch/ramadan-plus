#!/usr/bin/env python3
"""Record one commit into the live page's code feed (docs/live/code.jsonl).

For a given commit it writes one line per file the commit touched, plus one line
for the commit itself: path, kind of change, added/deleted line counts, a short
Arabic sentence, the commit, the branch, and a compact patch. That is what the
code pane of docs/live/ shows.

  GH_TOKEN=... python3 scripts/live/record_commit.py --sha a61b8d8 --branch main

Run by .github/workflows/live-code.yml after each ci run, and usable by hand.
No dependencies beyond the standard library.
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import urllib.error
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import policy as policy_mod

LIVE_DIR = os.path.join("docs", "live")
CODE = os.path.join(LIVE_DIR, "code.jsonl")
MAX_CODE_LINES = 400
MAX_FILES = 10          # per commit
MAX_PATCH_LINES = 30    # per file

KIND_AR = {
    "added": ("created", "أنشأ"),
    "modified": ("edited", "عدّل"),
    "removed": ("deleted", "حذف"),
    "renamed": ("renamed", "غيّر اسم"),
    "copied": ("created", "نسخ"),
    "changed": ("edited", "عدّل"),
}


def api(url: str, token: str):
    req = urllib.request.Request(url, headers={
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "live-code-recorder",
    })
    with urllib.request.urlopen(req, timeout=45) as r:
        return json.loads(r.read().decode())


def short(sha: str) -> str:
    return (sha or "")[:7]


def read_rows() -> list[str]:
    if not os.path.exists(CODE):
        return []
    with open(CODE, encoding="utf-8") as fh:
        return [ln for ln in fh.read().splitlines() if ln.strip()]


def already_recorded(rows: list[str], sha7: str) -> bool:
    needle = f'"commit": "{sha7}"'
    return any(needle in row for row in rows)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--sha", required=True)
    ap.add_argument("--branch", default="")
    ap.add_argument("--repo", default=os.environ.get("GITHUB_REPOSITORY", ""))
    ap.add_argument("--max-files", type=int, default=MAX_FILES)
    ap.add_argument("--patch-lines", type=int, default=MAX_PATCH_LINES)
    args = ap.parse_args()

    token = os.environ.get("GH_TOKEN") or os.environ.get("GITHUB_TOKEN") or ""
    if not token:
        print("no GH_TOKEN/GITHUB_TOKEN in the environment", file=sys.stderr)
        return 2
    if not args.repo:
        print("no repo (pass --repo or set GITHUB_REPOSITORY)", file=sys.stderr)
        return 2

    sha7 = short(args.sha)
    pol = policy_mod.load(".")

    branch = args.branch or ""
    if not branch:
        try:
            where = api(f"https://api.github.com/repos/{args.repo}/commits/{args.sha}/branches-where-head", token)
            if isinstance(where, list) and where:
                branch = where[0].get("name", "")
        except urllib.error.HTTPError:
            branch = ""
    if not policy_mod.branch_allowed(branch, pol):
        policy_mod.record_filter(".", 0, 1, f"إيداع على فرع مش على القائمة ({branch or 'فرع غير معروف'})")
        print(f"dropped: branch '{branch or '(unknown)'}' is not on the publish allowlist", file=sys.stderr)
        return 0

    rows = read_rows()
    if already_recorded(rows, sha7):
        print(f"{sha7} is already in the code feed - nothing to do")
        return 0

    try:
        commit = api(f"https://api.github.com/repos/{args.repo}/commits/{args.sha}", token)
    except urllib.error.HTTPError as e:
        print(f"GitHub said {e.code} for commit {args.sha}", file=sys.stderr)
        return 1

    subject = (commit.get("commit", {}).get("message") or "").split("\n")[0]
    # Page plumbing is not the project's work: skip the live page's own commits.
    if subject.startswith("live:") or "[skip ci]" in subject:
        print(f"{sha7} is a live-page commit - not recorded")
        return 0

    ts = (commit.get("commit", {}).get("committer", {}).get("date")
          or commit.get("commit", {}).get("author", {}).get("date") or "")
    subject = subject[:140]
    files = commit.get("files") or []

    new = []
    # The commit itself first, so it reads above the files it touched.
    new.append({
        "ts": ts, "kind": "committed", "ar": "أودع على فرع " + branch if branch else "أودع التغييرات",
        "commit": sha7, "branch": branch, "msg": subject,
    })

    files = sorted(files, key=lambda f: (f.get("additions", 0) + f.get("deletions", 0)), reverse=True)
    dropped = 0
    for f in files[:args.max_files]:
        kind, verb = KIND_AR.get(f.get("status", ""), ("edited", "عدّل"))
        name = os.path.basename(f.get("filename", ""))
        entry = {
            "ts": ts,
            "kind": kind,
            "file": f.get("filename", ""),
            "add": f.get("additions", 0),
            "del": f.get("deletions", 0),
            "ar": f"{verb} {name}",
            "commit": sha7,
            "branch": branch,
        }
        if kind == "renamed" and f.get("previous_filename"):
            entry["ar"] = f"{verb} {os.path.basename(f['previous_filename'])} إلى {name}"
        if not policy_mod.path_allowed(entry["file"], pol):
            dropped += 1
            print(f"dropped (path not on the allowlist): {entry['file']}", file=sys.stderr)
            continue
        patch = f.get("patch") or ""
        if patch:
            clean, secret_lines = policy_mod.scrub_diff(patch, entry["file"], pol)
            if clean:
                entry["diff"] = "\n".join(clean.splitlines()[:args.patch_lines])
            elif secret_lines:
                entry["diff_omitted"] = True
                dropped += 1
                print(f"diff dropped ({secret_lines} suspect line(s)): {entry['file']}", file=sys.stderr)
        new.append(entry)

    if len(files) > args.max_files:
        new.append({
            "ts": ts, "kind": "note", "commit": sha7, "branch": branch,
            "ar": f"و{len(files) - args.max_files} ملفاً آخر في نفس الإيداع",
        })

    rows.extend(json.dumps(e, ensure_ascii=False) for e in new)
    rows = rows[-MAX_CODE_LINES:]
    os.makedirs(LIVE_DIR, exist_ok=True)
    with open(CODE, "w", encoding="utf-8") as fh:
        fh.write("\n".join(rows) + "\n")
    kept = len(new) - 1
    policy_mod.record_filter(".", kept + 1, dropped,
                             f"إيداع {sha7}: " + (f"اتشال {dropped}" if dropped else "كله على القائمة"))
    print(f"recorded {sha7}: 1 commit line + {kept} file line(s), {dropped} dropped")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
