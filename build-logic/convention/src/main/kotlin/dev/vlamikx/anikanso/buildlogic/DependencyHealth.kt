// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.autonomousapps.DependencyAnalysisExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * The Dependency Analysis Gradle Plugin. Every module applies it through its convention plugin, and the root's
 * `buildHealth` gathers their advice: dependencies that are declared but unused, used but undeclared, or on the
 * wrong configuration.
 */
internal const val DEPENDENCY_ANALYSIS = "com.autonomousapps.dependency-analysis"

/** `buildHealth` in `ciCheck`, report only: it prints its advice and fails on none of it (ADR-0036). */
internal fun Project.configureDependencyHealth() {
    check(this == rootProject) { "buildHealth is for the root project only." }
    pluginManager.apply(DEPENDENCY_ANALYSIS)
    extensions.configure<DependencyAnalysisExtension> {
        // Spike S9 failed: its advice for KMP modules is wrong, so none of it may fail the build.
        issues { all { onAny { severity("warn") } } }
    }
    ciCheck("buildHealth")
}
