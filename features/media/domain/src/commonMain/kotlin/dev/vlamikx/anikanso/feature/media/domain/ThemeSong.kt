// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

/**
 * An opening or an ending of an anime, and the [url] of its page on AnimeThemes.moe. The [slug] numbers it, such as
 * "OP1" or "ED2". One that [is a spoiler][isSpoiler] gives something about the anime away.
 */
data class ThemeSong(
    val slug: String,
    val title: String?,
    val performers: List<String>,
    /** Those it plays in, such as "1–12, 14–25", "13", or "2–" while it goes on. Null when nobody wrote them down. */
    val episodes: String?,
    val isSpoiler: Boolean,
    val url: String,
)

/**
 * The [episodes] of every version of an opening or ending in one text, each such as "1-12, 14". Ranges that follow each
 * other become one: some have a version for each episode. What isn't only numbers stays as it was written.
 */
fun mergedEpisodes(episodes: List<String>): String? {
    val parts = episodes.flatMap { it.split(',') }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    if (parts.isEmpty()) return null
    val ranges = parts.map { it.toEpisodes() ?: return parts.joinToString { part -> part.replace('-', '–') } }
    return ranges.sortedBy { it.first }.fold(emptyList<IntRange>()) { merged, next ->
        val last = merged.lastOrNull()
        // Not `last + 1`, which overflows for a range without an end.
        if (last == null || next.first - 1 > last.last) {
            merged + listOf(next)
        } else {
            merged.dropLast(1) + listOf(last.first..maxOf(last.last, next.last))
        }
    }.joinToString { it.asText() }
}

/** "3", "1-12", or "2-" for one without an end. Null for anything else. */
private fun String.toEpisodes(): IntRange? {
    val (first, last) = EpisodeRange.matchEntire(this)?.destructured ?: return null
    val start = first.toIntOrNull() ?: return null
    val end = when {
        last.isEmpty() -> start
        last.length == 1 -> Int.MAX_VALUE
        else -> last.drop(1).trim().toIntOrNull() ?: return null
    }
    return (start..end).takeUnless { it.isEmpty() }
}

private fun IntRange.asText(): String = when (last) {
    first -> "$first"
    Int.MAX_VALUE -> "$first–"
    else -> "$first–$last"
}

private val EpisodeRange = Regex("""(\d+)\s*([-–]\s*\d*)?""")
