#!/usr/bin/env node
/*
 * The floor: points never go below zero.
 *
 * The lab proved the ordinary path on the live site - record Fajr, 25 points, un-record, 0 points,
 * the Fajr list empty - but it could not reach the state this test is about, because in a browser the
 * app recomputes the points from its own state the moment you touch it. The state that matters is the
 * one that arrives from a server sync: Fajr already recorded, and points at 0. Un-recording it must
 * leave 0, not -25.
 *
 * So the state is built by hand here, and the functions are the ones that ship: they are lifted out of
 * the copy of the site inside the APK and run in a small sandbox with only the stubs they need. A test
 * against a rewritten copy of addPoints would prove the copy works, which is not the question.
 *
 * Run: node scripts/test-floor-zero.mjs
 * Or against the copy inside a built APK:
 *   SITE=/tmp/apk/assets/site/app.js node scripts/test-floor-zero.mjs
 */
import { readFileSync } from "node:fs";
import vm from "node:vm";

const SITE = process.env.SITE || "webapp/src/main/assets/site/app.js";
const source = readFileSync(SITE, "utf8");

/** The source of one top-level function, matched to its closing brace. */
function lift(name) {
  const start = source.indexOf("function " + name + "(");
  if (start < 0) throw new Error("no function " + name + " in " + SITE);
  let depth = 0;
  for (let i = source.indexOf("{", start); i < source.length; i += 1) {
    if (source[i] === "{") depth += 1;
    else if (source[i] === "}") {
      depth -= 1;
      if (depth === 0) return source.slice(start, i + 1);
    }
  }
  throw new Error("unbalanced braces in " + name);
}

const NAMES = [
  "addPoints",
  "setFajrRecorded",
  "fajrSortKey",
  "dateKey",
  "yesterdayKey",
  "arUnit",
  "pad2",
  "arabicDigits",
];

/** A top-level `const NAME = ...;`, which the helpers above need as well as the functions. */
function liftConst(name) {
  const start = source.indexOf("const " + name + " =");
  if (start < 0) throw new Error("no const " + name + " in " + SITE);
  const from = source.indexOf("{", start);
  const bracket = source.indexOf("[", start);
  const first = from >= 0 && (bracket < 0 || from < bracket) ? from : bracket;
  if (first < 0) {
    // A simple value: up to the end of the statement.
    return source.slice(start, source.indexOf(";", start) + 1);
  }
  let depth = 0;
  for (let i = first; i < source.length; i += 1) {
    if (source[i] === "{" || source[i] === "[") depth += 1;
    else if (source[i] === "}" || source[i] === "]") {
      depth -= 1;
      if (depth === 0) return source.slice(start, source.indexOf(";", i) + 1);
    }
  }
  throw new Error("unbalanced " + name);
}

const CONSTS = ["AR_UNITS", "AR_DIGITS"];

/**
 * A fresh sandbox: the shipped functions, a state of our choosing, and recorders for the effects.
 *
 * The functions are run inside a `with` whose proxy answers every name they do not define with a
 * no-op, so the ones that also redraw the screen or talk to the network - refreshPointsDisplay and
 * friends - do not have to be lifted one by one. The names the test provides are answered by the
 * sandbox itself, because the proxy says "no" to them.
 */
function sandbox(state) {
  const toasts = [];
  const events = [];
  const saves = { count: 0 };
  const provided = {
    state,
    CONFIG: { points: { fajr: 25, dailyDeed: 5, quranPage: 1 } },
    showToast: (text) => toasts.push(String(text)),
    saveState: () => { saves.count += 1; },
    bumpCity: () => {},
    pointEvent: (kind) => events.push(kind),
    Date,
    Math,
    Number,
    Array,
    JSON,
    String,
    Object,
  };
  const names = new Set(Object.keys(provided));
  const noop = new Proxy({}, {
    has: (_target, key) => typeof key === "string" && !names.has(key),
    get: (_target, key) => (key === Symbol.unscopables ? undefined : () => {}),
  });
  const context = { ...provided, __noop: noop };
  vm.createContext(context);
  const body =
    CONSTS.map((name) => {
      try { return liftConst(name); } catch (missing) { return ""; }
    }).join("\n") + "\n" + NAMES.map(lift).join("\n") +
    "\nreturn { addPoints: addPoints, setFajrRecorded: setFajrRecorded };";
  const factory = vm.runInContext("(function(){ with (__noop) { " + body + " } })", context, { filename: SITE });
  const api = factory();
  return { context, api, toasts, events, saves };
}

/** The state main described: Fajr recorded by a sync, and the points at zero. */
function syncedState(points) {
  const today = new Date();
  const key =
    String(today.getDate()).padStart(2, "0") + "-" +
    String(today.getMonth() + 1).padStart(2, "0") + "-" +
    today.getFullYear();
  return {
    points,
    fajrDays: [key],
    fajrRecordedAt: 0,
    history: [],
    streak: 0,
    lastActive: key,
    today: { prayers: { Fajr: true }, fajrRecorded: true },
  };
}

let failures = 0;
function check(label, got, want) {
  const ok = got === want;
  if (!ok) failures += 1;
  console.log(`  ${ok ? "✓" : "✗"} ${label}: ${got}${ok ? "" : " (expected " + want + ")"}`);
}

console.log("=== الحالة الأصلية: فجر متسجل و٠ نقطة (جاية من مزامنة) ثم إلغاء التسجيل ===");
{
  const state = syncedState(0);
  const box = sandbox(state);
  console.log(`  قبل: points=${state.points} fajrDays=${JSON.stringify(state.fajrDays)}`);
  box.api.setFajrRecorded(false);
  console.log(`  بعد: points=${state.points} fajrDays=${JSON.stringify(state.fajrDays)} history=${JSON.stringify(state.history)}`);
  console.log(`  التوست: ${JSON.stringify(box.toasts)}`);
  check("points بعد الإلغاء", state.points, 0);
  check("النقط اللي اتخصمت فعلًا (applied)", state.history[0] && state.history[0].points, 0);
  check("قايمة الفجر رجعت فاضية", state.fajrDays.length, 0);
  check("الفجر مش متسجل", state.today.fajrRecorded, false);
  check("التوست مابيقولش سالب", /[-−]/.test(box.toasts.join(" ")), false);
}

console.log("");
console.log("=== حالة تانية: ١٠ نقطة بس، وإلغاء فجر بـ٢٥ ===");
{
  const state = syncedState(10);
  const box = sandbox(state);
  console.log(`  قبل: points=${state.points}`);
  box.api.setFajrRecorded(false);
  console.log(`  بعد: points=${state.points} applied=${state.history[0] && state.history[0].points}`);
  check("points", state.points, 0);
  check("applied", state.history[0] && state.history[0].points, -10);
}

console.log("");
console.log("=== الحالة العادية: ٠ نقطة ثم تسجيل فجر ===");
{
  const state = syncedState(0);
  state.fajrDays = [];
  state.today = { prayers: { Fajr: false }, fajrRecorded: false };
  const box = sandbox(state);
  box.api.setFajrRecorded(true);
  console.log(`  بعد: points=${state.points} applied=${state.history[0] && state.history[0].points} fajrDays=${JSON.stringify(state.fajrDays)}`);
  check("points", state.points, 25);
  check("applied", state.history[0] && state.history[0].points, 25);
  check("الفجر اتسجل", state.today.fajrRecorded, true);
  check("اليوم دخل القايمة", state.fajrDays.length, 1);
}

console.log("");
console.log("=== الحالة العادية: ٢٥ نقطة ثم إلغاء فجر ===");
{
  const state = syncedState(25);
  const box = sandbox(state);
  box.api.setFajrRecorded(false);
  console.log(`  بعد: points=${state.points} applied=${state.history[0] && state.history[0].points}`);
  check("points", state.points, 0);
  check("applied", state.history[0] && state.history[0].points, -25);
}

console.log("");
console.log("=== الدوال اللي اتغطت ===");
console.log("  " + NAMES.join(" · "));
console.log("");
console.log(failures === 0 ? "النتيجة: كله عدّى" : "النتيجة: " + failures + " فشل");
process.exit(failures === 0 ? 0 : 1);
