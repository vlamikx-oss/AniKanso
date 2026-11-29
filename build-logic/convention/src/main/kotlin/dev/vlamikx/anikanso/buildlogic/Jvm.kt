// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

internal val Project.jvmTargetVersion: String
    get() = libs.version("jvm-target")

/**
 * Runs the compilers on the JDK toolchain from the catalog and makes Kotlin emit the catalog's bytecode target
 * (ADR-0005). Android and desktop modules add their own Java settings on top of this.
 */
internal fun Project.configureJvmToolchain() {
    extensions.configure<JavaPluginExtension> {
        toolchain.languageVersion.set(JavaLanguageVersion.of(libs.version("jdk-toolchain")))
    }
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions.jvmTarget.set(JvmTarget.fromTarget(jvmTargetVersion))
    }
    // CI fails on warnings, so they get fixed instead of piling up. `ciCheck` does the same on any machine, because
    // it has to predict CI. Other local builds only show them.
    val isCi = providers.environmentVariable("CI").map { it.toBoolean() }.orElse(false)
    val runsCiCheck = runsCiCheck
    val failOnWarnings = isCi.map { it || runsCiCheck }
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
        compilerOptions.allWarningsAsErrors.set(failOnWarnings)
    }
}

/**
 * Keeps plain-JVM code to the JDK API of the bytecode target. Without this, code compiled on a newer toolchain could
 * call an API that the JDK a user runs doesn't have. Android compilations see the Android SDK instead.
 */
internal fun KotlinJvmCompilerOptions.restrictJdkApiTo(jvmTarget: String) {
    freeCompilerArgs.add("-Xjdk-release=$jvmTarget")
}

internal fun JavaCompile.restrictJdkApiTo(jvmTarget: String) {
    options.release.set(jvmTarget.toInt())
}
