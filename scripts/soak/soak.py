#!/usr/bin/env python3
"""Load and soak pass for RAMADAN+.

Pushes the three things the app actually depends on and reports what each one survived, with
numbers instead of an opinion:

  1. the backend (Cloudflare Worker + D1), authenticated reads only;
  2. the recitation CDN, the per-ayah mp3 files the player streams;
  3. the word-timings API on quran.com.

Deliberately absent: anything that writes. Account creation, chat, points events and media uploads
all cost D1 writes on a free tier whose daily quota is shared with the people using the app, and
burning it to produce a benchmark would break the app for a real person tonight. One guest account is
created at the start (one write) only to get a token, and everything after that is a GET.

Usage:
    RAMADAN_TOKEN=<access token> python3 scripts/soak/soak.py --out results.json
    RAMADAN_TOKEN=<access token> python3 scripts/soak/soak.py --ladder 50,100,200,300,400

What it found on 2026-12-12 (see the night-two report): the D1-backed read holds 350 simultaneous
requests with no failures and starts answering HTTP 500 from 400 up, while a path that does not exist
(routing only, no database) takes the same 400 simultaneous connections with no failures at all. That
is what the --ladder mode is for: it brackets the limit instead of asserting one number.

Exit code is 0 when every scenario stayed under its failure budget, 1 otherwise, so CI can run it.
"""

from __future__ import annotations

import argparse
import json
import os
import random
import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor

USER_AGENT = "RamadanPlus-Soak/1.0 (Android 14; soak harness)"
BACKEND = "https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1"
AUDIO_TEMPLATES = [
    "https://audio.qurancdn.com/Alafasy/mp3/{padded}.mp3",
    "https://audio.qurancdn.com/AbdulBaset/Murattal/mp3/{padded}.mp3",
    "https://mirrors.quranicaudio.com/everyayah/Husary_64kbps/{padded}.mp3",
    "https://cdn.islamic.network/quran/audio/128/ar.alafasy/{global_ayah}.mp3",
]
TIMINGS = "https://api.quran.com/api/v4/verses/by_key/{key}?audio=7"

# A failure budget per scenario: the share of requests allowed to fail before the run is a failure.
# Zero for reads: a read that fails is a person seeing an error screen.
BUDGET = {"reads": 0.0, "burst": 0.0, "audio": 0.01, "timings": 0.02, "errors-route": 1.0}


def request(url: str, method: str = "GET", body: bytes | None = None, headers: dict | None = None,
            timeout: float = 20.0) -> tuple[int, float, str | None]:
    """One request. Returns (status, milliseconds, failure kind), never raises."""
    # A realistic client, not Python's default: Cloudflare answers the default urllib agent with a
    # 403 before the Worker ever sees the request, which would measure the bot filter rather than
    # the app's path.
    outgoing = {"User-Agent": USER_AGENT}
    outgoing.update(headers or {})
    prepared = urllib.request.Request(url, method=method, data=body, headers=outgoing)
    started = time.perf_counter()
    try:
        with urllib.request.urlopen(prepared, timeout=timeout) as response:
            response.read(2048)
            return response.status, (time.perf_counter() - started) * 1000.0, None
    except urllib.error.HTTPError as error:
        try:
            error.read(2048)
        except Exception:
            pass
        return error.code, (time.perf_counter() - started) * 1000.0, "http"
    except Exception as failure:  # timeouts, resets, DNS
        return 0, (time.perf_counter() - started) * 1000.0, type(failure).__name__


def percentile(values: list[float], fraction: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    index = min(len(ordered) - 1, max(0, int(round(fraction * (len(ordered) - 1)))))
    return ordered[index]


def scenario(name: str, calls: list, concurrency: int) -> dict:
    """Runs one scenario: `calls` is a list of zero-argument request thunks."""
    started = time.perf_counter()
    with ThreadPoolExecutor(max_workers=concurrency) as pool:
        results = list(pool.map(lambda call: call(), calls))
    elapsed = time.perf_counter() - started
    latencies = [millis for status, millis, failure in results if status != 0]
    statuses: dict[str, int] = {}
    for status, _, failure in results:
        key = str(status) if failure != "http" else str(status)
        statuses[key] = statuses.get(key, 0) + 1
    failures = sum(1 for status, _, _ in results if status == 0 or status >= 500 or status == 429)
    return {
        "scenario": name,
        "requests": len(results),
        "concurrency": concurrency,
        "seconds": round(elapsed, 2),
        "throughput_per_second": round(len(results) / elapsed, 1) if elapsed else 0.0,
        "failures": failures,
        "failure_rate": round(failures / max(1, len(results)), 4),
        "statuses": statuses,
        "p50_ms": round(percentile(latencies, 0.50), 1),
        "p95_ms": round(percentile(latencies, 0.95), 1),
        "p99_ms": round(percentile(latencies, 0.99), 1),
        "max_ms": round(max(latencies), 1) if latencies else 0.0,
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--token", default=os.environ.get("RAMADAN_TOKEN", ""))
    parser.add_argument("--out", default="")
    parser.add_argument("--scale", type=float, default=1.0, help="multiplier on every request count")
    parser.add_argument("--path", default="/me", help="contract path the ladder climbs")
    parser.add_argument("--ladder", default="", help="comma separated concurrency steps, e.g. 50,100,200,400")
    args = parser.parse_args()

    if not args.token:
        print("no RAMADAN_TOKEN: creating one guest account (this is the only write in the run)")
        status, _, _ = request(
            BACKEND + "/auth/anonymous", "POST",
            json.dumps({"device_id": "soak-%d" % int(time.time())}).encode(),
            {"Content-Type": "application/json"},
        )
        print("  guest account: HTTP %s" % status)
        print("  re-run with --token from that answer to measure the authenticated paths")
        return 0

    auth = {"Authorization": "Bearer " + args.token, "Accept": "application/json"}
    scale = args.scale
    results = []

    if args.ladder:
        # Two requests per unit of concurrency, so every step is long enough to show a trend rather
        # than one lucky burst.
        for step in [int(value) for value in args.ladder.split(",") if value.strip()]:
            calls = [lambda: request(BACKEND + args.path, headers=auth) for _ in range(step * 2)]
            row = scenario("ladder %s @%d" % (args.path, step), calls, concurrency=step)
            results.append(row)
            print("%-28s n=%4d %5.1fs rps=%6.1f p50=%7.1f p95=%7.1f failures=%d %s"
                  % (row["scenario"], row["requests"], row["seconds"], row["throughput_per_second"],
                     row["p50_ms"], row["p95_ms"], row["failures"], row["statuses"]))

    reads = ["/me", "/points", "/gifts/catalog", "/friends", "/quran/progress"]
    calls = []
    for index in range(int(100 * scale)):
        calls.append(lambda path=reads[index % len(reads)]: request(BACKEND + path, headers=auth))
    results.append(scenario("backend reads, 5 endpoints", calls, concurrency=20))

    calls = [lambda: request(BACKEND + "/me", headers=auth) for _ in range(int(200 * scale))]
    results.append(scenario("backend /me burst", calls, concurrency=50))

    # Real ayahs, with their real global numbers: 2:255 is 262, 36:1 is 3706, 114:6 is 6236. A made
    # up global number is a 403 on cdn.islamic.network, which measures the harness rather than the CDN.
    AYAHS = [("002255", 262), ("001001", 1), ("114006", 6236), ("036001", 3706), ("055001", 4902)]
    calls = []
    for _ in range(int(60 * scale)):
        template = random.choice(AUDIO_TEMPLATES)
        padded, global_ayah = random.choice(AYAHS)
        url = template.format(padded=padded, global_ayah=global_ayah)
        # No bearer token to a media host: it is not needed there, and it is one less thing a CDN
        # edge can decide to refuse.
        headers = {"Range": "bytes=0-65535"}
        calls.append(lambda url=url, headers=headers: request(url, headers=headers))
    results.append(scenario("recitation CDN, 64 KB ranges", calls, concurrency=20))

    calls = []
    for _ in range(int(40 * scale)):
        key = random.choice(["2:255", "1:1", "18:10", "36:1", "55:1"])
        calls.append(lambda key=key: request(TIMINGS.format(key=key), headers=auth))
    results.append(scenario("word timings API", calls, concurrency=10))

    # The route the new error reporter posts to. Until it is deployed this is expected to be 404 and
    # that is not a failure of the app: it keeps its rows and tries again later.
    calls = [
        lambda: request(
            BACKEND + "/errors", "POST",
            json.dumps({"client": "soak", "install": "soak", "events": []}).encode(),
            {"Content-Type": "application/json"},
        )
        for _ in range(int(5 * scale))
    ]
    results.append(scenario("POST /v1/errors", calls, concurrency=2))

    ok = True
    for row in results:
        if row["scenario"].startswith("ladder"):
            # A ladder step is a measurement, not a pass/fail: the interesting part is where the
            # failures start, which the table shows as a number.
            row["budget"] = None
            row["verdict"] = "-"
            continue
        budget = BUDGET.get(row["scenario"].split(",")[0].strip(), 0.0)
        row["budget"] = budget
        row["verdict"] = "pass" if row["failure_rate"] <= budget else "FAIL"
        if row["verdict"] != "pass":
            ok = False

    print("\n| scenario | requests | conc | rps | p50 ms | p95 ms | p99 ms | max ms | failures | verdict |")
    print("|---|---|---|---|---|---|---|---|---|---|")
    for row in results:
        print("| {scenario} | {requests} | {concurrency} | {throughput_per_second} | {p50_ms} | {p95_ms} | "
              "{p99_ms} | {max_ms} | {failures} ({failure_rate:.2%}) | {verdict} |".format(**row))

    payload = {"generated_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "results": results}
    if args.out:
        with open(args.out, "w", encoding="utf-8") as handle:
            json.dump(payload, handle, indent=2, ensure_ascii=False)
        print("\nwritten to " + args.out)
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
