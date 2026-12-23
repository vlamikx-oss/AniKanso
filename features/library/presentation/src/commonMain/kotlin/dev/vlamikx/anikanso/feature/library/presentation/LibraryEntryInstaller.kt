// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.library.api.LibraryKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds the Library. It takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class LibraryEntryInstaller : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<LibraryKey> {
            LibraryRoute(
                // The app has no login screen to open yet.
                onLogIn = {},
                // Nor one with the details of an anime or manga.
                onOpenMedia = {},
                onBrowseDiscover = { navigator.switchTo(DiscoverKey) },
            )
        }
    }
}
