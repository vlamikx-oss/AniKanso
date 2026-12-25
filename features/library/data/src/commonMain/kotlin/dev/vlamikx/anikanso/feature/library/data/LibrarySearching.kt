// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.LibraryEntryWithMedia
import dev.vlamikx.anikanso.core.database.LibrarySearchQueries
import dev.vlamikx.anikanso.feature.library.domain.LibraryFilters
import kotlinx.serialization.json.Json

/** A `LIKE` pattern for each word of the [query], as [LibrarySearchQueries.search] takes them. */
internal fun searchPatterns(query: String): String = fold(query).split(Spaces).filter { it.isNotEmpty() }
    .map { word -> "%${word.replace(Wildcards) { """\${it.value}""" }}%" }
    .let { Json.encodeToString(it) }

/** Whether this entry gets through the [filters]. The database has looked at the genres already. */
internal fun LibraryEntryWithMedia.passes(filters: LibraryFilters): Boolean = with(filters) {
    val year = media.startYear
    val years = if (fromYear == null && toYear == null) null else (fromYear ?: 0)..(toYear ?: Int.MAX_VALUE)
    (statuses.isEmpty() || entry.status in statuses) &&
        (formats.isEmpty() || media.format in formats) &&
        (airing.isEmpty() || media.status in airing) &&
        (years == null || (year != null && year in years))
}

private val Spaces = Regex("\\s+")

/** What stands for something else in a pattern, the escape itself too. */
private val Wildcards = Regex("""[%_\\]""")
