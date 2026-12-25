// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.feature.discover.domain.GenresAndTags
import dev.vlamikx.anikanso.feature.discover.domain.TagCategory
import kotlinx.serialization.Serializable

/** AniList's genres and tags as the database keeps them, adult ones too, so that turning those on fetches nothing. */
@Serializable
internal data class StoredGenresAndTags(val genres: List<String>, val tags: List<StoredTag>)

/** One tag. The [category] is empty when it has none. */
@Serializable
internal data class StoredTag(val name: String, val category: String, val isAdult: Boolean)

/** What someone may pick: without [showAdult] neither the adult tags nor the adult genre. */
internal fun StoredGenresAndTags.shown(showAdult: Boolean) = GenresAndTags(
    genres = genres.filter { showAdult || it != ADULT_GENRE }.sorted(),
    tags = tags.filter { showAdult || !it.isAdult }
        .groupBy { it.category }
        .map { (category, tags) -> TagCategory(category, tags.map { it.name }.sorted()) }
        .sortedBy { it.name },
)

/** AniList marks its adult tags, but not this genre, which only adult media have. */
private const val ADULT_GENRE = "Hentai"
