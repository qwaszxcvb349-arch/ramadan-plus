#!/usr/bin/env python3
"""Check the verification manifest before a device run spends minutes on it.

The manifest is the whole contract between a row number and the taps that prove it, so a typo in
it is a row that silently proves nothing: a step verb the runner does not know, a row that does not
start with `launch` and therefore inherits whatever the previous row left on screen, or the same row
number twice. All of those are cheap to catch here and expensive to catch on a device.

usage: python3 scripts/check-verify-manifest.py [path]
"""
import re
import sys

VERBS_WITH_ARG = {"tap", "desc", "wait"}
VERBS_BARE = {"launch", "swipe_up", "swipe_down", "back"}
NEEDS = {"two-accounts", "session"}
ROW = re.compile(r"^\d+\.\d+$")


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else "scripts/verify/manifest.tsv"
    problems = []
    rows = {}
    count = 0

    for number, line in enumerate(open(path, encoding="utf-8").read().split("\n"), 1):
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        if line.startswith("row|"):
            continue
        count += 1
        fields = line.split("|")
        if len(fields) != 5:
            problems.append(f"{path}:{number}: expected 5 pipe-separated fields, found {len(fields)}")
            continue
        row, area, needs, steps, expect = (field.strip() for field in fields)

        if not ROW.match(row):
            problems.append(f"{path}:{number}: '{row}' is not a row number like 9.1")
        elif row in rows:
            problems.append(f"{path}:{number}: row {row} is already on line {rows[row]}")
        else:
            rows[row] = number

        if not area or area != area.lower() or " " in area:
            problems.append(f"{path}:{number}: area '{area}' should be one lowercase word")

        for token in [part.strip() for part in needs.split(",") if part.strip()]:
            if token not in NEEDS:
                problems.append(f"{path}:{number}: needs '{token}' is not one of {sorted(NEEDS)}")

        parsed = [step.strip() for step in steps.split(";") if step.strip()]
        if not parsed:
            problems.append(f"{path}:{number}: no steps")
        else:
            if parsed[0] != "launch":
                problems.append(f"{path}:{number}: every row starts with 'launch', this starts with '{parsed[0]}'")
            for step in parsed:
                verb, _, argument = step.partition(":")
                if verb in VERBS_WITH_ARG:
                    if not argument.strip():
                        problems.append(f"{path}:{number}: '{verb}' needs an argument")
                elif verb not in VERBS_BARE:
                    problems.append(f"{path}:{number}: '{verb}' is not a step the runner knows")

        expectations = [part.strip() for part in expect.split(";") if part.strip()]
        if not expectations:
            problems.append(f"{path}:{number}: row {row} has nothing to check on screen")

    if problems:
        for problem in problems:
            print(problem)
        print(f"\n{len(problems)} problem(s) in {count} rows")
        return 1
    print(f"{path}: {count} rows, every step and every expectation well formed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
