// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SearchType

/** What a search asks for. [of] makes one, and leaves out what makes no difference. */
data class SearchRequest(
    val type: SearchType,
    /** Empty for the titles that match the [filters] alone. */
    val query: String,
    val filters: SearchFilters = SearchFilters(),
    val sort: SearchSort = SearchSort.RELEVANCE,
) {
    companion object {

        /**
         * The search for [type] by [query], or null when there is nothing to search for. Anime and manga can be browsed
         * by their [filters] alone. People have neither filters nor a [sort], so they need a query.
         */
        fun of(type: SearchType, query: String, filters: SearchFilters, sort: SearchSort): SearchRequest? = when {
            type.mediaType == null -> if (query.isEmpty()) null else SearchRequest(type, query)
            query.isEmpty() && filters.isEmpty -> null
            else -> SearchRequest(type, query, filters, sort.usedFor(query))
        }
    }
}

/** What the anime or manga of a search have in common. One that is null or empty lets everything through. */
data class SearchFilters(
    val formats: Set<MediaFormat> = emptySet(),
    val statuses: Set<MediaStatus> = emptySet(),
    /** The first and the last year they may start in. */
    val fromYear: Int? = null,
    val toYear: Int? = null,
    /** They have every one of these, by AniList's English names. */
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    /** They have none of these. */
    val excludedGenres: Set<String> = emptySet(),
    val excludedTags: Set<String> = emptySet(),
    val country: Country? = null,
) {
    val isEmpty: Boolean get() = this == SearchFilters()

    /** These filters for [type], which has formats of its own. */
    fun keptFor(type: MediaType): SearchFilters = copy(formats = formats intersect type.formats.toSet())
}

/** The countries that AniList's titles come from, by its [code] for each. */
enum class Country(val code: String) { JAPAN("JP"), SOUTH_KOREA("KR"), CHINA("CN"), TAIWAN("TW") }

/** What comes first in the results of a search for anime or manga. */
enum class SearchSort {
    /** The best match for the query. */
    RELEVANCE,
    POPULARITY,
    SCORE,
    TRENDING,
    NEWEST,

    /** From A to Z, in the language that titles are shown in. */
    TITLE,
    ;

    /** This sort, or the most popular first where there is no [query] to be relevant to. */
    fun usedFor(query: String): SearchSort = if (this == RELEVANCE && query.isEmpty()) POPULARITY else this
}

/** The formats that a media of this type can have. */
val MediaType.formats: List<MediaFormat>
    get() = when (this) {
        MediaType.ANIME -> listOf(
            MediaFormat.TV,
            MediaFormat.TV_SHORT,
            MediaFormat.MOVIE,
            MediaFormat.SPECIAL,
            MediaFormat.OVA,
            MediaFormat.ONA,
            MediaFormat.MUSIC,
        )

        MediaType.MANGA -> listOf(MediaFormat.MANGA, MediaFormat.NOVEL, MediaFormat.ONE_SHOT)
    }

/** The type of media that a search for this finds, or null when it finds people. */
val SearchType.mediaType: MediaType?
    get() = when (this) {
        SearchType.ANIME -> MediaType.ANIME
        SearchType.MANGA -> MediaType.MANGA
        SearchType.CHARACTERS, SearchType.STAFF, SearchType.STUDIOS -> null
    }
