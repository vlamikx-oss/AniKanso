// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ArtifactCollection
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.attributes.Attribute
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault

/**
 * Fails with `[AF-BUILD-01]` when the catalog's `android-minSdk` is below the minSdk a library of the app needs
 * (ADR-0004). minSdk is derived from the dependencies, so the fix is always to raise it, never to pin an old library.
 */
@DisableCachingByDefault(because = "It reads a few small manifests and writes a one-line report.")
abstract class CheckMinSdkFloorTask : DefaultTask() {
    /** `android-minSdk` from the catalog. */
    @get:Input
    abstract val catalogMinSdk: Property<Int>

    /** The manifests of the app's libraries, which Gradle extracts from their AARs. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.ABSOLUTE)
    abstract val manifests: ConfigurableFileCollection

    /** Each manifest's path, mapped to the `group:name:version` of the library it came from. */
    @get:Input
    abstract val coordinatesByManifest: MapProperty<String, String>

    /** Written when the check passes, so Gradle skips it until a dependency or the catalog changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        // An Android app always has AARs (Compose, AndroidX), so finding none means the check read nothing.
        check(coordinatesByManifest.get().isNotEmpty()) { "checkMinSdkFloor found no library manifest to read." }
        val requirements = coordinatesByManifest.get().mapNotNull { (path, coordinates) ->
            val minSdk = minSdkOfManifest(java.io.File(path).readText()) ?: return@mapNotNull null
            DependencyMinSdk(coordinates, minSdk)
        }
        val violation = minSdkFloorViolation(catalogMinSdk.get(), requirements)
        if (violation != null) throw GradleException(violation)

        val highest = requirements.maxOfOrNull { it.minSdk } ?: 1
        report.get().asFile.writeText(
            "minSdk ${catalogMinSdk.get()} meets every library; the highest needs $highest.\n",
        )
    }
}

/** The artifact type of a library's extracted manifest, which AGP registers a transform for. */
private val ARTIFACT_TYPE = Attribute.of("artifactType", String::class.java)

/**
 * Registers `checkMinSdkFloor` over the libraries the app is built from, in debug and release. Every manifest merge
 * waits for it, so a too-low minSdk fails with `[AF-BUILD-01]` before the manifest merger's own, less useful error.
 */
internal fun Project.registerCheckMinSdkFloor(): TaskProvider<CheckMinSdkFloorTask> {
    val classpaths = listOf("debugRuntimeClasspath", "releaseRuntimeClasspath").map(::libraryManifestsOf)
    val check = tasks.register<CheckMinSdkFloorTask>("checkMinSdkFloor") {
        group = "verification"
        description = "Checks that android-minSdk in the catalog meets the minSdk of every library of the app."
        catalogMinSdk.set(libs.version("android-minSdk").toInt())
        for (libraryManifests in classpaths) {
            manifests.from(libraryManifests.map { it.artifactFiles })
            coordinatesByManifest.putAll(
                libraryManifests.flatMap { artifacts ->
                    artifacts.resolvedArtifacts.map { results ->
                        results.associate { result ->
                            val id = result.id.componentIdentifier as ModuleComponentIdentifier
                            result.file.absolutePath to "${id.group}:${id.module}:${id.version}"
                        }
                    }
                },
            )
        }
        report.set(layout.buildDirectory.file("reports/checkMinSdkFloor.txt"))
    }
    tasks.named { it.matches(MANIFEST_MERGE) }.configureEach { dependsOn(check) }
    return check
}

/**
 * The manifests AGP extracts from the AARs on the [classpath], one per library. AGP creates the variants'
 * configurations after the plugins have run, so the classpath is looked up when the task needs it.
 */
private fun Project.libraryManifestsOf(classpath: String): Provider<ArtifactCollection> = provider {
    configurations.getByName(classpath).incoming.artifactView {
        attributes { attribute(ARTIFACT_TYPE, "android-manifest") }
        // Project modules take minSdk from the catalog.
        componentFilter { it is ModuleComponentIdentifier }
    }.artifacts
}

/** `processDebugMainManifest`, `processReleaseMainManifest` and so on: where AGP merges the libraries' manifests. */
private val MANIFEST_MERGE = Regex("process[A-Za-z]*MainManifest")
