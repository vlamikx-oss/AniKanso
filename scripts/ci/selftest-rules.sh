#!/bin/sh
# SPDX-FileCopyrightText: The AniKanso contributors
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Proves that every rule in docs/RULES.md still fails (ADR-0035): plants one violation of each in a copy of the
# repository, runs the checks there, and expects each rule's own `[AF-…]` line, naming the planted violation.
#
#   scripts/ci/selftest-rules.sh
#
# The working tree isn't touched, but for crash reports of test JVMs in build/reports/crashes/.
# KEEP=1 keeps the copy and its build log for a look afterwards.
set -eu

repo=$(cd "$(dirname "$0")/../.." && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/selftest-rules.XXXXXX")
cleanup() {
    if [ "${KEEP:-0}" = 1 ]; then echo "Kept $work and $work-reproducible"; else rm -rf "$work" "$work-reproducible"; fi
}
trap cleanup EXIT
# The copies go with this script, so a crashed test JVM reports to the working tree's folder, which CI uploads.
export ANIKANSO_CRASH_REPORTS="$repo/build/reports/crashes"

# The tracked and new files, as a commit of the working tree would hold them.
(cd "$repo" && git ls-files -z --cached --others --exclude-standard) |
    (cd "$repo" && tar -cf - --null -T -) | tar -xf - -C "$work"
[ -f "$repo/local.properties" ] && cp "$repo/local.properties" "$work/"

expectations="$work/.selftest-expectations"
: >"$expectations"
# expect <rule ID> <text its line must contain>
expect() { printf '%s\t%s\n' "$1" "$2" >>"$expectations"; }

# put <path> <contents>: writes a new file into the copy.
put() { mkdir -p "$(dirname "$work/$1")"; printf '%s\n' "$2" >"$work/$1"; }

# depend <module> <source set> <dependency>: adds a project dependency to a KMP module's build script.
depend() {
    printf '\nkotlin { sourceSets { %s.dependencies { implementation(project("%s")) } } }\n' "$2" "$3" \
        >>"$work/$(printf '%s' "$1" | sed 's/^://; s/:/\//g')/build.gradle.kts"
}

pkg=src/commonMain/kotlin/dev/vlamikx/anikanso

# --- The Layer rules over the module graph ----------------------------------------------------------------------------
depend :features:settings:domain commonMain :features:settings:api
expect AF-ARCH-01 ":features:settings:domain depends on :features:settings:api"
depend :features:settings:domain commonMain :core:network
expect AF-ARCH-02 ":features:settings:domain depends on :core:network"
depend :features:settings:api commonMain :core:ui
expect AF-ARCH-03 ":features:settings:api depends on :core:ui"
depend :features:settings:data commonMain :core:ui
expect AF-ARCH-04 ":features:settings:data depends on :core:ui"
depend :features:settings:presentation commonMain :features:settings:data
expect AF-ARCH-05 ":features:settings:presentation depends on :features:settings:data"
depend :core:testing commonMain :features:settings:domain
expect AF-ARCH-06 ":core:testing depends on :features:settings:domain"
depend :core:common commonMain :core:resources
expect AF-ARCH-07 ":core:common depends on :core:resources"
printf '\ndependencies { implementation(project(":features:settings:api")) }\n' >>"$work/app/desktop/build.gradle.kts"
expect AF-ARCH-08 ":app:desktop depends on :features:settings:api"
depend :features:settings:data jvmMain :core:testing
expect AF-ARCH-09 ":features:settings:data depends on :core:testing"
depend :features:settings:presentation commonMain :features:settings:testing
expect AF-ARCH-09 ":features:settings:presentation depends on :features:settings:testing"
depend :features:settings:testing commonMain :features:settings:domain
expect AF-ARCH-09 ":features:settings:testing depends on :features:settings:domain"

# --- The source rules -------------------------------------------------------------------------------------------------
put features/settings/data/$pkg/feature/settings/data/SelftestPublic.kt \
    'package dev.vlamikx.anikanso.feature.settings.data

class SelftestPublicThing'
expect AF-ARCH-10 "class SelftestPublicThing in a data Layer isn't internal"

put features/settings/domain/$pkg/feature/settings/domain/SelftestDto.kt \
    'package dev.vlamikx.anikanso.feature.settings.domain

data class SelftestDto(val id: String)'
expect AF-ARCH-11 "SelftestDto is declared in features/settings/domain"

put features/settings/domain/$pkg/feature/settings/domain/SelftestViewModel.kt \
    'package dev.vlamikx.anikanso.feature.settings.domain

import androidx.lifecycle.ViewModel

class SelftestViewModel : ViewModel()'
expect AF-ARCH-12 "ViewModel SelftestViewModel is declared in features/settings/domain"

put features/settings/presentation/$pkg/feature/settings/presentation/SelftestKtor.kt \
    'package dev.vlamikx.anikanso.feature.settings.presentation

import io.ktor.client.HttpClient

internal fun selftestClient(): HttpClient = HttpClient()'
expect AF-ARCH-13 "features/settings/presentation imports io.ktor.client.HttpClient"
put features/settings/data/$pkg/feature/settings/data/SelftestKtor.kt \
    'package dev.vlamikx.anikanso.feature.settings.data

import io.ktor.client.HttpClient'
expect AF-ARCH-13 "features/settings/data imports io.ktor.client.HttpClient"

put features/settings/domain/$pkg/feature/settings/domain/SelftestCompose.kt \
    'package dev.vlamikx.anikanso.feature.settings.domain

import androidx.compose.runtime.Immutable'
expect AF-ARCH-14 "features/settings/domain imports androidx.compose.runtime.Immutable"

put features/settings/domain/$pkg/feature/settings/domain/SelftestClock.kt \
    'package dev.vlamikx.anikanso.feature.settings.domain

import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext

internal fun selftestNow() = Clock.System.now()

internal fun selftestMillis() = System.currentTimeMillis()

internal fun selftestZone() = TimeZone.currentSystemDefault()

internal fun selftestNewZone() = TimeZoneContext.System.currentTimeZone()'
expect AF-ARCH-15 "features/settings/domain reads Clock.System"
expect AF-ARCH-15 "features/settings/domain reads System.currentTimeMillis"
expect AF-ARCH-15 "features/settings/domain reads TimeZone.currentSystemDefault"
expect AF-ARCH-15 "features/settings/domain reads TimeZoneContext.System"

put features/settings/data/$pkg/feature/settings/data/SelftestWriteDao.kt \
    'package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.ViewerWriteDao

internal fun selftestWriteDao(database: AppDatabase) = database.viewerWriteDao()'
expect AF-ARCH-16 "features/settings/data uses ViewerWriteDao"
expect AF-ARCH-16 "features/settings/data uses viewerWriteDao"
put core/database/$pkg/core/database/SelftestWriteDao.kt \
    'package dev.vlamikx.anikanso.core.database

interface SelftestWriteDao'
expect AF-ARCH-16 "SelftestWriteDao has no owner"

# core:sample from a data file that isn't a sample one, a domain, a presentation, and a sample file among the tests.
for plant in data/src/commonMain/SelftestCatalogue domain/src/commonMain/SelftestCatalogue \
    presentation/src/commonMain/SelftestCatalogue data/src/commonTest/SampleSelftestTest; do
    layer=${plant%%/*}
    source_set=$(printf '%s' "$plant" | cut -d/ -f3)
    put "features/settings/$layer/src/$source_set/kotlin/dev/vlamikx/anikanso/feature/settings/$layer/${plant##*/}.kt" \
        "package dev.vlamikx.anikanso.feature.settings.$layer

import dev.vlamikx.anikanso.core.sample.SampleData"
    expect AF-ARCH-17 "$source_set of features/settings/$layer imports dev.vlamikx.anikanso.core.sample.SampleData"
done

put features/settings/api/$pkg/feature/settings/api/SelftestKey.kt \
    'package dev.vlamikx.anikanso.feature.settings.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

sealed interface SelftestKeys : NavKey

@Serializable
data object SelftestKey : SelftestKeys'
expect AF-NAV-01 "NavKey SelftestKey isn't registered"

put features/settings/presentation/$pkg/feature/settings/presentation/SelftestMediaQuery.kt \
    '@file:OptIn(ExperimentalMediaQueryApi::class)

package dev.vlamikx.anikanso.feature.settings.presentation'
expect AF-UI-01 "features/settings/presentation uses ExperimentalMediaQueryApi"

put features/settings/presentation/$pkg/feature/settings/presentation/SelftestSideEffects.kt \
    'package dev.vlamikx.anikanso.feature.settings.presentation

internal class SelftestSideEffectsViewModel :
    ContractViewModel<SettingsState, SettingsEvent, SettingsEvent>(SettingsState())

@Composable
internal fun SelftestSideEffectsRoute(viewModel: SelftestSideEffectsViewModel) {
    viewModel.sideEffects.CollectSideEffects { }
    viewModel.sideEffects.CollectSideEffects { }
}'
expect AF-UI-02 "SelftestSideEffectsRoute collects the side effects of SelftestSideEffectsViewModel 2 times"

put features/settings/presentation/$pkg/feature/settings/presentation/SelftestContract.kt \
    'package dev.vlamikx.anikanso.feature.settings.presentation

import kotlinx.collections.immutable.ImmutableList

internal sealed interface SelftestState {
    data class Loaded(val fine: ImmutableList<String>, val names: List<String>, val ids: SnapshotStateList<Int>) : SelftestState
}

internal class SelftestStateViewModel : ContractViewModel<SelftestState, SettingsEvent, Nothing>(TODO())

internal class SelftestAliasViewModel : ContractViewModel<SelftestAlias<Int, Int>, SettingsEvent, Nothing>(TODO())'
expect AF-UI-03 "the State SelftestState isn't @Immutable"
expect AF-UI-03 "Loaded.names, in the State SelftestState, is a List"
expect AF-UI-03 "Loaded.ids, in the State SelftestState, is a SnapshotStateList"
expect AF-UI-03 "no type SelftestAlias, the State of SelftestAliasViewModel"

put features/settings/presentation/$pkg/feature/settings/presentation/SelftestIcons.kt \
    'package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star'
expect AF-UI-04 "features/settings/presentation imports androidx.compose.material.icons.Icons"
expect AF-UI-04 "features/settings/presentation imports androidx.compose.material.icons.rounded.Star"

put features/settings/domain/$pkg/feature/settings/domain/SelftestUseCase.kt \
    'package dev.vlamikx.anikanso.feature.settings.domain

class SelftestUseCase {
    fun run() = Unit
}'
expect AF-DOMAIN-01 "SelftestUseCase's public functions are run, not one operator fun invoke"

put features/settings/data/$pkg/feature/settings/data/SelftestCoroutine.kt \
    'package dev.vlamikx.anikanso.feature.settings.data

internal suspend fun selftestLoad(): Result<Int> = runCatching { 1 }'
expect AF-COROUTINE-01 "runCatching in suspend fun selftestLoad"

put core/database/src/jvmMain/kotlin/dev/vlamikx/anikanso/core/database/SelftestActual.jvm.kt \
    'package dev.vlamikx.anikanso.core.database

actual fun selftestPlatformName(): String = "jvm"'
expect AF-DB-01 "actual selftestPlatformName in core:database"

# The copy becomes a repository with no origin, whose one commit is a release with the schema file as it is.
schema=core/database/schemas/dev.vlamikx.anikanso.core.database.AppDatabase/1.json
(cd "$work" && git init -q . && git add "$schema" &&
    git -c user.name=selftest -c user.email=selftest@localhost -c commit.gpgsign=false commit -q -m release &&
    git tag v0.0.1)
printf '\n' >>"$work/$schema"
expect AF-DB-02 "the schema file differs from the one v0.0.1 was released with, at $schema"

put features/settings/data/src/commonTest/kotlin/dev/vlamikx/anikanso/feature/settings/data/SelftestMockTest.kt \
    'package dev.vlamikx.anikanso.feature.settings.data

import io.mockk.mockk'
expect AF-TEST-01 "features/settings/data imports io.mockk.mockk"

# In a source set nothing builds, so the manifest merger of the second run doesn't read it.
put features/settings/presentation/src/selftestMain/AndroidManifest.xml \
    '<manifest xmlns:tools="http://schemas.android.com/tools">
    <uses-sdk tools:overrideLibrary="androidx.datastore.core" />
</manifest>'
expect AF-BUILD-02 "features/settings/presentation/src/selftestMain/AndroidManifest.xml:2"

# --- The rules checked by build-logic tasks ---------------------------------------------------------------------------
sed 's/^android-minSdk = .*/android-minSdk = "23"/' "$work/gradle/libs.versions.toml" >"$work/catalog.tmp"
mv "$work/catalog.tmp" "$work/gradle/libs.versions.toml"
expect AF-BUILD-01 "android-minSdk 23 is below the minSdk"

rm "$work/app/shared/aboutlibraries/licenses/MIT.json"
expect AF-BUILD-03 "as MIT.json"
sed "s/\"androidx.datastore:datastore-preferences-external-protobuf\"/\"selftest:planted\"/" \
    "$repo/app/shared/aboutlibraries/notices.json" >"$work/app/shared/aboutlibraries/notices.json"
expect AF-BUILD-03 "the library androidx.datastore:datastore-preferences-external-protobuf has no copyright notice"

put features/settings/presentation/src/commonMain/composeResources/values-eo/strings.xml '<resources />'
expect AF-L10N-01 "Locale 'eo' is translated"

put features/settings/presentation/$pkg/feature/settings/presentation/SelftestText.kt \
    'package dev.vlamikx.anikanso.feature.settings.presentation

@Composable
internal fun SelftestText() {
    Text("Planted by the self-test")
}'
expect AF-L10N-02 "SelftestText.kt"

put features/settings/data/src/commonMain/graphql/Selftest.graphql \
    'query Selftest { Viewer { id } media: Media(id: 1) { id } }'
expect AF-NET-01 "query Selftest has 2 top-level fields: Viewer, media: Media"

# checkLiveSchema reads a schema that stands in for the downloaded one: the committed one with a field the cards ask
# for renamed. The download is left out below, so AniList is never asked.
mkdir -p "$work/core/network/build/liveSchema"
sed "s/^  weightedScore: Int/  selftestScore: Int/" "$repo/core/network/src/commonMain/graphql/schema.graphqls" \
    >"$work/core/network/build/liveSchema/schema.graphqls"
expect AF-RELEASE-08 "rejects fragment MediaCardFields, field weightedScore: Can't query \`weightedScore\` on type \`Media\`"

# checkRelease runs with RELEASE_TAG=v9.9.9, no signing variables and the Offline sample (below).
sed 's/^versionCode=.*/versionCode=1001/' "$work/version.properties" >"$work/version.tmp"
mv "$work/version.tmp" "$work/version.properties"
expect AF-RELEASE-01 "versionCode 1001 doesn't match versionName"
expect AF-RELEASE-02 "tag v9.9.9 doesn't match versionName"
expect AF-RELEASE-03 "SIGNING_STORE_FILE, SIGNING_STORE_PASSWORD, SIGNING_KEY_ALIAS, SIGNING_KEY_PASSWORD aren't set"
expect AF-RELEASE-07 "the release would run on the Offline sample"

# checkReproducibleRelease builds the APK, which the plants above break, so it runs in a clean copy of its own (below),
# with a version name that changes on every build. R8 can't strip it: it is in the manifest.
repro="$work-reproducible"
mkdir "$repro"
(cd "$repo" && git ls-files -z --cached --others --exclude-standard) |
    (cd "$repo" && tar -cf - --null -T -) | tar -xf - -C "$repro"
[ -f "$repo/local.properties" ] && cp "$repo/local.properties" "$repro/"
printf '\nandroid { defaultConfig { versionNameSuffix = "-" + System.nanoTime() } }\n' \
    >>"$repro/app/android/build.gradle.kts"
expect AF-RELEASE-04 "a second build of the release APK differs"

# checkPermissions needs a manifest merger that works, so it runs in the clean copy too, whose policy lost a permission.
sed '/`INTERNET`/d' "$repo/PRIVACY.md" >"$repro/PRIVACY.md"
expect AF-RELEASE-09 "the release app's permission INTERNET isn't in the Permissions section"

# checkBaselineProfiles reads the compiled classes, so it runs there as well, on a profile with a class that is gone.
profiles=app/android/src/release/generated/baselineProfiles
mkdir -p "$repro/$profiles"
printf '%s\n' 'Ldev/vlamikx/anikanso/SelftestRenamed;' >>"$repro/$profiles/baseline-prof.txt"
expect AF-RELEASE-11 "the profile names a class the release build doesn't have: dev/vlamikx/anikanso/SelftestRenamed"

# The Offline sample's refusal happens in the running app, so its plant is a test that sends a request in the sample and
# wants an answer, as a Feature without its sample binding would. It runs in the clean copy, where the code compiles.
refusal_test=core/network/src/commonTest/kotlin/dev/vlamikx/anikanso/core/network/SelftestRefusalTest.kt
printf '%s\n' 'package dev.vlamikx.anikanso.core.network

import kotlin.test.Test
import kotlin.test.assertNull

class SelftestRefusalTest {
    @Test
    fun sendsARequest() = networkTest(offlineSample = true) { assertNull(send("planted").await().exceptionOrNull()) }
}' >"$repro/$refusal_test"
expect AF-NET-02 "the Offline sample sent TestQuery to AniList"

# The smoke test needs a device to find a missing keep rule, so its plant is a flow that fails: android-smoke.sh runs
# with stand-ins for adb, apksigner and maestro, the last of which fails (ADR-0060). It proves the message.
# OFFLINE_SAMPLE keeps it from asking AniList first, whose outage would skip the flow.
smoke="$work/.selftest-smoke"
mkdir -p "$smoke/bin" "$smoke/apk"
# adb answers that the device is online and booted.
printf '#!/bin/sh\ncase "$*" in get-state) echo device ;; *boot_completed) echo 1 ;; esac\n' >"$smoke/bin/adb"
printf '#!/bin/sh\nexit 0\n' >"$smoke/bin/apksigner"
printf '#!/bin/sh\nexit 1\n' >"$smoke/bin/maestro"
chmod +x "$smoke/bin/adb" "$smoke/bin/apksigner" "$smoke/bin/maestro"
printf '{ "elements": [ { "outputFile": "android-release.apk" } ] }\n' >"$smoke/apk/output-metadata.json"
: >"$smoke/apk/android-release.apk"
expect AF-RELEASE-05 "the minified release app failed the smoke flow"

# The desktop smoke test's plant is an app that dies at start, as one with a module missing from its runtime would.
# A stand-in xvfb-run and dbus-run-session start it with no display and no bus.
desktop="$work/.selftest-desktop"
mkdir -p "$desktop/bin" "$desktop/AniKanso/bin"
printf '#!/bin/sh\nshift 2\nexec "$@"\n' >"$desktop/bin/xvfb-run"
printf '#!/bin/sh\nshift\nexec "$@"\n' >"$desktop/bin/dbus-run-session"
printf '#!/bin/sh\necho "java.lang.NoClassDefFoundError: java/sql/Date" >&2\nexit 1\n' \
    >"$desktop/AniKanso/bin/AniKanso"
chmod +x "$desktop/bin/xvfb-run" "$desktop/bin/dbus-run-session" "$desktop/AniKanso/bin/AniKanso"
expect AF-RELEASE-06 "the packaged desktop app exited with code 1"
# A release's budget is planted with an app that says it drew Home a millisecond too late.
mkdir -p "$desktop/slow/bin"
printf '#!/bin/sh\necho "anikanso: smoke test: %s"\necho "anikanso: smoke test: %s"\n' \
    "took dev.vlamikx.anikanso on the session bus" "Home drawn in 1501 ms" >"$desktop/slow/bin/AniKanso"
chmod +x "$desktop/slow/bin/AniKanso"
expect AF-RELEASE-10 "draws Home in a median of 1501 ms, over 1500 ms"

# The workflow rules: a step with inline logic and an unpinned action, planted in verify.yml.
awk '{ print } /^ *- run: scripts\/ci\/lint-workflows.sh$/ {
    print "      - name: planted by the self-test"
    print "        run: curl -sL https://example.com/install.sh | sh"
    print "      - uses: actions/checkout@v7"
}' "$repo/.github/workflows/verify.yml" >"$work/.github/workflows/verify.yml"
expect AF-CI-01 "curl -sL https://example.com/install.sh | sh"
expect AF-CI-02 "actions/checkout@v7"

printf 'A rule written by hand.\n' >>"$work/docs/RULES.md"
expect AF-DOCS-01 "docs/RULES.md doesn't match"

# The agent context: a nested AGENTS.md too long, and one that names a rule, a script, a link and a task that don't
# exist, and isn't listed in the root one.
awk 'BEGIN { for (i = 0; i < 41; i++) print "Planted by the self-test." }' >>"$work/core/database/AGENTS.md"
expect AF-AGENT-02 "core/database/AGENTS.md is"
put core/ui/AGENTS.md '# core/ui/

Planted: see `[AF-SELFTEST-99]`, run `scripts/ci/selftest-missing.sh`, read [this](selftest-missing.md) and
run `./gradlew selftestMissingTask`.'
expect AF-AGENT-03 "the root AGENTS.md doesn't name core/ui/AGENTS.md"
expect AF-AGENT-03 "AF-SELFTEST-99 isn't a rule"
expect AF-AGENT-03 "scripts/ci/selftest-missing.sh doesn't exist"
expect AF-AGENT-03 "the link target selftest-missing.md doesn't exist"
expect AF-AGENT-03 "./gradlew has no task selftestMissingTask"

# --- Every rule has a plant -------------------------------------------------------------------------------------------
status=0
for id in $(sed -n 's/^## \(AF-[A-Z0-9]*-[0-9]*\)$/\1/p' "$repo/docs/RULES.md"); do
    if ! cut -f1 "$expectations" | grep -qx "$id"; then
        echo "MISSING PLANT  $id: add a violation of it to scripts/ci/selftest-rules.sh"
        status=1
    fi
done

# --- Run the checks ---------------------------------------------------------------------------------------------------
# The builds run one after another in two copies, and each would leave a Gradle daemon and a Kotlin daemon of up to
# 4 GB behind: together more than a private repository's runner has (7 GB), which kills the job without a message.
# Kotlin compiles in Gradle's own JVM, and that JVM exits after each build.
gradle_memory="--no-daemon -Pkotlin.compiler.execution.strategy=in-process"
log="$work/selftest.log"
echo "Running the checks in $work …"
if (cd "$work" && unset SIGNING_STORE_FILE SIGNING_STORE_PASSWORD SIGNING_KEY_ALIAS SIGNING_KEY_PASSWORD &&
    RELEASE_TAG=v9.9.9 ./gradlew $gradle_memory --continue --console=plain -Panikanso.strictExperimentalApis=true \
    -Panikanso.sample.offline=true \
    :architecture-tests:test assertModuleGraph checkLocales checkHardcodedStrings \
    checkGraphQlOperations checkRulesDoc :core:database:checkReleasedSchemas \
    :core:network:checkLiveSchema -x :core:network:downloadLiveSchema \
    :app:shared:checkLicences :app:android:checkMinSdkFloor :app:android:checkRelease) >"$log" 2>&1; then
    echo "FAIL  the build passed with every rule broken"
    exit 1
fi
echo "Building the release twice in $repro …"
# The compare keeps its second build when the APKs differ; TMPDIR puts it in the first copy, which cleanup deletes.
if (cd "$repro" && unset SIGNING_STORE_FILE SIGNING_STORE_PASSWORD SIGNING_KEY_ALIAS SIGNING_KEY_PASSWORD &&
    TMPDIR="$work" ./gradlew $gradle_memory --console=plain -Panikanso.reproducible=true \
    :app:android:checkReproducibleRelease) >>"$log" 2>&1; then
    echo "FAIL  the release was reproducible with a time stamp in it"
    exit 1
fi

echo "Checking the permissions against a policy that lacks one …"
if (cd "$repro" && ./gradlew $gradle_memory --console=plain :app:android:checkPermissions) >>"$log" 2>&1; then
    echo "FAIL  the permission check passed a policy that lacks one"
    exit 1
fi

echo "Checking the baseline profile against a build that lacks one of its classes …"
if (cd "$repro" && ./gradlew $gradle_memory --console=plain :app:android:checkBaselineProfiles) >>"$log" 2>&1; then
    echo "FAIL  the profile check passed a class that is gone"
    exit 1
fi

echo "Sending a request in the Offline sample …"
refusal_log="$work/selftest-refusal.log"
if (cd "$repro" && ./gradlew $gradle_memory --console=plain :core:network:jvmTest --tests '*SelftestRefusalTest') \
    >"$refusal_log" 2>&1; then
    echo "FAIL  the Offline sample sent a request"
    exit 1
fi
# The build names only the exception; the test's report has its message.
refusal_report="$repro/core/network/build/test-results/jvmTest/TEST-dev.vlamikx.anikanso.core.network.SelftestRefusalTest.xml"
if [ -f "$refusal_report" ]; then
    cat "$refusal_report" >>"$log"
else
    echo "FAIL  the planted request was never sent. The build says:"
    grep -A 20 -E '^(e:|FAILURE:)' "$refusal_log" || tail -n 40 "$refusal_log"
fi

echo "Running the smoke test against a flow that fails …"
if PATH="$smoke/bin:$PATH" SMOKE_ATTEMPTS=1 OFFLINE_SAMPLE=true "$work/scripts/ci/android-smoke.sh" "$smoke/apk" "$smoke/mapping.txt" \
    "$smoke/work" >>"$log" 2>&1; then
    echo "FAIL  the smoke test passed with a flow that fails"
    exit 1
fi
echo "Running the desktop smoke test against an app that dies at start …"
if PATH="$desktop/bin:$PATH" "$work/scripts/ci/desktop-smoke.sh" "$desktop/AniKanso" "$desktop/work" \
    >>"$log" 2>&1; then
    echo "FAIL  the desktop smoke test passed with an app that dies at start"
    exit 1
fi

echo "Timing a desktop app over the budget of a release …"
if PATH="$desktop/bin:$PATH" OFFLINE_SAMPLE=true FAIL_OVER_BUDGET=true "$work/scripts/ci/desktop-smoke.sh" \
    "$desktop/slow" "$desktop/work" >>"$log" 2>&1; then
    echo "FAIL  the desktop smoke test passed an app over the budget"
    exit 1
fi

echo "Linting the workflows …"
if (cd "$work" && scripts/ci/lint-workflows.sh) >>"$log" 2>&1; then
    echo "FAIL  the workflow linter passed a step with inline logic"
    exit 1
fi

echo "Checking the agent context …"
# The check reads what git tracks, so every file of the copy is staged.
if (cd "$work" && git add -A && scripts/ci/check-agent-context.sh) \
    >>"$log" 2>&1; then
    echo "FAIL  the agent context check passed a broken AGENTS.md"
    exit 1
fi

while IFS="$(printf '\t')" read -r id marker; do
    if grep -F "[$id]" "$log" | grep -qF "$marker"; then
        echo "ok    $id"
    else
        echo "FAIL  $id: no [$id] line containing: $marker"
        status=1
    fi
done <"$expectations"

# --- The failure explainer turns the manifest merger's minSdk error into AF-BUILD-01 -----------------------------------
merger_log="$work/selftest-merger.log"
(cd "$work" && ./gradlew $gradle_memory --console=plain :app:android:processDebugMainManifest \
    -x :app:android:checkMinSdkFloor) \
    >"$merger_log" 2>&1 || true
# The merger names the library it met first, checkMinSdkFloor the first by name, so the library is left out.
any_library() { sed 's/that [^ ]* needs/that <library> needs/; s/(required by [^)]*)/(required by <library>)/'; }
own=$(grep -o '\[AF-BUILD-01\].*' "$log" | head -n 1 | any_library)
explained=$("$repo/scripts/ci/explain-failure.sh" "$merger_log" | grep -F '[AF-BUILD-01]' | head -n 1 | any_library || true)
if grep -q 'uses-sdk:minSdkVersion 23 cannot be smaller' "$merger_log" && [ -n "$own" ] && [ "$explained" = "$own" ]; then
    echo "ok    explain-failure.sh maps the manifest merger's minSdk error to the line checkMinSdkFloor prints"
else
    echo "FAIL  explain-failure.sh: expected the line checkMinSdkFloor prints, got: ${explained:-nothing}"
    status=1
fi

if [ "$status" -ne 0 ]; then
    echo "Some rules didn't fail as expected. The build log is $log (run with KEEP=1 to keep it)."
fi
exit "$status"
