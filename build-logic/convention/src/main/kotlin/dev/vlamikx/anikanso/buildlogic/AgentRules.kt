// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

/**
 * Every rule a check enforces, with the ID its failure prints (ADR-0035). This is the one declaration of the rules:
 * `docs/RULES.md` is rendered from it (`generateRulesDoc`, checked by `checkRulesDoc`), and `:architecture-tests` gets
 * a copy of it as generated code. The checks in `build-logic` print [message], except `checkLocales` and
 * `checkHardcodedStrings`, which predate it and word their own lines but cite [why].
 *
 * A check whose violation has no line, such as a dependency between modules, names the file alone after "at".
 *
 * Adding a rule: add it here, make its check fail with [message], plant a violation of it in
 * `scripts/ci/selftest-rules.sh`, and run `./gradlew generateRulesDoc`.
 */
internal enum class AgentRule(
    val id: String,
    /** What must hold, as one sentence. */
    val rule: String,
    /** The usual repair. A check may print a more exact one for the case it found. */
    val fix: String,
    /** The task or test that fails when the rule is broken. */
    val checkedBy: String,
    adr: String,
) {
    ARCH_01(
        "AF-ARCH-01",
        "A Feature's `domain` doesn't depend on any `api`, its own included.",
        "remove the dependency; move the types both need to a core module such as core:model",
        GRAPH_CHECK,
        "0043-domain-independent-of-api.md",
    ),
    ARCH_02(
        "AF-ARCH-02",
        "A Feature's `domain` depends only on `core:common` and `core:model`.",
        "remove the dependency; a domain is pure Kotlin and declares interfaces that its data Layer implements",
        GRAPH_CHECK,
        LAYERS_ADR,
    ),
    ARCH_03(
        "AF-ARCH-03",
        "A Feature's `api` depends only on `core:navigation` and `core:model`.",
        "remove the dependency; an api holds only NavKeys, their SerializersModule and cross-feature contracts",
        GRAPH_CHECK,
        "0013-feature-api-modules.md",
    ),
    ARCH_04(
        "AF-ARCH-04",
        "A Feature's `data` depends only on its own `domain` and `api`, `core:network`, `core:database`, " +
            "`core:datastore`, `core:di`, `core:common`, `core:model` and `core:sample`.",
        "remove the dependency; reach another Feature through the contract in its api, never through its data",
        GRAPH_CHECK,
        LAYERS_ADR,
    ),
    ARCH_05(
        "AF-ARCH-05",
        "A Feature's `presentation` depends only on its own `domain` and `api`, other Features' `api`, " +
            "`core:designsystem`, `core:ui`, `core:resources`, `core:navigation`, `core:di`, `core:common` and " +
            "`core:model`.",
        "remove the dependency; call the domain's interfaces, and navigate to another Feature with a NavKey from " +
            "its api",
        GRAPH_CHECK,
        LAYERS_ADR,
    ),
    ARCH_06(
        "AF-ARCH-06",
        "No core module depends on a Feature or an app module.",
        "remove the dependency; core serves every Feature, so move the code the core module needs into it",
        GRAPH_CHECK,
        "0013-feature-api-modules.md",
    ),
    ARCH_07(
        "AF-ARCH-07",
        "A core module depends only on the core modules its row of the Layer table allows.",
        "remove the dependency, or move the code to a core module that may see both",
        GRAPH_CHECK,
        LAYERS_ADR,
    ),
    ARCH_08(
        "AF-ARCH-08",
        "`app:android` depends only on `app:shared` and `core:designsystem`; `app:desktop` only on `app:shared`, " +
            "`core:designsystem` and `core:common`.",
        "remove the dependency; app:shared is the Composition root, the one module that sees the Features",
        GRAPH_CHECK,
        LAYERS_ADR,
    ),
    ARCH_09(
        "AF-ARCH-09",
        "No main source set depends on `core:testing` or on a Feature's `testing`. A Feature's `testing` depends " +
            "only on its own `api`, `core:model` and `core:common`.",
        "depend on a testing module from a test source set (commonTest, jvmTest, androidHostTest) instead; in a " +
            "Feature's testing module, keep only fakes of its own api",
        GRAPH_CHECK,
        LAYERS_ADR,
    ),
    ARCH_10(
        "AF-ARCH-10",
        "Every top-level declaration in a Feature's `data` is `internal` or `private`.",
        "make it internal; the graph still sees an internal @ContributesBinding, and other modules use the " +
            "domain's interface",
        SOURCE_CHECK,
        LAYERS_ADR,
    ),
    ARCH_11(
        "AF-ARCH-11",
        "A `*Dto` type is declared only in a Feature's `data`.",
        "move it to the Feature's data and map it to a domain model there",
        SOURCE_CHECK,
        LAYERS_ADR,
    ),
    ARCH_12(
        "AF-ARCH-12",
        "A ViewModel is declared only in a Feature's `presentation`.",
        "move it to the Presentation layer of the Feature whose screen it serves",
        SOURCE_CHECK,
        "0011-one-viewmodel-per-entry.md",
    ),
    ARCH_13(
        "AF-ARCH-13",
        "Apollo and Room are imported only in a Feature's `data`, in `core:*` and in the Composition root. Ktor, " +
            "which only loads pictures for Coil, is imported only in `core:network` and in the Composition root.",
        "for Apollo or Room, move the code to the Feature's data and give the other Layers a domain type; for Ktor, " +
            "call the API through Apollo and let Coil load the pictures",
        SOURCE_CHECK,
        "0026-coil-image-loading.md",
    ),
    ARCH_14(
        "AF-ARCH-14",
        "A Feature's `domain` imports no Compose, Metro, Android, Ktor, Apollo or Room.",
        "drop the import; a domain is pure Kotlin, and its data Layer binds its interfaces with Metro",
        SOURCE_CHECK,
        "0043-domain-independent-of-api.md",
    ),
    ARCH_15(
        "AF-ARCH-15",
        "Only the Composition root reads the system clock or time zone: `Clock.System`, `System.currentTimeMillis`, " +
            "`TimeZone.currentSystemDefault()` and `TimeZoneContext.System` appear nowhere else.",
        "take a kotlin.time.Clock, or core:common's TimeZoneProvider for a calendar date, from the dependency graph; " +
            "a test passes core:testing's testClock() and TestTimeZoneProvider",
        SOURCE_CHECK,
        CLOCK_AND_MIGRATIONS_ADR,
    ),
    ARCH_16(
        "AF-ARCH-16",
        "Only the `data` Layer that owns a Viewer-owned table uses its write DAO, a DAO of `core:database` named " +
            "`XxxWriteDao`. Every write DAO has an owner. Tests may use any.",
        "call the owner's api from presentation, or contribute a SyncStep in the owner's data; a new write DAO " +
            "gets its owner in WriteDaoOwners in LayerRulesTest.kt",
        SOURCE_CHECK,
        "0067-feature-map-and-table-owners.md",
    ),
    ARCH_17(
        "AF-ARCH-17",
        "`core:sample` is imported only in a Feature's `data`, by its `Sample*.kt` files, and in the " +
            "Composition root. No test imports it.",
        "move what needs the sample to the data Layer's SampleXxxRemoteDataSource.kt, as features/AGENTS.md " +
            "shows; a preview or a test builds its own fixtures",
        SOURCE_CHECK,
        SAMPLE_ADR,
    ),
    NET_01(
        "AF-NET-01",
        "Every GraphQL operation has exactly one top-level field. Fragments spread at the root are looked into, and " +
            "an alias counts as a field.",
        "split the operation into one per field, or nest what it asks for under one field",
        "`checkGraphQlOperations`",
        "0073-one-throttle-for-anilist.md",
    ),
    NET_02(
        "AF-NET-02",
        "The Offline sample sends no request: its Apollo clients, for AniList and AnimeThemes.moe, refuse each one.",
        "bind the Feature's sample remote data source, as features/AGENTS.md shows",
        "`SampleRefusal` in `core:network`, while the Offline sample runs",
        SAMPLE_ADR,
    ),
    NAV_01(
        "AF-NAV-01",
        "Every `NavKey` is registered with `subclass(…)` in its `api`'s `SerializersModule`.",
        "add subclass(Key::class, Key.serializer()) to the polymorphic(NavKey::class) block of the Feature's api",
        SOURCE_CHECK,
        "0042-portable-common-code.md",
    ),
    UI_01(
        "AF-UI-01",
        "With `anikanso.strictExperimentalApis=true` in `gradle.properties`, only " +
            "`core:designsystem` opts in to `ExperimentalFoundationStyleApi` and `ExperimentalMediaQueryApi`. The " +
            "template leaves it off.",
        "remove the opt-in and use, or add, a core:designsystem component that wraps the experimental API",
        SOURCE_CHECK,
        "0014-experimental-api-containment.md",
    ),
    UI_02(
        "AF-UI-02",
        "A ViewModel's side effects are collected exactly once, by `CollectSideEffects` in its `XxxRoute`; a " +
            "ViewModel whose side effect type is `Nothing` has no collector.",
        "keep the one viewModel.sideEffects.CollectSideEffects { … } in the ViewModel's XxxRoute and delete the " +
            "others",
        SOURCE_CHECK,
        "0011-one-viewmodel-per-entry.md",
    ),
    UI_03(
        "AF-UI-03",
        "A Contract's State is `@Immutable`, and its collection properties are `ImmutableList`, `ImmutableSet` or " +
            "`ImmutableMap`.",
        "annotate the State with @Immutable, and hold its collections as kotlinx.collections.immutable's " +
            "ImmutableList, ImmutableSet or ImmutableMap",
        SOURCE_CHECK,
        "0077-performance-budget.md",
    ),
    UI_04(
        "AF-UI-04",
        "Icons come from `core:designsystem`'s `AppIcons`: nothing imports `androidx.compose.material.icons`.",
        "draw an AppIcons entry with its painter(); for a new meaning, add an entry with its two Material Symbols " +
            "files",
        SOURCE_CHECK,
        "0074-design-language-shelf-vermilion-sumi-enso.md",
    ),
    DOMAIN_01(
        "AF-DOMAIN-01",
        "A `*UseCase` lives in a Feature's `domain`, has one public function, `operator fun invoke`, and imports " +
            "no framework.",
        "move it to the domain, keep invoke as its only public function, and drop the framework import",
        SOURCE_CHECK,
        "0012-use-cases-when-needed.md",
    ),
    COROUTINE_01(
        "AF-COROUTINE-01",
        "No `runCatching` in a `suspend` function or in a `launch` or `async` block.",
        "use runSuspendCatching from core:common, which rethrows a CancellationException",
        SOURCE_CHECK,
        "0059-no-runcatching-in-suspending-code.md",
    ),
    DB_01(
        "AF-DB-01",
        "`PlatformDatabaseBindings` is the only hand-written `actual` in `core:database`.",
        "move the platform code into PlatformDatabaseBindings, or into the module that needs it",
        SOURCE_CHECK,
        "0053-database-platform-seam.md",
    ),
    DB_02(
        "AF-DB-02",
        "A Room schema file that was released never changes: every file of the newest `v*` tag under " +
            "`core/database/schemas` is still there, with the same content.",
        "raise the version in AppDatabase, add a migration to it, and restore the released file " +
            "(git checkout <tag> -- <file>)",
        "`checkReleasedSchemas` in `:core:database`, which fetches the tag",
        CLOCK_AND_MIGRATIONS_ADR,
    ),
    TEST_01(
        "AF-TEST-01",
        "No test imports a mocking library.",
        "write a fake of the interface (core:testing and a Feature's testing hold the shared ones) and pass it in",
        SOURCE_CHECK,
        "0042-portable-common-code.md",
    ),
    BUILD_01(
        "AF-BUILD-01",
        "`android-minSdk` in the catalog is at least the minSdk of every library the app uses.",
        "raise android-minSdk in gradle/libs.versions.toml to the minSdk the message names, in the same change",
        "`checkMinSdkFloor` in `:app:android`; `scripts/ci/explain-failure.sh` maps the manifest merger's error",
        "0004-derived-minsdk.md",
    ),
    BUILD_02(
        "AF-BUILD-02",
        "No manifest uses `tools:overrideLibrary`.",
        "delete the attribute and raise android-minSdk in gradle/libs.versions.toml to what the library needs",
        SOURCE_CHECK,
        "0004-derived-minsdk.md",
    ),
    BUILD_03(
        "AF-BUILD-03",
        "Every library the app ships names its licence, whose text is committed, and so is the copyright notice that " +
            "the licence asks for.",
        "check that the licence is compatible with GPL-3.0-or-later, then commit its text in " +
            "app/shared/aboutlibraries/licenses/, or the notice in notices.json beside it",
        "`checkLicences` in `:app:shared`",
        "0076-open-source-licences-with-aboutlibraries.md",
    ),
    L10N_01(
        "AF-L10N-01",
        "The locales Android advertises are exactly the locales the modules' Compose resources are translated into.",
        "add the missing values-<locale> folder on the side that lacks it, or delete the other one",
        "`checkLocales`",
        "0015-per-module-strings.md",
    ),
    L10N_02(
        "AF-L10N-02",
        "No user-facing text is typed into a module's main Kotlin code.",
        "move the text to the module's composeResources/values/strings.xml and read it with stringResource",
        "`checkHardcodedStrings`",
        "0015-per-module-strings.md",
    ),
    RELEASE_01(
        "AF-RELEASE-01",
        "`versionName` in `version.properties` is `MAJOR.MINOR.PATCH`, and `versionCode` is " +
            "`MAJOR * 1_000_000 + MINOR * 1_000 + PATCH`.",
        "set versionCode in version.properties to the value the message computes",
        RELEASE_CHECK,
        VERSIONING_ADR,
    ),
    RELEASE_02(
        "AF-RELEASE-02",
        "A release builds a commit tagged `v<versionName>`.",
        "tag the release commit v<versionName>, or fix versionName in version.properties to match the tag",
        RELEASE_CHECK,
        VERSIONING_ADR,
    ),
    RELEASE_03(
        "AF-RELEASE-03",
        "A release is signed: `SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and " +
            "`SIGNING_KEY_PASSWORD` are set, and the keystore file exists.",
        "export the missing variables, as docs/RELEASING.md describes",
        RELEASE_CHECK,
        "0020-forge-release-no-store-upload.md",
    ),
    RELEASE_04(
        "AF-RELEASE-04",
        "Two release builds with `-Panikanso.reproducible=true` give the same APK, byte for byte.",
        "find the difference with diffoscope and keep it out of the APK, such as a time stamp or an absolute path",
        "`checkReproducibleRelease` in `:app:android` (`scripts/ci/reproducible-compare.sh`), which " +
            "`ciRelease -Panikanso.reproducible=true` runs",
        "0034-reproducible-builds.md",
    ),
    RELEASE_05(
        "AF-RELEASE-05",
        "The minified release APK passes the Maestro smoke flow `.maestro/smoke.yaml` against the live API.",
        "retrace the device's crash with the release's R8 mapping and add the keep rule that is missing, best by " +
            "updating the library that should ship it; when AniList isn't answering, or the message says " +
            "that the emulator failed, run it again",
        "`ciSmoke` in `:app:android` (`scripts/ci/android-smoke.sh`), on a connected device or emulator",
        "0060-minified-smoke-test.md",
    ),
    RELEASE_06(
        "AF-RELEASE-06",
        "The packaged desktop app, started with `--smoke-test` on a virtual display, draws Home and exits with " +
            "code 0, with its AOT cache in use. With `--smoke-test=live`, it also loads Discover's first Chart from " +
            "AniList. In a release, it starts from the unpacked `.deb`, `.rpm` and `.tar.gz` too.",
        "read the app's output for the error; for a missing java.* or jdk.* class, add the module that " +
            "`:app:desktop:suggestRuntimeModules` lists to RUNTIME_MODULES in DesktopPackaging.kt; for an AOT " +
            "cache that can't be used, build the package again and find what changed its files or their timestamps",
        "`ciDesktopSmoke` in `:app:desktop` (`scripts/ci/desktop-smoke.sh`), in `verify` and in `ciRelease`, and " +
            "`checkDesktopPackages` (`scripts/ci/desktop-packages.sh`), in `ciRelease`",
        "0049-desktop-testing.md",
    ),
    RELEASE_07(
        "AF-RELEASE-07",
        "A release isn't the Offline sample: `anikanso.sample.offline` isn't `true`.",
        "drop -Panikanso.sample.offline=true, or take it out of gradle.properties; `ciSmoke` accepts it",
        RELEASE_CHECK,
        SAMPLE_ADR,
    ),
    RELEASE_08(
        "AF-RELEASE-08",
        "The live schemas of AniList and AnimeThemes.moe accept every operation and fragment for them.",
        "change the operation, or refresh the committed schema with " +
            "./gradlew :core:network:downloadServiceApolloSchemaFromIntrospection " +
            "(downloadAnimethemesApolloSchemaFromIntrospection for AnimeThemes)",
        "`checkLiveSchema` in `:core:network`, which `ciRelease` and the weekly `ciWatch` run and `ciCheck` doesn't, " +
            "and `checkLiveSchemaAnimeThemes`, which only `ciWatch` runs",
        "0031-apollo-default-engines.md",
    ),
    RELEASE_09(
        "AF-RELEASE-09",
        "`PRIVACY.md`'s Permissions section names every permission of the release app in backticks, those of a " +
            "library too: Android's by the short name, any other in full.",
        "add a row for it to the table, with what the app needs it for",
        "`checkPermissions` in `:app:android`, on the release variant's merged manifest",
        "0018-no-telemetry.md",
    ),
    RELEASE_10(
        "AF-RELEASE-10",
        "The packaged desktop app of a release draws Home within 1.5 s of its start, as the median of five starts.",
        "compare the job summaries of earlier runs to find the change that made the start slower, and make it " +
            "faster; when only this run is slow, run it again",
        "`ciDesktopSmoke` in `:app:desktop` (`scripts/ci/desktop-smoke.sh`), in `ciRelease`; in `verify` it only " +
            "writes the time to the job summary",
        PERFORMANCE_ADR,
    ),
    RELEASE_11(
        "AF-RELEASE-11",
        "Every class under `dev/vlamikx/anikanso/` that a committed baseline or startup profile names is in the " +
            "release build, before R8.",
        "generate the profiles again with ./gradlew :app:android:generateBaselineProfile " +
            "-Panikanso.sample.offline=true, as docs/RELEASING.md describes, and commit them",
        "`checkBaselineProfiles` in `:app:android`, which `ciRelease` runs and `ciCheck` doesn't",
        PERFORMANCE_ADR,
    ),
    CI_01(
        "AF-CI-01",
        "A workflow's `run:` step, and the emulator runner's `script:`, is one line that calls `./gradlew ci…` or " +
            "`scripts/ci/<name>.sh`, with no shell syntax and no `\${{ }}` expression.",
        "move the logic into a ci* Gradle task or a scripts/ci script, and pass values to it in the step's env block",
        WORKFLOW_CHECK,
        CI_ADR,
    ),
    CI_02(
        "AF-CI-02",
        "A workflow sets top-level `permissions:`, and every `uses:` names an allowlisted action pinned by its full " +
            "commit SHA, or a reusable workflow of this repository.",
        "add top-level permissions: {}; pin each action as owner/repo@<40-character commit SHA> # vX.Y.Z; add a new " +
            "action to the allowlist in scripts/ci/lint-workflows.sh only after reading its source",
        WORKFLOW_CHECK,
        "0023-supply-chain.md",
    ),
    AGENT_02(
        "AF-AGENT-02",
        "The root `AGENTS.md` is at most 120 lines long, and every nested `AGENTS.md` at most 40.",
        "shorten it: cite rule IDs and ADRs instead of restating them, and move detail to docs/",
        AGENT_CHECK,
        AGENT_ADR,
    ),
    AGENT_03(
        "AF-AGENT-03",
        "What an `AGENTS.md` names exists: each rule ID, each repository path, script and link, and each task of a " +
            "`./gradlew` command; the root `AGENTS.md` names every nested one.",
        "name what exists, or create it; list a nested AGENTS.md in the root one's pointers",
        AGENT_CHECK,
        AGENT_ADR,
    ),
    DOCS_01(
        "AF-DOCS-01",
        "`docs/RULES.md` matches the rules declared in `build-logic`.",
        "run ./gradlew generateRulesDoc and commit docs/RULES.md",
        "`checkRulesDoc`",
        "0035-agent-rule-ids.md",
    ),
    ;

    /** The ADR that explains the rule, relative to the root project. */
    val why: String = "docs/adr/$adr"

    /** The failure line: `[ID] what, at where. Fix: … . Why: docs/adr/….md`. */
    fun message(what: String, where: String, fix: String = this.fix): String =
        "[$id] $what, at $where. Fix: $fix. Why: $why"
}

private const val GRAPH_CHECK = "`assertModuleGraph` (module-graph-assert)"
private const val SOURCE_CHECK = "`:architecture-tests:test` (Konsist)"
private const val LAYERS_ADR = "0058-layer-dependency-rules.md"
private const val SAMPLE_ADR = "0070-offline-sample-on-invented-data.md"
private const val CLOCK_AND_MIGRATIONS_ADR =
    "0078-tests-on-fakes-and-room-a-virtual-clock-migrations-from-0-1-0.md"
private const val RELEASE_CHECK = "`checkRelease` in `:app:android`, which `ciRelease` runs first"
private const val VERSIONING_ADR = "0022-versioning.md"
private const val WORKFLOW_CHECK = "`scripts/ci/lint-workflows.sh`, in `verify`"
private const val CI_ADR = "0019-github-actions-only.md"
private const val AGENT_CHECK = "`scripts/ci/check-agent-context.sh`, in `verify`"
private const val PERFORMANCE_ADR = "0077-performance-budget.md"
private const val AGENT_ADR = "0035-agent-rule-ids.md"

/** `docs/RULES.md`, the index of [AgentRule]. */
internal const val RULES_DOC = "docs/RULES.md"

/** The text of [RULES_DOC]: one section per rule, in declaration order. */
internal fun renderRulesDoc(): String = buildString {
    appendLine("# Rules")
    appendLine()
    appendLine("Every rule a check enforces. A failure prints the rule's ID, where it broke, the fix and the ADR.")
    appendLine()
    appendLine(
        "Generated from `build-logic/convention/src/main/kotlin/" +
            "dev/vlamikx/anikanso/buildlogic/AgentRules.kt` by " +
            "`./gradlew generateRulesDoc`. Don't edit it by hand: `checkRulesDoc` fails when it is stale " +
            "(`[AF-DOCS-01]`).",
    )
    appendLine(
        "Third-party errors that can't print an ID are mapped to one by " +
            "`scripts/ci/explain-failure.sh <build log>`.",
    )
    for (rule in AgentRule.entries) {
        appendLine()
        appendLine("## ${rule.id}")
        appendLine()
        appendLine(rule.rule)
        appendLine()
        appendLine("- Fix: ${rule.fix}.")
        appendLine("- Checked by: ${rule.checkedBy}.")
        appendLine("- Why: [${rule.why.removePrefix("docs/")}](${rule.why.removePrefix("docs/")})")
    }
}
