#!/usr/bin/env bash
# Publish one ci run's screenshots to docs/live/. Called by live-frames.yml, and
# called again after a lost push race, so it must be safe to run twice on the
# same capture set.
#
#   frames-run.sh <shots-dir> <sha> <run-id> <branch>
set -euo pipefail

SHOTS="${1:?shots dir}"
SHA="${2:?sha}"
RUN="${3:?run id}"
BRANCH="${4:-main}"
SHA7="${SHA:0:7}"

# Take a good slice of the run's captures, not just the newest few: the publish
# policy decides what may appear, and the ones it allows are not always the
# newest (account screens come last in a run).
# The newest 24 was too few once a run started taking 80: the mode's captures (the messaging bar and
# its tabs) are taken in the middle of the walk, so the cap dropped them before the policy ever saw
# them, and the page showed a build whose new screens were missing. The mode frames are also named
# explicitly, so a longer run cannot push them out again.
mapfile -t SHOTS_LIST < <(
  {
    ls -t "$SHOTS"/screenshot-mode-*.png 2>/dev/null || true
    ls -t "$SHOTS"/screenshot-*.png 2>/dev/null | head -40 || true
  } | awk '!seen[$0]++'
)

if [ "${#SHOTS_LIST[@]}" -eq 0 ]; then
  echo "the artifact has no screenshots"
  python3 scripts/live/publish.py log "تشغيل الجهاز على نسخة $SHA7 انتهى بدون لقطات" \
    --event device_run --state idle --commit "$SHA7" --run "$RUN"
  exit 0
fi

# Synthetic-content declarations: the repo's vetted list, plus the capture
# step's own manifest when the artifact carries one.
SYN=(--synthetic docs/live/synthetic.json)
if [ -f "$SHOTS/capture-manifest.json" ]; then
  SYN+=(--synthetic "$SHOTS/capture-manifest.json")
fi

python3 scripts/live/publish.py frame "${SHOTS_LIST[@]}" "${SYN[@]}" \
  --commit "$SHA7" --run "$RUN" --branch "$BRANCH"

KEPT=$(jq -r '.events[-1].kept // 0' docs/live/filter.json 2>/dev/null || echo 0)
DROPPED=$(jq -r '.events[-1].dropped // 0' docs/live/filter.json 2>/dev/null || echo 0)
if [ "${DROPPED:-0}" -gt 0 ]; then
  python3 scripts/live/publish.py log "تشغيل الجهاز على نسخة $SHA7: اتنشرت $KEPT لقطة، واتشال $DROPPED لقطة مش على قائمة النشر" \
    --event device_run --state idle --commit "$SHA7" --run "$RUN"
else
  python3 scripts/live/publish.py log "تشغيل الجهاز على نسخة $SHA7: نُشرت $KEPT لقطة جديدة" \
    --event device_run --state idle --commit "$SHA7" --run "$RUN"
fi
