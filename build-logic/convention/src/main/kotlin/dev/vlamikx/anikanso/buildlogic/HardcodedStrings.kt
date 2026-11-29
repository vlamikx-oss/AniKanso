// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

/** A string literal shown to the user as it is, instead of read from the module's resources. */
internal data class HardcodedString(val line: Int, val text: String)

/**
 * The string literals in Kotlin [source] that the user would read untranslated (ADR-0015): a literal shown by `Text`
 * or `BasicText`, or passed as `text`, `contentDescription` or `title`, that holds a letter outside its templates.
 * Numbers, punctuation, an empty string and a literal made of templates only are allowed, and comments are skipped.
 *
 * It reads the source, not the compiled code, so a literal that reaches the screen through a constant or another
 * function escapes it. It catches the usual slip: typing the words straight into the composable.
 */
internal fun findHardcodedStrings(source: String): List<HardcodedString> {
    val scan = KotlinScan(source).apply { run() }
    return scan.literals.mapNotNull { literal ->
        val from = maxOf(0, literal.start - CONTEXT)
        val before = String(scan.code, from, literal.start - from)
        if (literal.shown.none(Char::isLetter) || !ShownArgument.containsMatchIn(before)) return@mapNotNull null
        HardcodedString(line = source.lineAt(literal.start), text = literal.text)
    }
}

// What comes just before a literal that is shown as it is: `Text(`, or `text =` and the like but not `text ==`.
private val ShownArgument = Regex("""(\b(Basic)?Text\s*\(|\b(text|contentDescription|title)\s*(?<![=!<>])=)\s*$""")

// The longest code before a literal that [ShownArgument] needs to see.
private const val CONTEXT = 200

private fun String.lineAt(index: Int) = 1 + (0 until index).count { this[it] == '\n' }

/**
 * Walks Kotlin source once. It collects the string literals and keeps a copy of the source, [code], in which comments
 * and literals are blanked, so a pattern over it sees only code.
 */
private class KotlinScan(private val source: String) {
    class Literal(val start: Int, val text: String, val shown: String)

    val literals = mutableListOf<Literal>()
    val code = source.toCharArray()
    private var index = 0

    fun run() = code(untilBrace = false)

    /** Where the line at [index] ends: its `\n`, or the end of the source. */
    private fun endOfLine(): Int = source.indexOf('\n', index).let { if (it < 0) source.length else it }

    /** Code up to the end of the source, or up to the `}` that closes a string template when [untilBrace]. */
    private fun code(untilBrace: Boolean) {
        var depth = 0
        while (index < source.length) {
            when {
                source.startsWith("//", index) -> blank(endOfLine())

                source.startsWith("/*", index) -> blockComment()

                source.startsWith("\"\"\"", index) -> string(raw = true)

                source[index] == '"' -> string(raw = false)

                source[index] == '\'' -> charLiteral()

                // A backticked name, such as a test's, may hold an apostrophe or a quote.
                source[index] == '`' ->
                    index =
                        source.indexOf('`', index + 1).let { if (it < 0) source.length else it + 1 }

                source[index] == '{' -> {
                    depth++
                    index++
                }

                source[index] == '}' -> {
                    if (untilBrace && depth == 0) return
                    depth--
                    index++
                }

                else -> index++
            }
        }
    }

    /** A block comment, which Kotlin lets nest. */
    private fun blockComment() {
        val start = index
        var depth = 0
        while (index < source.length) {
            when {
                source.startsWith("/*", index) -> {
                    depth++
                    index += 2
                }

                source.startsWith("*/", index) -> {
                    depth--
                    index += 2
                    if (depth == 0) break
                }

                else -> index++
            }
        }
        blankFrom(start)
    }

    private fun charLiteral() {
        val start = index
        index++
        // A char literal never spans lines, so a stray apostrophe can't swallow the code after it.
        while (index < source.length && source[index] != '\'' && source[index] != '\n') {
            index += if (source[index] == '\\') 2 else 1
        }
        index++
        blankFrom(start)
    }

    /** A string literal. Its templates are code, scanned as such, and left out of what it shows. */
    private fun string(raw: Boolean) {
        val start = index
        val quote = if (raw) "\"\"\"" else "\""
        index += quote.length
        val text = StringBuilder()
        val shown = StringBuilder()

        // The literal's own characters are blanked piece by piece, so a nested literal's blanking survives.
        fun take(count: Int, show: Boolean) {
            val piece = source.substring(index, minOf(index + count, source.length))
            text.append(piece)
            if (show) shown.append(piece)
            blank(index + piece.length)
        }
        while (index < source.length && !source.startsWith(quote, index)) {
            when {
                !raw && source[index] == '\\' -> take(if (source.startsWith("\\u", index)) 6 else 2, show = false)

                source.startsWith("\${", index) -> {
                    val expression = index
                    index += 2
                    code(untilBrace = true)
                    index++
                    text.append(source, expression, minOf(index, source.length))
                }

                source[index] == '$' && source.getOrNull(index + 1)?.let { it.isLetter() || it == '_' } == true -> {
                    var end = index + 1
                    while (end < source.length && (source[end].isLetterOrDigit() || source[end] == '_')) end++
                    take(end - index, show = false)
                }

                else -> take(1, show = true)
            }
        }
        // A raw string may end in more than three quotes; the extra ones belong to it.
        while (raw && source.startsWith("\"\"\"\"", index)) take(1, show = true)
        index = minOf(index + quote.length, source.length)
        blank(index, from = start, only = quote.length)
        blank(index, from = index - quote.length, only = quote.length)
        literals += Literal(start, text.toString(), shown.toString())
    }

    /** Blanks the characters from [index] to [end], keeping line breaks, and moves past them. */
    private fun blank(end: Int) {
        blank(end, from = index, only = end - index)
        index = end
    }

    private fun blank(end: Int, from: Int, only: Int) {
        for (i in from until minOf(from + only, end, code.size)) if (code[i] != '\n') code[i] = ' '
    }

    private fun blankFrom(start: Int) = blank(index, from = start, only = index - start)
}
