// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** `generateRulesDoc` and `checkRulesDoc` in a throwaway project that holds only the rules index. */
class RulesDocTest {
    @get:Rule
    val project = TemporaryFolder()

    @Test
    fun `the generated index lists every rule with its fix and ADR`() {
        setUp()

        gradle("generateRulesDoc").build()

        val doc = rulesDoc().readText()
        assertContains(doc, "## AF-ARCH-01\n")
        assertContains(doc, "## AF-COROUTINE-01\n")
        assertContains(doc, "- Why: [adr/0043-domain-independent-of-api.md](adr/0043-domain-independent-of-api.md)")
        assertContains(doc, "## AF-RELEASE-05\n")
        assertContains(doc, "- Why: [adr/0060-minified-smoke-test.md](adr/0060-minified-smoke-test.md)")
        assertEquals(TaskOutcome.SUCCESS, gradle("checkRulesDoc").build().task(":checkRulesDoc")?.outcome)
    }

    @Test
    fun `a stale index fails with AF-DOCS-01`() {
        setUp()
        gradle("generateRulesDoc").build()
        rulesDoc().appendText("A rule written by hand.\n")

        val output = gradle("checkRulesDoc").buildAndFail().output

        assertContains(
            output,
            "[AF-DOCS-01] docs/RULES.md doesn't match the rules declared in build-logic, at docs/RULES.md. " +
                "Fix: run ./gradlew generateRulesDoc and commit docs/RULES.md. Why: docs/adr/0035-agent-rule-ids.md",
        )
    }

    @Test
    fun `a missing index fails with AF-DOCS-01`() {
        setUp()

        assertContains(gradle("checkRulesDoc").buildAndFail().output, "[AF-DOCS-01] docs/RULES.md doesn't exist")
    }

    private fun rulesDoc() = File(project.root, "docs/RULES.md")

    private fun setUp() {
        copyVersionCatalogInto(project.root)
        project.newFile("settings.gradle.kts").writeText("rootProject.name = \"rules\"\n")
        project.newFile("build.gradle.kts").writeText("plugins { id(\"anikanso.quality\") }\n")
    }

    private fun gradle(task: String) = GradleRunner.create().withProjectDir(
        project.root,
    ).withPluginClasspath().withArguments(task, "--configuration-cache", "--stacktrace")
}
