// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus

/**
 * What to find in the Library. A title or a synonym has every word of the [query], in any order, in any case and with any
 * accents. An empty query lets everything through.
 */
data class LibrarySearch(val query: String = "", val filters: LibraryFilters = LibraryFilters()) {

    /** Whether there is nothing to search for. */
    val isEmpty: Boolean get() = query.isBlank() && filters.isEmpty
}

/** What the entries of a search have in common. One that is null or empty lets everything through. */
data class LibraryFilters(
    val statuses: Set<MediaListStatus> = emptySet(),
    val formats: Set<MediaFormat> = emptySet(),
    /** Whether the media is out yet. */
    val airing: Set<MediaStatus> = emptySet(),
    /** They have every one of these, by AniList's English names. */
    val genres: Set<String> = emptySet(),
    /** They have none of these. */
    val excludedGenres: Set<String> = emptySet(),
    /** The first and the last year the media may have started in. With either, one whose year is unknown is left out. */
    val fromYear: Int? = null,
    val toYear: Int? = null,
) {
    val isEmpty: Boolean get() = this == LibraryFilters()
}
