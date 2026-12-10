# INSTALLATION

## Build from source

Requirements: JDK 17, Android SDK platform 35 + build-tools 35.0.0.

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew :app:assembleDebug          # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest      # unit tests
./gradlew :app:connectedDebugAndroidTest   # instrumented tests (device or emulator)
```

## Install on a phone

1. Open the APK link on the phone (Release asset from CI, or the artifact of a CI run).
2. Allow "install unknown apps" for the browser when Android asks.
3. Install and open. The app is debug-signed while the project is in development; a release keystore comes later and its password lives in the vault, never in the repo.

## CI

`.github/workflows/ci.yml` runs on every push to `main`: it builds the debug APK, runs the unit tests, then starts an Android emulator and runs the instrumented tests, uploading screenshots. The repository is public on purpose: standard runners on public repositories are free and do not consume the account's included compute.
