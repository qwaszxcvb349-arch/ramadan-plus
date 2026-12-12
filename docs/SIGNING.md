# SIGNING — which key signs the APKs, and how to tell

Every preview this project publishes is an APK signed with one preview key. Android refuses to
install a package over one signed with a different key, so that key has to be the same one every
build, or every update costs an uninstall — and an uninstall takes the khatma progress, the adhkar
counters and the deeds with it.

## The pinned certificate

`scripts/check-signing.py` prints the APK's signing certificate on every build and fails when it is
not this one:

**certificate SHA-256**: `677c9814b990cb51641c3bb28c6bb5ee2a6dbddbbd566a6e2d0600943b518dfd`

**certificate SHA-1**: `AF:34:75:4C:E8:E4:6B:47:AF:2F:68:12:BB:86:9A:20:9D:08:71:69`
(`af34754ce8e46b47af2f6812bb869a209d087169`) — the same certificate, in the form Google Cloud asks
for when an Android OAuth client is registered for `com.ramadanplus`. Both are printed by
`scripts/check-signing.py` on every build; if Play App Signing is ever used, Google's own key gets its
own SHA-1 and sign-in breaks on Play-installed copies until it is added.

Read from the APK built by run 48909166444 on 2026-12-12 with
`apksigner verify --print-certs app-debug.apk`.

## How the key is kept

- `app/build.gradle.kts` signs the debug build with `~/.ramadan-preview/ramadan-preview.jks`. The
  key is named there rather than left to Android Gradle's default debug key, and a missing key stops
  the build instead of quietly producing an APK that cannot install over the last one.
- `scripts/preview-key.sh` creates the key when it is absent and prints its fingerprint.
- Both CI jobs restore and save that one directory under the constant cache key
  `ramadan-preview-keystore-v1`, with restore and save as separate steps so the save runs before
  anything is built on top of the key. `scripts/check-ci-config.py` fails if the two jobs ever drift
  onto different keys, or if the save step disappears.
- The device job proves the result on every run: it installs the newest published preview, writes a
  marker inside the app's data, installs its own build over it, and reads the marker back. Since
  run 48920281804 (commit dd702ea) that is a gate, not a note: the job fails when the marker does not
  survive, after the screenshots are taken.

**The proof, once, in its own words** - run 48920281804, device job green, 26 instrumented tests:

    published preview: …/releases/download/preview-0.5/ramadan-plus-0.5-preview-debug.apk
    this build's versionCode: 5
    install exit: 0
    installed versionCode after the attempt: 5
    marker after the update: install-over-proof
    cross-build install-over: PROVEN - this build replaced the published preview, and the marker
    written inside the app before the update survived it

A published APK went on a clean device, a file was written inside the app's own data directory, a
separately built APK was installed over it, Android accepted the update, and the file was still
there. The same check against 0.4 failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, which is why
0.4 could never be updated over.

## What went wrong before 2026-12-12

Nothing kept the key. Android generated a default debug key in the runner's home directory and the
runner was thrown away with the job, so **every build before this was signed with a different key**
and no update could install over the one before it.

The first attempt at a fix cached `~/.android/debug.keystore`, a path the runner never creates:
actions/cache reported "Path Validation Error ... no cache is being saved" in its post step and the
key went on rotating. The pinned certificate check is what caught it — run 48908130290 failed with
`093b8cb2…` where the pin said `dc3fb4dd…`. The second attempt named the key properly but still let
the combined `actions/cache` action do the saving, and the run that created the key left nothing in
the repo's cache list; the explicit save step is what fixed that, and the cache now holds the key.

## What the pin does and does not do

- It makes a key rotation visible. If the cache is ever evicted, the next build is signed with a new
  key, the fingerprint changes, and the build fails with the reason instead of publishing an APK
  nobody can install over.
- It is not custody. A GitHub Actions cache can be evicted, and a key that lives only there is a key
  that can disappear. A key worth keeping for years belongs somewhere backed up on purpose, and the
  private key must not go into this repository, which is public: a published key would let anyone
  sign a package that installs over his. When the cache does go, the cost is one uninstall, paid
  once, and `scripts/preview-key.sh` plus a new pin is the recovery.
- It does not retroactively fix anything. Every preview published before this — including 0.4 —
  was signed with a key that no longer exists, so **0.4 can never be updated over**. The first
  install of a build from here needs one uninstall of whatever is on the phone.

## Before installing a preview

An install older than the current build cannot export its data: the backup screen («نسخة احتياطية»
in the account tab) arrived with 0.5, and no build before it has one. So the choice is a real one,
and it is the reader's:

- If the numbers on the old install matter - the khatma progress, the adhkar counters, the points,
  the bookmarks - keep that install and do not install the new build. The two cannot be combined.
- If they do not, uninstall the old one and install the new build, and start again.

From 0.5 onward this stops being a choice: every build is signed with the same key, so updates
install over the last one and keep their data, and the backup screen is there to move that data
anywhere it is needed.
