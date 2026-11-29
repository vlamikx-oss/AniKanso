// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import androidx.room3.gradle.RoomExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Room 3 for `:core:database`, the one module that declares the database (ADR-0007).
 *
 * KSP runs Room's compiler once per target. The `@Database` class is in `commonMain`, and for each target Room
 * generates the `actual` of its `expect` constructor object, so `expect`/`actual` objects are switched on.
 *
 * Room writes each version's schema to `schemas/`. The files are checked in, so a review shows every schema change
 * and a migration can be written and tested against the version before it.
 */
class RoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpLibraryConventionPlugin::class.java)
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("androidx.room3")

        extensions.configure<RoomExtension> {
            schemaDirectory(layout.projectDirectory.dir("schemas"))
        }
        extensions.configure<KotlinMultiplatformExtension> {
            compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
            sourceSets.commonMain.dependencies {
                // `api`, because the module gives out the database and its DAOs, whose types are Room's.
                api(libs.library("room3-runtime"))
                implementation(libs.library("sqlite-bundled"))
            }
        }
        for (configuration in listOf("kspAndroid", "kspJvm")) {
            dependencies.add(configuration, libs.library("room3-compiler"))
        }
    }
}
