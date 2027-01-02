// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import androidx.baselineprofile.gradle.producer.BaselineProfileProducerExtension
import com.android.build.api.dsl.TestExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** The Android app that `:baselineprofile` drives and generates the profiles for. */
internal const val PROFILED_APP_PATH = ":app:android"

/**
 * `:baselineprofile`: a test module that runs the app on a device, records the classes and methods a typical session
 * uses, and writes them as the app's baseline and startup profiles (ADR-0034).
 * `./gradlew :app:android:generateBaselineProfile -Panikanso.sample.offline=true` runs it on the connected device or
 * emulator, which must run Android 13 (API 33) or later unless it is rooted.
 */
class BaselineProfileConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.test")
        pluginManager.apply("androidx.baselineprofile")

        extensions.configure<TestExtension> {
            namespace = "$BASE_PACKAGE.baselineprofile"
            compileSdk { fromCatalog(libs) }
            targetProjectPath = PROFILED_APP_PATH

            defaultConfig {
                // Profile capture without root needs Android 13. Older devices fail with a clear message instead.
                minSdk = maxOf(libs.version("android-minSdk").toInt(), PROFILE_CAPTURE_MIN_SDK)
                targetSdk = libs.version("android-targetSdk").toInt()
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
            compileOptions {
                sourceCompatibility = JavaVersion.toVersion(jvmTargetVersion)
                targetCompatibility = JavaVersion.toVersion(jvmTargetVersion)
            }
            lint { configureLint() }
        }
        extensions.configure<BaselineProfileProducerExtension> {
            // The device or emulator that is connected. A Gradle Managed Device would download a system image on
            // every machine that runs it.
            useConnectedDevices = true
        }
        configureJvmToolchain()
        configureModuleChecks()

        dependencies.add("implementation", libs.library("androidx-benchmark-macro-junit4"))
        dependencies.add("implementation", libs.library("androidx-test-ext-junit"))
        dependencies.add("implementation", libs.library("androidx-test-uiautomator"))

        // Nothing here runs without a device, so CI only compiles and analyses it. Both variants have the same sources;
        // the generator runs on `nonMinifiedRelease`. The module's `detektMain` only groups the variants' tasks.
        ciCheck("compileNonMinifiedReleaseKotlin", "detektNonMinifiedRelease")
    }
}

/** The first Android release that lets Macrobenchmark capture a profile from an app on a device that isn't rooted. */
private const val PROFILE_CAPTURE_MIN_SDK = 33
