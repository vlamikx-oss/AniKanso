// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

/**
 * Fails unless the locales Android advertises are exactly the locales the app is translated into (ADR-0015).
 *
 * Android advertises the locales of the app's own resources: AGP's `generateLocaleConfig` writes them into the
 * manifest's `localeConfig`, and the system's per-app language list offers those. The translations are every module's
 * Compose resources. A locale on only one side is a language the system offers but the app doesn't speak, or a
 * translation nobody can pick.
 */
@DisableCachingByDefault(because = "It reads folder names and writes a one-line report.")
abstract class CheckLocalesTask : DefaultTask() {
    /** The root project, which the paths in the messages are relative to. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    /** The files in the app's `values-…` folders. Their folders tell the locales; their contents don't matter. */
    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val androidValues: ConfigurableFileCollection

    /** The files in every module's main `composeResources/values-…` folders. */
    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val composeValues: ConfigurableFileCollection

    /** Written when the check passes, so Gradle skips it until a folder changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val root = rootDirectory.get().asFile

        // Each locale with the files that hold it, relative to the root project.
        fun byLocale(files: Set<File>) = files
            .mapNotNull { file -> localeOfValuesFolder(file.parentFile.name)?.let { it to file.relativeTo(root) } }
            .groupBy({ it.first }, { it.second.invariantSeparatorsPath })
            .mapValues { (_, paths) -> paths.sorted().joinToString() }
        val advertised = byLocale(androidValues.files)
        val translated = byLocale(composeValues.files)

        val problems = buildList {
            for (locale in (translated.keys - advertised.keys).sorted()) {
                val files = translated.getValue(locale)
                add(
                    "[AF-L10N-01] Locale '$locale' is translated, but Android doesn't advertise it, at $files. " +
                        "Fix: add $ANDROID_APP_RES/values-${valuesQualifierOf(locale)}/strings.xml with app_name " +
                        "translated, so the app offers the language, or delete the translation. Why: $STRINGS_ADR",
                )
            }
            for (locale in (advertised.keys - translated.keys).sorted()) {
                add(
                    "[AF-L10N-01] Android advertises locale '$locale', but no module's Compose resources are " +
                        "translated into it, at ${advertised.getValue(locale)}. Fix: add src/commonMain/" +
                        "composeResources/values-${valuesQualifierOf(locale)}/strings.xml to the modules, or delete " +
                        "that folder. Why: $STRINGS_ADR",
                )
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString(separator = "\n"))

        val locales = advertised.keys.sorted().joinToString().ifEmpty { "the default language only" }
        report.get().asFile.writeText("Locales besides the default: $locales\n")
    }
}
