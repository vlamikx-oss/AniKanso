// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.architecture

import java.io.File
import kotlin.test.Test

/** How these rules read the project, checked on every OS though CI runs only on Linux. */
class ProjectSourcesTest {
    /**
     * Konsist's module name and project path have the OS's separator. A rule that compares one with a `/` path passes
     * on Linux and fails on Windows, so the rules read the invariant ones from `ProjectSources.kt`.
     */
    @Test
    fun `the rules read module names and paths with a slash on every OS`() {
        val violations = File(ProjectSources.rootDir, "architecture-tests/src/test/kotlin").walkTopDown()
            .filter { it.extension == "kt" && it.name !in NotChecked }
            .sortedBy { it.path }
            .flatMap { file ->
                val text = file.readText().withoutComments()
                RawKonsistPath.findAll(text).map { match ->
                    val name = match.value
                    "${file.name}:${text.lineAt(match.range.first)} reads Konsist's $name. " +
                        "Fix: read invariant${name.replaceFirstChar(Char::uppercase)} from ProjectSources.kt."
                }
            }
            .toList()
        assertNoViolations(violations)
    }
}

/** `ProjectSources.kt` defines the invariant names, and this file spells the raw ones in its pattern. */
private val NotChecked = setOf("ProjectSources.kt", "ProjectSourcesTest.kt")

private val RawKonsistPath = Regex("""\b(moduleName|projectPath)\b""")
