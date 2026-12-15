# ENVIRONMENT_REPORT

What the project needs to build and what the checks actually run on. Every value
here was read from the repository, not remembered: the Gradle wrapper, the module
build file and the CI workflow. If a value moves, it moves in those files first
and this page follows.

## Toolchain

| Piece | Version | Where it is pinned |
| --- | --- | --- |
| JDK | 17 (Temurin) | `.github/workflows/ci.yml`, both jobs, `java-version: '17'` |
| Gradle | 8.13 | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | 8.7.3 | `gradle/libs.versions.toml`, `agp = "8.7.3"`, applied by alias in `app/build.gradle.kts` |
| Kotlin JVM target | 17 | `app/build.gradle.kts`, `kotlinOptions { jvmTarget = "17" }` |

The Android Gradle Plugin refuses to run on a JDK older than 17, so a machine
with Java 11 fails at the very first task with "Android Gradle plugin requires
Java 17 to run" rather than somewhere deeper. That is the whole reason the JDK is
named here first.

## Android

| Piece | Value | Where |
| --- | --- | --- |
| `compileSdk` | 35 | `app/build.gradle.kts` |
| `minSdk` | 24 | `app/build.gradle.kts` |
| `targetSdk` | 35 | `app/build.gradle.kts` |

`minSdk = 24` is what makes the foreground-service and notification paths carry
their version checks: `startForeground` with a type is API 29 and up, and the
notification channel is API 26 and up.

## The device the checks run on

| Piece | Value | Where |
| --- | --- | --- |
| API level | 34 | `.github/workflows/ci.yml`, the emulator step |
| Image | `google_apis`, `x86_64` | same |
| Profile | `pixel_6` | same |

The device job is serialised on one constant concurrency group, so only one
emulator ever runs at a time across every branch. That is deliberate: two device
runs on two branches once cancelled each other and both lost their result.

## What runs where

- **Build and unit tests** (`build + unit tests [no device]`): every push to every
  branch, and every dispatch. Compiles the app and the instrumented sources, runs
  the JVM tests, and uploads the debug APK.
- **Device job** (`emulator + instrumented tests`): a dispatch, or a push to
  `main`. It runs the instrumented suite and the screenshot harness
  (`scripts/emulator-checks.sh`) and uploads the frames and evidence beside them.

A branch push never joins the device queue. Device proof for a branch is a
`workflow_dispatch` on that branch, one at a time.

## Known environment failures, and what they are not

- `checkDebugAarMetadata` failing with a null path: the runner, before it
  compiles anything. Re-run the job; do not touch code.
- A device run that ends with `shortMsg=Process crashed` and no test summary: the
  app process died mid-suite. The summary is then absent on purpose, and no test
  result can be claimed from that run. `instrumented-tests.txt` names the test it
  died in.
