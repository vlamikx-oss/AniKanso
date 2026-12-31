# build-logic/

The convention plugins. A module's build script applies one and adds dependencies; logic lives here, in Kotlin, never
in a module's `build.gradle.kts` or in a workflow file (`[AF-CI-01]`).

## Plugin map (registered in `build-logic/convention/build.gradle.kts`)

- `anikanso.kmp.library`: Android and JVM targets, common tests on the JVM (ADR-0003, ADR-0044).
- `anikanso.kmp.compose`: Compose Multiplatform and its resources. `anikanso.android.hosttest`: Android host tests.
- `anikanso.feature.api`, `.domain`, `.data`, `.presentation`: one per Layer, each with what that Layer may use.
  `anikanso.feature.testing`: the fakes of a Feature's `api`.
- `anikanso.screenshots`: Roborazzi with accessibility checks. `anikanso.metro`: Metro DI.
- `anikanso.apollo`, `.apollo.animethemes`: GraphQL operations. `.apollo.schema`: `core:network`'s schemas, checked live.
- `anikanso.serialization`: kotlinx.serialization outside a Feature. `anikanso.room`: Room, with KSP.
- A module applies only these, never a third-party plugin by its ID: the plugins are on this build's classpath.
- `anikanso.android.application`, `anikanso.desktop.application`, `anikanso.baselineprofile`: the apps.
- `anikanso.desktop.keyring`: `ciDesktopKeyring`, the tests against a real keyring.
- `anikanso.licences`: the list of licences the app shows, and `checkLicences` (`[AF-BUILD-03]`).
- `anikanso.bugreport.form`: gives a module's tests the bug form that "Report a problem" fills in.
- `anikanso.test.jvm`: the crash reports and the CI time limit of test JVMs (docs/CI.md). Every module gets it.
- `anikanso.quality`, root only: the checks across modules, `ciCheck` and the Layer rules.
- `anikanso.architecture.tests`: the Konsist source rules in `architecture-tests`.

## Rules and checks

- Every rule is declared once, in `AgentRules.kt`. Adding one: declare it, make its check fail with its `message`,
  plant a violation in `scripts/ci/selftest-rules.sh`, and run `./gradlew generateRulesDoc` (`[AF-DOCS-01]`).
- A check joins `ciCheck` through `ciCheck(task)` in `CiCheck.kt`.
- Tasks stay configuration-cache safe: nothing reads `project` while a task runs.
- The checks have TestKit tests in `build-logic/convention/src/test/`, which `ciCheck` runs.

## Adding a dependency

1. Add the version and the library to `gradle/app.versions.toml` (`appLibs`), the only file Renovate updates here; a
   build script names no version. What must match a version in `libs.versions.toml` goes there (ADR-0029).
2. If it has to move with others (Kotlin with KSP, Metro and the Compose compiler; AGP; Room with SQLite), add it to
   that group in `renovate.json5`. Renovate automerges minor and patch updates outside those groups (ADR-0029).
3. Raise `android-minSdk` if it needs more (`[AF-BUILD-01]`), and record the dependency in an ADR.
4. For the desktop app, run `./gradlew :app:desktop:suggestRuntimeModules` and `./gradlew ciDesktopSmoke`
   (`[AF-RELEASE-06]`).
