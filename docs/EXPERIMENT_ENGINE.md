# EXPERIMENT_ENGINE

Phase 18 of the prompt, one line of it: «محرك تجارب: نسختين وقياس ونتيجة وقرار» - two versions, a
measurement, a result and a decision. This module is that engine, and nothing else. It has no
screen, no socket and no file; it is `:core:experiment`, plain Kotlin, 31 JVM tests.

## The shape

One experiment is `Experiment`: an `id`, a name, a goal, a hypothesis, the `Metric` it is judged on,
a sample floor (`minPerVariant`) and an `Approval`. There are exactly two `Variant`s. `A` is the
control - what the app does today - and `B` is the change under test.

`ExperimentEngine` does four things:

```kotlin
val assignment = engine.assign(experiment, subjectId, SubjectKind.REAL_USER) // Variant.A or B
engine.expose(experiment, subjectId)        // the person actually saw their variant
engine.convert(experiment, subjectId)       // the metric fired for them
val result = engine.result(experiment)      // counts, rates, lift, z, p, verdict
val decision = engine.decide(experiment, "ننشر ب")  // refused unless the sample clears the floor
```

## The rules, and where each one lives

| Rule | Where it is enforced |
|---|---|
| No experiment runs on a real user before the owner's grant | `assign` returns the control with `AssignmentReason.NOT_APPROVED` and records nothing |
| A refused experiment runs for nobody, developers included | `assign` returns the control with `AssignmentReason.REFUSED` |
| A developer may be measured while the owner is still deciding | `ApprovalState.REQUESTED` + `SubjectKind.DEVELOPER` buckets normally |
| An assignment is sticky: one person, one variant, forever | the variant is a hash of the experiment id and the subject id, never a random draw |
| Only people who were exposed count | `result` skips rows with `exposed = false` |
| A conversion counts once, and only after exposure | `convert` refuses both cases |
| A result is not a decision until the floor is met | `decide` throws unless `minPerVariant` is met in both variants |
| A decision is made once | the second `decide` throws; the first stays readable with its numbers |
| Every assignment, exposure, conversion and decision is on the record | `auditLog()`, append-only, in time order |

The approval gate is checked **before** the hash and **before** any row is written, which is why a
refused experiment that is later approved does not start with a control group full of people who
were never in it.

## The bucketing

`variantFor` = FNV-1a 64 over `"<experimentId>|<subjectId>"`, run through MurmurHash3's 64-bit
finalizer, taken modulo 10 000, split at 5 000. A is below the split.

Written out in `Bucketing.kt` rather than taken from the JDK on purpose. `String.hashCode` is
stable but its low bits are weak, and FNV-1a's own low bits are dominated by the last byte folded
in, which would put every id ending in the same character in the same variant; the avalanche step is
there for exactly that, and `BucketingTest` fails without it. Twenty thousand subjects land within
three points of half.

The subject id is whatever the app already has: the account's user id where there is one, the
install's device id otherwise. Two devices on one account share a variant, which is what "two
versions" has to mean for the measurement to be about the versions.

## The arithmetic

A two-proportion z-test on the pooled rate, two-sided, at `ALPHA = 0.05`. `p` comes from the normal
CDF, which comes from Abramowitz and Stegun 7.1.26 (about 1.5e-7 accurate, exact zero at zero).
`lift` is B's rate relative to A's, and it is `null` when A's rate is zero: a lift off nothing is not
a number, and reporting one would invite a decision on it.

Verdicts: `INSUFFICIENT_DATA` (below the floor), `A_BETTER`, `B_BETTER`, `NO_DIFFERENCE`. When both
variants are at 0 % or both at 100 % there is no spread to test, and the answer is
`NO_DIFFERENCE` rather than a division by zero dressed up as certainty.

This is deliberately the simplest test that answers the question the prompt asks. It is not a power
calculation; the sample floor is what keeps the answer honest, and `INSUFFICIENT_DATA` is a real
answer the engine will not turn into a decision.

## What is NOT built

- **No screen.** Nothing in the app calls the engine yet. There is no «التجارب» tab and no row in
  the account tab, because a screen for it was not asked for and the design round is open.
- **No persistence.** `snapshot()` returns the rows and the decisions as plain data and `restore()`
  reads them back, so the app layer can write them wherever it keeps state. Nothing here touches a
  file, a database or the network.
- **No server.** An experiment's assignment is local and deterministic, so it needs no call. If an
  experiment ever needs server-side measurement, that is a backend change, not this module.
- **Nothing has run on a device.** The 31 tests are JVM tests, compiled with kotlinc 2.0.21 against
  JUnit 4.13.2 and run here. The module has never been through Gradle or an emulator: CI is its
  first real build.

## How a stream wires it

`settings.gradle.kts` gains `include(":core:experiment")`, and the app adds
`implementation(project(":core:experiment"))`. Then one place decides, once per subject:

```kotlin
val variant = engine.assign(experiment, subjectId, SubjectKind.REAL_USER)
engine.expose(experiment, subjectId)   // only where the variant is actually drawn
// where the metric fires:
engine.convert(experiment, subjectId)
```

An experiment whose approval is not granted costs nothing: it returns the control and writes no row.
