# The verification walk

One run on a device walks `manifest.tsv` and, for each row in it, leaves a frame and the words that
were on that frame, both named after the specification row they prove:

```
verify-9.1.png       the picture
evidence-9.1.txt     the row, the steps, which window had focus, and every word on the screen
screen-9.1.txt       just the words, which is what the checks read
summary.txt          one line per row: ok, FAIL with what was missing, or SKIP with why
```

The row numbers are the ones in the 313-row review, because that is the list he was shown. Where
`docs/PROMPT_CHECKLIST.md` numbers the same requirement differently, this file follows the review.

## Adding a row

1. Find the row number and what it asks for in the review.
2. Add one line to `manifest.tsv`: `row|area|needs|steps|expect`, pipes not tabs (tab is an IFS
   whitespace character, so an empty `needs` field would collapse and shift every field after it).
3. `python3 scripts/check-verify-manifest.py` - it catches a step verb the runner does not know, a
   row that does not start with `launch`, a duplicate row number, or a row with nothing to check.
4. `DRY_RUN=1 bash scripts/verify-manifest.sh` - prints the plan without touching a device.
5. One device run. `bash scripts/verify-manifest.sh scripts/verify/manifest.tsv out 9.7` walks a
   single row, which is the cheap way to check a new line.

`scripts/emulator-checks.sh` runs the whole manifest at the end of every device run and fails the
run if any row does, so a row added here is walked from then on without another code change.

## What a pass means, and what it does not

A pass means the app reached that state by those taps and the expected words were on the screen, in
a frame that was saved. It does not mean the feature behind the row is correct - it means this row
is no longer "never run", which is what the review's "not verified" column actually tracks. For
example row 9.8 checks that the counter control is on the screen and tappable; it does not prove the
number rose. The frame is there so a person can look.

## Rows that cannot be walked yet

- **Two phones.** A row marked `needs|two-accounts` is reported as SKIPPED and never faked with one
  account. Those rows belong to the two-account scenario, which is its own deliberate run.
- **A state the app cannot reach by tapping.** No such row is in the manifest today. If one appears,
  it is written down here with the reason rather than given a fake step, because a step that taps
  nothing and then checks the previous screen is worse than an honest gap.
