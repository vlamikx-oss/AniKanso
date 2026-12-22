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
import kotlin.test.assertFalse

/** `checkGraphQlOperations` on fixture documents, in a throwaway project laid out like this one. */
class CheckGraphQlOperationsTest {
    @get:Rule
    val project = TemporaryFolder()

    @Test
    fun `passes when every operation has one top-level field, whatever is nested under it`() {
        setUp()
        document("core/network", "Cards", "fragment MediaCard on Media { id title { romaji english } }")
        document(
            "features/media/data",
            "Media",
            """
            query Media { Media(id: 1) { ...MediaCard characters { nodes { id } } staff { nodes { id } } } }
            query Card { card: Media(id: 1) { ...MediaCard } }
            """,
        )

        assertEquals(TaskOutcome.SUCCESS, check().build().task(":checkGraphQlOperations")?.outcome)
    }

    @Test
    fun `fails naming each operation and its fields, and counts aliases`() {
        setUp()
        document("features/media/data", "Two", "query Fine { Viewer { id } }\nquery Two { Media { id } Viewer { id } }")
        document(
            "features/library/data",
            "Aliases",
            "mutation Save { first: SaveMediaListEntry { id } second: SaveMediaListEntry { id } }",
        )

        val output = check().buildAndFail().output

        assertContains(
            output,
            "[AF-NET-01] query Two has 2 top-level fields: Media, Viewer, at " +
                "features/media/data/src/commonMain/graphql/Two.graphql:2. Fix: split the operation",
        )
        assertContains(
            output,
            "[AF-NET-01] mutation Save has 2 top-level fields: first: SaveMediaListEntry, " +
                "second: SaveMediaListEntry, at " +
                "features/library/data/src/commonMain/graphql/Aliases.graphql:1.",
        )
        assertContains(output, "Why: docs/adr/0073-")
        assertFalse("query Fine" in output, "An operation with one field was reported.")
    }

    @Test
    fun `looks into the fragments spread at the root, inline, nested and from another module`() {
        setUp()
        document("core/network", "Roots", "fragment Outer on Query { ...Inner Viewer { id } }")
        document("core/network", "Inner", "fragment Inner on Query { Media { id } }")
        document("features/home/data", "Spread", "query Spread { ...Outer }")
        document("features/home/data", "Inline", "query Inline { Page { total } ... on Query { Media { id } } }")

        val output = check().buildAndFail().output

        assertContains(output, "[AF-NET-01] query Spread has 2 top-level fields: Media, Viewer, at features/home/data")
        assertContains(output, "[AF-NET-01] query Inline has 2 top-level fields: Page, Media, at features/home/data")
    }

    @Test
    fun `reads a module's own fragment when another module has one of the same name`() {
        setUp()
        document("features/a/data", "Shared", "fragment Shared on Query { Media { id } Viewer { id } }")
        document("features/b/data", "Shared", "fragment Shared on Query { Media { id } }")
        document("features/b/data", "Spread", "query Spread { ...Shared }")

        assertEquals(TaskOutcome.SUCCESS, check().build().task(":checkGraphQlOperations")?.outcome)
    }

    @Test
    fun `reads a gql file too, as Apollo does`() {
        setUp()
        file("features/home/data/src/commonMain/graphql/Two.gql").writeText("query Two { Media { id } Viewer { id } }")

        assertContains(check().buildAndFail().output, "[AF-NET-01] query Two has 2 top-level fields: Media, Viewer")
    }

    private fun setUp() {
        file("settings.gradle.kts").writeText("rootProject.name = \"sample\"\n")
        copyVersionCatalogInto(project.root)
        file("build.gradle.kts").writeText("plugins { id(\"anikanso.quality\") }\n")
    }

    private fun document(module: String, name: String, text: String) =
        file("$module/src/commonMain/graphql/$name.graphql").writeText(text.trimIndent())

    private fun file(path: String) = File(project.root, path).apply { parentFile.mkdirs() }

    private fun check(): GradleRunner = GradleRunner.create()
        .withProjectDir(project.root)
        .withPluginClasspath()
        .withArguments("checkGraphQlOperations", "--configuration-cache", "--stacktrace")
}
