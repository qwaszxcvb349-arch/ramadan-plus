#!/usr/bin/env python3
"""Fail if scripts/emulator-checks.sh calls a function before it is defined.

Bash registers a function when execution reaches its definition, so a call above it fails with
"command not found" at run time - inside a capture that then reports its own, unrelated message.
That is exactly how the email screenshot went missing for five device runs while the log said the
account tab never came back.

usage: python3 scripts/check-emulator-script-order.py [path]
"""
import re
import sys

path = sys.argv[1] if len(sys.argv) > 1 else "scripts/emulator-checks.sh"
lines = open(path, encoding="utf-8").read().split("\n")

definitions = {}
for number, line in enumerate(lines, 1):
    match = re.match(r"^([a-z_]+)\(\)\s*\{", line)
    if match:
        definitions[match.group(1)] = number

problems = []
for name, defined_at in definitions.items():
    for number, line in enumerate(lines[: defined_at - 1], 1):
        if line.strip().startswith("#"):
            continue
        if re.search(r"(^|[;&|(\s])" + name + r"(\s|$|\))", line):
            problems.append((name, number, defined_at))
            break

if problems:
    for name, used_at, defined_at in problems:
        print(f"{path}: {name} is called at line {used_at} but defined at line {defined_at}")
    sys.exit(1)

print(f"{path}: every function is defined before it is called ({len(definitions)} functions)")
