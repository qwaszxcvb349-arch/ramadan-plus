#!/usr/bin/env python3
"""Fail the run when .github/workflows/ci.yml drifts from the layout it promises.

The restructure splits CI into two jobs:

  build  - compile the app and run every unit test, no device.
  device - the instrumented emulator run, serialised through a repo-wide concurrency group.

That split is only worth anything while it stays in place, and every part of it is easy to lose in
a later edit: the jobs merged back together, the per-branch group replaced, the device lock keyed
on the branch (which silently lets two branches drive the one emulator at the same time), or a test
task dropped because a job got slow.

This script checks the file, not a Gradle run: it proves the layout, not that the tests pass. The
build job's own output proves the latter. `--self-test` re-runs these checks against deliberately
broken copies of the same file, so a check that has stopped being able to fail is caught too.

Usage:
    python3 scripts/check-ci-config.py [--file PATH] [--self-test]
"""
from __future__ import annotations

import argparse
import copy
import sys

try:
    import yaml
except ImportError:  # pragma: no cover - CI installs it, the error names the fix
    sys.exit("PyYAML is required: python3 -m pip install pyyaml")

WORKFLOW = ".github/workflows/ci.yml"

# The device lock: a constant, so every branch joins the same queue.
DEVICE_LOCK = "android-emulator-device"
# The whole device concurrency block, pinned exactly: the lock is the one part of this pipeline where
# a small edit quietly destroys results, so it is compared as a dict, not field by field.
DEVICE_CONCURRENCY = {"group": DEVICE_LOCK, "cancel-in-progress": False}
# The workflow group must key on both the branch and the event: the branch keeps two branches from
# cancelling each other, the event keeps a push from cancelling a manual dispatch. Checked as a
# component ("github.ref" / "github.event_name" present), not as an exact string, because what
# matters is the behaviour and an exact pin would freeze a mistake in place - which it did once.

BUILD_TASK = ":app:assembleDebug"
TEST_TASK = "testDebugUnitTest"
EMULATOR_ACTION = "android-emulator-runner"
EMULATOR_SCRIPT = "scripts/emulator-checks.sh"
GUARD = "scripts/check-ci-config.py"
SUMMARY = "scripts/summarize-tests.py"
EXCLUSIONS = ("-x ", "--exclude-task")


def load(path):
    with open(path, encoding="utf-8") as fh:
        return yaml.safe_load(fh)


def triggers(doc):
    # PyYAML reads the bare key `on` as the boolean True (YAML 1.1).
    return doc.get("on", doc.get(True)) or {}


def steps(job):
    return (job or {}).get("steps") or []


def run_text(job):
    """Every shell command in the job, joined - what the job actually executes."""
    return "\n".join(str(s.get("run", "")) for s in steps(job))


def uses_text(job):
    return "\n".join(str(s.get("uses", "")) for s in steps(job))


def step_running(job, needle):
    for s in steps(job):
        if needle in str(s.get("run", "")):
            return s
    return None


def action_step(job, action):
    """The step that uses a given action, or None."""
    for s in steps(job):
        if action in str(s.get("uses", "")):
            return s
    return None


def sdk_step(job):
    for s in steps(job):
        if str(s.get("name", "")).startswith("Ensure Android SDK packages"):
            return str(s.get("run", ""))
    return None


def evaluate(doc):
    """Return [(name, ok, detail)] for every promise the workflow makes."""
    checks = []

    def check(name, ok, detail=""):
        checks.append((name, bool(ok), detail))

    jobs = (doc or {}).get("jobs") or {}
    build = jobs.get("build") or {}
    device = jobs.get("device") or {}

    # --- the workflow itself -------------------------------------------------
    conc = doc.get("concurrency") or {}
    group = str(conc.get("group", ""))
    check(
        "the workflow group carries the branch, so branches never cancel each other",
        "github.ref" in group,
        f"group={group!r} does not key on the branch",
    )
    check(
        "the workflow group carries the event, so a push cannot cancel a dispatch",
        "github.event_name" in group,
        f"group={group!r} does not key on the event: a push and a dispatch would share a group",
    )
    check(
        "the workflow group carries the commit, so a push cannot cancel the verification of the one before it",
        "github.sha" in group,
        f"group={group!r} does not key on the commit: a push would cancel the previous commit's build",
    )
    check(
        "a new run still replaces its own branch's older run of the same kind",
        conc.get("cancel-in-progress") is True,
        f"cancel-in-progress={conc.get('cancel-in-progress')!r}",
    )

    t = triggers(doc)
    push_branches = (t.get("push") or {}).get("branches") or []
    check(
        "a push to any branch runs the build job",
        push_branches == ["**"] or "**" in push_branches,
        f"push.branches={push_branches!r}: a stream branch would build nothing",
    )
    check(
        "triggers still include pull requests and manual dispatch",
        "pull_request" in t and "workflow_dispatch" in t,
        f"triggers={sorted(map(str, t))}",
    )

    check(
        "the workflow still only reads the repo",
        (doc.get("permissions") or {}).get("contents") == "read",
        f"permissions={(doc.get('permissions') or {}).get('contents')!r}",
    )

    # --- the two jobs are still two -----------------------------------------
    check(
        "exactly two jobs, build and device",
        set(jobs) == {"build", "device"},
        f"jobs={sorted(jobs)}",
    )

    # --- build: everything except a device ----------------------------------
    check(
        "build job builds the app",
        BUILD_TASK in run_text(build),
        f"{BUILD_TASK} is not run in the build job",
    )

    unit = step_running(build, TEST_TASK)
    check(
        "build job runs the unit tests of every module",
        unit is not None and f":app:{TEST_TASK}" not in str(unit.get("run", "")),
        "the unit test step is missing" if unit is None
        else f"it is narrowed to one module: {unit.get('run')!r}",
    )
    check(
        "build job compiles the instrumented sources without a device",
        "assembleDebugAndroidTest" in run_text(build),
        "androidTest is never compiled outside a device run",
    )
    check(
        "no test task is excluded",
        not any(bad in run_text(build) + run_text(device) for bad in EXCLUSIONS),
        "an -x / --exclude-task flag is present",
    )
    check(
        "a unit test failure fails the job",
        unit is not None and not unit.get("continue-on-error"),
        "the unit test step is allowed to fail",
    )
    check(
        "the test summary still gates the job",
        (lambda s: s is not None and not s.get("continue-on-error"))(
            step_running(build, SUMMARY)
        ),
        f"{SUMMARY} is missing or allowed to fail",
    )
    check(
        "build job never starts a device",
        "connectedDebugAndroidTest" not in run_text(build)
        and EMULATOR_ACTION not in uses_text(build),
        "the build job runs instrumented tests",
    )
    check(
        "build job is never queued behind the device",
        "concurrency" not in build,
        "the build job has its own concurrency block",
    )
    check(
        "this check itself runs in CI",
        GUARD in run_text(build),
        f"{GUARD} is not a build step",
    )

    # --- device: one emulator, one run at a time ----------------------------
    needs = device.get("needs")
    needs_list = [needs] if isinstance(needs, str) else list(needs or [])
    check(
        "device job waits for the build",
        "build" in needs_list,
        f"needs={needs!r}",
    )

    dconc = device.get("concurrency") or {}
    check(
        "device job takes one repo-wide lock, not one lock per branch",
        dconc.get("group") == DEVICE_LOCK,
        f"group={dconc.get('group')!r} (expected {DEVICE_LOCK!r})",
    )
    check(
        "a device job that finds the lock taken waits instead of running",
        dconc.get("cancel-in-progress") is False,
        f"cancel-in-progress={dconc.get('cancel-in-progress')!r}",
    )
    check(
        "the device lock block is exactly as designed, no key added or lost",
        dconc == DEVICE_CONCURRENCY,
        f"concurrency block is {dconc!r}, expected {DEVICE_CONCURRENCY!r}",
    )
    check(
        "the device job name says it is a queue",
        "queue" in str(device.get("name", "")).lower(),
        f"name={device.get('name')!r}",
    )
    emulator = action_step(device, EMULATOR_ACTION)
    emulator_script = str(((emulator or {}).get("with") or {}).get("script", ""))
    check(
        "device job still runs the instrumented suite",
        emulator is not None and EMULATOR_SCRIPT in emulator_script,
        f"{EMULATOR_ACTION} is missing or does not run {EMULATOR_SCRIPT}",
    )
    gate = str(device.get("if", ""))
    check(
        "device job is deliberate: main pushes and manual runs only",
        "workflow_dispatch" in gate and "refs/heads/main" in gate,
        f"if={gate!r}",
    )
    check(
        "device job has a timeout",
        device.get("timeout-minutes") is not None,
        "no timeout-minutes on the device job",
    )

    # --- the preview signing key -------------------------------------------
    def key_cache(job):
        for s in steps(job):
            if str(s.get("uses", "")).startswith("actions/cache") \
                    and "ramadan-preview" in str((s.get("with") or {}).get("path", "")):
                return s
        return None

    def makes_key(job):
        return step_running(job, "scripts/preview-key.sh") is not None

    def saves_key(job):
        return any(
            str(s.get("uses", "")).startswith("actions/cache/save")
            and "ramadan-preview" in str((s.get("with") or {}).get("path", ""))
            for s in steps(job)
        )

    build_key, device_key = key_cache(build), key_cache(device)
    check(
        "the build job caches the key it signs the APK with, creates it, and saves it",
        build_key is not None and makes_key(build) and saves_key(build),
        "no cache step for ~/.ramadan-preview, nothing runs scripts/preview-key.sh, "
        "or nothing saves the key in its own step",
    )
    check(
        "the device job uses the same signing key as the build job",
        device_key is not None and build_key is not None and makes_key(device)
        and (device_key.get("with") or {}).get("key") == (build_key.get("with") or {}).get("key"),
        "the two jobs would install packages signed with different keys",
    )

    # --- the two jobs must not drift apart ----------------------------------
    check(
        "both jobs set up the same Android SDK",
        sdk_step(build) is not None and sdk_step(build) == sdk_step(device),
        "the two 'Ensure Android SDK packages' steps differ or are missing",
    )

    return checks


def mutate_merge_jobs(doc):
    """The old shape: the device steps folded into the build job."""
    jobs = doc["jobs"]
    jobs["build"]["steps"] = jobs["build"]["steps"] + jobs["device"]["steps"]
    del jobs["device"]
    return doc


def mutate_lock_per_branch(doc):
    doc["jobs"]["device"]["concurrency"]["group"] = "android-emulator-${{ github.ref }}"
    return doc


def mutate_lock_cancels(doc):
    doc["jobs"]["device"]["concurrency"]["cancel-in-progress"] = True
    return doc


def mutate_lock_extra_key(doc):
    """A stray key in the lock block: the kind of edit that silently changes the queue."""
    doc["jobs"]["device"]["concurrency"]["queue"] = "single"
    return doc


def mutate_drop_unit_tests(doc):
    doc["jobs"]["build"]["steps"] = [
        s for s in doc["jobs"]["build"]["steps"]
        if TEST_TASK not in str(s.get("run", ""))
    ]
    return doc


def mutate_narrow_unit_tests(doc):
    for s in doc["jobs"]["build"]["steps"]:
        if TEST_TASK in str(s.get("run", "")):
            s["run"] = s["run"].replace(f"./gradlew {TEST_TASK}", f"./gradlew :app:{TEST_TASK}")
    return doc


def mutate_allow_test_failure(doc):
    for s in doc["jobs"]["build"]["steps"]:
        if TEST_TASK in str(s.get("run", "")):
            s["continue-on-error"] = True
    return doc


def mutate_exclude_tests(doc):
    for s in doc["jobs"]["build"]["steps"]:
        if TEST_TASK in str(s.get("run", "")):
            s["run"] = str(s["run"]) + " -x :core:quran:testDebugUnitTest"
    return doc


def mutate_branch_group_constant(doc):
    doc["concurrency"]["group"] = "ci"
    return doc


def mutate_group_without_event(doc):
    """The failure of 2026-12-11: a push and a dispatch sharing one group, so a push kills a dispatch."""
    doc["concurrency"]["group"] = "ci-${{ github.ref }}"
    return doc


def mutate_group_without_ref(doc):
    """No branch in the group: two branches would cancel each other."""
    doc["concurrency"]["group"] = "ci-${{ github.event_name }}"
    return doc


def mutate_cancel_nothing(doc):
    """Nothing cancels: every push would leave the branch's older run running as well."""
    doc["concurrency"]["cancel-in-progress"] = False
    return doc


def mutate_push_main_only(doc):
    """Push limited to main again: stream branches would produce no build at all."""
    triggers(doc)["push"]["branches"] = ["main"]
    return doc


def mutate_rename_job(doc):
    doc["jobs"]["device"]["name"] = "emulator + instrumented tests"
    return doc


def mutate_drop_needs(doc):
    del doc["jobs"]["device"]["needs"]
    return doc


def mutate_device_on_every_push(doc):
    del doc["jobs"]["device"]["if"]
    return doc


def mutate_drop_key_save(doc):
    """A key that is created but never stored: the next build rotates it and cannot install over."""
    doc["jobs"]["build"]["steps"] = [
        s for s in doc["jobs"]["build"]["steps"]
        if not str(s.get("uses", "")).startswith("actions/cache/save")
    ]
    return doc


def mutate_drop_androidtest_compile(doc):
    """androidTest compiled only on a device: a broken test costs a twenty-minute run to find."""
    doc["jobs"]["build"]["steps"] = [
        s for s in doc["jobs"]["build"]["steps"]
        if "assembleDebugAndroidTest" not in str(s.get("run", ""))
    ]
    return doc


def mutate_signing_key_drift(doc):
    """The device job on a different key than the build job: the install-over proof means nothing."""
    for s in doc["jobs"]["device"]["steps"]:
        if "ramadan-preview" in str((s.get("with") or {}).get("path", "")):
            s["with"]["key"] = "ramadan-preview-keystore-v2"
    return doc


def mutate_sdk_drift(doc):
    for s in doc["jobs"]["device"]["steps"]:
        if str(s.get("name", "")).startswith("Ensure Android SDK packages"):
            s["run"] = str(s["run"]).replace("android-35", "android-34")
    return doc


MUTATIONS = [
    ("jobs merged back into one", mutate_merge_jobs),
    ("device lock keyed on the branch", mutate_lock_per_branch),
    ("device lock cancels instead of waiting", mutate_lock_cancels),
    ("device lock block gains a stray key", mutate_lock_extra_key),
    ("unit test step dropped", mutate_drop_unit_tests),
    ("unit tests narrowed to the app module", mutate_narrow_unit_tests),
    ("unit test step allowed to fail", mutate_allow_test_failure),
    ("a test task excluded", mutate_exclude_tests),
    ("per-branch group replaced by a constant", mutate_branch_group_constant),
    ("group loses the event: a push cancels a dispatch again", mutate_group_without_event),
    ("group loses the branch: branches cancel each other", mutate_group_without_ref),
    ("nothing cancels any more", mutate_cancel_nothing),
    ("push limited to main again", mutate_push_main_only),
    ("device job name loses the queue", mutate_rename_job),
    ("device job no longer waits for the build", mutate_drop_needs),
    ("device job runs on every push", mutate_device_on_every_push),
    ("the two SDK setup steps drift", mutate_sdk_drift),
    ("the device job signs with a different key than the build job", mutate_signing_key_drift),
    ("the preview key is created but never saved", mutate_drop_key_save),
    ("androidTest is only compiled on a device", mutate_drop_androidtest_compile),
]


def self_test(doc):
    """Every mutation must be caught, and the real file must pass."""
    problems = []

    good = evaluate(copy.deepcopy(doc))
    bad_good = [c for c in good if not c[1]]
    if bad_good:
        problems.append(f"the real workflow already fails {len(bad_good)} check(s)")

    for name, mutation in MUTATIONS:
        mutated = evaluate(mutation(copy.deepcopy(doc)))
        caught = [c[0] for c in mutated if not c[1]]
        if not caught:
            problems.append(f"mutation not caught: {name}")
        else:
            print(f"ok   mutation caught: {name} -> {caught[0]}")
    return problems


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--file", default=WORKFLOW, help=f"workflow to check (default {WORKFLOW})")
    parser.add_argument("--self-test", action="store_true", help="check that the checks can fail")
    args = parser.parse_args()

    try:
        doc = load(args.file)
    except FileNotFoundError:
        print(f"FAIL - {args.file} not found")
        return 1
    except yaml.YAMLError as exc:
        print(f"FAIL - {args.file} is not valid YAML: {exc}")
        return 1

    checks = evaluate(doc)
    for name, ok, detail in checks:
        print(f"{'ok  ' if ok else 'FAIL'} - {name}{'' if ok else f' [{detail}]'}")

    failures = [c for c in checks if not c[1]]

    if args.self_test:
        problems = self_test(doc)
        for problem in problems:
            print(f"FAIL - self-test: {problem}")
        print(f"self-test: {len(MUTATIONS) - len([p for p in problems if 'mutation' in p])}"
              f"/{len(MUTATIONS)} mutations caught")
        failures += [(p, False, "") for p in problems]

    if failures:
        print(f"{len(failures)} of {len(checks)} checks failed")
        return 1

    print(f"all {len(checks)} checks passed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
