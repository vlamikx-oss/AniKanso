// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

// One plugin per Layer of a Feature, and one for its `testing`. Each adds the dependencies its module is allowed to have,
// so a build file rarely declares any by hand.

/** The `api` Layer: the Feature's navigation keys and their serializer registration (ADR-0013). */
class FeatureApiConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpLibraryConventionPlugin::class.java)
        pluginManager.apply(SerializationConventionPlugin::class.java)
        applyMetro()

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.commonMain.dependencies {
                api(project(":core:navigation"))
                implementation(libs.library("kotlinx-serialization-core"))
            }
        }
    }
}

/** The `domain` Layer: pure Kotlin, with no DI annotations and no dependency on its own `api` (ADR-0043). */
class FeatureDomainConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpLibraryConventionPlugin::class.java)
        measureCoverage()

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.commonMain.dependencies {
                // `api`, because a repository's failures are `AppError`s, so whoever calls it needs the type.
                api(project(":core:common"))
            }
        }
    }
}

/** The `data` Layer: `internal` implementations of the `domain` interfaces, contributed to the graph (ADR-0030). */
class FeatureDataConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpLibraryConventionPlugin::class.java)
        // Display-only data is cached as a serialised snapshot (ADR-0065).
        pluginManager.apply(SerializationConventionPlugin::class.java)
        applyMetro()
        measureCoverage()

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.commonMain.dependencies {
                // `api`, because the generated providers return `domain` types and `:app:shared` must see them.
                api(project(layerPath("domain")))
                implementation(project(":core:common"))
                implementation(project(":core:database"))
                implementation(project(":core:datastore"))
                implementation(project(":core:network"))
                // For the Feature's sample remote data source alone (`[AF-ARCH-17]`).
                implementation(project(":core:sample"))
                implementation(libs.library("kermit"))
                implementation(libs.library("kotlinx-serialization-core"))
            }
            sourceSets.commonTest.dependencies {
                implementation(project(":core:testing"))
                implementation(libs.library("kotlinx-coroutines-test"))
            }
        }
    }
}

/**
 * The Presentation layer: screens, their ViewModels and Contracts, and the entry installer that adds the screens to
 * the app. Every screen has form-factor previews and screenshot tests with accessibility checks (ADR-0016).
 */
class FeaturePresentationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(ScreenshotTestConventionPlugin::class.java)
        applyMetro()
        measureCoverage()

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.commonMain.dependencies {
                implementation(project(layerPath("api")))
                implementation(project(layerPath("domain")))
                implementation(project(":core:designsystem"))
                implementation(project(":core:navigation"))
                implementation(project(":core:ui"))
                implementation(libs.library("coil-compose"))
                implementation(libs.library("kotlinx-collections-immutable"))
                implementation(libs.library("lifecycle-runtime-compose"))
                implementation(libs.library("metrox-viewmodel-compose"))
            }
            sourceSets.commonTest.dependencies {
                implementation(project(":core:testing"))
            }
        }
    }
}

/** A Feature's `testing`: the fakes of its `api`, for the tests of every module that calls the `api` (ADR-0078). */
class FeatureTestingConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(KmpLibraryConventionPlugin::class.java)

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.commonMain.dependencies {
                // `api`, because a fake implements the contract, and a test tells it which `AppError` to fail with.
                api(project(layerPath("api")))
                api(project(":core:common"))
            }
        }
    }
}
