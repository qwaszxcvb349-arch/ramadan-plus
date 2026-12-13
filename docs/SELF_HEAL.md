# SELF-HEAL

The app detects its own failures and repairs the ones it can prove it repaired. This file records
what the layer does, what it deliberately will not do, and where the code came from.

## Where it came from

Ahmed asked for the multi-agent developer system built inside ARTEMIS to be taken apart and the
ready parts put into RAMADAN+ so the app finds and fixes its own bugs. ARTEMIS is a Python service
on a server it can read the logs of; RAMADAN+ is an Android app plus a Cloudflare Worker. The parts
that carried over are the parts that were about structure rather than about ARTEMIS's host:

| ARTEMIS | here | what survived |
|---|---|---|
| `artemis/core/actions.py` | `Actions.kt` | typed actions and a registry: nothing runs that is not a registered action |
| `artemis/core/permissions.py` | `Permissions.kt` | readonly < user < admin, checked before every run |
| `artemis/core/executor.py` | `Executor.kt` | one gate for every action, plus one retry for transient failures that is recorded as a fix |
| `artemis/core/errors.py` | `Errors.kt` | a stable error code per failure path |
| `artemis/core/repair.py` | `Monitor.kt` | failures and verified fixes logged separately, bounded |
| `artemis/diagnostics/checks.py` | `Checks.kt` | a check reports and never throws; a broken check is an error, not silence |
| `artemis/tracing/tracer.py`, `tracing/replay.py` | `Trace.kt` | typed trace events, replay of the replay-safe ones only |
| `artemis/core/engine.py`, `core/jobs.py` | `Engine.kt` | plan, run, record - stepped, so a stage can be repeated after a process death |

Written new, because ARTEMIS had no equivalent: the crash report and its fingerprint
(`Reports.kt`), the incident and its status machine (`Incidents.kt`), the persisted store that
survives the dying process, and the playbook (`Playbooks.kt`) - ARTEMIS asked a model to plan, and a
phone cannot ask a model what to do about its own crash.

## The loop

```
crash -> report -> fingerprint -> incident (persisted, before the process dies)
                                        |
                                   triage: is there a playbook?
                                    /            \
                            no  -> ESCALATED     yes -> TRIAGED
                                                          |
                                                   repair: run the plan
                                                    /            \
                                             failed -> ESCALATED  ok -> VERIFYING
                                                                    |
                                                        verify: did it work?
                                                          /            \
                                                     no -> ESCALATED   yes -> FIXED
```

- **Detect.** `SelfHealRuntime` installs an uncaught-exception handler. The report carries the
  exception type, its message, the first frame inside this app, the app version and the device. It
  carries no screen content, no token and no message body.
- **Group.** `Fingerprint` strips numbers, ids, quoted values, whitespace and case, then hashes
  exception + frame + message with FNV-1a 64. A crash loop opens one incident, not two hundred.
- **Persist.** The incident is written to `filesDir/selfheal/incidents.tsv` inside the handler,
  before the process goes away. That is the whole reason the store is a file.
- **Repair.** On the next start, `drain` advances each incident one stage at a time through the
  action registry, under `HealScope.USER`.
- **Verify.** The playbook's verification runs after the repair and its result is the only thing
  that can close the incident. A repair that ran without its verification passing ends ESCALATED
  and is **not** recorded as a fix.
- **Recur.** A crash that comes back after a verified fix reopens the incident. A green "fixed"
  line over a live defect is worse than no line.

## What it repairs on its own today

| Playbook | Defect | Repair | Verification |
|---|---|---|---|
| `notification.channel-missing` | a notification posted before its channel existed (`IllegalArgumentException: No Channel found for pkg ...`), which is the crash this app shipped | create the channel, which is silent and idempotent | read the channel back off `NotificationManager` |
| `cache.unreadable` | saved state that cannot be parsed (`JsonSyntaxException`, truncated file) | clear the cache, which holds nothing the server does not have | write and read the cache directory |

Anything else escalates with its diagnosis attached: a null pointer in a screen, a bug in a library,
a repair refused for lack of permission, a repair whose verification failed. Escalation is a result,
not an error path - the incident keeps the fingerprint, the sample report, the count and the reason.

## Health checks

`HealthRunner` runs checks that report and never throw. The runtime exposes `healthReport(context)`
over two of them: the layer's own error and verified-fix counts, and the number of incidents
escalated and still waiting for a developer. `ClockSkewCheck` lives in the module and is tested, but
is not wired: the app does not keep the server's clock reading anywhere the layer can read, and a
check that can only answer "unknown" is noise until it does.

## Adding a playbook

1. Register the actions it needs in `RamadanPlaybooks` with the lowest scope that works.
2. Add the `RepairPlaybook`: `matches` on the report, `plan` as a list of actions, `verify` as a
   list of actions that can only pass if the repair worked.
3. Test it against a surface that fails the way the real API fails, the way
   `RecordingNotificationSurface` throws Android's own exception text.
4. If the repair needs something the module cannot see, declare an interface in `:core:selfheal`
   and implement it in `:app` (`NotificationSurface`, `CacheSurface` are the two that exist).

A playbook without a verification is not a playbook.

## What is not built yet

- **Sending incidents to the backend.** The store is local. The next step is an endpoint
  (`POST /v1/self-heal/incidents`) on the Worker, and a sender that drains escalated incidents from
  the store. Until that exists, an escalated incident lives only on the device that hit it.
- **A developer agent that closes escalated incidents.** That is the other half of what Ahmed
  asked for: an incident that no playbook can repair should become a task for a coding agent that
  opens a pull request. It needs the endpoint above, a GitHub Actions workflow, and a runner - and
  it should never push to `main` without its tests passing.
- **Device-side proof of the loop.** `SelfHealDeviceTest` is written and has not run yet: it needs
  the emulator job.

## Honesty rules this file inherits

- A fix is recorded only after its verification passes.
- A check that cannot fail is reported as broken.
- A repair the app is not allowed to make is escalated with `permission_denied`, not retried.
- Nothing is claimed proven here that has not run. The unit tests in `:core:selfheal` ran; the
  device test has not.
