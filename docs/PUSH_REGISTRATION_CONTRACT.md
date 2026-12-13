# Device registration for push: what the client sends, what the server has to take

Written 13 December 2026, after probing the deployed Worker. This is the client half of the push
work plus the exact request to whoever owns the backend. Every server statement below is an
observation from a real call today, not a reading of the specification.

## What the deployed Worker does today

Probed against `https://ramadan-plus-backend.hmoo-al-king.workers.dev/v1` with a throwaway account:

| Request | Answer |
| --- | --- |
| `POST /v1/devices` with `device_id`, `platform`, `locale` and **no** token | `400 validation_failed`, `fields: {"fcm_token": "Required"}` |
| `POST /v1/auth/devices` | `404 not_found` |
| `GET /v1/auth/devices` | `401 unauthorized` (the route exists) |
| `GET /v1/push/register`, `POST /v1/push/register` | `404 not_found` |

So: registration exists, it is `POST /v1/devices`, it is authenticated, it **requires an FCM token**,
and there is no route that would take a topic instead.

`docs/API_SPECIFICATION.md` listed the call as `POST /auth/devices`. That row was wrong and is
corrected in the same commit as this file; the client (`HttpDevicesApi.register`) was already posting
to `/devices`, which is the route that exists.

## What the client sends

`DevicesPushRegistrar` is the only place a registration is made:

```json
POST /v1/devices
Authorization: Bearer <session>
{
  "device_id": "<uuid made once on the phone>",
  "platform": "android",
  "locale": "ar",
  "fcm_token": "<the address the channel produced>"
}
```

Nothing about push is sent while the build has no channel. The port (`PushDelivery`) refuses to call
the registrar when `channel == None`, and a unit test fails if that ever changes
(`PushDeliveryTest.with no channel the port says there is none and never calls the server`).

## What the server has to add for the ntfy path

Only if FCM is not the chosen channel. One field and one enum:

```sql
ALTER TABLE devices ADD COLUMN push_channel TEXT NOT NULL DEFAULT 'fcm'; -- 'fcm' | 'ntfy'
ALTER TABLE devices ADD COLUMN push_address TEXT;                       -- token or topic
```

and the endpoint accepting `push_channel` + `push_address` in place of `fcm_token`, keeping
`fcm_token` as an alias so the current client keeps working. The reason it matters: the address for
ntfy is a **topic**, and a topic is both the address and the password on that server, so it must be
stored the way a token is (per device, never logged, never returned in a list response). The device
list currently returns `id`, `name`, `platform`, `locale`, `last_seen_at`, `created_at` and no
address at all, which is the right shape and should stay that way.

## Which value is a secret and which is not

This is the part that gets moved to the wrong place later, so it is written down once:

| Value | Where it lives | Secret? |
| --- | --- | --- |
| Firebase project id | app + Worker config | no, it is an identifier |
| Firebase sender id | app + Worker config | no |
| Firebase service-account key (JSON) | **Worker secret only** | **yes** |
| FCM registration token (per device) | server database, sent by the app | no, but it is personal to one phone |
| ntfy topic | server database, sent by the app | effectively yes on ntfy.sh |
| Payload signing key | app **and** Worker secret | partly: it ships inside the APK, so it stops a stranger who guessed a topic, not someone who unpacks the app |

The service-account key never appears in the app, in the repository, or in a log. The app carries the
project id and sender id, which are not secrets, and nothing else.

## What is built and what is not

Built today, in `app/src/main/java/com/ramadanplus/notifications/`:

- `PushDelivery.kt` - the port, the channel enum, the address, and `NoChannelPushDelivery`, which is
  what the app is wired to and which reports "no channel" instead of pretending.
- `PushMessage.kt` - the wire format, HMAC-SHA256 signing and constant-time verification, and the
  intake gate that drops anything unsigned, malformed, or of a kind the person turned off.
- `DevicesPushRegistrar.kt` - the client half of registration, ready for the day a channel exists.
- `NotificationKind.deliverable(channel)` - the gift and group-reminder switches are disabled on a
  phone with no channel and become live the moment one is configured, with no screen edited.

Not built, because it needs the Firebase project: obtaining a real token, `FirebaseMessagingService`,
and the Worker call that sends. Those are next, and the proof for them is a notification arriving on
a locked phone, photographed.
