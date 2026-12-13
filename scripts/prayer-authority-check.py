#!/usr/bin/env python3
"""The timetable on the screen against a named authority, for the device's own date.

The owner's oldest complaint is that the prayer times are wrong. A JVM unit test compares the
calculation against published numbers, but a unit test does not prove that the number a person
reads on the phone is that number: the screen could round differently, draw the wrong city, or
show yesterday.

So this reads the times the app itself drew - the words uiautomator dumped from the device while
the Qena timetable was on screen - and compares them with what AlAdhan publishes for Qena's
coordinates with the Egyptian General Authority of Survey method (method=5, the 19.5/17.5 angles
the app's own PrayerSchedule uses). Both sets go into the evidence file whether they agree or not,
and a disagreement exits non-zero: a timetable nobody can check is the complaint, not the fix.

Usage: prayer-authority-check.py WORDS_FILE... [--date YYYY-MM-DD]
  WORDS_FILE  one screen word per line, as uiautomator dumped it. Several are accepted and read as
              one screen: the timetable is taller than a phone, so one dump holds the top of it and
              another holds the bottom, and the six rows only exist across both.
  --date      the device's date; defaults to today in Africa/Cairo
"""
import datetime
import json
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

# The city the app's own catalogue holds for Qena (app/.../prayer/PrayerCity.kt).
LATITUDE = 26.1667
LONGITUDE = 32.7167
CITY = "Qena"
METHOD = 5  # Egyptian General Authority of Survey
TOLERANCE_MINUTES = 2

PRAYERS = ["Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"]

ARABIC_DIGITS = str.maketrans("٠١٢٣٤٥٦٧٨٩", "0123456789")
CLOCK = re.compile(r"^([0-9]{1,2}):([0-9]{2})$")


def minutes(text):
    """A clock string in minutes since midnight, or None if the word is not a clock."""
    if not isinstance(text, str):
        return None
    cleaned = text.translate(ARABIC_DIGITS).strip()
    found = CLOCK.match(cleaned)
    if not found:
        return None
    hour, minute = int(found.group(1)), int(found.group(2))
    if hour > 23 or minute > 59:
        return None
    return hour * 60 + minute


def device_times(paths):
    """Every clock the screen drew, across every frame given, in order."""
    drawn = []
    for path in paths:
        with open(path, encoding="utf-8", errors="replace") as handle:
            words = [line.strip() for line in handle]
        drawn.extend((word, minutes(word)) for word in words if minutes(word) is not None)
    return drawn


def published(date):
    query = urllib.parse.urlencode(
        {
            "latitude": LATITUDE,
            "longitude": LONGITUDE,
            "method": METHOD,
        }
    )
    url = "https://api.aladhan.com/v1/timings/%s?%s" % (date.strftime("%d-%m-%Y"), query)
    with urllib.request.urlopen(url, timeout=30) as response:
        payload = json.load(response)
    timings = payload["data"]["timings"]
    zone = payload["data"].get("meta", {}).get("timezone", "?")
    method_name = payload["data"].get("meta", {}).get("method", {}).get("name", "?")
    return {name: timings[name].split(" ")[0] for name in PRAYERS}, zone, method_name, url


def main():
    arguments = sys.argv[1:]
    day_text = None
    if "--date" in arguments:
        at = arguments.index("--date")
        day_text = arguments[at + 1]
        arguments = arguments[:at] + arguments[at + 2:]
    if not arguments:
        print("usage: prayer-authority-check.py WORDS_FILE... [--date YYYY-MM-DD]")
        return 2
    if day_text:
        day = datetime.datetime.strptime(day_text, "%Y-%m-%d").date()
    else:
        day = datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=2))).date()

    drawn = device_times(arguments)
    print("--- prayer times: the device's screen against AlAdhan, %s ---" % day.isoformat())
    print("city: %s (%.4f, %.4f), method %d" % (CITY, LATITUDE, LONGITUDE, METHOD))
    if not drawn:
        print("RESULT: the device drew no clock at all on the timetable screen.")
        return 1
    print("the device drew, in order: %s" % ", ".join(word for word, _ in drawn))

    try:
        expected, zone, method_name, url = published(day)
    except (urllib.error.URLError, urllib.error.HTTPError, ValueError, KeyError, TimeoutError) as error:
        # Loud, not quiet: an authority nobody could reach is not an agreement.
        print("could not reach AlAdhan for %s: %s" % (day.isoformat(), error))
        print("RESULT: NOT CHECKED - the times on this screen have no second opinion in this run.")
        return 1

    print("source: %s" % url)
    print("note: the app rounds a prayer up to the whole minute and AlAdhan truncates, so a one "
          "minute difference is the rounding and not a wrong time.")
    print("AlAdhan method: %s, timezone %s" % (method_name, zone))
    print("")
    print("%-9s %-10s %-10s %s" % ("prayer", "device", "AlAdhan", "verdict"))
    drawn_minutes = [value for _, value in drawn]
    worst = 0
    misses = []
    for name in PRAYERS:
        want_text = expected[name]
        want = minutes(want_text)
        if want is None:
            print("%-9s %-10s %-10s %s" % (name, "-", want_text, "unreadable"))
            misses.append(name)
            continue
        if want in drawn_minutes:
            nearest = want
            delta = 0
        else:
            nearest = min(drawn_minutes, key=lambda value: abs(value - want))
            delta = nearest - want
        worst = max(worst, abs(delta))
        drawn_text = "%02d:%02d" % (nearest // 60, nearest % 60)
        verdict = "same" if delta == 0 else "off by %+d min" % delta
        if abs(delta) > TOLERANCE_MINUTES:
            misses.append(name)
        print("%-9s %-10s %-10s %s" % (name, drawn_text, want_text, verdict))

    print("")
    if misses:
        print("RESULT: MISMATCH on %s. The screen and the published timetable disagree by more "
              "than %d minutes." % (", ".join(misses), TOLERANCE_MINUTES))
        return 1
    print("RESULT: the device's screen matches AlAdhan's published times for %s on %s, every "
          "prayer within %d minutes (largest difference %d)."
          % (CITY, day.isoformat(), TOLERANCE_MINUTES, worst))
    return 0


if __name__ == "__main__":
    sys.exit(main())
