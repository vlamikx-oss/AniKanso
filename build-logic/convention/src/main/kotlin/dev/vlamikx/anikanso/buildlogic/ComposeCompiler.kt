// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Project
import org.gradle.api.tasks.PathSensitivity
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/**
 * The Compose compiler with the app's stability configuration, which declares types it doesn't compile, such as
 * `core:model`'s, as stable (ADR-0077). Every convention plugin whose modules contain composables applies it here.
 */
internal fun Project.applyComposeCompiler() {
    pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
    val stabilityConfiguration = isolated.rootProject.projectDirectory.file(STABILITY_CONFIGURATION)
    extensions.configure<ComposeCompilerGradlePluginExtension> {
        stabilityConfigurationFiles.add(stabilityConfiguration)
    }
    // The Compose plugin passes the file's path to the compiler, but doesn't make the file an input: without this, an
    // edit to it compiles nothing again.
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        inputs.file(stabilityConfiguration)
            .withPropertyName("composeStabilityConfiguration")
            .withPathSensitivity(PathSensitivity.RELATIVE)
    }
}

/** The stability configuration, relative to the root project. */
private const val STABILITY_CONFIGURATION = "config/compose/stability.conf"
