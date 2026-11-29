// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.cyclonedx.gradle.CyclonedxDirectTask
import org.cyclonedx.model.Component
import org.gradle.api.Project
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register

/** Where `ciRelease` puts the files of a GitHub Release, relative to the root project. CI uploads all of them. */
internal const val ANDROID_RELEASE_FILES_DIR = "build/release/android"

/**
 * Registers `collectReleaseFiles`, which copies the release's universal APK, its AAB and a CycloneDX SBOM of the
 * release runtime classpath into [ANDROID_RELEASE_FILES_DIR], named `<applicationId>-<versionName>.<apk|aab|cdx.json>`. The
 * release workflow attests and publishes that folder as it is (ADR-0023).
 */
internal fun Project.registerReleaseFiles(applicationId: String, versionName: String): TaskProvider<Sync> {
    val baseName = "$applicationId-$versionName"
    pluginManager.apply("org.cyclonedx.bom")
    val sbom = tasks.named<CyclonedxDirectTask>("cyclonedxDirectBom") {
        // What ships in the APK: the release runtime classpath, without the build tools, tests or lint.
        includeConfigs.set(listOf("releaseRuntimeClasspath"))
        jsonOutput.set(layout.buildDirectory.file("reports/sbom/$baseName.cdx.json"))
        xmlOutput.unsetConvention()
        projectType.set(Component.Type.APPLICATION)
        componentName.set(applicationId)
        componentVersion.set(versionName)
        failOnUnresolvedDependencies.set(true)
    }
    val collect = tasks.register<Sync>("collectReleaseFiles") {
        group = "build"
        description = "Copies the release APK, AAB and SBOM into $ANDROID_RELEASE_FILES_DIR."
        into(isolated.rootProject.projectDirectory.dir(ANDROID_RELEASE_FILES_DIR))
        from(sbom.flatMap { it.jsonOutput })
    }
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        val apks = variant.artifacts.get(SingleArtifact.APK)
        val bundle = variant.artifacts.get(SingleArtifact.BUNDLE)
        collect.configure {
            // The folder holds the one universal APK, next to AGP's metadata and the baseline profile's copy.
            from(apks) {
                include("*.apk")
                rename { "$baseName.apk" }
            }
            from(bundle) { rename { "$baseName.aab" } }
        }
    }
    return collect
}
