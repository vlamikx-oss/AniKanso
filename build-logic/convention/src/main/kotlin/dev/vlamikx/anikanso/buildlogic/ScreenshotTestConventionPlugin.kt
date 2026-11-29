// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidHostTestCompilation
import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Screenshot tests with accessibility checks on the Android host: Roborazzi draws each capture with Robolectric, and
 * ATF checks every one of them (ADR-0016). The goldens are in `screenshots/` next to the module's build file, in plain
 * Git. `ciCheck` compares the screens with them, and `recordRoborazziAndroidHostTest` records them again.
 *
 * There are no desktop goldens: the shared UI tests cover desktop (ADR-0049).
 */
class ScreenshotTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpComposeConventionPlugin::class.java)
        pluginManager.apply(AndroidHostTestConventionPlugin::class.java)
        pluginManager.apply("io.github.takahirom.roborazzi")

        extensions.configure<RoborazziExtension> {
            outputDir.set(layout.projectDirectory.dir(GOLDENS_DIR))
        }
        extensions.configure<KotlinMultiplatformExtension> {
            androidLibrary {
                compilations.withType<KotlinMultiplatformAndroidHostTestCompilation>().configureEach {
                    // Robolectric, which draws the screenshots, needs the module's resources and theme.
                    isIncludeAndroidResources = true
                }
            }
            sourceSets.matching { it.name == ANDROID_HOST_TEST }.configureEach {
                dependencies {
                    // `captureFormFactors`, which brings Roborazzi, ATF and Robolectric with it.
                    implementation(project(":core:testing"))
                }
            }
        }
        tasks.withType<Test>().configureEach {
            // Draws shadows and elevation the way a device does, instead of leaving them out.
            systemProperty("robolectric.pixelCopyRenderMode", "hardware")
        }

        ciCheck("verifyRoborazziAndroidHostTest")
    }
}

private const val GOLDENS_DIR = "screenshots"
