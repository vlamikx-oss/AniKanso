// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.FileTree
import org.gradle.kotlin.dsl.register

/**
 * The root project's checks, which look across modules. `./gradlew ciCheck` runs them with every module's own.
 *
 * - `checkLocales` (`[AF-L10N-01]`): the locales Android advertises are the locales the app is translated into.
 * - `checkHardcodedStrings` (`[AF-L10N-02]`): no user-facing string is typed into a module's main code.
 * - `checkGraphQlOperations` (`[AF-NET-01]`): every GraphQL operation has exactly one top-level field.
 * - `spotlessCheck`: every Kotlin file and Gradle script is formatted by ktlint.
 * - `koverVerifyCoverage`: the tests run 70% of the lines of every Feature's `domain`, `data` and ViewModels.
 * - `assertModuleGraph`: no module depends on one the Layer rules forbid.
 * - `buildHealth`: the dependency advice of every module, as a report.
 * - `checkRulesDoc` (`[AF-DOCS-01]`): `docs/RULES.md` lists the rules of [AgentRule]; `generateRulesDoc` rewrites it.
 * - The tests of these checks, in `build-logic`.
 *
 * Each module's own checks (detekt, Android Lint, `checkMinSdkFloor`) come from its convention plugin.
 */
class QualityConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        check(this == rootProject) { "anikanso.quality is for the root project only." }

        val checkLocales = tasks.register<CheckLocalesTask>("checkLocales") {
            group = "verification"
            description = "Checks that the locales Android advertises are the locales the app is translated into."
            rootDirectory.set(layout.projectDirectory)
            androidValues.from(
                layout.projectDirectory.dir(ANDROID_APP_RES).asFileTree.matching { include("values-*/**") },
            )
            composeValues.from(moduleMainFiles("composeResources/values-*/**"))
            report.set(layout.buildDirectory.file("reports/checkLocales.txt"))
        }
        ciCheck(checkLocales)

        val checkHardcodedStrings = tasks.register<CheckHardcodedStringsTask>("checkHardcodedStrings") {
            group = "verification"
            description = "Checks that no user-facing string is typed into the code instead of the resources."
            rootDirectory.set(layout.projectDirectory)
            sources.from(moduleMainFiles("kotlin/**/*.kt"))
            report.set(layout.buildDirectory.file("reports/checkHardcodedStrings.txt"))
        }
        ciCheck(checkHardcodedStrings)

        val checkGraphQlOperations = tasks.register<CheckGraphQlOperationsTask>("checkGraphQlOperations") {
            group = "verification"
            description = "Checks that every GraphQL operation has exactly one top-level field."
            rootDirectory.set(layout.projectDirectory)
            documents.from(GraphQlApi.entries.map { graphQlDocuments(it) })
            report.set(layout.buildDirectory.file("reports/checkGraphQlOperations.txt"))
        }
        ciCheck(checkGraphQlOperations)

        configureFormatting()
        configureCoverageGate()
        configureDependencyHealth()
        configureModuleGraphRules()
        registerRulesDocTasks()

        // The checks' own tests live in the included build that holds the checks.
        val buildLogic = gradle.includedBuilds.find { it.name == "build-logic" }
        if (buildLogic != null) ciCheck(buildLogic.task(":convention:test"))
    }
}

/** Why the app's strings live in resources and how its locales are kept: the ADR the string checks cite. */
internal val STRINGS_ADR = AgentRule.L10N_01.why

/**
 * The files under [path] in every module's main source sets (`main`, `commonMain`, `androidMain`, `jvmMain` …), never
 * a test's. Build output, hidden folders and `build-logic` are left out.
 */
internal fun Project.moduleMainFiles(path: String): FileTree =
    isolated.rootProject.projectDirectory.asFileTree.matching {
        include("**/src/main/$path", "**/src/*Main/$path")
        exclude("**/build/**", ".*/**", "build-logic/**")
    }

/** Every module's GraphQL operations and fragments for [api]. Apollo reads both extensions. */
internal fun Project.graphQlDocuments(api: GraphQlApi): FileTree =
    moduleMainFiles("${api.folder}/**/*.graphql") + moduleMainFiles("${api.folder}/**/*.gql")
