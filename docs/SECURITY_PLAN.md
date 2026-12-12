# SECURITY_PLAN

Named per checklist row 1.6. This is the state of the code at `76491dd`, not a wish list. The
server-side plan is not in this file: it belongs to whoever owns the Cloudflare Worker, and the
items below that depend on it are marked as open.

## What the app actually sends and holds

The app talks to one backend, the Cloudflare Worker, over HTTPS, through `data/net/ApiClient`. It
has twelve API areas (accounts, assistant, chat, devices, friends, gifts, groups, media, points,
quran, statuses, sync). So the older line "no network calls, no credentials" is not true of this
app and is not repeated here.

Credentials it holds:

- A session token pair from `/auth/...`, stored by `PrefsTokenStore` in the app's private
  SharedPreferences. **It is not encrypted at rest.** The class says so in its own comment; moving
  to `EncryptedSharedPreferences` changes that one class and nothing that calls it. This is the
  first open item below.
- A Google ID token, obtained on the device through Credential Manager and passed to the Worker for
  verification. The app never sees a Google password.
- The recovery code for an email account, shown once at registration and by
  `POST /auth/email/recovery-code`, because a person who loses it loses the account.

## Permissions, and why each one is there

| Permission | Why |
| --- | --- |
| `INTERNET` | The backend |
| `ACCESS_COARSE_LOCATION` | Prayer times; the app keeps a typed city when it is refused |
| `POST_NOTIFICATIONS` | Prayer, meal and qiyam reminders |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | The adhan player and the Quran player |
| `FOREGROUND_SERVICE_DATA_SYNC` | Catching up when the network returns |
| `RECORD_AUDIO` | Voice questions to the assistant, and voice notes in chat |
| `SCHEDULE_EXACT_ALARM` | Prayer times have to ring on the minute |
| `RECEIVE_BOOT_COMPLETED` | Re-arming alarms after a restart |

No permission is requested before the feature that needs it, and a refusal leaves the rest of the
app working.

## What the server owns

- Points, levels, badges, titles and frames. The client reports events and reads totals; no request
  in the client sends a balance.
- Media quota: 200 files and 20 MB per account. A 413 carries the server's own Arabic sentence when
  it writes one, and the app falls back to stating the limits (`MediaQuota`).
- Membership and friendship rules. The client draws what the server returns; it does not decide who
  may message whom.
- Rate limits, including 30 status posts an hour. The app shows the refusal rather than retrying in
  a loop.

## Storage and secrets

- `android:allowBackup="false"`: app data is not swept into cloud backups.
- No secret is in the repository. The GitHub token used for publishing lives in the vault and is
  read inside the command that needs it, then deleted; CI credentials live in GitHub Actions
  secrets. `google-services.json`-style client configuration is not a secret, and this app has none
  because it has no Firebase project.
- Nothing in the app claims encryption beyond what the platform provides. There is no E2EE claim
  anywhere, and the chat is not presented as end-to-end encrypted.

## Google sign-in

The consent screen is in Google's Testing mode with one registered test account, so it works for
that account and is refused for everyone else. The screen says this before the tap, and says it
again in words if the refusal comes back. Email and password works for everyone.

## Open items

1. **Token storage is not encrypted at rest.** One class to change; no caller changes.
2. **Token refresh and expiry** are handled by the API client's failure path, but there is no test
   that a token expiring mid-session recovers without the person noticing. Row 3.6 is 🟡 partly for
   this.
3. **Logs.** The app never prints a token (`Tokens.toString` redacts both), but nothing audits the
   rest of the log output before a release.
4. **Server-side authorization** is not audited from here. Everything above about who may do what is
   what the client shows, and the client is not the guard.
