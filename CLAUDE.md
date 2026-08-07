# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

BluePlanet-App is an Android portfolio app (originally a SESI/SENAI course project) currently undergoing a **complete rewrite**: Java + Views → Kotlin + Jetpack Compose + Clean Architecture, on branch `refactor/kotlin-compose-rewrite`. This is not incremental — the old Java sources have already been deleted (Task 1, commit `eec8b28`), and the new Kotlin code is being built from scratch feature by feature. `master` still holds the old app; do not assume `master`'s code reflects current reality.

Full spec: `docs/superpowers/specs/2026-07-19-kotlin-compose-rewrite-design.md`.
Full task-by-task implementation plan (TDD, with checkboxes): `docs/superpowers/plans/2026-07-19-kotlin-compose-rewrite.md`. **Always check this plan's checkbox state before assuming a task is done or not done** — checkboxes may lag behind actual commits (e.g. Task 1 is functionally complete but its boxes are unchecked). Cross-check against `git log` on this branch.

The plan itself instructs agentic workers to drive it with `superpowers:subagent-driven-development` or `superpowers:executing-plans` — use one of those skills when picking up plan work rather than improvising task order.

## Current state (check `git log` to confirm this is still accurate)

- Branch `refactor/kotlin-compose-rewrite`, one commit ahead of `origin/refactor/kotlin-compose-rewrite`.
- Task 1 done: root/`app` `build.gradle` migrated to Kotlin/Compose/Hilt plugins, package renamed to `com.blueplanet.app`, old Java sources and View-based resources removed.
- **No Kotlin source files exist yet** — the module currently has no `.kt` files and no `<activity>` in the manifest (that lands in Task 14). Tasks 2 onward (core layer, theme, per-feature domain/data/presentation, navigation, security rules, README) are not started.
- `app/google-services.json` is gitignored from Task 1 onward — each developer supplies their own from their own Firebase project. If it's missing, Task 1 Step 1 (manual Firebase console setup) needs to be redone/confirmed before anything that touches Firebase will run.

## Build / test commands

Standard Gradle wrapper, Gradle 8.9, AGP 8.7.2, Kotlin 2.0.21, JVM target 17, `compileSdk`/`targetSdk` 34, `minSdk` 28:

```
./gradlew build                  # full build
./gradlew assembleDebug          # debug APK only
./gradlew test                   # JVM unit tests (JUnit4 + kotlinx-coroutines-test + Turbine + MockK)
./gradlew testDebugUnitTest --tests "com.blueplanet.app.some.PackageTest"   # single test class
./gradlew connectedAndroidTest   # instrumented tests (needs an emulator/device)
```

No CI config exists in this repo (yet) — Task 16 covers final manual verification, not automation.

## Architecture

Clean Architecture, organized **by feature**, not by layer at the top level:

```
com.blueplanet.app/
├─ core/        (Material 3 theme, shared UI components, Result<T>, UiState<T>, utils)
├─ di/          (Hilt modules: FirebaseModule, RepositoryModule)
├─ navigation/  (NavHost + route definitions)
├─ splash/      presentation only (SplashScreen + SplashViewModel, rotating-planet animation)
├─ auth/        domain / data / presentation  (login, register)
├─ user/        domain / data / presentation  (profile)
├─ media/       domain / data                 (image upload)
├─ feed/        domain / data / presentation  (home feed, post detail)
└─ post/        domain / data / presentation  (create post)
```

Per feature, up to three layers:
- **domain** — pure Kotlin: models (`User`, `Post`), repository interfaces, use cases. No Android/Firebase imports.
- **data** — repository implementations against Firebase (Auth, Firestore, Storage — via KTX/coroutines), DTOs, and Firestore-doc ↔ domain-model mappers.
- **presentation** — one Hilt `ViewModel` per screen exposing `StateFlow<UiState<T>>` (sealed: `Loading` / `Success(data)` / `Error(message)`), and a corresponding Compose screen taking that ViewModel as a parameter defaulted to `hiltViewModel()` (so tests can inject one manually without pulling in Hilt test infra).

Cross-cutting rules from the spec/plan (see Global Constraints in the plan doc for the authoritative list):
- Firestore only — **no Realtime Database** (the old app used both inconsistently; this rewrite unifies on Firestore: `users/{uid}`, `posts/{postId}`).
- No like/comment feature — the icons exist in old layouts but were never wired up; out of scope here too.
- Error messages shown to users stay in **pt-BR**, reusing the old app's copy where an equivalent already existed (e.g. "Preencha todos os campos solicitados!").
- Errors flow up as a sealed `Result<T>` (`Success`/`Failure(Throwable)`) from use cases; the ViewModel maps Firebase failures to the friendly pt-BR messages.
- Dependency injection via Hilt throughout; DI wiring lives in `di/`.
