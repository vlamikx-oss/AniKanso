// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.description

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlin.test.Test
import kotlin.test.assertEquals

/** What becomes of HTML in the shapes AniList sends it in. */
class DescriptionParserTest {

    @Test
    fun boldAndItalicAndLinksStay() {
        val text = parse(
            "<p><strong>Bounty:</strong> 30, <b>so</b> <em>far</em> and <i>on</i>, says " +
                "<a href=\"https://anilist.co/character/40/Luffy-Monkey\">Luffy</a>. </p>",
        )

        assertEquals("Bounty: 30, so far and on, says Luffy.", text.text)
        assertEquals(listOf("Bounty:", "so"), text.styled { it.fontWeight == FontWeight.Bold })
        assertEquals(listOf("far", "on"), text.styled { it.fontStyle == FontStyle.Italic })
        assertEquals(listOf("Luffy" to "https://anilist.co/character/40/Luffy-Monkey"), text.links())
    }

    @Test
    fun oneStyleInAnotherKeepsBoth() {
        val text = parse("a <b>b <i>c</i></b> <i><a href='https://example.com/?a=1&amp;b=2'>d</a></i>")

        assertEquals("a b c d", text.text)
        assertEquals(listOf("b c"), text.styled { it.fontWeight == FontWeight.Bold })
        assertEquals(listOf("c", "d"), text.styled { it.fontStyle == FontStyle.Italic })
        assertEquals(listOf("d" to "https://example.com/?a=1&b=2"), text.links())
    }

    @Test
    fun linesBreakWhereAniListBreaksThemWithOneEmptyLineAtMost() {
        val cases = mapOf(
            "one<br>two" to "one\ntwo",
            "one<br />\ntwo" to "one\ntwo",
            "one<br><br><br />\n<br>two" to "one\n\ntwo",
            "<p>one</p>\n<p>two</p>" to "one\n\ntwo",
            "<p>one<br></p><p><br>two</p>" to "one\n\ntwo",
            "<ul>\n<li>one</li>\n<li>two</li>\n</ul>\nthree" to "• one\n• two\n\nthree",
            "<h1>one</h1>two" to "one\n\ntwo",
            "<br><p> one\n  two </p><br>" to "one two",
        )
        for ((html, text) in cases) assertEquals(text, parse(html).text, html)
    }

    @Test
    fun picturesAndWhatIsNotTextAreLeftOut() {
        val text = parse(
            "one <img src='https://example.com/a.png' alt=\"a > b\">two<!-- <b>no</b> --> " +
                "<a href=\"https://example.com/\"><img src=\"b.png\"></a>three",
        )

        assertEquals("one two three", text.text)
        assertEquals(emptyList(), text.links())
    }

    @Test
    fun entitiesBecomeWhatTheyStandFor() {
        val text = parse(
            "&quot;Tom &amp; Mia&quot; " +
                "&#039;&#x2019;&rsquo; &lt;b&gt; &hellip; &#128512; &unknown; &#0; R&D",
        )

        assertEquals("\"Tom & Mia\" '’’ <b> … \uD83D\uDE00 &unknown; &#0; R&D", text.text)
    }

    @Test
    fun aSpoilerIsHiddenUntilItIsRevealed() {
        val html = "<p>Fruit: <span class='markdown_spoiler'><span>" +
            "<strong>Nika</strong><br />\na god</span></span>.</p>\n" +
            "<p><span class=\"markdown_spoiler\"><span> He is <a href=\"https://anilist.co/character/1\">Lakan</a>" +
            "</span></span></p>"

        assertEquals("Fruit: [0].\n\n[1]", parse(html).text)
        assertEquals(emptyList(), parse(html).links())
        val first = parse(html, revealed = setOf(0))
        assertEquals("Fruit: Nika\na god.\n\n[1]", first.text)
        assertEquals(listOf("Nika"), first.styled { it.fontWeight == FontWeight.Bold })
        val both = parse(html, revealed = setOf(0, 1))
        assertEquals("Fruit: Nika\na god.\n\nHe is Lakan", both.text)
        assertEquals(listOf("Lakan" to "https://anilist.co/character/1"), both.links())
    }

    /** Whatever is wrong with the HTML, it must not give a spoiler away. */
    @Test
    fun onlyItsOwnEndClosesASpoiler() {
        val cases = mapOf(
            "<p>a <span class='markdown_spoiler'><span>b</p><p>c</span></span> d</p>" to "a [0] d",
            "<i>a <span class='markdown_spoiler'><span>b</i> c</span></span> d" to "a [0] d",
            "a <span class='markdown_spoiler'><span>b</span> c" to "a [0]",
            "a <span class='markdown_spoiler'>b <span class='markdown_spoiler'>c</span> d</span> e" to "a [0] e",
        )
        for ((html, text) in cases) assertEquals(text, parse(html).text, html)
    }

    @Test
    fun whatIsNotClosedInOrderStillReads() {
        val text = parse("a < b <b>c <i>d</b> e</i> f</u> <a href='https://example.com/'>g")

        assertEquals("a < b c d e f g", text.text)
        assertEquals(listOf("c d"), text.styled { it.fontWeight == FontWeight.Bold })
        assertEquals(listOf("g" to "https://example.com/"), text.links())
    }

    @Test
    fun onlyAnAddressOnTheWebIsALink() {
        val text = parse(
            "<a href='javascript:alert(1)'>a</a> <a href='intent://x'>b</a> " +
                "<a>c</a> <a href='HTTP://d.e/'>d</a>",
        )

        assertEquals("a b c d", text.text)
        assertEquals(listOf("d" to "HTTP://d.e/"), text.links())
    }

    private fun parse(html: String, revealed: Set<Int> = emptySet()): AnnotatedString =
        parseDescription(html, linkStyles = null, onOpenLink = {}, revealed) { append("[$it]") }

    private fun AnnotatedString.styled(matches: (SpanStyle) -> Boolean): List<String> =
        spanStyles.filter { matches(it.item) }.sortedBy { it.start }.map { text.substring(it.start, it.end) }

    private fun AnnotatedString.links(): List<Pair<String, String>> = getLinkAnnotations(0, length)
        .map { text.substring(it.start, it.end) to (it.item as LinkAnnotation.Url).url }
}
