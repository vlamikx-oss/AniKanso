// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.desktop.DesktopExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/**
 * The desktop entry point, `:app:desktop`. `./gradlew :app:desktop:run` opens the window (ADR-0041); `ciAssemble`,
 * `ciRelease` and `ciDesktopSmoke` build, package and smoke-test it (ADR-0045, ADR-0049).
 */
class DesktopApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        pluginManager.apply("org.jetbrains.compose")
        applyComposeCompiler()

        configureJvmToolchain()
        configureModuleChecks()
        tasks.withType<KotlinJvmCompile>().configureEach { compilerOptions.restrictJdkApiTo(jvmTargetVersion) }
        tasks.withType<JavaCompile>().configureEach { restrictJdkApiTo(jvmTargetVersion) }

        val version = versionProperties()
        val compose = extensions.getByType<ComposeExtension>()
        // Since Compose 1.13, `compose-ui` carries the renderer's native libraries for every desktop operating system,
        // and packaging keeps only the target's, so there is no `currentOs` runtime to add.
        dependencies.add("implementation", libs.library("compose-ui"))
        (compose as ExtensionAware).extensions.configure<DesktopExtension> {
            application {
                mainClass = "$modulePackage.MainKt"
                // Ending the process calls the C library (ADR-0050), and Skia and SQLite load libraries of their own.
                jvmArgs += "--enable-native-access=ALL-UNNAMED"
                // These reach `run` and every packaged app alike. `main()` hands them to the graph's `BuildInfo`.
                if (offlineSample) jvmArgs += "-D$OFFLINE_SAMPLE_PROPERTY=true"
                jvmArgs += "-D$DESKTOP_CLIENT_ID_PROPERTY=${aniListClientId(DESKTOP_CLIENT_ID_PROPERTY)}"
                jvmArgs += "-D$VERSION_NAME_PROPERTY=${version.getProperty("versionName")}"
                jvmArgs += "-D$VERSION_CODE_PROPERTY=${version.getProperty("versionCode")}"
            }
            configureDesktopPackaging(this, version.getProperty("versionName"))
        }
        val shellLocaleName = MESSAGES_LOCALE_VARIABLES
            .map { name -> providers.environmentVariable(name).filter(String::isNotEmpty) }
            .reduce { first, next -> first.orElse(next) }
        tasks.withType<JavaExec>().matching { it.name == "run" }.configureEach {
            // `run` starts a debug build, which logs what it does. A packaged app never gets this property, so it logs
            // warnings and errors only (ADR-0018).
            systemProperty("anikanso.debug", true)
            // Gradle starts the app with its own locale, not the shell's, so `run` would stay English under a German
            // system. A packaged app reads the system's. Pass the shell's on, so `run` shows the language a user
            // would see (ADR-0015).
            jvmArgumentProviders += ShellLocaleArguments(shellLocaleName)
        }

        ciCheck("test")
    }
}

/** The system properties that give the desktop app the version literals, which Android has in its `BuildConfig`. */
private const val VERSION_NAME_PROPERTY = "anikanso.versionName"
private const val VERSION_CODE_PROPERTY = "anikanso.versionCode"
