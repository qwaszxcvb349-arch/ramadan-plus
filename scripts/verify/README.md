# The verification walk

One run on a device walks `manifest.tsv` and, for each row in it, leaves a frame and the words that
were on that frame, both named after the specification row they prove:

```
verify-9.1.png       the picture
evidence-9.1.txt     the row, the steps, the build, which window had focus, and every word
screen-9.1.txt       just the words, which is what the checks read
summary.txt          the build, then one line per row: ok, FAIL with what was missing, or SKIP why
FAILURES.txt         one line per failed row, and empty when nothing failed - so the person reading
                     the artifacts sees what broke without opening every evidence file
```

Every evidence file carries the build it was verified against: `versionName` read off the device
(what is actually installed) and `commit`/`ref` from the run that produced the build. A row verified
against an old build is the same trap as a verdict read from an old frame, so the two travel
together.

The row numbers are the ones in the 313-row review, because that is the list he was shown. Where
`docs/PROMPT_CHECKLIST.md` numbers the same requirement differently, this file follows the review.

## Adding a row

1. Find the row number and what it asks for in the review.
2. Add one line to `manifest.tsv`: `row|area|needs|steps|expect`, pipes not tabs (tab is an IFS
   whitespace character, so an empty `needs` field would collapse and shift every field after it).
   `needs` is empty for a row one phone can prove, or `session` for a row that reads the server,
   `two-accounts` for a row that needs a second person, or `manual` for a row only a person can
   check - and a `manual` row needs the optional sixth field, the note saying what to look at.
3. `python3 scripts/check-verify-manifest.py` - it catches a step verb the runner does not know, a
   row that does not start with `launch`, a duplicate row number, or a row with nothing to check.
4. `DRY_RUN=1 bash scripts/verify-manifest.sh` - prints the plan without touching a device.
5. One device run. `bash scripts/verify-manifest.sh scripts/verify/manifest.tsv out 9.7` walks a
   single row, which is the cheap way to check a new line.

Steps that change the device, and put it back after their row:

```
permission:grant:android.permission.ACCESS_COARSE_LOCATION
permission:deny:android.permission.POST_NOTIFICATIONS
appops:deny:SCHEDULE_EXACT_ALARM      the switch that silences an exact alarm without a dialog
zone:UTC                              the device time zone, restored to the one the run started in
geo:26.1551,32.7160                   the emulator's position feed, latitude first
```

`scripts/emulator-checks.sh` runs the whole manifest at the end of every device run and fails the
run if any row does, so a row added here is walked from then on without another code change.

## What a pass means, and what it does not

A pass means the app reached that state by those taps and the expected words were on the screen, in
a frame that was saved. It does not mean the feature behind the row is correct - it means this row
is no longer "never run", which is what the review's "not verified" column actually tracks. For
example row 9.8 checks that the counter control is on the screen and tappable; it does not prove the
number rose. The frame is there so a person can look.

## Rows that cannot be walked yet

- **Two phones.** A row marked `two-accounts` is reported as SKIPPED and never faked with one
  account. Those rows belong to the two-account scenario, which is its own deliberate run.
- **A signed-in device.** A row marked `session` reads the server. `scripts/emulator-checks.sh`
  passes `HAS_SESSION=1` when its session block created an account, and the walker skips those rows
  otherwise instead of reporting a server screen with no account as a failure.
- **A state the app cannot reach by tapping.** None in the manifest today. If one appears it is
  written down here with the reason rather than given a fake step, because a step that taps nothing
  and then checks the previous screen is worse than an honest gap.

- **A person.** `8.8`, the adhan itself, is marked `manual`. A frame of the prayer screen proves
  nothing about whether the alarm rang: what proves it is the notification in the shade and the log
  showing the alarm scheduled and then fired. The row is skipped with that note rather than passed on
  a screen.

## What would put the rest in

Every row of sections 8, 9 and 12 that is not in the manifest, and the one action that would put it
there. This is the list to hand to whoever runs the verification pass; none of them is blocked on
code.

| Row | What it needs |
|---|---|
| 12.2 | A signed-in run that reads one mushaf page, then سجل النقاط showing the page's entry at ٥ points. |
| 12.3 | A signed-in run that finishes the morning adhkar session, then the ledger line for it at ١٠. |
| 12.4 | The same for the evening adhkar. |
| 12.5 | A signed-in run that checks off the day's deed, then the ledger line at ١٥. |
| 12.6 | A signed-in run that completes a day of the wird plan, then the ledger line at ٢٠. |
| 12.7 | A signed-in run that records today's Fajr, then the ledger line at ٢٥. |
| 12.8 | A khatma finished inside the run - 604 pages - which no single run can do; it needs a second account that already holds a finished khatma, and the ledger read from that account. |
| 12.15 | A run that reports the same act twice (check the deed off, on, off, on) and a ledger that shows one entry, not two. |
| 12.16 | Nothing a screen can show: the client cannot write a balance because no call takes an amount, and `PointsApiContractTest` holds that. Proving it on a device would need a tampered build. |

Everything else in those three sections is in the manifest: section 9 in full, section 8 in full with
8.8 as the manual row, and 12.10-12.14 as session rows.
