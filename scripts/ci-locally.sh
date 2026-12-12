#!/usr/bin/env bash
# Do what CI does, in the same order, on this machine.
#
# The workflow is the build of record: every push runs `scripts/check-ci-config.py`, assembles the
# debug APK, runs the unit tests of every module, prints the test summary, and refuses an APK whose
# certificate is not the pinned one. This runs those same steps with the same scripts, so a person
# with the repository and a JDK can reproduce a CI result without reading the YAML first.
#
# It is not the device job: the instrumented tests and the screenshots need an emulator, and
# `scripts/emulator-checks.sh` is what the workflow runs on one. This stops at what a machine without
# a device can prove.
#
# Usage: bash scripts/ci-locally.sh
set -euo pipefail
cd "$(dirname "$0")/.."

echo "=== 1/4 the CI layout still holds"
python3 scripts/check-ci-config.py

echo "=== 2/4 the preview signing key exists"
bash scripts/preview-key.sh

echo "=== 3/4 build the debug APK"
./gradlew :app:assembleDebug --stacktrace

echo "=== 4/4 unit tests of every module, then the summary CI gates on"
./gradlew testDebugUnitTest --stacktrace
python3 scripts/summarize-tests.py

echo "=== the APK carries the pinned certificate"
python3 scripts/check-signing.py app/build/outputs/apk/debug/*.apk

echo "=== done: what CI proves without a device, this just proved too"
