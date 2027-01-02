// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.ScopedArtifacts
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.util.zip.ZipFile

/**
 * Fails with `[AF-RELEASE-11]` for every class of the app that a committed baseline or startup profile names and the
 * release build doesn't have (ADR-0077). R8 renames classes, and translates the profile with them, so this reads the
 * classes from before it.
 */
@DisableCachingByDefault(because = "It reads names only, which is faster than a cache.")
abstract class CheckBaselineProfilesTask : DefaultTask() {
    /** The committed profiles. None is fine: the app then starts a little slower. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val profiles: ConfigurableFileCollection

    /** The release build's classes in JARs: those of the modules and of the libraries. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val jars: ListProperty<RegularFile>

    /** And those in folders. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val directories: ListProperty<Directory>

    /** Written when the check passes, so Gradle skips it until a profile or a class changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val classes = jars.get().flatMapTo(mutableSetOf()) { classesInJar(it.asFile) }
        directories.get().flatMapTo(classes) { classesInDirectory(it.asFile) }
        // Without any, the check would blame every line of the profiles.
        check(classes.isNotEmpty()) { "checkBaselineProfiles found no class of the app in the release build." }
        val files = profiles.files.sortedBy { it.name }
        val violations = files.mapNotNull { baselineProfileViolation(it.name, it.readText(), classes) }
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString(separator = "\n"))
        report.get().asFile.writeText("The release build has every class of the app in ${files.size} profiles.\n")
    }
}

/** The app's own classes in [jar], named as in a profile: `dev/vlamikx/anikanso/MainActivity`. */
private fun classesInJar(jar: File): List<String> = ZipFile(jar).use { zip ->
    zip.entries().asSequence().map { it.name }.mapNotNull(::appClassOf).toList()
}

private fun classesInDirectory(directory: File): List<String> =
    directory.walkTopDown().mapNotNull { appClassOf(it.relativeTo(directory).invariantSeparatorsPath) }.toList()

private fun appClassOf(path: String): String? =
    path.takeIf { it.startsWith(APP_CLASSES) && it.endsWith(CLASS_FILE) }?.removeSuffix(CLASS_FILE)

/**
 * The app's classes that a [profile] names, whether a line is for the class or the class is in a method's signature. D8
 * makes some classes only after the ones this is compared with, such as `Foo$$ExternalSyntheticLambda0` for a lambda in
 * `Foo`: those count as the class they are made from.
 */
internal fun appClassesOfProfile(profile: String): Set<String> =
    PROFILE_CLASS.findAll(profile).map { it.groupValues[1].substringBefore(D8_CLASS) }.toSortedSet()

/**
 * The `[AF-RELEASE-11]` message when the [profile] in the file [name] has classes of the app that aren't among the
 * [classes] of the release build, or null when it has none. One message has them all: one fix is for all of them.
 */
internal fun baselineProfileViolation(name: String, profile: String, classes: Set<String>): String? {
    val missing = appClassesOfProfile(profile) - classes
    if (missing.isEmpty()) return null
    val shown = missing.take(MAX_SHOWN).joinToString() + if (missing.size > MAX_SHOWN) " and more" else ""
    val count = if (missing.size == 1) "a class" else "${missing.size} classes"
    return AgentRule.RELEASE_11.message(
        what = "the profile names $count the release build doesn't have: $shown",
        where = "$PROFILE_FOLDER/$name",
    )
}

private val APP_CLASSES = BASE_PACKAGE.replace('.', '/') + "/"
private const val CLASS_FILE = ".class"
private const val D8_CLASS = "$\$ExternalSynthetic"
private const val MAX_SHOWN = 10

/** A class in a profile is written as in bytecode: `L`, the name with slashes, `;`. */
private val PROFILE_CLASS = Regex("L(${Regex.escape(APP_CLASSES)}[^;]+);")

/** Where `generateBaselineProfile` writes the profiles, relative to the root project. */
private const val PROFILE_FOLDER = "app/android/src/release/generated/baselineProfiles"

/**
 * Registers `checkBaselineProfiles` over the release variant's classes. Only `ciRelease` runs it, so a refactor never
 * needs a phone.
 */
internal fun Project.registerCheckBaselineProfiles(): TaskProvider<CheckBaselineProfilesTask> {
    val check = tasks.register<CheckBaselineProfilesTask>("checkBaselineProfiles") {
        group = "verification"
        description = "Checks that the release build has every class of the app that its baseline profiles name."
        profiles.from(
            isolated.rootProject.projectDirectory.dir(PROFILE_FOLDER).asFileTree.matching {
                include("*.txt")
            },
        )
        report.set(layout.buildDirectory.file("reports/checkBaselineProfiles.txt"))
    }
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        variant.artifacts.forScope(ScopedArtifacts.Scope.ALL).use(check).toGet(
            ScopedArtifact.CLASSES,
            CheckBaselineProfilesTask::jars,
            CheckBaselineProfilesTask::directories,
        )
    }
    return check
}
