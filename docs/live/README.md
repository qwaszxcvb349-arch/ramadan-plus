# الشاشة الحيّة — the live build page

A phone page that shows a project **while it is being built**: the app's own
screens as they are captured, and the code as files change, with the diff.

Live at **https://qwaszxcvb349-arch.github.io/ramadan-plus/live/**

Two panes on one page:

- **الشاشة** — the newest emulator screenshot, a strip of the last ones, and the
  activity log.
- **الكود** — one card per file that changed or command that ran: path, kind of
  change, `+added / −deleted`, a sentence, the commit, and the patch.

On a phone the two panes are tabs; on a wide screen they sit side by side.

## What it does not do

The code does not stream character by character, and the page says so in one
line. Whoever is writing it is not at a keyboard in a window you are watching.
What is real: every file at the moment it changes, with its diff; every command
at the moment it runs; every commit with its hash.

## Everything project-specific lives in `config.json`

```json
{
  "project": "رمضان بلس",
  "project_sub": "التطبيق وهو يُبنى، لحظة بلحظة",
  "repo": "qwaszxcvb349-arch/ramadan-plus",
  "base": ".",
  "paths": { "frames": "frames.json", "status": "status.jsonl", "code": "code.jsonl" },
  "frames_dir": "frames/"
}
```

`base` is where the data files live, relative to the page (`.` = same folder).
The page logic never mentions a repository: to serve another project, copy this
folder into that repo and edit `config.json`.

## The three feeds

All three are plain files next to the page. Pushing them is all it takes; the
page re-reads them every 8 seconds.

### 1. `frames.json` + `frames/` — the screens

```json
{
  "updated": "2026-12-13T14:04:02Z",
  "frames": [
    {
      "file": "frames/20261213T133802Z-1bed75d-screenshot-identity-signed-in.png",
      "ts": "2026-12-13T13:38:02Z",
      "label": "الهوية — مسجّل الدخول",
      "commit": "1bed75d",
      "version": "0.5.0",
      "run": "49111150297",
      "branch": "nav/screens"
    }
  ]
}
```

Newest first, capped at 40 entries (older files are pruned). `ts` is the UTC
capture time; the page shows Cairo time. `commit` is what the page prints on the
frame — a frame without one is flagged `بدون إصدار`.

### 2. `status.jsonl` — what the build is doing

One JSON object per line, appended:

```json
{"ts":"2026-12-13T14:05:12Z","state":"running","event":"compiled","ar":"تم بناء APK لنسخة 0.5.0","commit":"8853bfd","version":"0.5.0"}
```

`state` is `running` while work is happening and `idle` when it stops. The newest
line decides the banner: `running` younger than 12 minutes → **البناء يعمل الآن**;
older → the page says it does not know whether the build is still running; `idle`
→ **السجل لا يقول إن هناك بناءً جارياً الآن**. Capped at 500 lines.

### 3. `code.jsonl` — what changed in the code

One JSON object per line, appended:

```json
{"ts":"2026-12-11T07:30:48Z","kind":"created","file":"app/src/main/java/com/ramadanplus/ui/assistant/AssistantScreen.kt","add":303,"del":0,"ar":"أنشأ AssistantScreen.kt","commit":"fc2da1b","branch":"main","msg":"assistant: the screen from the backend stream","diff":"@@ -0,0 +1,303 @@\n+package com.ramadanplus.ui.assistant\n..."}
```

| field | meaning |
| --- | --- |
| `ts` | when it happened, UTC (`Z`) |
| `kind` | `created`, `edited`, `deleted`, `renamed`, `committed`, `command`, `test`, `note` |
| `file` | repo-relative path (omit for a command) |
| `cmd` | the command, for `kind: command` |
| `add` / `del` | lines added / removed |
| `ar` | the sentence the page prints, in Arabic |
| `commit` | short hash; shown on every card, `بدون إصدار` if missing |
| `branch` | optional |
| `msg` | optional commit subject, shown small under the sentence |
| `diff` | optional patch or added lines; the page shows 8 lines and expands on tap |

Capped at 400 lines. The page shows the newest 120.

## What may be published (the policy)

The repository and the page are public, so nothing is published by default.
`docs/live/policy.json` is the allowlist, enforced by `scripts/live/policy.py`
before anything is written:

- **branches** — only these branches appear at all (`main`, `nav/screens`,
  `stream/*`, …). A commit on any other branch is dropped whole.
- **paths** — only these file paths appear in the code feed (`app/src/main/**`,
  `app/src/test/**`, `core/**`, `scripts/**`, `docs/*.md`).
- **deny_paths** — always dropped whatever else says otherwise: `.env` and every
  dotfile, `*.keystore`, `*.jks`, `*.p12`, `*.pem`, `*.key`,
  `google-services.json`, `GoogleService-Info.plist`, `local.properties`,
  `gradle.properties`, anything named like credentials or secrets, `id_rsa*`.
- **frames** — only these capture names may be published as pictures. Sign-in,
  OTP, account settings and anything carrying a token are not on the list at all.
- **synthetic_required** — chat, group, status, call, contact, invite/QR,
  appearance and family captures are published **unblurred** only when the
  capture is declared synthetic: invented people, invented messages, the test
  account. The declaration lives in `docs/live/synthetic.json` (vetted by hand)
  or in `capture-manifest.json` inside the artifact, which the capture step can
  write. Anything on those screens without a declaration is dropped and named.
- **identifiers** — every published capture is scanned with OCR, and only words
  that are genuinely identifying are blurred: emails, phone numbers, URLs, long
  tokens, and configured real names. Everything else stays visible - bubbles,
  timestamps, ticks, chips, composer, tabs, empty states. A capture on a
  synthetic-required screen that cannot be scanned is dropped.
- **redact** — fixed boxes per capture name, for a known identifying element
  such as an email band: `{"capture": {"mode": "blur", "boxes": [[x1,y1,x2,y2]]}}`,
  fractions of the picture.
- **diffs** — every added line is checked for credential shapes (api keys,
  tokens, `scheme://user:pass@`, long hex/base64, private keys, `password =`…).
  One suspect line drops the whole hunk; the card then says `diff_omitted`.

Anything not on a list is dropped, not published by default. Each run records
what it did in `docs/live/filter.json`, and the page prints it under the status
banner: **آخر تصفية قبل النشر: 18:12 — اتنشر 8 · اتشال 3**. That line is there so
it is visible that filtering ran, including when it dropped nothing.

## Feeding it

The helper writes all three, and `--push` commits and pushes:

```bash
# a screenshot
python3 scripts/live/publish.py frame shot.png --commit a61b8d8 --run 49111150297 --push

# a line about what the build is doing
python3 scripts/live/publish.py log "تم بناء APK لنسخة 0.5.0" \
  --event compiled --state running --commit a61b8d8 --push

# a file that changed, with its patch
python3 scripts/live/publish.py code --file ui/calls/CallInfo.kt --kind edited \
  --add 180 --del 12 --say "كتب شاشة تفاصيل المكالمة" --commit a61b8d8 \
  --diff-file /tmp/callinfo.patch --push

# a command that ran
python3 scripts/live/publish.py code --cmd "./gradlew testDebugUnitTest" --kind command \
  --say "شغّل اختبارات الوحدة" --commit a61b8d8 --push
```

Two workflows feed it without anyone typing:

- **`live-frames.yml`** — after each `ci` run: downloads that run's
  `emulator-screenshots` artifact, publishes the newest 8 screenshots, appends a
  log line.
- **`live-code.yml`** — after each `ci` run: records that run's commit into
  `code.jsonl` (one line for the commit, one per changed file, with the patch),
  using `scripts/live/record_commit.py`. Run it by hand with the commit hash in
  the `sha` input.

Both commit with `[skip ci]`, so feeding the page never starts a build.

## Using it in another project

1. Copy `docs/live/` (page, config, README) and `scripts/live/` into the repo.
2. Copy `.github/workflows/live-frames.yml` and `live-code.yml`.
3. Edit `config.json`: `project`, `repo`, and `base` if the folder moves.
4. Settings → Pages → Deploy from a branch → `main` / `docs`.
5. If that repo's CI workflow is not called `ci`, change `workflows: ["ci"]` in
   both workflows, and the artifact name `emulator-screenshots` if it differs.

Nothing in the page assumes Ramadan+; only `config.json` does.

## Notes

- No build step, no dependency, no external font or script. `index.html` is the
  whole page and works from a checkout: `python3 -m http.server` in `docs/`.
- Every poll adds `?t=<timestamp>` to the data files so the CDN never serves a
  stale copy, while pictures get a version that only changes when the frame does.
- A picture that has not appeared yet is retried twice before the page says
  anything, and a placeholder holds the frame's shape so nothing jumps: GitHub
  Pages republishes about a minute after a push.
- GitHub Pages serves this from `main` → `/docs`; `docs/index.html` redirects to
  `/live/`.
