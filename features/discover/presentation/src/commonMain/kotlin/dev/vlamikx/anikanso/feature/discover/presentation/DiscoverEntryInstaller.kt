// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.discover.api.ChartKey
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.discover.api.SearchKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds Discover's landing, the screen of one Chart and the search. Each takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class DiscoverEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<DiscoverKey> {
            DiscoverRoute(
                messages = messages,
                onOpenChart = { chart -> navigator.navigate(ChartKey(chart)) },
                onOpenSearch = { type -> navigator.navigate(SearchKey(type)) },
            )
        }
        entry<ChartKey> { key ->
            ChartRoute(messages, key.chart, onBack = navigator::back)
        }
        entry<SearchKey> { key ->
            SearchRoute(messages, key.type, onBack = navigator::back)
        }
    }
}
