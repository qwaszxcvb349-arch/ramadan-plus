# TESTING

Full plan: TEST_PLAN.md. This file records what has actually run, with the numbers read from the
result files rather than from a summary line.

## The counts as they stand, 2026-12-11

| What | Count | Command | Where |
|---|---|---|---|
| `:app` unit tests | 420 passed, 0 failed | `./gradlew :app:testDebugUnitTest` | local sandbox, JDK 17 |
| `:core:design` | 76 passed | `./gradlew :core:design:test` | local sandbox |
| `:core:points` | 32 passed | `./gradlew :core:points:test` | local sandbox |
| `:core:prayer` | 12 passed | `./gradlew :core:prayer:test` | local sandbox |
| `:core:quran` | 12, last local run 2026-12-10 | `./gradlew :core:quran:test` | **not reproducible offline here** |
| instrumented on an emulator | 17 passed | CI `emulator + instrumented tests` | run 48744129534, 2026-12-11 |

`:core:quran` is the exception and it is stated rather than hidden: its tests need `org.json`, which
this sandbox cannot resolve offline, so its last local numbers are from 2026-12-10 and CI is where
they actually run.

## Runs worth naming

| Date | What | Result | Where |
|---|---|---|---|
| 2026-12-11 | device run 48744129534 | build + 17 instrumented tests green, screenshots produced | CI |
| 2026-12-11 | device run 48749435904 | green; photographed the adhan picker with a recording selected | CI |
| 2026-12-11 | device run 48740184603 | **failed** 1 of 17: `everyAboutPageOpensFromTheAccountTabAndReturns`, the terms row had moved below the fold when the account tab grew. Fixed in 5078c66 (the tab scrolls, the test scrolls to the row). | CI |
| 2026-12-11 | `:app:testDebugUnitTest` after the integration | 391 passed, 0 failed | local sandbox |
| 2026-12-11 | `:app:compileDebugKotlin` on the integrated branch | BUILD SUCCESSFUL | local sandbox |

## What the pictures prove, and what they do not

- A screenshot proves what a screen draws on that emulator, at that clock, with that data. It does
  not prove a notification fires, an alarm survives a reboot, or audio plays.
- The adhan alarm has never been heard on a device. The playback service has never played a
  recording outside a unit test's reach. Both are named as open in `docs/STATUS.md` and go to a real
  phone before anyone is told they work.

## Honesty rules

- A test is "passed" only with a named run and its output.
- A number quoted anywhere comes from the result files, not from the summary line.
- The sandbox has no emulator (no `/dev/kvm`, no VMX/SVM, 1 vCPU), so no UI claim may come from it.
- Emulator screenshots prove rendering, not real-device behaviour (alarms, lock screen, battery, audio).
- A green local build in this sandbox is not evidence that CI will be green: different Gradle, no
  network, and `:core:quran` cannot even resolve its test dependency here.
