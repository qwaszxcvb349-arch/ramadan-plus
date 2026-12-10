# TESTING

Full plan: TEST_PLAN.md. This file records what has actually run.

## Run so far

| Date | What | Result | Where |
|---|---|---|---|
| 2026-12-10 | `:app:testDebugUnitTest` (navigation model, 4 tests) | 4 passed, 0 failed | local sandbox, JDK 17 |
| 2026-12-10 | `:app:compileDebugAndroidTestKotlin` | compiles | local sandbox |
| 2026-12-10 | full `assembleDebug` packaging | proven on a probe app | local sandbox |
| — | instrumented tests on an emulator | **not run yet** | CI (first push) |
| — | anything on a real phone | **not run yet** | his device |

## Honesty rules

- A test is "passed" only with a named run and its output.
- The sandbox has no emulator (no `/dev/kvm`, no VMX/SVM, 1 vCPU), so no UI claim may come from it.
- Emulator screenshots prove rendering, not real-device behaviour (alarms, lock screen, battery, audio).
