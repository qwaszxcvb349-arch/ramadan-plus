# SECURITY

Full plan: SECURITY_PLAN.md. This file records the current state of the code.

## Now

- No network calls, no credentials, no analytics, no third-party SDKs in the app yet.
- `android:allowBackup="false"` so app data is not swept into cloud backups.
- No secrets in the repository. The push token lives in the vault; CI secrets will live in GitHub Actions secrets.
- Nothing in the app claims encryption beyond what the platform provides.

## When Firebase lands

- `google-services.json` is client configuration, not a secret; the service-account key stays in the Cloudflare Worker.
- Firestore rules are deny-by-default and are tested in the emulator before any feature is called done.
- Points and counters are unwritable by clients at the rules level.
