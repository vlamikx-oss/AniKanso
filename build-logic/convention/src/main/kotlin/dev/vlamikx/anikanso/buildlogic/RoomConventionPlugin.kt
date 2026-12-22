// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import androidx.room3.gradle.RoomExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Room 3 for `:core:database`, the one module that declares the database (ADR-0007).
 *
 * KSP runs Room's compiler once per target. The `@Database` class is in `commonMain`, and for each target Room
 * generates the `actual` of its `expect` constructor object, so `expect`/`actual` objects are switched on.
 *
 * Room writes each version's schema to `schemas/`. The files are checked in, so a review shows every schema change
 * and a migration can be written and tested against the version before it. `checkReleasedSchemas` (`[AF-DB-02]`)
 * keeps those of a release as they were. JVM tests find the folder in the system property `anikanso.roomSchemas`.
 */
class RoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpLibraryConventionPlugin::class.java)
        pluginManager.apply("com.google.devtools.ksp")
        pluginManager.apply("androidx.room3")

        extensions.configure<RoomExtension> {
            schemaDirectory(layout.projectDirectory.dir(SCHEMAS_DIR))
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
        registerCheckReleasedSchemas()
        tasks.withType<Test>().configureEach {
            val schemas = layout.projectDirectory.dir(SCHEMAS_DIR)
            inputs.dir(schemas).withPropertyName("roomSchemas").withPathSensitivity(PathSensitivity.RELATIVE)
            systemProperty("anikanso.roomSchemas", schemas.asFile.absolutePath)
            // Room's plugin copies the files after KSP, but doesn't say which tasks read them.
            mustRunAfter(COPY_ROOM_SCHEMAS)
        }
    }
}

/** The folder in the module that holds a file for each schema version. */
internal const val SCHEMAS_DIR = "schemas"

/** The task of Room's plugin that copies the files KSP wrote into [SCHEMAS_DIR]. */
internal const val COPY_ROOM_SCHEMAS = "copyRoomSchemas"
