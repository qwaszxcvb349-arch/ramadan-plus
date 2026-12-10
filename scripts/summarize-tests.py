#!/usr/bin/env python3
"""Print a per-module unit test summary from Gradle's JUnit XML, and fail if anything failed.

The Gradle console output hides passing tests, so this is what makes the CI log itself
show which tests actually ran.
"""
import glob
import sys
import xml.etree.ElementTree as ET

total = failed = 0
patterns = ["*/build/test-results/testDebugUnitTest/TEST-*.xml", "*/*/build/test-results/testDebugUnitTest/TEST-*.xml"]
files = sorted({f for p in patterns for f in glob.glob(p)})
if not files:
    print("No unit test results found - nothing ran.")
    sys.exit(1)
for path in files:
    root = ET.parse(path).getroot()
    tests = int(root.get("tests", 0))
    bad = int(root.get("failures", 0)) + int(root.get("errors", 0))
    total += tests
    failed += bad
    print(f"{root.get('name')}: {tests} tests, {bad} failed")
print(f"TOTAL: {total} tests, {failed} failed")
sys.exit(1 if failed else 0)
