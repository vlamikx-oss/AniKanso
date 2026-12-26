// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class CheckLicencesTest {

    @Test
    fun `passes when every licence has a text`() {
        val definitions = definitions(library("a:one", "MIT"), library("a:two", "MIT", "Apache-2.0"))

        assertEquals(emptyList(), violations(definitions))
    }

    @Test
    fun `names a licence without a text once, with the libraries that have it`() {
        val definitions = definitions(library("a:two", "EPL-2.0"), library("a:one", "MIT", "EPL-2.0"))

        val violation = violations(definitions).single()

        assertContains(
            violation,
            "[AF-BUILD-03] the licence \"Eclipse Public License 2.0\" (https://example.org/epl) of a:one, a:two has " +
                "no committed text, at $TEXTS. Fix: check that it's compatible with GPL-3.0-or-later",
        )
        assertContains(violation, "as EPL-2.0.json, like the others, with \"hash\": \"EPL-2.0\"")
        assertContains(violation, "Why: docs/adr/0076-open-source-licences-with-aboutlibraries.md")
    }

    @Test
    fun `counts the libraries of a licence that many have`() {
        val definitions = definitions(*Array(9) { library("a:lib$it", "EPL-2.0") })

        assertContains(violations(definitions).single(), "of a:lib0, a:lib1, a:lib2 and 6 more has no committed text")
    }

    @Test
    fun `an empty text is none, and a licence without an address says so`() {
        val violation = violations(definitions(library("a:one", "blank"))).single()

        assertContains(violation, "the licence \"Blank\" (no address) of a:one has no committed text")
    }

    @Test
    fun `a licence that only a library names has no text either`() {
        val violation = violations(definitions(library("a:one", "MTI"))).single()

        assertContains(violation, "the licence \"MTI\" (no address) of a:one has no committed text")
    }

    @Test
    fun `names a library whose licence asks for a notice that is missing`() {
        val libraries = shippedLibraries(
            definitions(library("a:one", "BSD"), library("a:two", "BSD"), library("a:three", "MIT")),
        )

        val violation = noticeViolations(libraries, mapOf("a:one" to "Copyright (c) 2026 One"), TEXTS).single()

        assertContains(
            violation,
            "[AF-BUILD-03] the library a:two has no copyright notice, which its licence asks for, at " +
                "app/shared/aboutlibraries/notices.json. Fix: copy the notice",
        )
    }

    @Test
    fun `a library that states no notice passes once that is written down`() {
        val libraries = shippedLibraries(definitions(library("a:one", "BSD")))

        assertEquals(emptyList(), noticeViolations(libraries, mapOf("a:one" to null), TEXTS))
    }

    @Test
    fun `names a library without a licence`() {
        val violation = violations(definitions(library("a:one"))).single()

        assertContains(violation, "[AF-BUILD-03] the library a:one names no licence, at $TEXTS. Fix: ")
        assertContains(violation, "app/shared/aboutlibraries/libraries/")
    }

    private fun violations(definitions: String) = licenceViolations(shippedLibraries(definitions), TEXTS)

    private fun library(id: String, vararg licences: String) =
        """{ "uniqueId": "$id", "name": "$id", "licenses": [${licences.joinToString { "\"$it\"" }}] }"""

    /** As AboutLibraries writes them. */
    private fun definitions(vararg libraries: String) = """
        {
          "libraries": [${libraries.joinToString()}],
          "licenses": {
            "Apache-2.0": { "content": "A text", "hash": "Apache-2.0", "name": "Apache License 2.0" },
            "EPL-2.0": { "hash": "EPL-2.0", "url": "https://example.org/epl", "name": "Eclipse Public License 2.0" },
            "BSD": { "content": "Copyright (c) <year> <owner>. \\n\\nThe terms", "hash": "BSD", "name": "BSD License" },
            "MIT": { "content": "A text", "hash": "MIT", "name": "MIT License" },
            "blank": { "content": " ", "hash": "blank", "name": "Blank" }
          }
        }
    """.trimIndent()
}

private const val TEXTS = "app/shared/aboutlibraries/licenses"
