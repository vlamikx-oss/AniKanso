// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import groovy.json.JsonSlurper
import kotlin.test.Test
import kotlin.test.assertEquals

class LicenceNoticesTest {

    @Test
    fun `reads one notice for several libraries, and that one states none`() {
        val json = """
            [
              { "libraries": ["a:one", "a:two"], "source": "somewhere", "notice": "Copyright 2026 A" },
              { "libraries": ["b:none"], "source": "somewhere", "notice": null }
            ]
        """

        val expected = mapOf("a:one" to "Copyright 2026 A", "a:two" to "Copyright 2026 A", "b:none" to null)
        assertEquals(expected, copyrightNotices(json))
    }

    @Test
    fun `each library gets its own notice in the place its licence has for it`() {
        val texts = textsWith(mapOf("a:one" to "Copyright 2026 One & Co. \$1", "a:two" to "Copyright 2026 Two"))

        assertEquals(listOf("MIT\n\nCopyright 2026 One & Co. \$1\n\nThe terms", "Apache <year>"), texts["a:one"])
        assertEquals(listOf("MIT\n\nCopyright 2026 Two\n\nThe terms"), texts["a:two"])
    }

    @Test
    fun `a library that states no notice says so`() {
        assertEquals(listOf("MIT\n\n$NO_NOTICE\n\nThe terms"), textsWith(mapOf("a:two" to null))["a:two"])
    }

    @Test
    fun `a library without an entry keeps the general text`() {
        val general = "MIT\n\nCopyright (c) <year> <copyright holders>\n\nThe terms"
        assertEquals(listOf(general), textsWith(emptyMap())["a:two"])
    }

    /** The texts of each library's licences, read back as the app does: by the licence's key. */
    private fun textsWith(notices: Map<String, String?>): Map<String, List<String>> {
        val root = JsonSlurper().parseText(withNotices(DEFINITIONS, notices)) as Map<*, *>
        val licences = root["licenses"] as Map<*, *>
        return (root["libraries"] as List<*>).associate { value ->
            val library = value as Map<*, *>
            library["uniqueId"] as String to (library["licenses"] as List<*>).map { key ->
                val licence = licences[key] as Map<*, *>
                assertEquals(key, licence["hash"])
                licence["content"] as String
            }
        }
    }
}

private const val DEFINITIONS = """
{
  "libraries": [
    { "uniqueId": "a:one", "licenses": ["MIT", "Apache-2.0"] },
    { "uniqueId": "a:two", "licenses": ["MIT"] }
  ],
  "licenses": {
    "Apache-2.0": { "content": "Apache <year>", "hash": "Apache-2.0", "name": "Apache License 2.0" },
    "MIT": {
      "content": "MIT\n\nCopyright (c) <year> <copyright holders>\n\nThe terms",
      "hash": "MIT",
      "name": "MIT License"
    }
  }
}
"""
