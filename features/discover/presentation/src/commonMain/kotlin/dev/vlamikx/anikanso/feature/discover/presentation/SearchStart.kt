// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.saveable.listSaver
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.feature.discover.domain.Country
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchSort

/**
 * What a search looks for when it opens. The [query] is there only for a search that is opened again: it goes with the
 * text of the field, which the screen keeps.
 */
internal data class SearchStart(
    val type: SearchType,
    val query: String = "",
    val filters: SearchFilters = SearchFilters(),
    val sort: SearchSort = SearchSort.RELEVANCE,
) {
    companion object {

        /** Keeps it while the system has ended the app in the background: as lists of names, one for each part. */
        val Saver = listSaver<SearchStart, List<String>>(
            save = { start ->
                val filters = start.filters
                listOf(
                    listOf(start.type.name),
                    listOf(start.query),
                    listOf(start.sort.name),
                    filters.formats.map { it.name },
                    filters.statuses.map { it.name },
                    listOfNotNull(filters.fromYear?.toString()),
                    listOfNotNull(filters.toYear?.toString()),
                    filters.genres.toList(),
                    filters.tags.toList(),
                    filters.excludedGenres.toList(),
                    filters.excludedTags.toList(),
                    listOfNotNull(filters.country?.name),
                    listOfNotNull(filters.library?.name),
                )
            },
            restore = { saved ->
                val parts = saved.iterator()
                SearchStart(
                    type = SearchType.valueOf(parts.next().single()),
                    query = parts.next().single(),
                    sort = SearchSort.valueOf(parts.next().single()),
                    filters = SearchFilters(
                        formats = parts.next().map(MediaFormat::valueOf).toSet(),
                        statuses = parts.next().map(MediaStatus::valueOf).toSet(),
                        fromYear = parts.next().singleOrNull()?.toInt(),
                        toYear = parts.next().singleOrNull()?.toInt(),
                        genres = parts.next().toSet(),
                        tags = parts.next().toSet(),
                        excludedGenres = parts.next().toSet(),
                        excludedTags = parts.next().toSet(),
                        country = parts.next().singleOrNull()?.let(Country::valueOf),
                        library = parts.next().singleOrNull()?.let(LibraryFilter::valueOf),
                    ),
                )
            },
        )
    }
}
