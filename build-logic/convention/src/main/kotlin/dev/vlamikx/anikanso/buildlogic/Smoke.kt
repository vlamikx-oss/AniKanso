// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.api.tasks.Exec
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.process.CommandLineArgumentProvider

private const val CI_SMOKE = "ciSmoke"

/**
 * Registers `ciSmoke`, which runs `.maestro/smoke.yaml` on the release APK `assembleRelease` builds, on the connected
 * device or emulator, through `scripts/ci/android-smoke.sh`. It needs a device, so `ciCheck` doesn't run it. While
 * AniList isn't answering it runs nothing and passes, unless [skipLiveChecksOnOutage] is off. Why it works this way:
 * ADR-0060.
 */
internal fun Project.registerCiSmoke() {
    val workDir = layout.buildDirectory.dir("smoke")
    tasks.register<Exec>(CI_SMOKE) {
        group = "verification"
        description = "Runs the Maestro smoke flow on the minified release APK, on the connected device or emulator."
        executable = isolated.rootProject.projectDirectory.file("scripts/ci/android-smoke.sh").asFile.absolutePath
        environment("SKIP_ON_OUTAGE", skipLiveChecksOnOutage)
        environment("OFFLINE_SAMPLE", offlineSample)
        // A test on a device: its result depends on the device and the API, which Gradle can't compare.
        outputs.upToDateWhen { false }
    }
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        val apks = variant.artifacts.get(SingleArtifact.APK)
        val mapping = variant.artifacts.get(SingleArtifact.OBFUSCATION_MAPPING_FILE)
        tasks.named<Exec>(CI_SMOKE) {
            // The folder is the packaging task's output, so the release APK is built first.
            inputs.dir(apks).withPropertyName("apks")
            // R8's mapping, which the failure names for retracing the crash.
            inputs.file(mapping).withPropertyName("mapping")
            argumentProviders += CommandLineArgumentProvider {
                listOf(apks, mapping, workDir).map { it.get().asFile.absolutePath }
            }
        }
    }
}
