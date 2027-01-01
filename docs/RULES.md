# Rules

Every rule a check enforces. A failure prints the rule's ID, where it broke, the fix and the ADR.

Generated from `build-logic/convention/src/main/kotlin/dev/vlamikx/anikanso/buildlogic/AgentRules.kt` by `./gradlew generateRulesDoc`. Don't edit it by hand: `checkRulesDoc` fails when it is stale (`[AF-DOCS-01]`).
Third-party errors that can't print an ID are mapped to one by `scripts/ci/explain-failure.sh <build log>`.

## AF-ARCH-01

A Feature's `domain` doesn't depend on any `api`, its own included.

- Fix: remove the dependency; move the types both need to a core module such as core:model.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0043-domain-independent-of-api.md](adr/0043-domain-independent-of-api.md)

## AF-ARCH-02

A Feature's `domain` depends only on `core:common` and `core:model`.

- Fix: remove the dependency; a domain is pure Kotlin and declares interfaces that its data Layer implements.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-03

A Feature's `api` depends only on `core:navigation` and `core:model`.

- Fix: remove the dependency; an api holds only NavKeys, their SerializersModule and cross-feature contracts.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0013-feature-api-modules.md](adr/0013-feature-api-modules.md)

## AF-ARCH-04

A Feature's `data` depends only on its own `domain` and `api`, `core:network`, `core:database`, `core:datastore`, `core:di`, `core:common`, `core:model` and `core:sample`.

- Fix: remove the dependency; reach another Feature through the contract in its api, never through its data.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-05

A Feature's `presentation` depends only on its own `domain` and `api`, other Features' `api`, `core:designsystem`, `core:ui`, `core:resources`, `core:navigation`, `core:di`, `core:common` and `core:model`.

- Fix: remove the dependency; call the domain's interfaces, and navigate to another Feature with a NavKey from its api.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-06

No core module depends on a Feature or an app module.

- Fix: remove the dependency; core serves every Feature, so move the code the core module needs into it.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0013-feature-api-modules.md](adr/0013-feature-api-modules.md)

## AF-ARCH-07

A core module depends only on the core modules its row of the Layer table allows.

- Fix: remove the dependency, or move the code to a core module that may see both.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-08

`app:android` depends only on `app:shared` and `core:designsystem`; `app:desktop` only on `app:shared`, `core:designsystem` and `core:common`.

- Fix: remove the dependency; app:shared is the Composition root, the one module that sees the Features.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-09

No main source set depends on `core:testing` or on a Feature's `testing`. A Feature's `testing` depends only on its own `api`, `core:model` and `core:common`.

- Fix: depend on a testing module from a test source set (commonTest, jvmTest, androidHostTest) instead; in a Feature's testing module, keep only fakes of its own api.
- Checked by: `assertModuleGraph` (module-graph-assert).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-10

Every top-level declaration in a Feature's `data` is `internal` or `private`.

- Fix: make it internal; the graph still sees an internal @ContributesBinding, and other modules use the domain's interface.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-11

A `*Dto` type is declared only in a Feature's `data`.

- Fix: move it to the Feature's data and map it to a domain model there.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0058-layer-dependency-rules.md](adr/0058-layer-dependency-rules.md)

## AF-ARCH-12

A ViewModel is declared only in a Feature's `presentation`.

- Fix: move it to the Presentation layer of the Feature whose screen it serves.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0011-one-viewmodel-per-entry.md](adr/0011-one-viewmodel-per-entry.md)

## AF-ARCH-13

Apollo and Room are imported only in a Feature's `data`, in `core:*` and in the Composition root. Ktor, which only loads pictures for Coil, is imported only in `core:network` and in the Composition root.

- Fix: for Apollo or Room, move the code to the Feature's data and give the other Layers a domain type; for Ktor, call the API through Apollo and let Coil load the pictures.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0026-coil-image-loading.md](adr/0026-coil-image-loading.md)

## AF-ARCH-14

A Feature's `domain` imports no Compose, Metro, Android, Ktor, Apollo or Room.

- Fix: drop the import; a domain is pure Kotlin, and its data Layer binds its interfaces with Metro.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0043-domain-independent-of-api.md](adr/0043-domain-independent-of-api.md)

## AF-ARCH-15

Only the Composition root reads the system clock or time zone: `Clock.System`, `System.currentTimeMillis`, `TimeZone.currentSystemDefault()` and `TimeZoneContext.System` appear nowhere else.

- Fix: take a kotlin.time.Clock, or core:common's TimeZoneProvider for a calendar date, from the dependency graph; a test passes core:testing's testClock() and TestTimeZoneProvider.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0078-tests-on-fakes-and-room-a-virtual-clock-migrations-from-0-1-0.md](adr/0078-tests-on-fakes-and-room-a-virtual-clock-migrations-from-0-1-0.md)

## AF-ARCH-16

Only the `data` Layer that owns a Viewer-owned table uses its write DAO, a DAO of `core:database` named `XxxWriteDao`. Every write DAO has an owner. Tests may use any.

- Fix: call the owner's api from presentation, or contribute a SyncStep in the owner's data; a new write DAO gets its owner in WriteDaoOwners in LayerRulesTest.kt.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0067-feature-map-and-table-owners.md](adr/0067-feature-map-and-table-owners.md)

## AF-ARCH-17

`core:sample` is imported only in a Feature's `data`, by its `Sample*.kt` files, and in the Composition root. No test imports it.

- Fix: move what needs the sample to the data Layer's SampleXxxRemoteDataSource.kt, as features/AGENTS.md shows; a preview or a test builds its own fixtures.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0070-offline-sample-on-invented-data.md](adr/0070-offline-sample-on-invented-data.md)

## AF-NET-01

Every GraphQL operation has exactly one top-level field. Fragments spread at the root are looked into, and an alias counts as a field.

- Fix: split the operation into one per field, or nest what it asks for under one field.
- Checked by: `checkGraphQlOperations`.
- Why: [adr/0073-one-throttle-for-anilist.md](adr/0073-one-throttle-for-anilist.md)

## AF-NET-02

The Offline sample sends no request: its Apollo clients, for AniList and AnimeThemes.moe, refuse each one.

- Fix: bind the Feature's sample remote data source, as features/AGENTS.md shows.
- Checked by: `SampleRefusal` in `core:network`, while the Offline sample runs.
- Why: [adr/0070-offline-sample-on-invented-data.md](adr/0070-offline-sample-on-invented-data.md)

## AF-NAV-01

Every `NavKey` is registered with `subclass(…)` in its `api`'s `SerializersModule`.

- Fix: add subclass(Key::class, Key.serializer()) to the polymorphic(NavKey::class) block of the Feature's api.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0042-portable-common-code.md](adr/0042-portable-common-code.md)

## AF-UI-01

With `anikanso.strictExperimentalApis=true` in `gradle.properties`, only `core:designsystem` opts in to `ExperimentalFoundationStyleApi` and `ExperimentalMediaQueryApi`. The template leaves it off.

- Fix: remove the opt-in and use, or add, a core:designsystem component that wraps the experimental API.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0014-experimental-api-containment.md](adr/0014-experimental-api-containment.md)

## AF-UI-02

A ViewModel's side effects are collected exactly once, by `CollectSideEffects` in its `XxxRoute`; a ViewModel whose side effect type is `Nothing` has no collector.

- Fix: keep the one viewModel.sideEffects.CollectSideEffects { … } in the ViewModel's XxxRoute and delete the others.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0011-one-viewmodel-per-entry.md](adr/0011-one-viewmodel-per-entry.md)

## AF-UI-03

A Contract's State is `@Immutable`, and its collection properties are `ImmutableList`, `ImmutableSet` or `ImmutableMap`.

- Fix: annotate the State with @Immutable, and hold its collections as kotlinx.collections.immutable's ImmutableList, ImmutableSet or ImmutableMap.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0077-performance-budget.md](adr/0077-performance-budget.md)

## AF-UI-04

Icons come from `core:designsystem`'s `AppIcons`: nothing imports `androidx.compose.material.icons`.

- Fix: draw an AppIcons entry with its painter(); for a new meaning, add an entry with its two Material Symbols files.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0074-design-language-shelf-vermilion-sumi-enso.md](adr/0074-design-language-shelf-vermilion-sumi-enso.md)

## AF-DOMAIN-01

A `*UseCase` lives in a Feature's `domain`, has one public function, `operator fun invoke`, and imports no framework.

- Fix: move it to the domain, keep invoke as its only public function, and drop the framework import.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0012-use-cases-when-needed.md](adr/0012-use-cases-when-needed.md)

## AF-COROUTINE-01

No `runCatching` in a `suspend` function or in a `launch` or `async` block.

- Fix: use runSuspendCatching from core:common, which rethrows a CancellationException.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0059-no-runcatching-in-suspending-code.md](adr/0059-no-runcatching-in-suspending-code.md)

## AF-DB-01

`PlatformDatabaseBindings` is the only hand-written `actual` in `core:database`.

- Fix: move the platform code into PlatformDatabaseBindings, or into the module that needs it.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0053-database-platform-seam.md](adr/0053-database-platform-seam.md)

## AF-DB-02

A Room schema file that was released never changes: every file of the newest `v*` tag under `core/database/schemas` is still there, with the same content.

- Fix: raise the version in AppDatabase, add a migration to it, and restore the released file (git checkout <tag> -- <file>).
- Checked by: `checkReleasedSchemas` in `:core:database`, which fetches the tag.
- Why: [adr/0078-tests-on-fakes-and-room-a-virtual-clock-migrations-from-0-1-0.md](adr/0078-tests-on-fakes-and-room-a-virtual-clock-migrations-from-0-1-0.md)

## AF-TEST-01

No test imports a mocking library.

- Fix: write a fake of the interface (core:testing and a Feature's testing hold the shared ones) and pass it in.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0042-portable-common-code.md](adr/0042-portable-common-code.md)

## AF-BUILD-01

`android-minSdk` in the catalog is at least the minSdk of every library the app uses.

- Fix: raise android-minSdk in gradle/libs.versions.toml to the minSdk the message names, in the same change.
- Checked by: `checkMinSdkFloor` in `:app:android`; `scripts/ci/explain-failure.sh` maps the manifest merger's error.
- Why: [adr/0004-derived-minsdk.md](adr/0004-derived-minsdk.md)

## AF-BUILD-02

No manifest uses `tools:overrideLibrary`.

- Fix: delete the attribute and raise android-minSdk in gradle/libs.versions.toml to what the library needs.
- Checked by: `:architecture-tests:test` (Konsist).
- Why: [adr/0004-derived-minsdk.md](adr/0004-derived-minsdk.md)

## AF-BUILD-03

Every library the app ships names its licence, whose text is committed, and so is the copyright notice that the licence asks for.

- Fix: check that the licence is compatible with GPL-3.0-or-later, then commit its text in app/shared/aboutlibraries/licenses/, or the notice in notices.json beside it.
- Checked by: `checkLicences` in `:app:shared`.
- Why: [adr/0076-open-source-licences-with-aboutlibraries.md](adr/0076-open-source-licences-with-aboutlibraries.md)

## AF-L10N-01

The locales Android advertises are exactly the locales the modules' Compose resources are translated into.

- Fix: add the missing values-<locale> folder on the side that lacks it, or delete the other one.
- Checked by: `checkLocales`.
- Why: [adr/0015-per-module-strings.md](adr/0015-per-module-strings.md)

## AF-L10N-02

No user-facing text is typed into a module's main Kotlin code.

- Fix: move the text to the module's composeResources/values/strings.xml and read it with stringResource.
- Checked by: `checkHardcodedStrings`.
- Why: [adr/0015-per-module-strings.md](adr/0015-per-module-strings.md)

## AF-RELEASE-01

`versionName` in `version.properties` is `MAJOR.MINOR.PATCH`, and `versionCode` is `MAJOR * 1_000_000 + MINOR * 1_000 + PATCH`.

- Fix: set versionCode in version.properties to the value the message computes.
- Checked by: `checkRelease` in `:app:android`, which `ciRelease` runs first.
- Why: [adr/0022-versioning.md](adr/0022-versioning.md)

## AF-RELEASE-02

A release builds a commit tagged `v<versionName>`.

- Fix: tag the release commit v<versionName>, or fix versionName in version.properties to match the tag.
- Checked by: `checkRelease` in `:app:android`, which `ciRelease` runs first.
- Why: [adr/0022-versioning.md](adr/0022-versioning.md)

## AF-RELEASE-03

A release is signed: `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD` are set, and the keystore file exists.

- Fix: export the missing variables, as docs/RELEASING.md describes.
- Checked by: `checkRelease` in `:app:android`, which `ciRelease` runs first.
- Why: [adr/0020-forge-release-no-store-upload.md](adr/0020-forge-release-no-store-upload.md)

## AF-RELEASE-04

Two release builds with `-Panikanso.reproducible=true` give the same APK, byte for byte.

- Fix: find the difference with diffoscope and keep it out of the APK, such as a time stamp or an absolute path.
- Checked by: `checkReproducibleRelease` in `:app:android` (`scripts/ci/reproducible-compare.sh`), which `ciRelease -Panikanso.reproducible=true` runs.
- Why: [adr/0034-reproducible-builds.md](adr/0034-reproducible-builds.md)

## AF-RELEASE-05

The minified release APK passes the Maestro smoke flow `.maestro/smoke.yaml` against the live API.

- Fix: retrace the device's crash with the release's R8 mapping and add the keep rule that is missing, best by updating the library that should ship it; when AniList isn't answering, or the message says that the emulator failed, run it again.
- Checked by: `ciSmoke` in `:app:android` (`scripts/ci/android-smoke.sh`), on a connected device or emulator.
- Why: [adr/0060-minified-smoke-test.md](adr/0060-minified-smoke-test.md)

## AF-RELEASE-06

The packaged desktop app, started with `--smoke-test` on a virtual display, draws Home and exits with code 0, with its AOT cache in use. With `--smoke-test=live`, it also loads Discover's first Chart from AniList. In a release, it starts from the unpacked `.deb`, `.rpm` and `.tar.gz` too.

- Fix: read the app's output for the error; for a missing java.* or jdk.* class, add the module that `:app:desktop:suggestRuntimeModules` lists to RUNTIME_MODULES in DesktopPackaging.kt; for an AOT cache that can't be used, build the package again and find what changed its files or their timestamps.
- Checked by: `ciDesktopSmoke` in `:app:desktop` (`scripts/ci/desktop-smoke.sh`), in `verify` and in `ciRelease`, and `checkDesktopPackages` (`scripts/ci/desktop-packages.sh`), in `ciRelease`.
- Why: [adr/0049-desktop-testing.md](adr/0049-desktop-testing.md)

## AF-RELEASE-07

A release isn't the Offline sample: `anikanso.sample.offline` isn't `true`.

- Fix: drop -Panikanso.sample.offline=true, or take it out of gradle.properties; `ciSmoke` accepts it.
- Checked by: `checkRelease` in `:app:android`, which `ciRelease` runs first.
- Why: [adr/0070-offline-sample-on-invented-data.md](adr/0070-offline-sample-on-invented-data.md)

## AF-RELEASE-08

The live schemas of AniList and AnimeThemes.moe accept every operation and fragment for them.

- Fix: change the operation, or refresh the committed schema with ./gradlew :core:network:downloadServiceApolloSchemaFromIntrospection (downloadAnimethemesApolloSchemaFromIntrospection for AnimeThemes).
- Checked by: `checkLiveSchema` in `:core:network`, which `ciRelease` and the weekly `ciWatch` run and `ciCheck` doesn't, and `checkLiveSchemaAnimeThemes`, which only `ciWatch` runs.
- Why: [adr/0031-apollo-default-engines.md](adr/0031-apollo-default-engines.md)

## AF-RELEASE-09

`PRIVACY.md`'s Permissions section names every permission of the release app in backticks, those of a library too: Android's by the short name, any other in full.

- Fix: add a row for it to the table, with what the app needs it for.
- Checked by: `checkPermissions` in `:app:android`, on the release variant's merged manifest.
- Why: [adr/0018-no-telemetry.md](adr/0018-no-telemetry.md)

## AF-RELEASE-10

The packaged desktop app of a release draws Home within 1.5 s of its start, as the median of five starts.

- Fix: compare the job summaries of earlier runs to find the change that made the start slower, and make it faster; when only this run is slow, run it again.
- Checked by: `ciDesktopSmoke` in `:app:desktop` (`scripts/ci/desktop-smoke.sh`), in `ciRelease`; in `verify` it only writes the time to the job summary.
- Why: [adr/0077-performance-budget.md](adr/0077-performance-budget.md)

## AF-RELEASE-11

Every class under `dev/vlamikx/anikanso/` that a committed baseline or startup profile names is in the release build, before R8.

- Fix: generate the profiles again with ./gradlew :app:android:generateBaselineProfile -Panikanso.sample.offline=true, as docs/RELEASING.md describes, and commit them.
- Checked by: `checkBaselineProfiles` in `:app:android`, which `ciRelease` runs and `ciCheck` doesn't.
- Why: [adr/0077-performance-budget.md](adr/0077-performance-budget.md)

## AF-CI-01

A workflow's `run:` step, and the emulator runner's `script:`, is one line that calls `./gradlew ci…` or `scripts/ci/<name>.sh`, with no shell syntax and no `${{ }}` expression.

- Fix: move the logic into a ci* Gradle task or a scripts/ci script, and pass values to it in the step's env block.
- Checked by: `scripts/ci/lint-workflows.sh`, in `verify`.
- Why: [adr/0019-github-actions-only.md](adr/0019-github-actions-only.md)

## AF-CI-02

A workflow sets top-level `permissions:`, and every `uses:` names an allowlisted action pinned by its full commit SHA, or a reusable workflow of this repository.

- Fix: add top-level permissions: {}; pin each action as owner/repo@<40-character commit SHA> # vX.Y.Z; add a new action to the allowlist in scripts/ci/lint-workflows.sh only after reading its source.
- Checked by: `scripts/ci/lint-workflows.sh`, in `verify`.
- Why: [adr/0023-supply-chain.md](adr/0023-supply-chain.md)

## AF-AGENT-02

The root `AGENTS.md` is at most 120 lines long, and every nested `AGENTS.md` at most 40.

- Fix: shorten it: cite rule IDs and ADRs instead of restating them, and move detail to docs/.
- Checked by: `scripts/ci/check-agent-context.sh`, in `verify`.
- Why: [adr/0035-agent-rule-ids.md](adr/0035-agent-rule-ids.md)

## AF-AGENT-03

What an `AGENTS.md` names exists: each rule ID, each repository path, script and link, and each task of a `./gradlew` command; the root `AGENTS.md` names every nested one.

- Fix: name what exists, or create it; list a nested AGENTS.md in the root one's pointers.
- Checked by: `scripts/ci/check-agent-context.sh`, in `verify`.
- Why: [adr/0035-agent-rule-ids.md](adr/0035-agent-rule-ids.md)

## AF-DOCS-01

`docs/RULES.md` matches the rules declared in `build-logic`.

- Fix: run ./gradlew generateRulesDoc and commit docs/RULES.md.
- Checked by: `checkRulesDoc`.
- Why: [adr/0035-agent-rule-ids.md](adr/0035-agent-rule-ids.md)
