// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The `[AF-RELEASE-08]` messages for fixture documents against a small schema. */
class LiveSchemaTest {
    @Test
    fun `passes valid documents, a fragment of another module and one nothing spreads`() {
        val violations = violations(
            file(
                "core/network",
                "Cards",
                "fragment Card on Media { id title { romaji } }\nfragment Lone on Title { romaji }",
            ),
            file("features/media/data", "Media", "query Media(\$id: Int) { Media(id: \$id, sort: [ID]) { ...Card } }"),
        )

        assertEquals(emptyList(), violations)
    }

    @Test
    fun `names the operation, the path of the field and the file for a field the schema lacks`() {
        val violations = violations(
            file(
                "features/media/data",
                "Media",
                "query Fine { Media { id } }\nquery Media {\n  Media { title { native } }\n}",
            ),
        )

        assertEquals(
            listOf(
                "[AF-RELEASE-08] AniList's live schema rejects query Media, field Media.title.native: Can't query " +
                    "`native` on type `Title`, at features/media/data/src/commonMain/graphql/Media.graphql:3. " +
                    "Fix: change the operation, or refresh the committed schema with ./gradlew " +
                    ":core:network:downloadServiceApolloSchemaFromIntrospection " +
                    "(downloadAnimethemesApolloSchemaFromIntrospection for AnimeThemes). " +
                    "Why: docs/adr/0031-apollo-default-engines.md",
            ),
            violations,
        )
    }

    @Test
    fun `reports a fragment once, where it is, however many modules spread it`() {
        val violations = violations(
            file("core/network", "Cards", "fragment Card on Media { gone }"),
            file("features/a/data", "A", "query A { Media { ...Card } }"),
            file("features/b/data", "B", "query B { Media { ...Card } }"),
        )

        assertEquals(1, violations.size, violations.joinToString("\n"))
        assertContains(
            violations.single(),
            "rejects fragment Card, field gone: Can't query `gone` on type `Media`, at core/network/",
        )
    }

    @Test
    fun `reports arguments, enum values, variables and types the schema lacks`() {
        val violations = violations(
            file("a", "Argument", "query Argument { Media(old: 1) { id } }"),
            file("a", "Value", "query Value { Media(sort: [OLD]) { id } }"),
            file("a", "Variable", "query Variable(\$id: String) { Media(id: \$id) { id } }"),
            file("a", "Type", "fragment Type on Manga { id }"),
        )

        assertEquals(4, violations.size, violations.joinToString("\n"))
        assertContains(violations[1], "query Argument, field Media: Unknown argument `old`")
        assertContains(violations[0], "fragment Type: Cannot find type `Manga`")
        assertContains(violations[2], "query Value, field Media: ")
        assertContains(violations[3], "query Variable, field Media: Variable `id` of type `String`")
    }

    @Test
    fun `reads a module's own fragment when another module has one of the same name`() {
        val violations = violations(
            file("features/a/data", "A", "fragment Shared on Media { id }"),
            file(
                "features/b/data",
                "B",
                "fragment Shared on Title { romaji }\nquery B { Media { title { ...Shared } } }",
            ),
        )

        assertEquals(emptyList(), violations)
    }

    @Test
    fun `allows a deprecated field, which still answers`() {
        assertEquals(emptyList(), violations(file("a", "Old", "query Old { Media { score } }")))
    }

    private fun violations(vararg files: GraphQlFile) = liveSchemaViolations("AniList", files.toList(), SCHEMA)

    private fun file(module: String, name: String, text: String) =
        GraphQlFile("$module/src/commonMain/graphql/$name.graphql", text)

    private companion object {
        const val SCHEMA = """
            type Query { Media(id: Int, sort: [MediaSort]): Media }
            type Media { id: Int! title: Title score: Int @deprecated(reason: "Use another") }
            type Title { romaji: String }
            enum MediaSort { ID }
        """
    }
}
