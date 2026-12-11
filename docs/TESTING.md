# TESTING

Full plan: TEST_PLAN.md. This file records what has actually run.

## Run so far

| Date | What | Result | Where |
|---|---|---|---|
| 2026-12-10 | `:app:testDebugUnitTest` (navigation model, 4 tests) | 4 passed, 0 failed | local sandbox, JDK 17 |
| 2026-12-11 | `:core:selfheal` unit tests (41 tests: fingerprint, executor gates, checks, trace/replay, incidents, persistence, playbooks, the end-to-end repair loop) | 41 passed, 0 failed | sandbox, `kotlinc 2.0.21` + JUnit 4.13.2 (no Gradle in the sandbox; CI runs the same sources through `testDebugUnitTest`) |
| — | `SelfHealDeviceTest` (channel deleted, crash ingested, repaired, real notification posted) | **not run yet** | CI emulator job |
| 2026-12-10 | `:app:compileDebugAndroidTestKotlin` | compiles | local sandbox |
| 2026-12-10 | full `assembleDebug` packaging | proven on a probe app | local sandbox |
| — | instrumented tests on an emulator | **not run yet** | CI (first push) |
| — | anything on a real phone | **not run yet** | his device |

## Honesty rules

- A test is "passed" only with a named run and its output.
- The sandbox has no emulator (no `/dev/kvm`, no VMX/SVM, 1 vCPU), so no UI claim may come from it.
- Emulator screenshots prove rendering, not real-device behaviour (alarms, lock screen, battery, audio).
