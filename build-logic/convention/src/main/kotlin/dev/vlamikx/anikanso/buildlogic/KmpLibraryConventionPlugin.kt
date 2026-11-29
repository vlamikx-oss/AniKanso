// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A Kotlin Multiplatform library for the two targets the template ships: Android and the JVM (ADR-0003).
 *
 * Common tests run on the JVM only. A module that needs tests on the Android host adds
 * `anikanso.android.hosttest` (ADR-0044).
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        pluginManager.apply("com.android.kotlin.multiplatform.library")
        pluginManager.apply("com.android.lint")

        extensions.configure<KotlinMultiplatformExtension> {
            jvm {
                compilerOptions.restrictJdkApiTo(jvmTargetVersion)
                compilations.configureEach {
                    compileJavaTaskProvider?.configure { restrictJdkApiTo(jvmTargetVersion) }
                }
            }
            androidLibrary {
                namespace = modulePackage
                compileSdk = libs.version("android-compileSdk").toInt()
                minSdk = libs.version("android-minSdk").toInt()
                lint { configureLint() }
            }
            sourceSets.commonTest.dependencies {
                implementation(kotlin("test"))
            }
        }
        configureJvmToolchain()
        configureModuleChecks()

        ciCheck(JVM_TEST, COMPILE_ANDROID_MAIN, LINT_ANDROID_MAIN)
    }
}

/** Android Lint on the Android side of the module: what `androidMain` and the common code it compiles call. */
private const val LINT_ANDROID_MAIN = "lintAndroidMain"

/** The task that runs the common tests, on the JVM. */
internal const val JVM_TEST = "jvmTest"

/** No Android host test compiles the Android side of a pure module, so `ciCheck` compiles it. */
private const val COMPILE_ANDROID_MAIN = "compileAndroidMain"

internal fun KotlinMultiplatformExtension.androidLibrary(
    configure: KotlinMultiplatformAndroidLibraryTarget.() -> Unit,
) {
    (this as ExtensionAware).extensions.configure("android", configure)
}
