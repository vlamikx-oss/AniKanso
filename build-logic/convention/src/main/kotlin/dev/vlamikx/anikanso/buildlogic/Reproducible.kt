// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Project
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.gradle.process.CommandLineArgumentProvider

/** The Gradle property that makes the APK reproducible: `-Panikanso.reproducible=true` (ADR-0034). */
internal const val REPRODUCIBLE_PROPERTY = "anikanso.reproducible"

/** Whether this build was asked for a reproducible APK, as a store that rebuilds from source needs. */
internal val Project.reproducibleBuild: Boolean
    get() = providers.gradleProperty(REPRODUCIBLE_PROPERTY).map { it.toBoolean() }.getOrElse(false)

/**
 * Whether a reproducible build skips the task [name]: every task that compiles, merges or expands the ART profile.
 * Its output, `baseline.prof` in the APK, isn't byte-identical from one machine to the next, so a reproducible APK
 * goes without it (ADR-0034). The `clean…` tasks that delete such a task's old output aren't among them.
 */
internal fun disabledByReproducibleBuild(name: String): Boolean = "ArtProfile" in name && !name.startsWith("clean")

/** Skips the ART-profile tasks of a reproducible build, and deletes what they wrote in an earlier build. */
internal fun Project.skipArtProfileTasks() {
    tasks.named { disabledByReproducibleBuild(it) }.configureEach {
        enabled = false
        // A skipped task leaves the profile of an earlier build in place, and packaging would pack it. Gradle's
        // `clean<Task>` rule deletes it first; a skipped task's dependencies still run. Checked with the
        // configuration cache on.
        dependsOn("clean" + name.replaceFirstChar(Char::uppercase))
    }
}

/**
 * Registers `checkReproducibleRelease`, which builds the release APK again in a copy of the source tree and fails
 * with `[AF-RELEASE-04]` when the two differ. A [signed] APK is compared with apksigcopier, an unsigned one byte for
 * byte, so the check also runs without the signing secrets.
 */
internal fun Project.registerCheckReproducibleRelease(signed: Boolean): TaskProvider<Exec> =
    tasks.register<Exec>("checkReproducibleRelease") {
        group = "verification"
        description = "Builds the release APK again in a copy of the source tree and compares the two."
        dependsOn("assembleRelease")
        val script = isolated.rootProject.projectDirectory.file("scripts/ci/reproducible-compare.sh").asFile
        // AGP's names for the universal release APK of the module `android`.
        val apk = if (signed) "android-release.apk" else "android-release-unsigned.apk"
        val path = layout.buildDirectory.file("outputs/apk/release/$apk")
        argumentProviders += CommandLineArgumentProvider { listOf(path.get().asFile.absolutePath) }
        executable = script.absolutePath
    }
