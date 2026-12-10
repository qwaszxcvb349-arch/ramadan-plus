
## 2026-12-10 18:40 EET
- Mushaf page body now cut to a whole number of 48sp lines (no half-line at the bottom). Awaiting CI picture.
- OPEN, not closed: playback paused itself at ~4 s in run 48589069722 (commit 9fe58b1), did not reproduce in 48591622295. pause() logs its caller stack and the bar logs every play/pause tap; keep both permanently. Read logcat for "pause called from here" if it recurs.
- Next: printed-mushaf layout behind the same page view (needs Quran Foundation app credentials).
