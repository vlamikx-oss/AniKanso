// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.discover.api.ChartKey
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.discover.api.GenreSearchKey
import dev.vlamikx.anikanso.feature.discover.api.SearchKey
import dev.vlamikx.anikanso.feature.discover.api.SeasonalKey
import dev.vlamikx.anikanso.feature.discover.api.TagSearchKey
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.library.api.EditEntryKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds Discover's landing, the screens of one Chart and of the Seasons, and the search. Each takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class DiscoverEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        val editEntry = { mediaId: Int -> navigator.navigate(EditEntryKey(mediaId)) }
        entry<DiscoverKey> {
            DiscoverRoute(
                messages = messages,
                onOpenChart = { chart -> navigator.navigate(ChartKey(chart)) },
                onOpenSeason = { season -> navigator.navigate(SeasonalKey(season.season, season.year)) },
                onOpenSearch = { type -> navigator.navigate(SearchKey(type)) },
                onEditEntry = editEntry,
            )
        }
        entry<ChartKey> { key ->
            ChartRoute(messages, key.chart, onBack = navigator::back, onEditEntry = editEntry)
        }
        entry<SeasonalKey> { key ->
            SeasonalRoute(messages, Season(key.season, key.year), onBack = navigator::back, onEditEntry = editEntry)
        }
        entry<SearchKey> { key ->
            SearchRoute(
                messages,
                SearchStart(key.type),
                focusField = true,
                onBack = navigator::back,
                onEditEntry = editEntry,
            )
        }
        // Someone who comes for a genre or a tag wants its titles, and no keyboard in front of them.
        entry<GenreSearchKey> { key ->
            val start = SearchStart(key.type.toSearchType(), filters = SearchFilters(genres = setOf(key.genre)))
            SearchRoute(messages, start, focusField = false, onBack = navigator::back, onEditEntry = editEntry)
        }
        entry<TagSearchKey> { key ->
            val start = SearchStart(key.type.toSearchType(), filters = SearchFilters(tags = setOf(key.tag)))
            SearchRoute(messages, start, focusField = false, onBack = navigator::back, onEditEntry = editEntry)
        }
    }
}
