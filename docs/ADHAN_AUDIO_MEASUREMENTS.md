# The bundled adhan recordings, measured

Ahmed's complaint: the adhan starts with a minute or two of noise instead of the call. This is what
the three files actually contain, measured, and what was changed.

Method: each file was decoded to 16 kHz mono PCM, then cut into 50-100 ms windows. For every window
two numbers were taken: RMS in dBFS, and the strongest normalised autocorrelation at a pitch lag of
2-15 ms (50-500 Hz). A voice is periodic, so a window of the call scores 0.75-1.00; a hiss, a crowd
or a room hum does not, and stays under about 0.5. The "first voiced window" below is the first
window scoring 0.75 with the next two windows still above 0.6, so one click cannot be mistaken for
the start of the call.

## Before

| file | duration | first voiced window | leading content |
| --- | --- | --- | --- |
| `adhan_cc0_beautiful.ogg` | 151.5 s | 1.0 s | 0.9 s below -50 dBFS, then the voice at full level |
| `adhan_makkah_2013.ogg` | 185.3 s | 0.5 s | 0.1 s of digital silence, then a quiet opening at -23 dBFS that is already voiced |
| `adhan_makkah_maghrib.ogg` | 291.0 s | **114.7 s** | 1.0 s of digital silence, then 113.7 s of continuous noise at -21 to -24 dBFS, no pitch, no voice |

So the complaint is real and it is one file: `adhan_makkah_maghrib.ogg` spends **one minute and
fifty-five seconds** on crowd/room noise before the muadhdhin's first word. The other two start
within a second.

The noise in that file is *before* the call, not inside it: from 114.7 s onward the periodicity stays
0.8-0.95 for the rest of the recording, which is the call itself. That is why trimming is the right
fix here rather than a re-record.

## What was changed

`adhan_makkah_maghrib.ogg` was cut at **114.4 s** - 0.3 s before the first voiced window, so the
call's attack is not clipped - with a 10 ms fade-in to avoid a click at the join, and re-encoded to
Opus 40 kbps mono (the original was 38 kbps mono, so nothing audible was thrown away for it).

| | before | after |
| --- | --- | --- |
| duration | 291.0 s | 176.6 s |
| removed | - | 114.4 s of noise before the call |
| first voiced window | 114.7 s | 0.3 s |
| first second | noise at -21 to -24 dBFS | the muadhdhin, -15 dBFS, periodic (0.81-0.84) from 0.3 s |

The full original is kept in the repository at `audio/originals/adhan_makkah_maghrib_full.ogg` - it
is not deleted, it just no longer ships in the APK. The resource name is unchanged, so
`bundledAdhanResId` and everything that points at it keep working.

`adhan_cc0_beautiful.ogg` and `adhan_makkah_2013.ogg` were left alone: a lead-in of 0.9 s and 0.5 s
is not what he described, and cutting into a voiced opening to save a second is how an adhan ends up
starting mid-word.

## What this does not prove

These are numbers from the files, not from a phone. Whether the trimmed recording now starts with
the call on his device is a thing to hear in a device run; the measurement says the noise is gone
from the start of the file, not that the playback path adds none of its own.
