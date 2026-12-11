# ARCHITECTURE

Full architecture lives in the project's planning documents (PROJECT_ARCHITECTURE.md, DATABASE_SCHEMA.md, API_SPECIFICATION.md). This file records what the code actually does today.

## Modules

| Module | Purpose | State |
|---|---|---|
| `:core:model` | Pure Kotlin models shared by everything (`TopDestination`, `AppInfo`) | exists |
| `:core:design` | Theme: navy/gold colour scheme (light + dark), Arabic-first type scale | exists |
| `:core:selfheal` | the self-heal layer: typed actions, the executor gate, checks, fingerprints, incidents, playbooks (pure Kotlin, no Android imports) | exists |
| `:app` | Activity, navigation shell, screens, tests | exists |
| `:core:data`, `:core:network`, `:feature:*` | repositories, Firebase, feature screens | not created yet |

## Rules the code follows from the start

1. **RTL once.** `LocalLayoutDirection` is provided as `Rtl` at the activity, so no screen re-implements direction handling.
2. **One composable per destination.** Each of the five destinations has its own function, so a phase replaces one screen without touching the shell.
3. **No fake data in a screen.** A screen that is not built says which phase builds it.
4. **Repository boundary.** Firebase will be reached only through repository interfaces in `:core:data`, never from a screen or a ViewModel directly.
5. **Server-owned numbers.** Points, levels, unread counts and membership counts are written only by the Cloudflare Worker, never by the app.
6. **Repairs go through the registry.** The self-heal layer can only run actions registered in `:core:selfheal`, and an incident closes only when its verification passes (see `docs/SELF_HEAL.md`).

## Launcher icon

Adaptive icon (`mipmap-anydpi-v26/ic_launcher.xml`) with a navy background `#0B1526` and a
gold crescent-and-star foreground, generated as PNGs for every density (48-192 px legacy,
108-432 px foreground) and checked visually and with `aapt2 dump badging` in the built APK.
The design is deliberately plain: a real icon pass (Islamic ornament, 3D balance) belongs with
the Phase 2 design work, and he should see it before it is considered final.
