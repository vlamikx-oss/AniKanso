## Agent skills

### Issue tracker

Local markdown under `.scratch/<feature>/` (spec.md + issues/NN-<slug>.md). See `docs/agents/issue-tracker.md`.

### Triage labels

Default vocabulary (needs-triage, needs-info, ready-for-agent, ready-for-human, wontfix) as a `Status:` line. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: root `GLOSSARY.md` + `docs/adr/`. See `docs/agents/domain.md`.

## Purpose

A Kotlin Multiplatform app for Android and the Linux desktop: Compose UI, Metro DI, Ktor and Apollo, Room, Navigation 3.
Rules are enforced by checks. A failure prints `[AF-<AREA>-<NN>] what, at where. Fix: … Why: docs/adr/…`: do the Fix.
Every rule is in `docs/RULES.md`. This file only says where to look; it never restates a rule.

## Commands

- `./gradlew :app:desktop:run`: the fast loop. Opens the desktop window, no emulator. Use it to try every UI change.
- `./gradlew ciCheck`: every check CI runs on a pull request. Green before you call anything done.
- `./gradlew :app:android:installDebug`: the Android app, on the connected device or emulator.
- `./gradlew -Panikanso.sample.offline=true :app:desktop:run`: the bundled sample data, no network.
- `./gradlew recordRoborazziAndroidHostTest`: re-record the screenshot goldens; review the diff of `screenshots/`.
- `scripts/new-feature.sh <feature> [--screen <Screen>]`: a new Feature, or a screen in one (skills below).
- `scripts/ci/explain-failure.sh <build log>`: turns a third-party error (manifest merger, Gradle) into an AF fix.
- `scripts/ci/check-agent-context.sh`: after editing any AGENTS.md (`[AF-AGENT-02]`, `[AF-AGENT-03]`).

`docs/CI.md` lists how to run every CI job locally.

## Where things go

- A Feature is `features/<name>/` with four Layers; `features/AGENTS.md` has the anatomy.
- `api`: NavKeys, their `SerializersModule`, cross-Feature contracts (`[AF-ARCH-03]`, `[AF-NAV-01]`).
- `domain`: pure Kotlin, interfaces and models, use cases only when needed (`[AF-ARCH-01]`, `[AF-ARCH-02]`,
  `[AF-ARCH-14]`, `[AF-DOMAIN-01]`).
- `data`: repositories, DTOs, mappers, all `internal` (`[AF-ARCH-04]`, `[AF-ARCH-10]`, `[AF-ARCH-11]`).
- `presentation`: Contract, ViewModel, Route and Screen (`[AF-ARCH-05]`, `[AF-ARCH-12]`, `[AF-UI-02]`, `[AF-UI-03]`).
- `core/*`: shared by every Feature, never depending on one (`[AF-ARCH-06]`, `[AF-ARCH-07]`). Shared values, and the
  picks of a title or a name, are in `core/model`.
- `app/shared`: the Composition root and the desktop shell. `app/android`, `app/desktop`: entry points only
  (`[AF-ARCH-08]`).
- Apollo and Room only in `data`, `core/*` and the Composition root; Ktor only in `core/network` and the
  Composition root (`[AF-ARCH-13]`).
- Strings in the module's `composeResources/values/strings.xml` (`[AF-L10N-01]`, `[AF-L10N-02]`).
- Tests: fakes, never mocks (`[AF-TEST-01]`); `core/testing` and a Feature's `testing` only from test source sets
  (`[AF-ARCH-09]`).

## Gotchas

- Prefer `core/designsystem`'s wrappers to the experimental Styles and `mediaQuery`; opt in where
  needed (ADR-0014). `anikanso.strictExperimentalApis=true` makes it a rule (`[AF-UI-01]`).
- Register every NavKey in its `api`'s `SerializersModule`: a missing one crashes the desktop app (`[AF-NAV-01]`).
- The GraphQL schema of the whole app is in `core/network`; a `data` Layer adds only its operations.
- Kotlin, KSP, Metro and the Compose compiler move together (Renovate group `kotlin`); never bump one alone.
- No `runCatching` in suspending code: it swallows cancellation (`[AF-COROUTINE-01]`).
- The desktop app has no screen reader, no deep links, an unreliable system dark theme and runs on XWayland
  (ADR-0048). Don't try to fix these; the README lists them.
- The desktop app bundles a trimmed Java runtime: after adding a library, run the desktop smoke test
  (`./gradlew ciDesktopSmoke`, `[AF-RELEASE-06]`).

## Dependency policy

- Newest stable versions. A library the template lacks goes in `gradle/app.versions.toml` (`appLibs`), the rest is in
  `gradle/libs.versions.toml` (ADR-0029); `build-logic/AGENTS.md` says how to add one.
- When a library needs a higher minSdk, raise `android-minSdk` (`[AF-BUILD-01]`, `[AF-BUILD-02]`, ADR-0004).
- A new dependency gets an ADR in `docs/adr/`.

## Never

- Edit `docs/RULES.md` by hand: run `./gradlew generateRulesDoc` (`[AF-DOCS-01]`).
- Weaken a check, skip a test or add `@Suppress` to get green. Fix the cause, or ask.
- Put logic in a workflow file: it belongs in a `ci*` task or `scripts/ci/` (`[AF-CI-01]`, `[AF-CI-02]`).
- Use mocking libraries, or call the network or the database from `presentation`.
- Commit secrets, keystores or `local.properties`.

## Definition of done

- `./gradlew ciCheck` is green locally.
- New or changed screens have `@FormFactorPreviews` and recorded Roborazzi goldens, with the diff reviewed.
- User-facing strings are in the module's resources.
- The pull request's title follows Conventional Commits: it becomes the squashed commit (ADR-0062).
- An ADR exists if a dependency was added or a recorded decision changed.

## Adaptation points

Places an app is meant to change, each documented where it lives:

- Version codes for hotfixes, pre-release names, release-please, Play publishing: `docs/RELEASING.md`.
- Confining the experimental Compose APIs to `core/designsystem`: `gradle.properties` (ADR-0014).
- Desktop packages for Windows, macOS or Linux arm64, and shrinking the desktop app with ProGuard:
  `docs/RELEASING.md` (ADR-0045, ADR-0047).
- Crash reports with ACRA, ABI splits: `docs/ARCHITECTURE.md`.
- Another CI forge: `docs/CI.md`. Template updates: `docs/TEMPLATE-UPDATES.md`. Translations: `docs/TRANSLATING.md`.

## Android skills

`scripts/install-skills.sh` installs Google's Android skills into `.agents/skills/`. Use them when:

- `adaptive`: a layout must fit phones, foldables, tablets, desktop windows, mouse and keyboard.
- `navigation-3`, `navigation-event`: back stacks, scenes, deep links, predictive back.
- `edge-to-edge`: content under the system bars or the keyboard.
- `testing-setup`: a new kind of test or test harness.
- `r8-analyzer`: keep rules, or the minified smoke test fails (`[AF-RELEASE-05]`).
- `jetpack-compose-performance`: jank or too many recompositions.
- `android-intent-security`, `android-permissions-security`: the manifest, intents or permissions change.

The template's own skills, `add-feature`, `add-screen` and `release`, wrap its scripts.

## Pointers

- `GLOSSARY.md`: the words to use. `docs/adr/`: one ADR per decision. `docs/ARCHITECTURE.md`: the overview.
- Read `features/AGENTS.md` before working in `features/`.
- Read `core/designsystem/AGENTS.md` before working in `core/designsystem/`.
- Read `core/database/AGENTS.md` before working in `core/database/`.
- Read `build-logic/AGENTS.md` before working in `build-logic/` or `gradle/libs.versions.toml`.
