// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals

class HardcodedStringsTest {
    @Test
    fun `finds a literal shown by Text`() {
        val source = """
            @Composable
            fun Greeting() {
                Text("Hello")
            }
        """.trimIndent()

        assertEquals(listOf(HardcodedString(line = 3, text = "Hello")), findHardcodedStrings(source))
    }

    @Test
    fun `finds literals passed as text, contentDescription or title, across lines`() {
        val source = """
            Text(
                text = "Hello",
            )
            Icon(painter, contentDescription = "Close")
            Window(onCloseRequest = ::exit, title = ${"\"\"\""}My app${"\"\"\""})
        """.trimIndent()

        assertEquals(
            listOf(
                HardcodedString(line = 2, text = "Hello"),
                HardcodedString(line = 4, text = "Close"),
                HardcodedString(line = 5, text = "My app"),
            ),
            findHardcodedStrings(source),
        )
    }

    @Test
    fun `finds the words in a template`() {
        val source = "Text(\"\${count} items\")"

        assertEquals(listOf(HardcodedString(line = 1, text = "\${count} items")), findHardcodedStrings(source))
    }

    @Test
    fun `allows resources, numbers, punctuation and literals that aren't shown`() {
        val source = """
            Text(stringResource(Res.string.hello))
            Text("${'$'}count")
            Text("${'$'}{index + 1}")
            Text(" · ")
            Text("")
            Icon(painter, contentDescription = null)
            logger.d { "Event: ${'$'}event" }
            val key = "header"
            const val SCREEN = "settings-screen"
            Column(Modifier.testTag("settings-theme")) { Header() }
            AnimatedContent(state, label = "list-detail")
            LabeledValue("Status", "Alive")
            Text(text = name)
            Text("←")
        """.trimIndent()

        assertEquals(emptyList(), findHardcodedStrings(source))
    }

    @Test
    fun `ignores comments`() {
        val source = """
            // Text("Hello")
            /* Text("Hello") */
            /** Such as `Text("Hello")`. */
            Text(stringResource(Res.string.hello)) // text = "Hello"
        """.trimIndent()

        assertEquals(emptyList(), findHardcodedStrings(source))
    }

    @Test
    fun `reads past an apostrophe in a backticked name and char literals`() {
        val source = """
            fun `doesn't show it`() = Unit
            val quote = '"'
            val escaped = '\''
            Text("Hello")
        """.trimIndent()

        assertEquals(listOf(HardcodedString(line = 4, text = "Hello")), findHardcodedStrings(source))
    }

    @Test
    fun `keeps counting lines after a raw string and a template with a nested string`() {
        val source = """
            val pattern = ${"\"\"\""}
                a
            ${"\"\"\""}
            val label = "${'$'}{names.joinToString(", ")} more"
            Text("Hello")
        """.trimIndent()

        assertEquals(listOf(HardcodedString(line = 5, text = "Hello")), findHardcodedStrings(source))
    }
}
