#!/usr/bin/env bash
# Make sure the one preview signing key exists, and print which key it is.
#
# Android refuses to install a package over one signed with a different key, so the APK this project
# publishes has to carry the same certificate every time. The key lives in ~/.ramadan-preview, CI
# caches that directory under a constant key, app/build.gradle.kts signs the debug build with it, and
# scripts/check-signing.py fails the build when the certificate stops matching the pinned one.
#
# Creating it here rather than letting Android Gradle invent a default debug key is the whole point.
# The default key is written wherever the runner's home happens to be, and the first version of the
# cache step pointed at ~/.android/debug.keystore, which the runner never created: actions/cache
# said "no cache is being saved", every build was signed with a brand new key, and no update could
# install over the one before it. If this file ever disappears the fingerprint changes and the build
# fails loudly instead of publishing an APK nobody can install over.
set -euo pipefail

DIR="${PREVIEW_KEYSTORE_DIR:-$HOME/.ramadan-preview}"
KS="$DIR/ramadan-preview.jks"
ALIAS="${PREVIEW_KEY_ALIAS:-ramadan-preview}"
PASS="${PREVIEW_KEYSTORE_PASS:-ramadanpreview}"

# The secret is the durable copy: the Actions cache is evicted after a quiet period, and a lost key
# means nobody can install an update over the app that is already on the phone - only uninstall it,
# which takes the person's progress with it. The cache stays as the fast path; this is the one that
# survives. The value is never printed.
if [ -n "${PREVIEW_KEYSTORE_B64:-}" ] && [ ! -f "$KS" ]; then
  mkdir -p "$DIR"
  if printf '%s' "$PREVIEW_KEYSTORE_B64" | base64 -d > "$KS" 2>/dev/null && [ -s "$KS" ]; then
    chmod 600 "$KS"
    echo "preview signing key restored from the repository secret"
  else
    rm -f "$KS"
    echo "the repository secret is not a readable keystore; falling back" >&2
  fi
fi

if [ -f "$KS" ]; then
  echo "preview signing key found at $KS"
else
  echo "no preview signing key at $KS - creating one; the pinned certificate will change"
  mkdir -p "$DIR"
  keytool -genkeypair \
    -keystore "$KS" \
    -alias "$ALIAS" \
    -storepass "$PASS" -keypass "$PASS" \
    -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=Ramadan Plus preview, O=Ramadan Plus, C=EG"
fi

echo "--- the key the APK will be signed with ---"
keytool -list -v -keystore "$KS" -alias "$ALIAS" -storepass "$PASS" \
  | grep -E '(Alias name|SHA256:)' || true
