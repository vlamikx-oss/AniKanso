// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType

/** The package every module's own package starts with. */
internal const val BASE_PACKAGE = "dev.vlamikx.anikanso"

/** The Android app ID, which also names the release files. It may differ from [BASE_PACKAGE] (ADR-0025). */
internal const val APPLICATION_ID = "dev.vlamikx.anikanso"

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.version(alias: String): String = findVersion(alias).get().requiredVersion

internal fun VersionCatalog.library(alias: String): Provider<MinimalExternalModuleDependency> = findLibrary(alias).get()

/**
 * The Android platform to compile against, from `android-compileSdk` in the version catalog: `37`, or `37.1` for a
 * minor API level, which libraries such as Compose 1.13 require.
 */
internal fun CompileSdkSpec.fromCatalog(libs: VersionCatalog) {
    val levels = libs.version("android-compileSdk").split('.').map(String::toInt)
    version = release(levels[0]) { minorApiLevel = levels.getOrElse(1) { 0 } }
}

/**
 * Whether the app is built to run on the bundled sample data instead of the live API: `-Panikanso.sample.offline=true`
 * (ADR-0009). Each app hands it to `BuildInfo` in its own way.
 */
internal val Project.offlineSample: Boolean
    get() = providers.gradleProperty(OFFLINE_SAMPLE_PROPERTY).map { it.toBoolean() }.getOrElse(false)

/** The Gradle property behind [offlineSample]. The desktop app reads a system property of the same name. */
internal const val OFFLINE_SAMPLE_PROPERTY = "anikanso.sample.offline"

/** `:features:characters:data` becomes `dev.vlamikx.anikanso.feature.characters.data` (ADR-0027). */
internal val Project.modulePackage: String
    get() = path.split(':')
        .filter { it.isNotEmpty() }
        .joinToString(separator = ".", prefix = "$BASE_PACKAGE.") { if (it == "features") "feature" else it }

/** The path of another Layer of the same Feature: `:features:characters:data` and `domain` give `:features:characters:domain`. */
internal fun Project.layerPath(layer: String): String = "${path.substringBeforeLast(':')}:$layer"
