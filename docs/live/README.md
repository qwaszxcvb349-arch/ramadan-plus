# الشاشة الحيّة — the RAMADAN+ live page

A phone page that shows the app **while it is being built**: the newest emulator
screenshot, a strip of the last ones, and a running activity log.

Live at **https://qwaszxcvb349-arch.github.io/ramadan-plus/live/**

Everything it shows comes from three files in this folder. Nothing else feeds it.

| Path | What it is | Who writes it |
| --- | --- | --- |
| `docs/live/frames/<file>.png` | one screenshot | the capture step / the `live-frames` workflow |
| `docs/live/frames.json` | manifest, **newest frame first** | `scripts/live/publish.py frame` |
| `docs/live/status.jsonl` | activity log, one JSON object per line, append-only | `scripts/live/publish.py log` |

The page re-reads both JSON files every 8 seconds. GitHub Pages republishes a
commit in about a minute, so a pushed frame shows up within roughly a minute of
the push, not instantly.

---

## 1. Push a screenshot

Only two things are required: the PNG goes in `docs/live/frames/`, and an entry
for it goes at the **top** of `frames.json`. The helper does both:

```bash
python3 scripts/live/publish.py frame path/to/screenshot-home.png \
  --commit 1bed75d --version 0.4.0-preview --run 49111150297 --branch main --push
```

`frames.json` entry the page reads:

```json
{
  "file": "frames/20261213T133802Z-1bed75d-screenshot-identity-signed-in.png",
  "ts": "2026-12-13T13:38:02Z",
  "label": "الهوية — مسجّل الدخول",
  "commit": "1bed75d",
  "version": "0.4.0-preview",
  "run": "49111150297",
  "run_url": "https://github.com/qwaszxcvb349-arch/ramadan-plus/actions/runs/49111150297",
  "branch": "main"
}
```

Rules the page enforces:

- **No picture without a version.** `commit` is what the page shows on the
  frame. A frame with an empty `commit` is still displayed but flagged
  `بدون إصدار`, so never publish one that way.
- `ts` is the **capture time in UTC** (`Z`). The page converts it to Cairo time.
- `label` is Arabic, shown over the frame. Known `screenshot-*.png` names are
  mapped automatically by `publish.py`; anything else gets a label from the
  filename, so pass `--label` when it matters.
- Frames are sorted by `ts`, newest first. `frames.json` is capped at 40
  entries; older files are deleted from `docs/live/frames/` by the helper.

## 2. Append an activity line

```bash
python3 scripts/live/publish.py log "تم بناء APK لنسخة 0.4.0" \
  --event compiled --state running --commit 1bed75d --version 0.4.0-preview --push
```

One JSON object per line, appended to `docs/live/status.jsonl`:

```json
{"ts":"2026-12-13T14:05:12Z","state":"running","event":"compiled","ar":"تم بناء APK لنسخة 0.4.0","commit":"1bed75d","version":"0.4.0-preview","run":"49118606085"}
```

| Field | Meaning |
| --- | --- |
| `ts` | when it happened, UTC (`Z`) |
| `state` | `running` while a build/device run is in progress, `idle` when nothing is running |
| `event` | short machine label: `build_start`, `compiled`, `device_pass`, `device_fail`, `error`, `run_end`, `note` … |
| `ar` | the line the page prints, in Arabic |
| `commit` / `version` / `run` | optional; shown as badges next to the line |

What the page does with it:

- The **newest line decides the state**. `state: running` newer than 12 minutes
  → the page says **البناء يعمل الآن**. Older than 12 minutes → it says it does
  not know whether the build is still running. `state: idle` → **لا يوجد بناء
  جارٍ الآن**.
- So: write a `running` line when work starts, keep appending as it progresses,
  and write an `idle` line (`--event run_end`) when it stops. A build that stops
  without writing `idle` turns the page amber after 12 minutes rather than
  leaving it looking live.
- Log is capped at the last 500 lines.

## 3. Automatic frames from CI

`.github/workflows/live-frames.yml` runs when a `ci` run finishes (and on
demand): it downloads that run's `emulator-screenshots` artifact, publishes the
newest screenshots with the run's commit, appends one log line, and pushes. So
device screenshots land on the page without anyone doing anything.

It writes its commits with `[skip ci]`, so publishing frames never starts
another build.

## Notes

- No build step, no dependency, no external font or script: `index.html` is the
  whole page and it works offline from a checkout (`python3 -m http.server` in
  `docs/`).
- GitHub Pages serves from `main` → `/docs`. The page is at `/live/`;
  `docs/index.html` redirects there.
- Cache: every poll adds a `?t=<timestamp>` query so the CDN never serves a
  stale copy of `frames.json` or `status.jsonl`.
