// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchSort

/** A search for anime or manga as AniList takes it. An empty [query] finds everything that the [filters] let through. */
internal data class MediaSearch(
    val type: MediaType,
    val query: String,
    val filters: SearchFilters,
    val order: MediaOrder,
)

/** What AniList can sort a search or a Season by. The names are in the labels of stored lists, so they never change. */
internal enum class MediaOrder {
    RELEVANCE,
    POPULARITY,
    SCORE,
    TRENDING,
    NEWEST,
    START_DATE,
    TITLE_ROMAJI,
    TITLE_ENGLISH,
    TITLE_NATIVE,
}

/** The order of this sort for someone who reads titles in [language]. */
internal fun SearchSort.order(language: TitleLanguage): MediaOrder = when (this) {
    SearchSort.RELEVANCE -> MediaOrder.RELEVANCE
    SearchSort.POPULARITY -> MediaOrder.POPULARITY
    SearchSort.SCORE -> MediaOrder.SCORE
    SearchSort.TRENDING -> MediaOrder.TRENDING
    SearchSort.NEWEST -> MediaOrder.NEWEST
    SearchSort.TITLE -> titleOrder(language)
}

/** From A to Z in [language]. */
internal fun titleOrder(language: TitleLanguage): MediaOrder = when (language) {
    TitleLanguage.ROMAJI, TitleLanguage.ROMAJI_STYLISED -> MediaOrder.TITLE_ROMAJI
    TitleLanguage.ENGLISH, TitleLanguage.ENGLISH_STYLISED -> MediaOrder.TITLE_ENGLISH
    TitleLanguage.NATIVE, TitleLanguage.NATIVE_STYLISED -> MediaOrder.TITLE_NATIVE
}
