# Error reporting: crashes, failed playback and failed calls

Opened 2026-12-12. Written by the Quran/playback worker; the app side is in
`app/src/main/java/com/ramadanplus/monitoring/`, the backend side is one route on the Worker this
project already runs.

## Why this and not Crashlytics

`app/build.gradle.kts` is not mine to change, and Crashlytics is not a library you drop in: it needs
the Google Services Gradle plugin, a `google-services.json` per app, and a Firebase project. The
project already has a Cloudflare Worker with D1 on free tiers and no card. One more route there costs
nothing, keeps the data in the owner's own account, and adds no dependency to the app. The trade is
that this file and the route below are the whole system, so both are deliberately small and both are
allowed to fail without taking anything else with them.

## What the app records

| Kind | When | Fields |
|------|------|--------|
| `crash` | any uncaught exception, written to disk synchronously in the default handler before the process dies | exception class, message, stack (4000 chars) |
| `playback` | `QuranPlayback.fail(...)`: the player gave up on an ayah | the Arabic message, surah, ayah, reciter, the state it was in, the URL it was on |
| `network` | `UrlConnectionTransport`: an `IOException`, or a `5xx` or `429` answer | method, URL **without its query string**, status or cause |

Never recorded: session tokens, `Authorization` headers, query strings, request or response bodies,
anything a person typed, contact names, message text. `ErrorQueue.redact` also strips `Bearer ...`,
`token=...`, `secret=...`, `password=...` and anything shaped like a JWT, in case a message ever
carries one by accident.

Kept on the phone in `filesDir/errors/queue.log`, one row per line, capped at 200 rows and 256 KB,
oldest dropped first. A repeat of the same failure inside ten minutes raises a `count` instead of
adding a row, so a stuck loop cannot push out everything else. Every row carries a random `id` of its
own, and that id is the only thing the app trusts when it deletes a row (see below).

## Endpoint contract

`POST https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1/errors`

Headers: `Content-Type: application/json`, `X-Error-Client: ramadan-plus-android`,
`X-Error-Install: <random per install>`. No authentication: the body carries nothing private, and a
route that needs a token cannot be called by the app at the moment it is crashing.

```json
{
  "client": "ramadan-plus-android",
  "install": "b1f0…-uuid",
  "device": "android 14 (sdk 34) · samsung SM-A155F · app 0.9",
  "events": [
    {"at": 1765572000000, "id": "3f2a…-uuid", "kind": "playback", "message": "تعذر تشغيل التلاوة…",
     "count": 3, "detail": "surah=2 ayah=255 reciter=alafasy status=Loading url=https://audio.qurancdn.com/…"}
  ]
}
```

**The response must echo the ids it stored.** The app deletes a row only when the answer contains
that row's id as a quoted string, anywhere in the body:

```json
{"stored": 1, "events": [{"id": "3f2a…-uuid", "stored": true}]}
```

That rule is deliberate and shape-agnostic. The deployed route answered `202` for a body it did not
recognise and stored nothing; treating a `2xx` as "stored" would have deleted every row on the phone
while the phone believed it had been collected. So:

| answer | what the app does |
|---|---|
| any status, with some of our ids echoed | drops exactly those rows, keeps the rest |
| `2xx` with no ids echoed | keeps the whole batch, logs `answered <status> and echoed no ids` |
| `404` (route not deployed), `5xx`, `429`, timeout | keeps the whole batch |

A retry happens at most once a minute, and only while rows are waiting. Nothing is retried in a tight
loop, and an id echoed for a row the phone has already dropped is ignored.

## The Worker route (to deploy)

Add to the existing Worker, and run the DDL once:

```sql
CREATE TABLE IF NOT EXISTS error_events (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  received_at INTEGER NOT NULL,
  at INTEGER NOT NULL,
  install TEXT NOT NULL,
  device TEXT,
  kind TEXT NOT NULL,
  message TEXT NOT NULL,
  detail TEXT,
  count INTEGER NOT NULL DEFAULT 1
);
CREATE INDEX IF NOT EXISTS error_events_kind ON error_events (kind, received_at);
```

```js
// POST /v1/errors. The response echoes one id per row it stored, and the app deletes nothing else.
async function postErrors(request, env) {
  const body = await request.json().catch(() => null);
  if (!body || !Array.isArray(body.events)) {
    return new Response(JSON.stringify({ error: "bad_request" }), { status: 400 });
  }
  const events = body.events.slice(0, 50);
  const install = String(body.install || "").slice(0, 64);
  const device = String(body.device || "").slice(0, 200);
  const now = Date.now();
  const statements = events.map((event) =>
    env.DB.prepare(
      `INSERT INTO error_events (received_at, at, install, device, kind, message, detail, count)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?)`
    ).bind(
      now,
      Number(event.at) || now,
      install,
      device,
      String(event.kind || "unknown").slice(0, 40),
      String(event.message || "").slice(0, 2000),
      event.detail ? String(event.detail).slice(0, 4000) : null,
      Number(event.count) || 1
    )
  );
  if (statements.length) await env.DB.batch(statements);
  // Echo the ids that were actually written. Anything the app does not see here stays on the phone.
  return new Response(
    JSON.stringify({
      stored: statements.length,
      events: events.map((event) => ({ id: String(event.id || ""), stored: Boolean(event.id) })),
    }),
    { status: 200, headers: { "content-type": "application/json" } }
  );
}
```

Retention: keep 30 days, pruned by the Worker's scheduled handler
(`DELETE FROM error_events WHERE received_at < ?`), because D1's free tier is a size limit as well as
a write limit.

## Reading it

```sql
-- what is failing, most frequent first, last 24 h
SELECT kind, message, SUM(count) AS hits, COUNT(DISTINCT install) AS phones, MAX(received_at) AS last_seen
FROM error_events
WHERE received_at > (strftime('%s','now') - 86400) * 1000
GROUP BY kind, message
ORDER BY hits DESC
LIMIT 50;
```

## Until the route exists

The app writes the queue and posts anyway. A `404` is logged once per attempt
(`adb logcat -s RamadanPlusErrors`) and the rows stay. That means a phone that has been running with
this build already has the evidence on disk when the route goes live.
