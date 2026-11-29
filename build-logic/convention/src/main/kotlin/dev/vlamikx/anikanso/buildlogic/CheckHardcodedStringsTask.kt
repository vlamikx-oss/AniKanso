// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.SkipWhenEmpty
import org.gradle.api.tasks.TaskAction

/** Fails on a user-facing string typed into the code instead of read from the module's resources (ADR-0015). */
@CacheableTask
abstract class CheckHardcodedStringsTask : DefaultTask() {
    /** The root project, which the paths in the messages are relative to. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    /** Every module's main Kotlin sources. Tests may type what they look for. */
    @get:InputFiles
    @get:SkipWhenEmpty
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    /** Written when the check passes, so Gradle skips it until a source changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val root = rootDirectory.get().asFile
        val problems = sources.files.sorted().flatMap { file ->
            val path = file.relativeTo(root).invariantSeparatorsPath
            val strings = "${path.substringBefore("/src/")}/src/commonMain/composeResources/values/strings.xml"
            findHardcodedStrings(file.readText()).map { found ->
                "[AF-L10N-02] \"${found.text}\" is shown as it is at $path:${found.line}. " +
                    "Fix: add it to $strings (or core/resources if several modules show it) and show it with " +
                    "stringResource(Res.string.<name>), so it can be translated. Why: $STRINGS_ADR"
            }
        }
        if (problems.isNotEmpty()) throw GradleException(problems.joinToString(separator = "\n"))
        report.get().asFile.writeText("Checked ${sources.files.size} files.\n")
    }
}
