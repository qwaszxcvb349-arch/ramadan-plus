#!/usr/bin/env bash
# Runs a Gradle task, and tries again when the failure is Maven's rate limit rather than the code.
#
# Maven Central answers 429 when the runner asks for too much at once, and the build dies on a task
# that has nothing to do with the change - twice on 19 Dec, once on `:core:prayer:extractReleaseAnnotations`
# and once on a plain dependency resolve. A 429 is not a verdict about the code, so retrying it is not
# hiding a failure; a compile error or a failed test is never retried and comes back as it is.
set -uo pipefail

attempts="${GRADLE_ATTEMPTS:-3}"
wait_seconds="${GRADLE_RETRY_WAIT:-30}"

n=1
while [ "$n" -le "$attempts" ]; do
  echo "gradle-retry: attempt $n of $attempts: $*"
  "$@" > >(tee build-output.txt) 2> >(tee -a build-output.txt >&2)
  status=$?
  if [ "$status" -eq 0 ]; then
    exit 0
  fi
  echo "gradle-retry: attempt $n failed with status $status"
  n=$((n + 1))
  [ "$n" -gt "$attempts" ] && break
  # Only a dependency-resolution failure is worth another try. Everything else is the build telling
  # the truth about the code, and running it three times just makes the answer slow.
  if ! grep -qE "429|Too Many Requests|Could not resolve|Could not GET|Connection reset" build-output.txt 2>/dev/null; then
    echo "gradle-retry: the failure is not a network one, not trying again"
    exit "$status"
  fi
  echo "gradle-retry: waiting ${wait_seconds}s before trying again"
  sleep "$wait_seconds"
done
exit 1
