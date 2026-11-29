// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault

/** Writes `docs/RULES.md` from [AgentRule]. */
@DisableCachingByDefault(because = "It writes one small file into the sources.")
abstract class GenerateRulesDocTask : DefaultTask() {
    @get:Input
    abstract val content: Property<String>

    @get:OutputFile
    abstract val doc: RegularFileProperty

    @TaskAction
    fun generate() = doc.get().asFile.writeText(content.get())
}

/** Fails with `[AF-DOCS-01]` unless `docs/RULES.md` is what [GenerateRulesDocTask] would write. */
@DisableCachingByDefault(because = "It compares one small file and writes a one-line report.")
abstract class CheckRulesDocTask : DefaultTask() {
    @get:Input
    abstract val expected: Property<String>

    /** `docs/RULES.md`, as a collection so that a missing file fails the check, not the task's validation. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val doc: ConfigurableFileCollection

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val file = doc.singleFile
        val what = when {
            !file.isFile -> "$RULES_DOC doesn't exist"
            file.readText() != expected.get() -> "$RULES_DOC doesn't match the rules declared in build-logic"
            else -> null
        }
        if (what != null) throw GradleException(AgentRule.DOCS_01.message(what, where = RULES_DOC))
        report.get().asFile.writeText("$RULES_DOC lists all ${AgentRule.entries.size} rules.\n")
    }
}

/** `generateRulesDoc`, and `checkRulesDoc` in `ciCheck`. */
internal fun Project.registerRulesDocTasks() {
    val docFile = layout.projectDirectory.file(RULES_DOC)
    val generate = tasks.register<GenerateRulesDocTask>("generateRulesDoc") {
        group = "documentation"
        description = "Writes $RULES_DOC from the rules declared in build-logic."
        content.set(renderRulesDoc())
        doc.set(docFile)
    }
    val check = tasks.register<CheckRulesDocTask>("checkRulesDoc") {
        group = "verification"
        description = "Checks that $RULES_DOC lists the rules declared in build-logic."
        expected.set(renderRulesDoc())
        doc.from(docFile)
        mustRunAfter(generate)
        report.set(layout.buildDirectory.file("reports/checkRulesDoc.txt"))
    }
    ciCheck(check)
}
