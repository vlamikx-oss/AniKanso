// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.api

import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SearchType
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/**
 * The Discover screen. Deep link: `/discover`. The serial name is the link's path, so renaming it
 * breaks the links already shared.
 */
@Serializable
@SerialName("discover")
data object DiscoverKey : NavKey

/** All of one Chart. Deep link: `/chart/{chart}`, with the chart's name, such as `/chart/TOP_100_ANIME`. */
@Serializable
@SerialName("chart")
data class ChartKey(val chart: Chart) : NavKey

/**
 * The anime of one Season. Deep link: `/season/{season}/{year}`, with the season's name, such as `/season/FALL/2026`. A
 * year that has no Seasons to pick opens on the nearest one that has.
 */
@Serializable
@SerialName("season")
data class SeasonalKey(val season: MediaSeason, val year: Int) : NavKey

/** The search, which opens on [type]. Deep link: `/search/{type}`, with the name of the type, such as `/search/ANIME`. */
@Serializable
@SerialName("search")
data class SearchKey(val type: SearchType) : NavKey

/**
 * The search on the [type] of media that has [genre], which is AniList's English name for it. Deep link:
 * `/search-genre/{type}/{genre}`, such as `/search-genre/ANIME/Slice%20of%20Life`.
 */
@Serializable
@SerialName("search-genre")
data class GenreSearchKey(val type: MediaType, val genre: String) : NavKey

/** The same for a [tag]. Deep link: `/search-tag/{type}/{tag}`, such as `/search-tag/MANGA/Food`. */
@Serializable
@SerialName("search-tag")
data class TagSearchKey(val type: MediaType, val tag: String) : NavKey

/** Registers the Feature's keys. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object DiscoverNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(DiscoverKey::class, DiscoverKey.serializer())
            subclass(ChartKey::class, ChartKey.serializer())
            subclass(SeasonalKey::class, SeasonalKey.serializer())
            subclass(SearchKey::class, SearchKey.serializer())
            subclass(GenreSearchKey::class, GenreSearchKey.serializer())
            subclass(TagSearchKey::class, TagSearchKey.serializer())
        }
    }
}
