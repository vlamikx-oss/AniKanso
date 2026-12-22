// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Fails with `[AF-NET-01]` for every GraphQL operation that doesn't have exactly one top-level field. AniList's rate
 * limit counts those fields, so with one each a request costs one, and the throttle needn't read queries (ADR-0073).
 */
@DisableCachingByDefault(because = "It reads a few small files and writes a one-line report.")
abstract class CheckGraphQlOperationsTask : DefaultTask() {
    /** The root project, which the paths in the messages are relative to. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    /** Every module's operations and fragments. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val documents: ConfigurableFileCollection

    /** Written when the check passes, so Gradle skips it until a document changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val root = rootDirectory.get().asFile
        val files = documents.files.map { GraphQlFile(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }
        val violations = topLevelFieldViolations(files)
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString(separator = "\n"))
        report.get().asFile.writeText("Every operation in ${files.size} files has one top-level field.\n")
    }
}
