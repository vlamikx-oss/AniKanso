// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.description

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * AniList's HTML as text for the screen: bold, italic, links and line breaks. Pictures and everything else are left out.
 *
 * Compose reads HTML with `AnnotatedString.fromHtml` on Android only, so this does it for both platforms.
 *
 * AniList marks a spoiler as `<span class='markdown_spoiler'>`. The spoilers count from 0, and [appendSpoiler] puts
 * something in the place of each that isn't in [revealed].
 */
internal fun parseDescription(
    html: String,
    linkStyles: TextLinkStyles?,
    onOpenLink: (String) -> Unit,
    revealed: Set<Int> = emptySet(),
    appendSpoiler: AnnotatedString.Builder.(index: Int) -> Unit,
): AnnotatedString {
    val parser = DescriptionParser(revealed, appendSpoiler) { url ->
        LinkAnnotation.Url(url, linkStyles) { onOpenLink(url) }
    }
    var end = 0
    for (tag in Tag.findAll(html)) {
        parser.text(html.substring(end, tag.range.first))
        // A comment has no name.
        tag.groups[NAME]?.let { name ->
            val isClosing = tag.groupValues[SLASH].isNotEmpty()
            if (isClosing) {
                parser.close(name.value.lowercase())
            } else {
                parser.open(name.value.lowercase(), attributes = tag.groupValues[ATTRIBUTES])
            }
        }
        end = tag.range.last + 1
    }
    parser.text(html.substring(end))
    return parser.finish()
}

private class DescriptionParser(
    private val revealed: Set<Int>,
    private val appendSpoiler: AnnotatedString.Builder.(index: Int) -> Unit,
    private val link: (String) -> LinkAnnotation.Url,
) {
    private val builder = AnnotatedString.Builder()
    private val open = mutableListOf<Element>()
    private var spoilers = 0

    // White space is written only once something follows it, as a browser does.
    private var pendingBreaks = 0
    private var pendingSpace = false

    private val isHidden: Boolean get() = open.any { it.isHidden }

    fun text(html: String) {
        if (isHidden) return
        for (part in WhiteSpace.split(html.decodeEntities()).withIndex()) {
            // Between two parts there was white space.
            if (part.index > 0) pendingSpace = true
            if (part.value.isNotEmpty()) write { append(part.value) }
        }
    }

    fun open(name: String, attributes: String) {
        when (name) {
            "br" -> addBreaks(1)

            "li" -> {
                breakLine(1)
                if (!isHidden) write { append("• ") }
            }

            in Paragraphs -> breakLine(2)
        }
        if (name in WithoutEnd) return

        val spoiler = if (name == "span" && SPOILER in attributes) spoilers++ else null
        val isHidden = spoiler != null && spoiler !in revealed
        if (spoiler != null && isHidden && !this.isHidden) write { appendSpoiler(spoiler) }
        val url = if (name == "a") attributes.webAddress() else null
        open += Element(name, isSpoiler = spoiler != null, isHidden = isHidden, url = url)
    }

    /** What isn't closed in the order it was opened in is closed with what is around it. */
    fun close(name: String) {
        if (name in Paragraphs) breakLine(2)
        val index = open.indexOfLast { it.name == name }
        // Only its own end closes a spoiler, or a mistake in the HTML would give it away.
        if (index < 0 || (index + 1..open.lastIndex).any { open[it].isSpoiler }) return
        while (open.size > index) end(open.removeAt(open.lastIndex))
    }

    fun finish(): AnnotatedString {
        while (open.isNotEmpty()) end(open.removeAt(open.lastIndex))
        return builder.toAnnotatedString()
    }

    private fun end(element: Element) {
        val start = element.start ?: return
        when {
            element.name in Bold -> builder.addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, builder.length)
            element.name in Italic -> builder.addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, builder.length)
            element.url != null -> builder.addLink(link(element.url), start, builder.length)
        }
    }

    private fun addBreaks(count: Int) {
        if (!isHidden) pendingBreaks = minOf(pendingBreaks + count, MAX_BREAKS)
    }

    /** At least [count] breaks: those of a paragraph's end and of the next one's start are the same. */
    private fun breakLine(count: Int) {
        if (!isHidden) pendingBreaks = maxOf(pendingBreaks, count)
    }

    private fun write(append: AnnotatedString.Builder.() -> Unit) {
        if (builder.length > 0) {
            if (pendingBreaks > 0) {
                builder.append("\n".repeat(pendingBreaks))
            } else if (pendingSpace) {
                builder.append(' ')
            }
        }
        pendingBreaks = 0
        pendingSpace = false
        open.forEach { if (it.start == null) it.start = builder.length }
        builder.append()
    }

    private class Element(val name: String, val isSpoiler: Boolean, val isHidden: Boolean, val url: String?) {
        /** Where its first text is, once it has any. */
        var start: Int? = null
    }
}

/** The address of a link to the web. Any other kind could make the device do something else than open a page. */
private fun String.webAddress(): String? {
    val match = Address.find(this) ?: return null
    val url = match.groupValues.drop(1).first { it.isNotEmpty() }.decodeEntities().trim()
    return url.takeIf { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
}

private fun String.decodeEntities(): String = if ('&' !in this) {
    this
} else {
    Entity.replace(this) { entity ->
        val name = entity.groupValues[1]
        val code = when {
            name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(radix = 16)
            name.startsWith("#") -> name.drop(1).toIntOrNull()
            else -> null
        }
        NamedEntities[name] ?: code?.toText() ?: entity.value
    }
}

/** The character of a code point, or null for one that isn't any. */
private fun Int.toText(): String? = when (this) {
    in 1..<FIRST_SURROGATE, in LAST_SURROGATE + 1..<FIRST_PAIR -> toChar().toString()

    in FIRST_PAIR..LAST_PAIR -> {
        val offset = this - FIRST_PAIR
        charArrayOf(
            (FIRST_SURROGATE + (offset shr PAIR_BITS)).toChar(),
            (FIRST_LOW_SURROGATE + (offset and PAIR_MASK)).toChar(),
        ).concatToString()
    }

    else -> null
}

/** A comment, or a tag: whether it closes, its name and its attributes. */
private val Tag = Regex("""<!--[\s\S]*?-->|<(/?)([a-zA-Z][a-zA-Z0-9]*)((?:"[^"]*"|'[^']*'|[^>"'])*+)>""")
private const val SLASH = 1
private const val NAME = 2
private const val ATTRIBUTES = 3

private val Address = Regex("""\bhref\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s"'>]+))""", RegexOption.IGNORE_CASE)
private val Entity = Regex("&(#[xX]?[0-9a-fA-F]+|[a-zA-Z]+);")

/** A space that doesn't break is no white space here, as in HTML. */
private val WhiteSpace = Regex("""[ \t\r\n]+""")

/** The class of a spoiler. */
private const val SPOILER = "markdown_spoiler"

private val Bold = setOf("b", "strong", "h1", "h2", "h3", "h4", "h5", "h6")
private val Italic = setOf("i", "em")
private val Paragraphs =
    setOf("p", "div", "center", "blockquote", "pre", "ul", "ol", "hr", "h1", "h2", "h3", "h4", "h5", "h6")
private val WithoutEnd = setOf("br", "hr", "img", "input", "source")

/** An empty line at most. AniList's people often add several. */
private const val MAX_BREAKS = 2

/** The ones AniList writes, and those that its people do. */
private val NamedEntities = mapOf(
    "amp" to "&",
    "lt" to "<",
    "gt" to ">",
    "quot" to "\"",
    "apos" to "'",
    "nbsp" to "\u00A0",
    "ndash" to "–",
    "mdash" to "—",
    "hellip" to "…",
    "lsquo" to "‘",
    "rsquo" to "’",
    "ldquo" to "“",
    "rdquo" to "”",
    "eacute" to "é",
    "times" to "×",
)

// How UTF-16 writes a code point above 0xFFFF: as a pair of surrogates.
private const val FIRST_SURROGATE = 0xD800
private const val FIRST_LOW_SURROGATE = 0xDC00
private const val LAST_SURROGATE = 0xDFFF
private const val FIRST_PAIR = 0x10000
private const val LAST_PAIR = 0x10FFFF
private const val PAIR_BITS = 10
private const val PAIR_MASK = 0x3FF

/** Whether AniList's [html] has any text to show, a spoiler included. One that is only a picture has none. */
fun hasDescriptionText(html: String): Boolean =
    parseDescription(html, linkStyles = null, onOpenLink = {}, appendSpoiler = { append("?") }).isNotEmpty()
