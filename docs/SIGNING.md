# SIGNING — which key signs the APKs, and how to tell

Every preview this project publishes is an APK signed with the build's debug key. Android refuses to
install a package over one signed with a different key, so the key has to be the same one every time
or an update means an uninstall, and an uninstall takes the khatma progress, the adhkar counters and
the deeds with it.

**What changed on 2026-12-12.** Until then nothing kept the debug keystore: Android generated it in
the runner's home directory on first use and the runner was thrown away with the job, so **every
build was signed with a different key** and every update needed an uninstall. The keystore is now
cached under a constant key (`android-debug-keystore-v1` in `.github/workflows/ci.yml`).

**The pinned certificate.** `scripts/check-signing.py` prints the APK's signing certificate on every
build and fails when it is not this one:

**certificate SHA-256**: `dc3fb4dd4f77ca8b199263a9e8874cb68652fa8d6ca4b4368926ef32cc0c9f44`

Read from the APK built by run 48907871002 on 2026-12-12 with
`apksigner verify --print-certs app-debug.apk`.

**What that pin does and does not do.**

- It makes a cache eviction visible. If the keystore cache is ever lost, the next build is signed with
  a new key, the fingerprint changes, and the build fails with the reason instead of publishing an
  APK that cannot install over the last one.
- It is not custody. A GitHub Actions cache can be evicted, and a key that lives only there is a key
  that can disappear. A key worth keeping for years belongs in a place that is backed up on purpose -
  which is a decision for the owner of the app, not something to invent here.
- It does not retroactively fix anything. The previews published before 2026-12-12 were each signed
  with a different key, so the first install of a cached-key build still needs one uninstall.

**Before you install a preview:** if it is the first build after 2026-12-12, uninstall the old one
first. From then on, updates install over the last build and keep their data - which is what
`docs/SIGNING.md` and the `install-over` step in `scripts/emulator-checks.sh` exist to prove.
