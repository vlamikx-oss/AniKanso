// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A Kotlin Multiplatform library that contains composables.
 *
 * Its strings and other resources go in `src/commonMain/composeResources`, and the generated `Res` class is
 * `internal` to the module (ADR-0015).
 *
 * Its common tests can use `runComposeUiTest`. They run on the JVM with the desktop renderer, offscreen and in AWT's
 * headless mode, so they need no display (ADR-0049).
 */
class KmpComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpLibraryConventionPlugin::class.java)
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        val compose = extensions.getByType<ComposeExtension>()

        extensions.configure<KotlinMultiplatformExtension> {
            androidLibrary {
                // Compose resources reach an Android app as assets, and an Android KMP library only packs assets
                // when its Android resources are on.
                androidResources.enable = true
            }
            sourceSets.commonMain.dependencies {
                implementation(libs.library("compose-runtime"))
                implementation(libs.library("compose-foundation"))
                implementation(libs.library("compose-ui"))
                implementation(libs.library("compose-material3"))
                implementation(libs.library("compose-components-resources"))
                implementation(libs.library("compose-ui-tooling-preview"))
            }
            // Shared UI tests: `runComposeUiTest` in `commonTest`, which runs on the JVM only (ADR-0044). There it
            // draws offscreen with the desktop renderer, so it covers desktop behaviour without a display (ADR-0049).
            sourceSets.commonTest.dependencies {
                implementation(libs.library("compose-ui-test"))
            }
            sourceSets.jvmTest.dependencies {
                // The desktop renderer's native library, for the operating system that runs the tests. CI runs
                // Linux x64.
                implementation(compose.dependencies.desktop.currentOs)
                // `Dispatchers.Main` on the JVM, the Swing event thread the desktop app uses too. It runs without a
                // display.
                implementation(libs.library("kotlinx-coroutines-swing"))
            }
        }
        tasks.withType<Test>().matching { it.name == JVM_TEST }.configureEach {
            // A UI test that reaches for a display fails here as it would on a CI runner, which has none.
            systemProperty("java.awt.headless", true)
        }
        (compose as ExtensionAware).extensions.configure<ResourcesExtension> {
            // The default package comes from the module's name, and every Presentation layer is called
            // `presentation`.
            packageOfResClass = "$modulePackage.generated.resources"
        }
    }
}
