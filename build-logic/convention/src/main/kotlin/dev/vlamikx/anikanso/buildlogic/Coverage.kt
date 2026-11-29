// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlinx.kover.gradle.plugin.dsl.KoverProjectExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Makes this Feature Layer's coverage count towards the gate at the root. Its common tests run on the JVM only
 * (ADR-0044), so the JVM is the one variant measured.
 */
internal fun Project.measureCoverage() {
    pluginManager.apply(KOVER)
    extensions.configure<KoverProjectExtension> {
        currentProject {
            createVariant(COVERAGE_VARIANT) { add("jvm") }
        }
    }
    // Writes to the root from here, which Isolated Projects would refuse; it is off (ADR-0036). A new Feature counts
    // without any change at the root.
    rootProject.dependencies.add("kover", rootProject.dependencies.project(mapOf("path" to path)))
}

/**
 * The coverage gate (BLUEPRINT §10): the lines of every Feature's `domain` and `data` and of every ViewModel, run by
 * the tests of all those modules together, must reach [MIN_LINE_COVERAGE] percent. Merging matters: a `domain` has
 * almost no tests of its own, because the tests of its `data` and its ViewModels run its code.
 *
 * `koverVerifyCoverage`, in `ciCheck`, fails below it. `koverHtmlReportCoverage` shows which lines no test runs.
 * Generated code and composables are left out, and so is everything in a Presentation layer but its ViewModels.
 */
internal fun Project.configureCoverageGate() {
    check(this == rootProject) { "The coverage gate is for the root project only." }
    pluginManager.apply(KOVER)
    extensions.configure<KoverProjectExtension> {
        currentProject {
            // Merges the variant of the same name from every project in the `kover` configuration.
            createVariant(COVERAGE_VARIANT) {}
        }
        reports {
            filters {
                includes {
                    classes(
                        "$BASE_PACKAGE.feature.*.domain.*",
                        "$BASE_PACKAGE.feature.*.data.*",
                        // A ViewModel and the lambdas and nested classes compiled out of it.
                        "*ViewModel",
                        "*ViewModel\$*",
                    )
                }
                excludes {
                    annotatedBy("androidx.compose.runtime.Composable")
                    // Apollo's models (`anikanso.apollo` generates them into `<module>.graphql`), Metro's factories.
                    packages("$BASE_PACKAGE.feature.*.data.graphql")
                    classes("*\$\$Metro*", "*MetroFactory*", "*MetroContribution*")
                }
            }
            verify {
                rule("Line coverage of domain, data and ViewModels") {
                    minBound(MIN_LINE_COVERAGE)
                }
            }
        }
    }
    ciCheck("koverVerify${COVERAGE_VARIANT.replaceFirstChar(Char::uppercaseChar)}")
}

private const val KOVER = "org.jetbrains.kotlinx.kover"

/** The Kover variant the Feature Layers measure and the root merges. */
private const val COVERAGE_VARIANT = "coverage"

/** The percentage of lines the tests must run (BLUEPRINT §10). */
private const val MIN_LINE_COVERAGE = 70
